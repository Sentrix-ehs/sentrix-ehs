package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class EncodedPhoto(
    val base64: String,
    val width: Int,
    val height: Int,
    val mimeType: String = "image/jpeg"
)

object PhotoProcessor {

    fun createTempCameraUri(context: Context, prefix: String = "ehs_capture"): Uri {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1080,
        maxBase64Chars: Int = 330_000
    ): Result<EncodedPhoto> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected image")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IllegalArgumentException("Invalid image format")
            }

            val exifMatrix = readExifOrientationMatrix(rawBytes)

            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDimension * 2 ||
                (bounds.outHeight / sampleSize) > maxDimension * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: throw IllegalStateException("Could not decode image")

            val upright = if (!exifMatrix.isIdentity) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, exifMatrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            var current = scaleToMax(upright, maxDimension)
            if (current !== upright) upright.recycle()

            var quality = 82
            var b64 = ""
            var finalW = current.width
            var finalH = current.height

            while (quality >= 28) {
                val out = ByteArrayOutputStream()
                current.compress(Bitmap.CompressFormat.JPEG, quality, out)
                b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (b64.length <= maxBase64Chars) {
                    finalW = current.width
                    finalH = current.height
                    break
                }
                if (quality <= 45 && (current.width > 640 || current.height > 640)) {
                    val shrunk = scaleToMax(current, (maxOf(current.width, current.height) * 0.78f).toInt())
                    if (shrunk !== current) {
                        current.recycle()
                        current = shrunk
                    }
                }
                quality -= 10
            }

            val resultWidth = finalW.coerceIn(1, 2048)
            val resultHeight = finalH.coerceIn(1, 2048)
            current.recycle()

            if (b64.length > maxBase64Chars) {
                throw IllegalStateException("Image is too large even after compression. Please pick a smaller image.")
            }

            EncodedPhoto(
                base64 = b64,
                width = resultWidth,
                height = resultHeight
            )
        }
    }

    /**
     * Rotates an already-encoded Base64 photo by [degrees] clockwise (e.g. 90f) and bakes the
     * upright pixels into a fresh JPEG so UI, Firestore, and PDF/Excel exports all agree.
     */
    suspend fun rotateBase64Photo(
        base64: String,
        degrees: Float = 90f,
        maxDimension: Int = 1080,
        maxBase64Chars: Int = 330_000
    ): Result<EncodedPhoto> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = decodeBase64Bytes(base64)
                ?: throw IllegalArgumentException("Invalid image data")
            val decodeOpts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: throw IllegalStateException("Could not decode image")
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
            var current = scaleToMax(rotated, maxDimension)
            if (current !== rotated) rotated.recycle()

            var quality = 86
            var b64 = ""
            var finalW = current.width
            var finalH = current.height
            while (quality >= 30) {
                val out = ByteArrayOutputStream()
                current.compress(Bitmap.CompressFormat.JPEG, quality, out)
                b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (b64.length <= maxBase64Chars) {
                    finalW = current.width
                    finalH = current.height
                    break
                }
                if (quality <= 48 && (current.width > 640 || current.height > 640)) {
                    val shrunk = scaleToMax(current, (maxOf(current.width, current.height) * 0.8f).toInt())
                    if (shrunk !== current) {
                        current.recycle()
                        current = shrunk
                    }
                }
                quality -= 10
            }
            current.recycle()
            EncodedPhoto(
                base64 = b64,
                width = finalW.coerceIn(1, 2048),
                height = finalH.coerceIn(1, 2048)
            )
        }
    }

    /**
     * Handles all 8 standard EXIF orientation values (rotations, flips, transposes) so camera
     * captures and gallery picks are always normalized upright regardless of device firmware.
     */
    private fun readExifOrientationMatrix(rawBytes: ByteArray): Matrix {
        val orientation = runCatching {
            val exif = ExifInterface(ByteArrayInputStream(rawBytes))
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        return matrixForExifOrientation(orientation)
    }

    private fun matrixForExifOrientation(orientation: Int): Matrix {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> { /* ORIENTATION_NORMAL or ORIENTATION_UNDEFINED */ }
        }
        return matrix
    }

    private val decodedBitmapCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val decodedImageBitmapCache = object : LruCache<String, ImageBitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val kb = (value.width.toLong() * value.height.toLong() * 4L) / 1024L
            return kb.toInt().coerceAtLeast(1)
        }
    }

    private fun buildCacheKey(base64: String, maxDimensionPx: Int): String =
        "${base64.length}_${base64.hashCode()}_${base64.take(16)}_$maxDimensionPx"

    fun decodeBase64Bytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        val afterPrefix = base64.substringAfter("base64,", base64)
        var needsClean = false
        for (i in 0 until afterPrefix.length) {
            val ch = afterPrefix[i]
            if (ch.isWhitespace() || ch == '-' || ch == '_') {
                needsClean = true
                break
            }
        }
        val cleaned = if (!needsClean) {
            afterPrefix
        } else {
            buildString(afterPrefix.length) {
                for (i in 0 until afterPrefix.length) {
                    val ch = afterPrefix[i]
                    if (!ch.isWhitespace()) {
                        append(
                            when (ch) {
                                '-' -> '+'
                                '_' -> '/'
                                else -> ch
                            }
                        )
                    }
                }
            }
        }
        if (cleaned.length < 4) return null
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            Base64.decode(padded, Base64.DEFAULT).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun getCachedImageBitmap(base64: String?, maxDimensionPx: Int = 512): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return decodedImageBitmapCache.get(buildCacheKey(base64, maxDimensionPx))
    }

    suspend fun decodeBase64ToImageBitmapAsync(
        base64: String?,
        maxDimensionPx: Int = 512
    ): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val key = buildCacheKey(base64, maxDimensionPx)
        decodedImageBitmapCache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodedImageBitmapCache.get(key)?.let { return@withContext it }
            runCatching {
                val bytes = decodeBase64Bytes(base64) ?: return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                if (maxDimensionPx > 0 && bounds.outWidth > 0 && bounds.outHeight > 0) {
                    while ((bounds.outWidth / (sampleSize * 2)) >= maxDimensionPx &&
                        (bounds.outHeight / (sampleSize * 2)) >= maxDimensionPx
                    ) {
                        sampleSize *= 2
                    }
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
                val imgBmp = bmp.asImageBitmap()
                decodedImageBitmapCache.put(key, imgBmp)
                imgBmp
            }.getOrNull()
        }
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val cacheKey = "${base64.length}_${base64.hashCode()}_${base64.take(24)}"
        decodedBitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return runCatching {
            val bytes = decodeBase64Bytes(base64) ?: return null
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.also { bmp ->
                decodedBitmapCache.put(cacheKey, bmp)
            }
        }.getOrNull()
    }

    /**
     * Decodes a fresh software ARGB_8888 bitmap for PDF Canvas rendering so PdfDocument
     * never encounters a recycled or hardware-backed bitmap.
     */
    fun decodeFreshBitmapForPdf(base64: String?): Bitmap? {
        val bytes = decodeBase64Bytes(base64) ?: return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val exifMatrix = readExifOrientationMatrix(bytes)
            if (!exifMatrix.isIdentity) {
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, exifMatrix, true).also {
                    if (it !== bmp) bmp.recycle()
                }
            } else {
                bmp
            }
        }.getOrNull()
    }

    /**
     * Decodes a local image file off-main-thread friendly with [inSampleSize] bounds and EXIF orientation correction.
     */
    fun decodeFileSampled(filePath: String, maxDimension: Int = 1600): Bitmap? {
        return runCatching {
            val file = File(filePath)
            if (!file.exists() || !file.canRead()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDimension * 2 ||
                (bounds.outHeight / sampleSize) > maxDimension * 2
            ) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(filePath, opts) ?: return null
            val exifMatrix = runCatching {
                val orient = ExifInterface(filePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                matrixForExifOrientation(orient)
            }.getOrElse { Matrix() }

            val upright = if (!exifMatrix.isIdentity) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, exifMatrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            val scaled = scaleToMax(upright, maxDimension)
            if (scaled !== upright) upright.recycle()
            scaled
        }.getOrNull()
    }

    /**
     * Draws a bitmap centered and aspect-ratio preserved inside [boxRect] with a clean border frame.
     */
    fun drawBitmapAspectFit(
        canvas: Canvas,
        bitmap: Bitmap,
        boxRect: Rect,
        bgPaint: Paint? = null,
        borderPaint: Paint? = null
    ) {
        if (bgPaint != null) canvas.drawRect(boxRect, bgPaint)
        val bw = bitmap.width.coerceAtLeast(1).toFloat()
        val bh = bitmap.height.coerceAtLeast(1).toFloat()
        val pad = 2f
        val availW = (boxRect.width() - pad * 2f).coerceAtLeast(1f)
        val availH = (boxRect.height() - pad * 2f).coerceAtLeast(1f)
        val scale = minOf(availW / bw, availH / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = boxRect.left + pad + (availW - drawW) / 2f
        val top = boxRect.top + pad + (availH - drawH) / 2f
        val dest = Rect(left.toInt(), top.toInt(), (left + drawW).toInt(), (top + drawH).toInt())
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, dest, imgPaint)
        if (borderPaint != null) canvas.drawRect(boxRect, borderPaint)
    }

    private fun scaleToMax(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
