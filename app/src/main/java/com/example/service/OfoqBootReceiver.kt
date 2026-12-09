package com.example.service

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.util.Log
import com.example.MainActivity

private const val TAG = "OfoqBootReceiver"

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

        // Default to auto-launch on TV hardware, off on phones unless explicitly enabled
        val shouldAutoLaunch = prefs.getBoolean(MouseControlBus.KEY_AUTO_LAUNCH_BOOT, isTv)
        if (!shouldAutoLaunch) return

        runCatching {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            context.startActivity(launchIntent)
            Log.d(TAG, "Auto-launched Ofoq TV on boot ($action)")
        }.onFailure {
            Log.w(TAG, "Could not auto-launch Ofoq TV on boot", it)
        }
    }
}
