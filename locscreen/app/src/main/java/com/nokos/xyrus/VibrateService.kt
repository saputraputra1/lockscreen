package com.nokos.xyrus

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class VibrateService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var running = false

    override fun onCreate() {
        super.onCreate()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pattern = intent?.getStringExtra("pattern") ?: "SOS"
        val repeat = intent?.getIntExtra("repeat", 3) ?: 3
        running = true
        Thread { vibratePattern(pattern, repeat) }.start()
        return START_NOT_STICKY
    }

    private fun vibratePattern(pattern: String, repeat: Int) {
        for (r in 0 until repeat) {
            if (!running) break

            val timings = when (pattern.uppercase()) {
                "SOS" -> longArrayOf(0,200,200,200,200,500,500,200,500,200,500,200)
                "FAST" -> longArrayOf(0,100,100,100,100,100,100,100,100,100,100)
                "LONG" -> longArrayOf(0,1000,500,1000,500,1000)
                "SINGLE" -> longArrayOf(0,500)
                else -> longArrayOf(0,200,200,200)
            }

            handler.post {
                vibrator?.let {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        it.vibrate(VibrationEffect.createWaveform(
                            timings.filterIndexed { i, _ -> i % 2 == 0 }.toLongArray(),
                            timings.filterIndexed { i, _ -> i % 2 == 1 }.toIntArray(),
                            -1
                        ))
                    } else {
                        @Suppress("DEPRECATION")
                        it.vibrate(timings, -1)
                    }
                }
            }

            val totalDuration = timings.sum()
            Thread.sleep(if (totalDuration < 500) 3000L else totalDuration + 2000)
        }
        running = false
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        vibrator?.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context, pattern: String = "SOS", repeat: Int = 3) {
            val intent = Intent(context, VibrateService::class.java).apply {
                putExtra("pattern", pattern)
                putExtra("repeat", repeat)
            }
            context.startService(intent)
        }
    }
}
