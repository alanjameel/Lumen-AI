package com.lumenchat.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.lumenchat.app.data.model.AttachmentType
import com.lumenchat.app.data.model.PendingAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object MediaProcessor {

    const val MAX_IMAGE_EDGE_PX = 1024
    const val JPEG_QUALITY = 80
    const val MAX_PDF_BYTES = 15L * 1024L * 1024L // 15 MB cap before base64 expansion

    fun createCameraOutputUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Downscales an image to max 1024px on its longest edge, compresses to JPEG 80%,
     * and caches a local copy in app storage so thumbnails survive app restarts.
     */
    suspend fun processImageUri(
        context: Context,
        uri: Uri
    ): Result<PendingAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(context, uri)
                ?: "photo_${System.currentTimeMillis()}.jpg"

            // Pass 1: Read bounds only
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: error("Unable to open selected image.")

            val srcW = boundsOptions.outWidth.coerceAtLeast(1)
            val srcH = boundsOptions.outHeight.coerceAtLeast(1)
            var sampleSize = 1
            while (max(srcW / sampleSize, srcH / sampleSize) > MAX_IMAGE_EDGE_PX * 2) {
                sampleSize *= 2
            }

            // Pass 2: Decode subsampled bitmap
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: error("Unable to decode image.")

            val longest = max(decoded.width, decoded.height).coerceAtLeast(1)
            val scaled: Bitmap = if (longest > MAX_IMAGE_EDGE_PX) {
                val ratio = MAX_IMAGE_EDGE_PX.toFloat() / longest.toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            // Compress to JPEG 80%
            val outBytes = ByteArrayOutputStream().use { baos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
                baos.toByteArray()
            }

            // Save persistent thumbnail copy in internal files/attachments
            val id = "img_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
            val savedFile = File(attachmentsDir, "$id.jpg")
            FileOutputStream(savedFile).use { fos -> fos.write(outBytes) }

            val finalBitmap = BitmapFactory.decodeByteArray(outBytes, 0, outBytes.size)
                ?: scaled

            PendingAttachment(
                id = id,
                type = AttachmentType.IMAGE,
                displayName = displayName,
                sizeBytes = outBytes.size.toLong(),
                mimeType = "image/jpeg",
                sourceUri = uri,
                localFilePath = savedFile.absolutePath,
                compressedBitmap = finalBitmap
            )
        }
    }

    /**
     * Validates PDF file size against the 15 MB inline limit and reads bytes off the main thread.
     */
    suspend fun processPdfUri(
        context: Context,
        uri: Uri
    ): Result<PendingAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(context, uri) ?: "document.pdf"
            val declaredSize = queryFileSize(context, uri)

            if (declaredSize != null && declaredSize > MAX_PDF_BYTES) {
                throw PdfTooLargeException(
                    "PDF is too large (${formatFileSize(declaredSize)}). Maximum supported size is 15 MB."
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > MAX_PDF_BYTES) {
                        throw PdfTooLargeException(
                            "PDF exceeds the 15 MB inline upload limit. Please select a smaller file."
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: error("Unable to read the selected PDF file.")

            if (bytes.isEmpty()) {
                error("The selected PDF file is empty.")
            }

            PendingAttachment(
                id = "pdf_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                type = AttachmentType.PDF,
                displayName = displayName,
                sizeBytes = bytes.size.toLong(),
                mimeType = "application/pdf",
                sourceUri = uri,
                pdfBytes = bytes
            )
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${kb.roundToInt()} KB"
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long? {
        return context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        }
    }
}

class PdfTooLargeException(message: String) : IllegalArgumentException(message)
