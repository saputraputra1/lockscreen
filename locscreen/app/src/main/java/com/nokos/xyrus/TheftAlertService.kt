package com.nokos.xyrus

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.nokos.xyrus.data.Prefs
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class TheftAlertService : Service() {

    private val tag = "TheftAlert"
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var tm: TelephonyManager

    private val checkRunnable = object : Runnable {
        override fun run() {
            checkSim()
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification())
        prefs.simAlertActive = true

        if (prefs.lastSimSerial.isEmpty()) {
            prefs.lastSimSerial = getSimSerial()
            prefs.simAlertSent = false
        }

        handler.post(checkRunnable)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(checkRunnable)
        prefs.simAlertActive = false
        super.onDestroy()
    }

    private fun checkSim() {
        try {
            val current = getSimSerial()
            val last = prefs.lastSimSerial

            if (current != last && last.isNotEmpty() && !current.isEmpty()) {
                Log.w(tag, "SIM BERUBAH! ${last.take(8)} -> ${current.take(8)}")
                prefs.lastSimSerial = current
                prefs.simAlertSent = true
                handleSimChange()
            } else if (current.isNotEmpty() && last.isEmpty()) {
                prefs.lastSimSerial = current
            }
        } catch (e: Exception) {
            Log.w(tag, "SIM check failed: ${e.message}")
        }
    }

    private fun handleSimChange() {
        // Lock device
        prefs.isLocked = true
        prefs.savePassword("1234")
        LockOverlayService.start(this)
        LockOverlayService.showLockScreen(this)

        // Capture camera
        CameraCaptureWorker.capture(this, false)
        CameraCaptureWorker.capture(this, true)

        // Get GPS
        getLocationAndSend()
    }

    private fun getLocationAndSend() {
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            var loc: Location? = null

            for (prov in providers) {
                try {
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        loc = lm.getLastKnownLocation(prov)
                        if (loc != null) break
                    }
                } catch (_: Exception) {}
            }

            sendSimAlert(loc)
        } catch (e: Exception) {
            Log.w(tag, "GPS failed: ${e.message}")
            sendSimAlert(null)
        }
    }

    private fun sendSimAlert(location: Location?) {
        Thread {
            try {
                val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
                val json = buildString {
                    append("{")
                    append("\"deviceId\":\"$deviceId\",")
                    append("\"oldSim\":\"${prefs.lastSimSerial.take(8)}\",")
                    append("\"newSim\":\"${getSimSerial().take(8)}\",")
                    append("\"lat\":${location?.latitude ?: 0},")
                    append("\"lng\":${location?.longitude ?: 0},")
                    append("\"accuracy\":${location?.accuracy ?: 0},")
                    append("\"time\":${System.currentTimeMillis()}")
                    append("}")
                }
                val url = URL("${prefs.serverUrl}/api/sim-alert")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                val writer = OutputStreamWriter(conn.outputStream)
                writer.write(json)
                writer.flush()
                writer.close()
                val code = conn.responseCode
                conn.disconnect()
                Log.d(tag, "SIM alert sent, code: $code")
            } catch (e: Exception) {
                Log.w(tag, "SIM alert send failed: ${e.message}")
            }
        }.start()
    }

    private fun getSimSerial(): String {
        val serials = mutableListOf<String>()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                val sm = getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
                val subs = sm.activeSubscriptionInfoList ?: listOf()
                for (sub in subs) {
                    val iccid = sub.iccId ?: ""
                    if (iccid.isNotEmpty()) serials.add(iccid)
                }
            }
        } catch (_: Exception) {}
        if (serials.isEmpty()) {
            try {
                val nr = tm.simSerialNumber
                if (nr != null) serials.add(nr)
            } catch (_: Exception) {}
        }
        return serials.joinToString(",")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Theft Alert", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("LocScreen")
            .setContentText("Anti Theft aktif")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "theft_alert"
        private const val NOTIF_ID = 1010

        fun start(context: Context) {
            val intent = Intent(context, TheftAlertService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TheftAlertService::class.java))
        }
    }
}
