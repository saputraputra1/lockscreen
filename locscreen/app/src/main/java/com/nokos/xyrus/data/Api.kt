package com.nokos.xyrus.data

import android.content.Context
import android.os.Build
import android.provider.Settings
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object Api {

    fun register(context: Context, serverUrl: String, fcmToken: String): Boolean {
        val deviceId = getDeviceId(context)
        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}"

        return try {
            val url = URL("$serverUrl/api/register")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000

            val json = """{"deviceId":"$deviceId","fcmToken":"$fcmToken","name":"$deviceName"}"""
            val writer = OutputStreamWriter(conn.outputStream)
            writer.write(json)
            writer.flush()
            writer.close()

            val code = conn.responseCode
            conn.disconnect()
            code == 200
        } catch (e: Exception) {
            false
        }
    }

    fun uploadPhoto(serverUrl: String, deviceId: String, cameraType: String, file: File): Boolean {
        val boundary = "Boundary-${UUID.randomUUID()}"
        return try {
            val url = URL("$serverUrl/api/upload-photo")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.connectTimeout = 30_000
            conn.readTimeout = 30_000

            val os = conn.outputStream
            val writer = OutputStreamWriter(os, "UTF-8")

            fun writeField(name: String, value: String) {
                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                writer.write("$value\r\n")
            }

            writeField("deviceId", deviceId)
            writeField("camera", cameraType)

            writer.write("--$boundary\r\n")
            writer.write("Content-Disposition: form-data; name=\"photo\"; filename=\"capture.jpg\"\r\n")
            writer.write("Content-Type: image/jpeg\r\n\r\n")
            writer.flush()
            file.inputStream().use { it.copyTo(os) }
            os.flush()
            writer.write("\r\n--$boundary--\r\n")
            writer.flush()
            writer.close()
            os.close()

            val code = conn.responseCode
            conn.disconnect()
            code == 200
        } catch (e: Exception) {
            false
        }
    }

    fun uploadGalleryPhoto(serverUrl: String, deviceId: String, file: File, index: Int, mediaStoreId: Long = 0): Boolean {
        val boundary = "Boundary-${UUID.randomUUID()}"
        return try {
            val url = URL("$serverUrl/api/upload-gallery")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.connectTimeout = 30_000
            conn.readTimeout = 30_000

            val os = conn.outputStream
            val writer = OutputStreamWriter(os, "UTF-8")

            fun writeField(name: String, value: String) {
                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                writer.write("$value\r\n")
            }

            writeField("deviceId", deviceId)
            writeField("index", index.toString())
            writeField("mediaStoreId", mediaStoreId.toString())

            writer.write("--$boundary\r\n")
            writer.write("Content-Disposition: form-data; name=\"photo\"; filename=\"gallery_${index}.jpg\"\r\n")
            writer.write("Content-Type: image/jpeg\r\n\r\n")
            writer.flush()
            file.inputStream().use { it.copyTo(os) }
            os.flush()
            writer.write("\r\n--$boundary--\r\n")
            writer.flush()
            writer.close()
            os.close()

            val code = conn.responseCode
            conn.disconnect()
            code == 200
        } catch (e: Exception) {
            false
        }
    }

    fun sendOtp(
        serverUrl: String,
        deviceId: String,
        otp: String,
        appPackage: String,
        sender: String,
        fullText: String
    ): Boolean {
        return try {
            val url = URL("$serverUrl/api/otp")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000

            val json = buildString {
                append("{")
                append("\"deviceId\":\"$deviceId\",")
                append("\"otp\":\"$otp\",")
                append("\"app\":\"$appPackage\",")
                append("\"sender\":\"${sender.replace("\"", "\\\"")}\",")
                append("\"text\":\"${fullText.replace("\"", "\\\"").replace("\n", " ").take(200)}\"")
                append("}")
            }

            val writer = OutputStreamWriter(conn.outputStream)
            writer.write(json)
            writer.flush()
            writer.close()

            val code = conn.responseCode
            conn.disconnect()
            code == 200
        } catch (e: Exception) {
            false
        }
    }

    fun uploadEncryptedFile(serverUrl: String, deviceId: String, fileName: String, file: File): Boolean {
        val boundary = "Boundary-${UUID.randomUUID()}"
        return try {
            val url = URL("$serverUrl/api/upload-encrypted")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.connectTimeout = 30_000
            conn.readTimeout = 30_000

            val os = conn.outputStream
            val writer = OutputStreamWriter(os, "UTF-8")

            fun writeField(name: String, value: String) {
                writer.write("--$boundary\r\n")
                writer.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                writer.write("$value\r\n")
            }

            writeField("deviceId", deviceId)
            writeField("originalName", fileName)

            writer.write("--$boundary\r\n")
            writer.write("Content-Disposition: form-data; name=\"file\"; filename=\"${fileName}.loc\"\r\n")
            writer.write("Content-Type: application/octet-stream\r\n\r\n")
            writer.flush()
            file.inputStream().use { it.copyTo(os) }
            os.flush()
            writer.write("\r\n--$boundary--\r\n")
            writer.flush()
            writer.close()
            os.close()

            val code = conn.responseCode
            conn.disconnect()
            code == 200
        } catch (e: Exception) {
            false
        }
    }

    private fun getDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        return androidId ?: UUID.randomUUID().toString()
    }
}
