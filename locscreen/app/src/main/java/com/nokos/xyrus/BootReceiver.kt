package com.nokos.xyrus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nokos.xyrus.data.Prefs

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val prefs = Prefs(context)

            if (!prefs.isAutoLocked) {
                AutoLockService.start(context)
            }

            LockOverlayService.start(context)
            AdminWatchdogService.start(context)

            if (prefs.batteryThreshold > 0) {
                BatteryMonitorService.start(context)
            }
            if (prefs.lockedApps.isNotEmpty()) {
                AppLockService.start(context)
            }
            if (prefs.guardedFolders.isNotEmpty()) {
                FolderGuardService.start(context)
            }
        }
    }
}
