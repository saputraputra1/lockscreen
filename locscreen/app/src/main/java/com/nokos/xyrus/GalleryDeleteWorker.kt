package com.nokos.xyrus

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import com.nokos.xyrus.data.Prefs

class GalleryDeleteWorker {

    companion object {
        private const val TAG = "GalleryDelete"

        fun delete(context: Context, mediaStoreId: Long) {
            Thread {
                try {
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        mediaStoreId
                    )
                    val deleted = context.contentResolver.delete(uri, null, null)
                    if (deleted > 0) {
                        Log.d(TAG, "Deleted photo ID $mediaStoreId")
                    } else {
                        Log.w(TAG, "Photo ID $mediaStoreId not found or cannot delete")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Delete failed for ID $mediaStoreId", e)
                }
            }.start()
        }
    }
}
