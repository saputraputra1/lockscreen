package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.FileObserver
import android.os.IBinder
import android.util.Log
import com.nokos.xyrus.data.Prefs

class FolderGuardService : Service() {

    private lateinit var prefs: Prefs
    private val observers = mutableListOf<FileObserver>()
    private var running = false

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        startForeground(NOTIF_ID, notification)
        running = true
        startWatching()
        return START_STICKY
    }

    override fun onBind(p0: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        running = false
        stopWatching()
    }

    private fun startWatching() {
        stopWatching()
        val folders = prefs.guardedFolders
        val extensions = prefs.blockedExtensions
        if (folders.isEmpty()) return
        if (extensions.isEmpty()) return

        for (folderPath in folders) {
            try {
                val observer = object : FileObserver(folderPath, CREATE or CLOSE_WRITE or MOVED_TO) {
                    override fun onEvent(event: Int, path: String?) {
                        if (!running) return
                        if (path == null) return
                        val fullPath = "$folderPath/$path"
                        val ext = path.substringAfterLast('.', "").lowercase()
                        if (ext.isNotEmpty() && ext in extensions) {
                            Log.d("FolderGuard", "New file with blocked ext: $fullPath")
                            FileLockManager.scanAndLockNewFiles(this@FolderGuardService, folderPath)
                        }
                    }
                }
                observer.startWatching()
                observers.add(observer)
                Log.d("FolderGuard", "Watching: $folderPath")

                FileLockManager.scanAndLockNewFiles(this, folderPath)
            } catch (e: Exception) {
                Log.w("FolderGuard", "Failed to watch $folderPath: ${e.message}")
            }
        }
    }

    private fun stopWatching() {
        for (obs in observers) {
            try {
                obs.stopWatching()
            } catch (_: Exception) {}
        }
        observers.clear()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Folder Guard",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga folder dari file berbahaya"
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
            .setContentTitle("Folder Guard")
            .setContentText("Melindungi folder yang dijaga")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIF_ID = 1006
        private const val CHANNEL_ID = "folderguard_channel"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, FolderGuardService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FolderGuardService::class.java))
        }
    }
}
