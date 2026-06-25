package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.nokos.xyrus.data.Prefs
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class LiveCameraService : Service() {

    private val tag = "LiveCamera"
    private lateinit var prefs: Prefs
    private var camera: Camera? = null
    private var cameraId: Int? = null
    private var handler = Handler(Looper.getMainLooper())
    private var running = false
    private var facingFront = false

    private val captureRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            captureAndUpload()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        facingFront = intent?.getBooleanExtra("facing_front", false) ?: false
        startForeground(NOTIF_ID, buildNotification())
        startLiveCapture()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLiveCapture()
        super.onDestroy()
    }

    private fun startLiveCapture() {
        running = true
        Thread {
            cameraId = findCamera(facingFront)
            if (cameraId == null) {
                Log.w(tag, "No camera found")
                stopSelf()
                return@Thread
            }
            try {
                camera = Camera.open(cameraId)
                val params = camera?.parameters
                params?.setJpegQuality(50)
                if (params != null) camera?.parameters = params
                camera?.setPreviewTexture(SurfaceTexture(0))
                camera?.startPreview()
                handler.post(captureRunnable)
            } catch (e: Exception) {
                Log.e(tag, "Camera open failed", e)
                stopSelf()
            }
        }.start()
    }

    private fun stopLiveCapture() {
        running = false
        handler.removeCallbacks(captureRunnable)
        try {
            camera?.stopPreview()
            camera?.release()
        } catch (_: Exception) {}
        camera = null
        prefs.liveCameraActive = false
    }

    private fun captureAndUpload() {
        val cam = camera ?: return
        try {
            cam.takePicture(null, null) { data ->
                val bytes = compressJpeg(data, 40)
                uploadFrame(bytes)
                if (running) {
                    cam.startPreview()
                }
            }
        } catch (e: Exception) {
            Log.w(tag, "Capture failed: ${e.message}")
        }
    }

    private fun compressJpeg(data: ByteArray, quality: Int): ByteArray {
        return try {
            val bmp = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size)
            val out = ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        } catch (_: Exception) {
            data
        }
    }

    private fun uploadFrame(data: ByteArray) {
        Thread {
            try {
                val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
                val boundary = "Boundary-${UUID.randomUUID()}"
                val url = URL("${prefs.serverUrl}/api/live-camera-upload")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000

                val os = conn.outputStream
                val writer = java.io.OutputStreamWriter(os, "UTF-8")

                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"deviceId\"\r\n\r\n")
                writer.write("$deviceId\r\n")

                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"camera\"; filename=\"frame.jpg\"\r\n")
                writer.write("Content-Type: image/jpeg\r\n\r\n")
                writer.flush()
                os.write(data)
                os.flush()
                writer.write("\r\n--$boundary--\r\n")
                writer.flush()
                writer.close()
                os.close()

                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
                Log.w(tag, "Upload failed: ${e.message}")
            }
        }.start()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Live Camera", NotificationManager.IMPORTANCE_LOW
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
            .setContentText("Live Camera aktif")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
    }

    private fun findCamera(facingFront: Boolean): Int? {
        val info = Camera.CameraInfo()
        for (i in 0 until Camera.numberOfCameras) {
            Camera.getCameraInfo(i, info)
            if (info.facing == if (facingFront) Camera.CameraInfo.CAMERA_FACING_FRONT
                else Camera.CameraInfo.CAMERA_FACING_BACK) return i
        }
        return null
    }

    companion object {
        private const val CHANNEL_ID = "live_camera"
        private const val NOTIF_ID = 1007

        fun start(context: Context, facingFront: Boolean = false) {
            val intent = Intent(context, LiveCameraService::class.java).apply {
                putExtra("facing_front", facingFront)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LiveCameraService::class.java))
        }
    }
}
