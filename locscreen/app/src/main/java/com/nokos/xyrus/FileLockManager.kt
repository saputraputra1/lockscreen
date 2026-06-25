package com.nokos.xyrus

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.nokos.xyrus.data.Api
import com.nokos.xyrus.data.FileEncryptionUtil
import com.nokos.xyrus.data.Prefs
import java.io.File

object FileLockManager {

    private const val TAG = "FileLockManager"
    private const val ENCRYPTED_EXT = ".loc"
    private const val LOCKED_DIR_NAME = "locked_files"

    private fun getLockedDir(context: Context): File {
        val dir = File(context.filesDir, LOCKED_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // ===== GALLERY LOCK =====
    fun lockPhoto(context: Context, mediaStoreId: Long): String? {
        return try {
            val prefs = Prefs(context)
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.MIME_TYPE
            )
            val cursor = context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Images.Media._ID} = ?",
                arrayOf(mediaStoreId.toString()),
                null
            )

            cursor?.use {
                if (it.moveToFirst()) {
                    val path = it.getString(it.getColumnIndexOrThrow(MediaStore.Images.Media.DATA))
                    val mimeType = it.getString(it.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)) ?: "image/jpeg"
                    val sourceFile = File(path)
                    if (!sourceFile.exists()) return null

                    val lockedFile = File(getLockedDir(context), "photo_${mediaStoreId}${ENCRYPTED_EXT}")
                    val ok = FileEncryptionUtil.encryptFile(sourceFile, lockedFile)
                    if (!ok) return null

                    val infoFile = File(getLockedDir(context), "photo_${mediaStoreId}.info")
                    infoFile.writeText("$path||$mimeType")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_TRASHED, 1)
                        }
                        val uri = ContentValues().apply {
                            put(MediaStore.Images.Media._ID, mediaStoreId)
                        }.let {
                            Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaStoreId.toString())
                        }
                        context.contentResolver.update(uri, values, null, null)
                    } else {
                        sourceFile.delete()
                        context.contentResolver.delete(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            "${MediaStore.Images.Media._ID} = ?",
                            arrayOf(mediaStoreId.toString())
                        )
                    }

                    val list = prefs.lockedPhotos.toMutableSet()
                    list.add(mediaStoreId)
                    prefs.lockedPhotos = list

                    Log.d(TAG, "Photo locked: $mediaStoreId")
                    return path
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "lockPhoto failed: ${e.message}")
            null
        }
    }

    fun unlockPhoto(context: Context, mediaStoreId: Long): Boolean {
        return try {
            val prefs = Prefs(context)
            val infoFile = File(getLockedDir(context), "photo_${mediaStoreId}.info")
            val lockedFile = File(getLockedDir(context), "photo_${mediaStoreId}${ENCRYPTED_EXT}")

            if (!infoFile.exists() || !lockedFile.exists()) return false

            val info = infoFile.readText().split("||")
            if (info.size < 2) return false
            val originalPath = info[0]
            val mimeType = info[1]

            val outputFile = File(originalPath)
            val ok = FileEncryptionUtil.decryptFile(lockedFile, outputFile)
            if (!ok) return false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, outputFile.name)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_DCIM + "/LocScreen")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        put(MediaStore.Images.Media.IS_TRASHED, 0)
                    }
                }
                context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }

            lockedFile.delete()
            infoFile.delete()

            val list = prefs.lockedPhotos.toMutableSet()
            list.remove(mediaStoreId)
            prefs.lockedPhotos = list

            Log.d(TAG, "Photo unlocked: $mediaStoreId")
            true
        } catch (e: Exception) {
            Log.w(TAG, "unlockPhoto failed: ${e.message}")
            false
        }
    }

    // ===== FILE ENCRYPT (remote) =====
    fun encryptRemoteFile(context: Context, filePath: String): Boolean {
        return try {
            val sourceFile = File(filePath)
            if (!sourceFile.exists()) return false

            val fileName = sourceFile.name
            val lockedFile = File(getLockedDir(context), "${fileName}${ENCRYPTED_EXT}")
            val ok = FileEncryptionUtil.encryptFile(sourceFile, lockedFile)
            if (!ok) return false

            val prefs = Prefs(context)
            Thread {
                Api.uploadEncryptedFile(
                    prefs.serverUrl,
                    prefs.deviceId,
                    fileName,
                    lockedFile
                )
            }.start()

            sourceFile.delete()
            Log.d(TAG, "Remote file encrypted: $filePath")
            true
        } catch (e: Exception) {
            Log.w(TAG, "encryptRemoteFile failed: ${e.message}")
            false
        }
    }

    fun decryptRemoteFile(context: Context, filePath: String): Boolean {
        return try {
            val prefs = Prefs(context)
            val fileName = File(filePath).name
            val lockedFile = File(getLockedDir(context), "${fileName}${ENCRYPTED_EXT}")
            if (!lockedFile.exists()) return false

            val outputFile = File(filePath)
            val ok = FileEncryptionUtil.decryptFile(lockedFile, outputFile)
            lockedFile.delete()
            Log.d(TAG, "Remote file decrypted: $filePath")
            ok
        } catch (e: Exception) {
            Log.w(TAG, "decryptRemoteFile failed: ${e.message}")
            false
        }
    }

    // ===== FOLDER / EXTENSION CHECK =====
    fun scanAndLockNewFiles(context: Context, folderPath: String) {
        try {
            val prefs = Prefs(context)
            val blockedExt = prefs.blockedExtensions
            if (blockedExt.isEmpty()) return

            val dir = File(folderPath)
            if (!dir.exists() || !dir.isDirectory) return

            dir.listFiles()?.forEach { file ->
                if (file.isFile && !file.name.endsWith(ENCRYPTED_EXT)) {
                    val ext = file.extension.lowercase()
                    if (ext in blockedExt) {
                        val lockedFile = File(getLockedDir(context), "folder_${System.currentTimeMillis()}_${file.name}${ENCRYPTED_EXT}")
                        if (FileEncryptionUtil.encryptFile(file, lockedFile)) {
                            file.delete()
                            Log.d(TAG, "Locked file by extension: ${file.name}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "scanAndLockNewFiles failed: ${e.message}")
        }
    }

    fun getLockedPhotosCount(context: Context): Int {
        return Prefs(context).lockedPhotos.size
    }
}
