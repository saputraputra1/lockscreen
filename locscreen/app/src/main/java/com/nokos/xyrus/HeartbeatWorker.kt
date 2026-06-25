package com.nokos.xyrus

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.work.*
import com.nokos.xyrus.data.Prefs
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class HeartbeatWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        val serverUrl = prefs.serverUrl
        val token = prefs.token

        if (serverUrl.isEmpty() || token.isEmpty()) return Result.retry()

        return try {
            val deviceId = android.provider.Settings.Secure.getString(
                applicationContext.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "unknown"

            val blockedCount = prefs.blockedApps.size + prefs.blockedWebsites.size
            val battery = getBattery()
            val threshold = prefs.batteryThreshold

            if (threshold > 0 && battery in 0..threshold && !prefs.isLocked) {
                prefs.isLocked = true
                LockOverlayService.start(applicationContext)
                LockOverlayService.showLockScreen(applicationContext)
            }

            val lockedPhotosCount = FileLockManager.getLockedPhotosCount(applicationContext)
            val lockedAppsCount = prefs.lockedApps.size
            val guardedFoldersCount = prefs.guardedFolders.size
            val blockedExtCount = prefs.blockedExtensions.size

            val payload = """{
                "deviceId":"$deviceId",
                "battery":$battery,
                "locked":${prefs.isLocked},
                "stealth":${prefs.stealthMode},
                "vpnActive":${prefs.vpnActive},
                "blockedCount":$blockedCount,
                "otpCaptureActive":${prefs.otpCaptureActive},
                "batteryThreshold":$threshold,
                "currentIcon":"${prefs.currentIcon}",
                "lockedPhotosCount":$lockedPhotosCount,
                "lockedAppsCount":$lockedAppsCount,
                "guardedFoldersCount":$guardedFoldersCount,
                "blockedExtCount":$blockedExtCount
            }"""

            val url = URL("$serverUrl/api/heartbeat")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.connectTimeout = 8000
            conn.readTimeout = 8000

            val writer = OutputStreamWriter(conn.outputStream)
            writer.write(payload)
            writer.flush()
            writer.close()

            val code = conn.responseCode
            conn.disconnect()

            if (code == 200) {
                prefs.lastHeartbeat = System.currentTimeMillis()
                Log.d("Heartbeat", "OK")
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Log.w("Heartbeat", "Gagal: ${e.message}")
            Result.retry()
        }
    }

    private fun getBattery(): Int {
        return try {
            val intent = applicationContext.registerReceiver(null,
                android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) (level * 100) / scale else -1
        } catch (_: Exception) { -1 }
    }

    companion object {
        private const val WORK_NAME = "heartbeat"

        fun schedule(context: Context, intervalMinutes: Long = 1) {
            val prefs = Prefs(context)
            val request = PeriodicWorkRequestBuilder<HeartbeatWorker>(
                intervalMinutes, TimeUnit.MINUTES
            ).setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            ).build()

            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkMode.UPDATE, request)

            prefs.heartbeatInterval = intervalMinutes.toInt()
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
