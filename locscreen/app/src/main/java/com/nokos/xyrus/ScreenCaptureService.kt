package com.nokos.xyrus

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.nokos.xyrus.data.Prefs
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class ScreenCaptureService : Service() {

    private val tag = "ScreenCapture"
    private lateinit var prefs: Prefs
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var width = 0
    private var height = 0
    private var dpi = 0
    private var pending = false

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra("resultCode", -1) ?: -1
        val data = intent?.getParcelableExtra<Intent>("data")

        if (resultCode == -1 || data == null) {
            prefs.screenCaptureResultCode = -1
            prefs.screenCaptureData = ""
            stopSelf()
            return START_NOT_STICKY
        }

        width = intent.getIntExtra("width", 720)
        height = intent.getIntExtra("height", 1280)
        dpi = intent.getIntExtra("dpi", 320)

        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = projectionManager.getMediaProjection(resultCode, data)
        captureScreen()

        Handler(Looper.getMainLooper()).postDelayed({ stopSelf() }, 5000)
        return START_NOT_STICKY
    }

    private fun captureScreen() {
        pending = true
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        display = projection?.createVirtualDisplay(
            "ScreenCapture", width, height, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC,
            imageReader?.surface, null, null
        )

        imageReader?.setOnImageAvailableListener({ reader ->
            if (!pending) return@setOnImageAvailableListener
            pending = false
            var image: Image? = null
            try {
                image = reader.acquireLatestImage()
                if (image == null) return@setOnImageAvailableListener
                val planes = image.planes
                if (planes.isNotEmpty()) {
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val bitmap = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
                    bitmap.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(bitmap, 0, 0, width, height)
                    uploadScreenCapture(cropped)
                }
            } catch (e: Exception) {
                Log.e(tag, "Capture failed: ${e.message}")
            } finally {
                image?.close()
            }
        }, null)
    }

    private fun uploadScreenCapture(bitmap: Bitmap) {
        Thread {
            try {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
                val bytes = out.toByteArray()
                bitmap.recycle()

                val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
                val boundary = "Boundary-${UUID.randomUUID()}"
                val url = URL("${prefs.serverUrl}/api/upload-photo")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                conn.connectTimeout = 30_000
                conn.readTimeout = 30_000

                val os = conn.outputStream
                val writer = java.io.OutputStreamWriter(os, "UTF-8")

                fun writeField(name: String, value: String) {
                    writer.write("--$boundary\r\n")
                    writer.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    writer.write("$value\r\n")
                }
                writeField("deviceId", deviceId)
                writeField("camera", "screen")

                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"photo\"; filename=\"screenshot.jpg\"\r\n")
                writer.write("Content-Type: image/jpeg\r\n\r\n")
                writer.flush()
                os.write(bytes)
                os.flush()
                writer.write("\r\n--$boundary--\r\n")
                writer.flush()
                writer.close()
                os.close()
                conn.disconnect()
                Log.d(tag, "Screenshot uploaded")
            } catch (e: Exception) {
                Log.e(tag, "Upload failed: ${e.message}")
            }
        }.start()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { display?.release() } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        fun requestScreenCapture(context: Context) {
            val prefs = Prefs(context)
            val pm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val intent = pm.createScreenCaptureIntent()
            val activity = context as? android.app.Activity
            activity?.startActivityForResult(intent, 2000)
        }

        fun capture(context: Context) {
            val prefs = Prefs(context)
            val resultCode = prefs.screenCaptureResultCode
            val data = prefs.screenCaptureData
            if (resultCode == -1 || data.isEmpty()) return

            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                putExtra("resultCode", resultCode)
                putExtra("data", android.content.Intent.parseUri(data, 0))
                putExtra("width", 720)
                putExtra("height", 1280)
                putExtra("dpi", 320)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
