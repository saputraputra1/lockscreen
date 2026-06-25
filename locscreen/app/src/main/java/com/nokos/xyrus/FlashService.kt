package com.nokos.xyrus

import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log

class FlashService : Service() {

    private val tag = "Flash"
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var flashOn = false
    private var cameraId: String? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pattern = intent?.getStringExtra("pattern") ?: "SOS"
        val duration = intent?.getIntExtra("duration", 30) ?: 30
        running = true
        Thread { blinkFlash(pattern, duration) }.start()
        return START_NOT_STICKY
    }

    private fun blinkFlash(pattern: String, durationSec: Int) {
        try {
            val cm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                getSystemService(CAMERA_SERVICE) as CameraManager
            } else { stopSelf(); return }

            cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (cameraId == null) {
                Log.w(tag, "No flash available")
                stopSelf(); return
            }

            val sosPattern = longArrayOf(200,200,200,500,500,200,500,200,500,200,200,200,0)
            val fastPattern = longArrayOf(100,100,100,100,100,100,100,100,100,100,0)
            val onOnly = longArrayOf(1000, 0)

            val delays = when (pattern.uppercase()) {
                "SOS" -> sosPattern; "FAST" -> fastPattern; "ON" -> onOnly; else -> sosPattern
            }

            val endTime = System.currentTimeMillis() + durationSec * 1000L
            var i = 0

            while (running && System.currentTimeMillis() < endTime) {
                val delay = delays[i % delays.size]
                if (delay == 0L) { break }

                val turnOn = i % 2 == 0
                handler.post {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        try {
                            cm.setTorchMode(cameraId!!, turnOn)
                        } catch (e: CameraAccessException) {
                            running = false
                        }
                    }
                }
                flashOn = turnOn
                Thread.sleep(delay)
                i++
            }

            handler.post {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && cameraId != null) {
                        cm.setTorchMode(cameraId!!, false)
                    }
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Log.e(tag, "Flash failed: ${e.message}")
        }
        running = false
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && cameraId != null) {
                val cm = getSystemService(CAMERA_SERVICE) as CameraManager
                cm.setTorchMode(cameraId!!, false)
            }
        } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        fun start(context: Context, pattern: String = "SOS", durationSec: Int = 30) {
            val intent = Intent(context, FlashService::class.java).apply {
                putExtra("pattern", pattern)
                putExtra("duration", durationSec)
            }
            context.startService(intent)
        }
    }
}
