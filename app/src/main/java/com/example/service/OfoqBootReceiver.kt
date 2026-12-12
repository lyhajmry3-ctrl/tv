package com.example.service

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.MainActivity

private const val TAG = "OfoqBootReceiver"

/**
 * Resilient TV Boot Receiver.
 * Chinese Android TVs frequently deliver BOOT_COMPLETED before HDMI / DisplayManager
 * finishes initializing, causing single-shot launches to drop into a black screen.
 * We schedule staged launch attempts (immediate + 2.5s + 6s) safely via goAsync().
 */
class OfoqBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isBootAction = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        if (!isBootAction) return

        val prefs = context.getSharedPreferences(MouseControlBus.BOOT_PREFS_NAME, Context.MODE_PRIVATE)
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val shouldAutoLaunch = prefs.getBoolean(MouseControlBus.KEY_AUTO_LAUNCH_BOOT, isTv)
        if (!shouldAutoLaunch) return

        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        val handler = Handler(Looper.getMainLooper())

        fun launchOfoq(stage: String) {
            runCatching {
                val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                }
                appCtx.startActivity(launchIntent)
                Log.d(TAG, "Auto-launched Ofoq TV on boot [$stage] ($action)")
            }.onFailure {
                Log.w(TAG, "Boot auto-launch attempt [$stage] failed", it)
            }
        }

        launchOfoq("immediate")
        handler.postDelayed({ launchOfoq("2.5s") }, 2_500L)
        handler.postDelayed({
            launchOfoq("6.0s")
            runCatching { pendingResult.finish() }
        }, 6_000L)
    }
}
