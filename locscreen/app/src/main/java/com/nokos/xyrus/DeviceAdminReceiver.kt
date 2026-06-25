package com.nokos.xyrus

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.nokos.xyrus.data.Prefs

class DeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "Device Admin diaktifkan", Toast.LENGTH_SHORT).show()
        AdminWatchdogService.start(context)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        LockOverlayService.start(context)
        LockOverlayService.showLockScreen(context)
        return "\u26A0\uFE0F PERINGATAN! Menonaktifkan admin akan mengunci device dan tidak bisa dibuka tanpa password dari admin panel."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        if (Prefs(context).isLocked) return
        Prefs(context).isLocked = true
        LockOverlayService.start(context)
        LockOverlayService.showLockScreen(context)
    }
}
