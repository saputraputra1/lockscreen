package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.nokos.xyrus.data.Prefs
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class VoiceRecorderService : Service() {

    private val tag = "VoiceRecorder"
    private lateinit var prefs: Prefs
    private var recorder: MediaRecorder? = null
    private var handler = Handler(Looper.getMainLooper())
    private var running = false
    private var chunkIndex = 0

    private val recordRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            recordAndUploadChunk()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification())
        startRecording()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopRecording()
        super.onDestroy()
    }

    private fun startRecording() {
        running = true
        handler.post(recordRunnable)
    }

    private fun stopRecording() {
        running = false
        handler.removeCallbacks(recordRunnable)
        try {
            recorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {}
        recorder = null
        prefs.voiceRecorderActive = false
    }

    private fun recordAndUploadChunk() {
        val file = File(cacheDir, "voice_chunk_${chunkIndex++}_${System.currentTimeMillis()}.m4a")
        try {
            recorder?.apply {
                try { stop() } catch (_: Exception) {}
                release()
            }
            recorder = null

            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioBitRate(128000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            val rec = recorder ?: return

            object : Thread() {
                override fun run() {
                    try {
                        sleep(CHUNK_DURATION_MS)
                        if (!running) return
                        try { rec.stop() } catch (_: Exception) {}
                        rec.release()
                        recorder = null

                        if (file.exists()) {
                            uploadAudio(file)
                        }

                        if (running) {
                            handler.post(recordRunnable)
                        }
                    } catch (e: Exception) {
                        Log.w(tag, "Chunk failed: ${e.message}")
                        if (running) handler.post(recordRunnable)
                    }
                }
            }.start()

        } catch (e: Exception) {
            Log.e(tag, "Record start failed", e)
            if (running) {
                handler.postDelayed(recordRunnable, 2000)
            }
        }
    }

    private fun uploadAudio(file: File) {
        Thread {
            try {
                val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
                val boundary = "Boundary-${UUID.randomUUID()}"
                val url = URL("${prefs.serverUrl}/api/voice-upload")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                conn.connectTimeout = 30_000
                conn.readTimeout = 120_000

                val os = conn.outputStream
                val writer = java.io.OutputStreamWriter(os, "UTF-8")

                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"deviceId\"\r\n\r\n")
                writer.write("$deviceId\r\n")

                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"audio\"; filename=\"voice_${chunkIndex}.m4a\"\r\n")
                writer.write("Content-Type: audio/mp4\r\n\r\n")
                writer.flush()
                file.inputStream().use { it.copyTo(os) }
                os.flush()
                writer.write("\r\n--$boundary--\r\n")
                writer.flush()
                writer.close()
                os.close()

                val code = conn.responseCode
                conn.disconnect()
                Log.d(tag, "Audio chunk uploaded, code: $code")
            } catch (e: Exception) {
                Log.w(tag, "Audio upload failed: ${e.message}")
            } finally {
                file.delete()
            }
        }.start()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Voice Recorder", NotificationManager.IMPORTANCE_LOW
            ).apply { setShowBadge(false) }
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
            .setContentText("Voice Recorder aktif")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "voice_recorder"
        private const val NOTIF_ID = 1008
        private const val CHUNK_DURATION_MS = 10_000L

        fun start(context: Context) {
            val intent = Intent(context, VoiceRecorderService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, VoiceRecorderService::class.java))
        }
    }
}
