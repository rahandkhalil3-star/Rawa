package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.MessageType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class MediaAttachmentMetadata(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Long?,
    val height: Long?,
    val durationMs: Long?,
    val localFilePath: String,
    val messageType: MessageType
) {
    val is4k: Boolean
        get() {
            val w = width ?: 0L
            val h = height ?: 0L
            return maxOf(w, h) >= 3840L || minOf(w, h) >= 2160L
        }
}

object MediaAttachmentHelper {

    suspend fun importOriginalQuality(
        context: Context,
        sourceUri: Uri,
        requestedType: MessageType? = null
    ): Result<MediaAttachmentMetadata> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val detectedMime = resolver.getType(sourceUri) ?: "application/octet-stream"

            var displayName = "attachment_${System.currentTimeMillis()}"
            var reportedSize = -1L
            resolver.query(sourceUri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val targetFile = File(attachmentsDir, "${System.currentTimeMillis()}_$safeName")

            // Byte-for-byte lossless copy — zero re-encoding, zero compression, zero quality loss
            val copiedBytes = resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("نەتوانرا فایلەکە بخوێنرێتەوە"))

            val finalSize = if (copiedBytes > 0) copiedBytes else maxOf(reportedSize, targetFile.length())
            val finalType = when {
                requestedType != null -> requestedType
                detectedMime.startsWith("video/") -> MessageType.VIDEO_4K
                detectedMime.startsWith("image/") -> MessageType.IMAGE
                else -> MessageType.FILE
            }

            var width: Long? = null
            var height: Long? = null
            var durationMs: Long? = null

            if (finalType == MessageType.VIDEO_4K || detectedMime.startsWith("video/")) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(targetFile.absolutePath)
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toLongOrNull()
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toLongOrNull()
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } catch (_: Exception) {
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }
            } else if (finalType == MessageType.IMAGE || detectedMime.startsWith("image/")) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(targetFile.absolutePath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    width = opts.outWidth.toLong()
                    height = opts.outHeight.toLong()
                }
            }

            Result.success(
                MediaAttachmentMetadata(
                    fileName = displayName,
                    mimeType = detectedMime,
                    sizeBytes = finalSize,
                    width = width,
                    height = height,
                    durationMs = durationMs,
                    localFilePath = targetFile.absolutePath,
                    messageType = finalType
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatByteSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatDuration(durationMs: Long?): String {
        if (durationMs == null || durationMs <= 0L) return ""
        val totalSeconds = durationMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun openAttachmentWithSystem(context: Context, localPath: String, mimeType: String?) {
        val file = File(localPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, file.name)
        context.startActivity(chooser)
    }

    fun shareAttachmentOriginal(context: Context, localPath: String, mimeType: String?) {
        val file = File(localPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "ناردنی فایل بە کوالێتی ڕەسەن")
        context.startActivity(chooser)
    }
}
