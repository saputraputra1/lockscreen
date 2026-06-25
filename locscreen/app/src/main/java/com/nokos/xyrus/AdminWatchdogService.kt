package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import com.nokos.xyrus.data.Prefs

class AdminWatchdogService : Service() {

    private lateinit var prefs: Prefs
    private lateinit var dpm: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private val handler = Handler(mainLooper)

    private val checkRunnable = object : Runnable {
        override fun run() {
            val isAdmin = dpm.isAdminActive(adminComponent)
            if (!isAdmin && !prefs.isLocked) {
                prefs.isLocked = true
                LockOverlayService.start(this@AdminWatchdogService)
                LockOverlayService.showLockScreen(this@AdminWatchdogService)
            }
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        dpm = getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, DeviceAdminReceiver::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification())
        handler.post(checkRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkRunnable)
        super.onDestroy()
    }

    override fun onBind(p0: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "LocScreen Watchdog",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Memantau status Device Admin"
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setPriority(Notification.PRIORITY_LOW)
        }
            .setContentTitle("LocScreen Watchdog")
            .setContentText("Perlindungan anti-uninstall aktif")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIF_ID = 1003
        private const val CHANNEL_ID = "locscreen_watchdog"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, AdminWatchdogService::class.java))
        }
    }
}
