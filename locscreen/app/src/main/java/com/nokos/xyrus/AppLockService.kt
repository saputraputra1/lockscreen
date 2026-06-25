package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.nokos.xyrus.data.Prefs

class AppLockService : Service() {

    private lateinit var prefs: Prefs
    private var running = false
    private var lastForegroundPkg = ""

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        startForeground(NOTIF_ID, notification)
        running = true
        monitorLoop()
        return START_STICKY
    }

    override fun onBind(p0: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        running = false
    }

    private fun monitorLoop() {
        Thread {
            while (running) {
                try {
                    if (prefs.lockedApps.isNotEmpty()) {
                        val currentPkg = getForegroundPackage()
                        if (currentPkg != null && currentPkg != lastForegroundPkg) {
                            lastForegroundPkg = currentPkg
                            if (currentPkg in prefs.lockedApps && currentPkg !in prefs.appLockWhitelist) {
                                val timeout = prefs.appLockWhitelist[currentPkg]
                                if (timeout == null || System.currentTimeMillis() > timeout) {
                                    Log.d("AppLock", "Locked app detected: $currentPkg")
                                    showAppLockOverlay(currentPkg)
                                }
                            }
                        }
                    }
                    Thread.sleep(500)
                } catch (e: Exception) {
                    Log.w("AppLock", "Monitor error: ${e.message}")
                }
            }
        }.start()
    }

    private fun getForegroundPackage(): String? {
        return try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - 1000 * 60 * 5,
                now
            )
            if (stats.isNotEmpty()) {
                stats.maxByOrNull { it.lastTimeUsed }?.packageName
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun showAppLockOverlay(packageName: String) {
        val intent = Intent(this, AppLockOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("locked_package", packageName)
        }
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "App Lock Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitoring aplikasi yang dikunci"
                setShowBadge(false)
            }
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setPriority(Notification.PRIORITY_LOW)
        }
        return builder
            .setContentTitle("App Lock")
            .setContentText("Memantau aplikasi terkunci")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIF_ID = 1005
        private const val CHANNEL_ID = "applock_channel"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, AppLockService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AppLockService::class.java))
        }
    }
}
