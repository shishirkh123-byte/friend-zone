package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class AvatarStorage(private val context: Context) {
    private val avatarDir: File
        get() = File(context.filesDir, "avatars").apply { if (!exists()) mkdirs() }

    suspend fun saveFromUri(uri: Uri, keyPrefix: String): String? = withContext(Dispatchers.IO) {
        try {
            val safeKey = keyPrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
            val destFile = File(avatarDir, "${safeKey}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            destFile.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun deleteAvatarFile(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        try {
            val file = File(path)
            if (file.exists() && file.parentFile?.absolutePath == avatarDir.absolutePath) {
                file.delete()
            }
        } catch (_: Throwable) {
        }
    }
}
