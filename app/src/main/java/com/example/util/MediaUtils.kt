package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.media.ExifInterface
import com.example.data.model.UploadedImageInfo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.max

object MediaUtils {
    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )
    private const val MAX_INPUT_BYTES = 20L * 1024L * 1024L // 20 MB
    private const val MAX_DIMENSION_PX = 1600
    private const val MAX_API_BYTES = 3_200_000 // ~3.2 MB compressed payload

    fun processSelectedImage(context: Context, uri: Uri): Result<UploadedImageInfo> {
        return try {
            val resolver = context.contentResolver
            val mimeType = (resolver.getType(uri) ?: guessMimeFromUri(uri)).lowercase()
            if (mimeType !in ALLOWED_MIME_TYPES) {
                return Result.failure(
                    IllegalArgumentException("Unsupported image format ($mimeType). Please select JPG, JPEG, PNG, or WEBP.")
                )
            }

            var displayName = "studio_frame.jpg"
            var sizeBytes = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Unable to read selected image file."))

            if (sizeBytes <= 0L) sizeBytes = rawBytes.size.toLong()
            if (sizeBytes > MAX_INPUT_BYTES) {
                return Result.failure(
                    IllegalArgumentException("Image exceeds 20 MB limit (${formatBytes(sizeBytes)}).")
                )
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) {
                return Result.failure(IllegalArgumentException("Invalid or corrupted image file."))
            }

            // Decode scaled bitmap if oversized
            var sampleSize = 1
            val maxDim = max(origW, origH)
            while (maxDim / sampleSize > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return Result.failure(IllegalArgumentException("Could not decode image."))

            val oriented = applyExifOrientation(rawBytes, decoded)
            val scaled = scaleBitmapIfNeeded(oriented, MAX_DIMENSION_PX)

            // Compress cleanly for API base64 payload without excessive quality loss
            val apiStream = ByteArrayOutputStream()
            var quality = 90
            val outFormat = if (mimeType == "image/png" && rawBytes.size < MAX_API_BYTES && scaled === oriented) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            val outMime = if (outFormat == Bitmap.CompressFormat.PNG) "image/png" else "image/jpeg"

            scaled.compress(outFormat, quality, apiStream)
            while (apiStream.size() > MAX_API_BYTES && quality > 60 && outFormat == Bitmap.CompressFormat.JPEG) {
                apiStream.reset()
                quality -= 8
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, apiStream)
            }
            val apiBytes = apiStream.toByteArray()
            val apiBase64 = Base64.encodeToString(apiBytes, Base64.NO_WRAP)

            // Create small thumbnail for Firestore metadata storage (< 150 KB)
            val thumbBitmap = scaleBitmapIfNeeded(scaled, 280)
            val thumbStream = ByteArrayOutputStream()
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 72, thumbStream)
            val thumbBase64 = Base64.encodeToString(thumbStream.toByteArray(), Base64.NO_WRAP)

            val wasCompressed = scaled.width != origW || scaled.height != origH || apiBytes.size < rawBytes.size

            Result.success(
                UploadedImageInfo(
                    displayName = displayName,
                    mimeType = outMime,
                    originalWidth = origW,
                    originalHeight = origH,
                    originalSizeBytes = sizeBytes,
                    compressedSizeBytes = apiBytes.size.toLong(),
                    previewBitmap = scaled,
                    apiBase64 = apiBase64,
                    thumbBase64 = thumbBase64,
                    wasCompressed = wasCompressed
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun guessMimeFromUri(uri: Uri): String {
        val str = uri.toString().lowercase()
        return when {
            str.endsWith(".png") -> "image/png"
            str.endsWith(".webp") -> "image/webp"
            str.endsWith(".jpg") || str.endsWith(".jpeg") -> "image/jpeg"
            else -> "image/jpeg"
        }
    }

    private fun applyExifOrientation(bytes: ByteArray, bitmap: Bitmap): Bitmap {
        return try {
            val exif = ExifInterface(bytes.inputStream())
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / max(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun saveVideoToDeviceGallery(context: Context, sourcePathOrUri: String, fileName: String): Result<String> {
        return try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "motion_video" } + ".mp4"
            val sourceFile = File(sourcePathOrUri.removePrefix("file://"))
            if (!sourceFile.exists()) {
                return Result.failure(IllegalStateException("Video file not found on device cache."))
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MotionAIStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Failed to create MediaStore entry."))

                resolver.openOutputStream(destUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: return Result.failure(IllegalStateException("Unable to open output stream."))

                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
                Result.success("Movies/MotionAIStudio/$safeName")
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
                if (!dir.exists()) dir.mkdirs()
                val destFile = File(dir, safeName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(destFile).use { out ->
                        input.copyTo(out)
                    }
                }
                Result.success(destFile.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.2f MB", mb)
    }
}
