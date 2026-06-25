package com.nokos.xyrus

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log

class AlarmService : Service() {

    private val tag = "Alarm"
    private var player: MediaPlayer? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val duration = intent?.getIntExtra("duration", 10) ?: 10
        Thread { playAlarm(duration) }.start()
        return START_NOT_STICKY
    }

    private fun playAlarm(durationSec: Int) {
        try {
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_RAISE, 0)
            }
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)

            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            if (uri == null) {
                stopSelf(); return
            }

            player = MediaPlayer().apply {
                setDataSource(this@AlarmService, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                start()
            }

            Thread.sleep(durationSec * 1000L)

            try {
                player?.apply { stop(); release() }
            } catch (_: Exception) {}
            player = null
        } catch (e: Exception) {
            Log.e(tag, "Alarm failed: ${e.message}")
        }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { player?.apply { stop(); release() } } catch (_: Exception) {}
        player = null
        super.onDestroy()
    }

    companion object {
        fun start(context: Context, durationSec: Int = 10) {
            val intent = Intent(context, AlarmService::class.java).apply {
                putExtra("duration", durationSec)
            }
            context.startService(intent)
        }
    }
}
