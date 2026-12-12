package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

private const val TAG = "OfoqInstallReceiver"

sealed interface AppInstallEvent {
    data object PendingUserConfirmation : AppInstallEvent
    data object Success : AppInstallEvent
    data class SignatureConflict(val rawMessage: String) : AppInstallEvent
    data class Failed(val statusCode: Int, val rawMessage: String) : AppInstallEvent
}

object AppInstallEventBus {
    private val _events = MutableSharedFlow<AppInstallEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppInstallEvent> = _events.asSharedFlow()

    fun emit(event: AppInstallEvent) {
        _events.tryEmit(event)
    }
}

/**
 * Receives callbacks from Android's official [PackageInstaller.Session] API.
 * Streaming APK bytes into a PackageInstaller session avoids broken FileProvider /
 * ACTION_VIEW handlers on Chinese Android TV ROMs ("تعذر فتح الحزمة") and returns
 * exact structured conflict/parse status codes.
 */
class OfoqInstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val statusMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        Log.d(TAG, "PackageInstaller callback status=$status message=$statusMsg")

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    runCatching {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(confirmIntent)
                        AppInstallEventBus.emit(AppInstallEvent.PendingUserConfirmation)
                    }.onFailure { err ->
                        Log.e(TAG, "Failed to launch PackageInstaller confirmation activity", err)
                        AppInstallEventBus.emit(
                            AppInstallEvent.Failed(
                                statusCode = PackageInstaller.STATUS_FAILURE,
                                rawMessage = err.localizedMessage ?: "Cannot start installer UI"
                            )
                        )
                    }
                } else {
                    AppInstallEventBus.emit(
                        AppInstallEvent.Failed(
                            statusCode = PackageInstaller.STATUS_FAILURE,
                            rawMessage = "Missing confirmation intent"
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                AppInstallEventBus.emit(AppInstallEvent.Success)
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                AppInstallEventBus.emit(AppInstallEvent.SignatureConflict(statusMsg))
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                AppInstallEventBus.emit(
                    AppInstallEvent.Failed(
                        statusCode = status,
                        rawMessage = statusMsg.ifBlank { "USER_CANCELLED" }
                    )
                )
            }

            else -> {
                val looksLikeConflict = statusMsg.contains("INCOMPATIBLE", ignoreCase = true) ||
                    statusMsg.contains("SIGNATURE", ignoreCase = true) ||
                    statusMsg.contains("CONFLICT", ignoreCase = true)
                if (looksLikeConflict) {
                    AppInstallEventBus.emit(AppInstallEvent.SignatureConflict(statusMsg))
                } else {
                    AppInstallEventBus.emit(AppInstallEvent.Failed(statusCode = status, rawMessage = statusMsg))
                }
            }
        }
    }
}
