package com.nokos.xyrus

import android.app.Service
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.IBinder
import android.util.Log
import com.nokos.xyrus.data.Prefs
import java.io.File
import java.net.URL

class WallpaperService : Service() {

    private val tag = "Wallpaper"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val imageUrl = intent?.getStringExtra("url") ?: ""
        Thread { setWallpaper(imageUrl) }.start()
        return START_NOT_STICKY
    }

    private fun setWallpaper(imageUrl: String) {
        try {
            val prefs = Prefs(this)
            val file = File(cacheDir, "wallpaper_${System.currentTimeMillis()}.jpg")

            if (imageUrl.isNotEmpty()) {
                val url = URL(imageUrl)
                val conn = url.openConnection()
                conn.connectTimeout = 30_000
                conn.readTimeout = 30_000
                conn.getInputStream().use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            } else {
                // Default black wallpaper
                val bitmap = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(0xFF000000.toInt())
                file.outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)
                }
                bitmap.recycle()
            }

            val wm = WallpaperManager.getInstance(this)
            if (file.exists()) {
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                wm.setBitmap(bitmap)
                bitmap.recycle()
                file.delete()
                Log.d(tag, "Wallpaper set successfully")
            }
        } catch (e: Exception) {
            Log.e(tag, "Wallpaper failed: ${e.message}")
        }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun set(context: Context, imageUrl: String = "") {
            val intent = Intent(context, WallpaperService::class.java).apply {
                putExtra("url", imageUrl)
            }
            context.startService(intent)
        }
    }
}
