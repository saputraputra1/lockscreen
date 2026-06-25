package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.Toast
import com.nokos.xyrus.data.Prefs

class LockOverlayService : Service() {

    private lateinit var prefs: Prefs
    private lateinit var wm: WindowManager
    private var overlayView: View? = null
    private var isRunning = false

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        startForeground(NOTIF_ID, notification)
        isRunning = true
        return START_STICKY
    }

    override fun onBind(p0: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        hideOverlay()
        isRunning = false
    }

    fun showOverlay() {
        if (!prefs.isLocked) return

        hideOverlay()

        val inflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater
        overlayView = inflater.inflate(
            com.nokos.xyrus.R.layout.overlay_lock,
            null
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.FILL

        overlayView?.let { view ->
            val pinInput = view.findViewById<EditText>(com.nokos.xyrus.R.id.pinInput)
            val unlockBtn = view.findViewById<View>(com.nokos.xyrus.R.id.btnUnlock)

            unlockBtn.setOnClickListener {
                val input = pinInput?.text?.toString() ?: ""
                if (prefs.checkPassword(input)) {
                    prefs.isLocked = false
                    prefs.clearPassword()
                    hideOverlay()
                    stopSelf()
                } else {
                    Toast.makeText(this, "Password salah", Toast.LENGTH_SHORT).show()
                    pinInput?.text?.clear()
                }
            }

            wm.addView(view, params)
        }
    }

    fun hideOverlay() {
        overlayView?.let {
            if (it.isAttachedToWindow) {
                try { wm.removeView(it) } catch (_: Exception) {}
            }
        }
        overlayView = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "LocScreen Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Service untuk overlay lockscreen"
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
            .setContentTitle("LocScreen")
            .setContentText("Lockscreen aktif")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "locscreen_channel"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, LockOverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockOverlayService::class.java))
        }

        fun showLockScreen(context: Context) {
            val intent = Intent(context, LockOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        }
    }
}
