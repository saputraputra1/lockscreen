package com.nokos.xyrus

import android.content.Context
import android.hardware.Camera
import android.graphics.SurfaceTexture
import android.provider.Settings
import android.util.Log
import com.nokos.xyrus.data.Api
import com.nokos.xyrus.data.Prefs
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CameraCaptureWorker {

    companion object {
        private const val TAG = "CameraCapture"

        fun capture(context: Context, facingFront: Boolean) {
            Thread {
                try {
                    val cameraId = findCamera(facingFront) ?: return@Thread
                    val camera = Camera.open(cameraId)
                    val params = camera.parameters
                    params.setJpegQuality(85)
                    camera.parameters = params
                    camera.setPreviewTexture(SurfaceTexture(0))
                    camera.startPreview()

                    val latch = CountDownLatch(1)
                    var jpegData: ByteArray? = null

                    camera.takePicture(null, null) { data ->
                        jpegData = data
                        latch.countDown()
                    }

                    latch.await(10, TimeUnit.SECONDS)
                    camera.stopPreview()
                    camera.release()

                    val bytes = jpegData ?: return@Thread
                    val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { it.write(bytes) }

                    val prefs = Prefs(context)
                    val serverUrl = prefs.serverUrl
                    val deviceId = Settings.Secure.getString(
                        context.contentResolver, Settings.Secure.ANDROID_ID
                    ) ?: "unknown"
                    val cameraType = if (facingFront) "front" else "back"

                    if (serverUrl.isNotEmpty()) {
                        Api.uploadPhoto(serverUrl, deviceId, cameraType, file)
                    }

                    file.delete()
                } catch (e: Exception) {
                    Log.e(TAG, "Capture failed", e)
                }
            }.start()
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
    }
}
