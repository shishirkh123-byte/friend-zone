package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.R
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

data class StagedLocalMedia(
    val mediaId: String,
    val kind: String, // "photo" or "audio"
    val localFile: File,
    val fileName: String,
    val mimeType: String,
    val byteSize: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Double = 0.0,
    val trackTitle: String = ""
)

class MediaTransferStore(private val context: Context) {

    companion object {
        // 640 KB raw bytes per Firestore chunk document (safely below 1 MiB document ceiling, zero compression)
        const val CHUNK_SIZE_BYTES = 640 * 1024

        fun formatByteSize(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) {
                return String.format(Locale.US, "%.1f KB", kb)
            }
            val mb = kb / 1024.0
            if (mb < 1024.0) {
                return String.format(Locale.US, "%.2f MB", mb)
            }
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.2f GB", gb)
        }

        fun formatDuration(seconds: Double): String {
            val totalSec = seconds.coerceAtLeast(0.0).toLong()
            val hours = totalSec / 3600L
            val mins = (totalSec % 3600L) / 60L
            val secs = totalSec % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }
    }

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    private val cacheRoot: File
        get() = File(context.cacheDir, "pinghandle_media").apply { if (!exists()) mkdirs() }

    private val activeDownloads = ConcurrentHashMap<String, CompletableDeferred<File?>>()

    fun getCachedMediaFileIfReady(mediaId: String, fileName: String, expectedByteSize: Long): File? {
        if (mediaId.isBlank()) return null
        val target = cacheFileFor(mediaId, fileName)
        if (!target.exists() || target.length() <= 0L) return null
        if (expectedByteSize > 0L && target.length() != expectedByteSize) return null
        return target
    }

    private fun cacheFileFor(mediaId: String, fileName: String): File {
        val safeMedia = mediaId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "media.bin" }.take(80)
        return File(cacheRoot, "${safeMedia}_$safeName")
    }

    suspend fun stageOriginalImage(uri: Uri): StagedLocalMedia? = withContext(Dispatchers.IO) {
        val mediaId = "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val resolvedName = queryDisplayName(uri) ?: "photo_${System.currentTimeMillis()}.jpg"
        val mime = context.contentResolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "image/jpeg"
        val destFile = cacheFileFor(mediaId, resolvedName)

        copyUriUntouched(uri, destFile) ?: return@withContext null
        val exactBytes = destFile.length()
        if (exactBytes <= 0L) {
            destFile.delete()
            return@withContext null
        }

        // Decode header bounds ONLY (inJustDecodeBounds = true) so zero pixel memory is allocated
        var imgWidth = 0
        var imgHeight = 0
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            FileInputStream(destFile).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            imgWidth = opts.outWidth.coerceAtLeast(0)
            imgHeight = opts.outHeight.coerceAtLeast(0)
        }

        StagedLocalMedia(
            mediaId = mediaId,
            kind = "photo",
            localFile = destFile,
            fileName = resolvedName.take(180),
            mimeType = mime.take(96),
            byteSize = exactBytes,
            width = imgWidth,
            height = imgHeight
        )
    }

    suspend fun stageAudioFile(uri: Uri): StagedLocalMedia? = withContext(Dispatchers.IO) {
        val mediaId = "aud_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val resolvedName = queryDisplayName(uri) ?: "audio_${System.currentTimeMillis()}.mp3"
        val mime = context.contentResolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "audio/mpeg"
        val destFile = cacheFileFor(mediaId, resolvedName)

        copyUriUntouched(uri, destFile) ?: return@withContext null
        val exactBytes = destFile.length()
        if (exactBytes <= 0L) {
            destFile.delete()
            return@withContext null
        }

        var durationSec = 0.0
        var embeddedTitle = ""
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(destFile.absolutePath)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durMs > 0L) {
                durationSec = durMs / 1000.0
            }
            embeddedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
        }
        runCatching { retriever.release() }

        val displayTitle = embeddedTitle.ifBlank {
            resolvedName.substringBeforeLast('.').ifBlank { resolvedName }
        }.take(160)

        StagedLocalMedia(
            mediaId = mediaId,
            kind = "audio",
            localFile = destFile,
            fileName = resolvedName.take(180),
            mimeType = mime.take(96),
            byteSize = exactBytes,
            durationSec = durationSec,
            trackTitle = displayTitle
        )
    }

    suspend fun uploadStagedMedia(
        chatId: String,
        uploaderUid: String,
        staged: StagedLocalMedia,
        parentCollection: String = "chats",
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val totalBytes = staged.byteSize
        val totalChunks = maxOf(1, ceil(totalBytes.toDouble() / CHUNK_SIZE_BYTES).toInt())
        val mediaRef = db.collection(parentCollection).document(chatId)
            .collection("media").document(staged.mediaId)

        var uploadedSoFar = 0L
        val buffer = ByteArray(CHUNK_SIZE_BYTES)
        FileInputStream(staged.localFile).use { input ->
            var chunkIndex = 0
            while (true) {
                var offset = 0
                while (offset < CHUNK_SIZE_BYTES) {
                    val read = input.read(buffer, offset, CHUNK_SIZE_BYTES - offset)
                    if (read <= 0) break
                    offset += read
                }
                if (offset <= 0) break

                val exactSlice = if (offset == buffer.size) buffer else buffer.copyOf(offset)
                mediaRef.collection("chunks").document(chunkIndex.toString())
                    .set(
                        mapOf(
                            "index" to chunkIndex,
                            "uploaderUid" to uploaderUid,
                            "data" to Blob.fromBytes(exactSlice)
                        )
                    )
                    .await()

                uploadedSoFar += offset
                chunkIndex++
                onProgress(uploadedSoFar.coerceAtMost(totalBytes), totalBytes)
            }
        }

        mediaRef.set(
            mapOf(
                "mediaId" to staged.mediaId,
                "uploaderUid" to uploaderUid,
                "kind" to staged.kind,
                "fileName" to staged.fileName,
                "mimeType" to staged.mimeType,
                "byteSize" to staged.byteSize,
                "chunkCount" to totalChunks,
                "chunkSize" to CHUNK_SIZE_BYTES,
                "width" to staged.width,
                "height" to staged.height,
                "durationSec" to staged.durationSec,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun ensureCachedMediaFile(
        chatId: String,
        mediaId: String,
        fileName: String,
        expectedByteSize: Long,
        parentCollection: String = "chats",
        onProgress: ((Float) -> Unit)? = null
    ): File? = withContext(Dispatchers.IO) {
        getCachedMediaFileIfReady(mediaId, fileName, expectedByteSize)?.let {
            onProgress?.invoke(1f)
            return@withContext it
        }

        val key = "$parentCollection:$chatId:$mediaId"
        val existingDeferred = activeDownloads[key]
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        val deferred = CompletableDeferred<File?>()
        val prev = activeDownloads.putIfAbsent(key, deferred)
        if (prev != null) {
            return@withContext prev.await()
        }

        try {
            val mediaRef = db.collection(parentCollection).document(chatId).collection("media").document(mediaId)
            val manifest = mediaRef.get().await()
            if (!manifest.exists()) {
                deferred.complete(null)
                return@withContext null
            }

            val chunkCount = (manifest.getLong("chunkCount") ?: 0L).toInt()
            val resolvedName = manifest.getString("fileName")?.takeIf { it.isNotBlank() } ?: fileName
            if (chunkCount <= 0) {
                deferred.complete(null)
                return@withContext null
            }

            val destFile = cacheFileFor(mediaId, resolvedName)
            val partFile = File(cacheRoot, "${destFile.name}.part")
            if (partFile.exists()) partFile.delete()

            FileOutputStream(partFile).use { output ->
                for (i in 0 until chunkCount) {
                    val chunkSnap = mediaRef.collection("chunks").document(i.toString()).get().await()
                    val blob = chunkSnap.getBlob("data")
                        ?: throw IllegalStateException("Missing chunk $i for $mediaId")
                    output.write(blob.toBytes())
                    onProgress?.invoke((i + 1).toFloat() / chunkCount.toFloat())
                }
                output.flush()
            }

            if (destFile.exists()) destFile.delete()
            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                partFile.delete()
            }

            deferred.complete(destFile)
            destFile
        } catch (_: Throwable) {
            deferred.complete(null)
            null
        } finally {
            activeDownloads.remove(key, deferred)
        }
    }

    suspend fun saveOriginalPhotoToDevice(
        chatId: String,
        mediaId: String,
        fileName: String,
        mimeType: String?,
        expectedByteSize: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cached = ensureCachedMediaFile(chatId, mediaId, fileName, expectedByteSize)
                ?: return@withContext Result.failure(IllegalStateException("Could not download original photo."))

            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank {
                "PingHandle_${System.currentTimeMillis()}.jpg"
            }
            val safeMime = mimeType?.takeIf { it.startsWith("image/") } ?: "image/jpeg"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Images.Media.MIME_TYPE, safeMime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PingHandle")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create gallery entry."))

                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(cached).use { input ->
                        input.copyTo(out)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to write original image."))

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Result.success("Pictures/PingHandle/$safeName")
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val outDir = File(baseDir, "PingHandle").apply { if (!exists()) mkdirs() }
                val dest = File(outDir, safeName)
                cached.copyTo(dest, overwrite = true)
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(safeMime), null)
                Result.success(dest.absolutePath)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun clearCachedMediaForChat(mediaIds: List<String>) {
        if (mediaIds.isEmpty()) return
        runCatching {
            val files = cacheRoot.listFiles() ?: return
            files.forEach { file ->
                if (mediaIds.any { id -> file.name.startsWith("${id}_") }) {
                    file.delete()
                }
            }
        }
    }

    private fun copyUriUntouched(uri: Uri, destFile: File): File? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                    }
                    output.flush()
                }
            } ?: return null
            destFile
        } catch (_: Throwable) {
            if (destFile.exists()) destFile.delete()
            null
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
