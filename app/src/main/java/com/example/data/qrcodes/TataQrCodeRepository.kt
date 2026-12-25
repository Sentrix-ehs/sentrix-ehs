package com.example.data.qrcodes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.annotation.Keep
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.EnumMap

enum class TataQrSourceType(val label: String) {
    LINK("Direct Link"),
    QR_SCAN("QR Scan"),
    QR_IMAGE("QR Image");

    companion object {
        fun fromRaw(raw: String?): TataQrSourceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LINK
    }
}

@Keep
@IgnoreExtraProperties
data class TataQrCodeItem(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val sortOrder: Int = 0,
    val title: String = "",
    val url: String = "",
    val category: String = "General",
    val sourceType: String = TataQrSourceType.LINK.name,
    val qrImageBase64: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val sourceTypeEnum: TataQrSourceType get() = TataQrSourceType.fromRaw(sourceType)
}

data class TataQrSeed(
    val srNo: Int,
    val title: String,
    val url: String,
    val category: String
)

val DEFAULT_TATA_QR_CATEGORIES = listOf(
    "Lifting & Height",
    "Electrical & Tools",
    "Environment & PPE",
    "Fire & Plant",
    "Permits & Audits",
    "Custom"
)

val DEFAULT_TATA_QR_SEEDS: List<TataQrSeed> = listOf(
    TataQrSeed(1, "Lifting Tools & Tackles Inspection Register", "https://forms.office.com/r/i5ikzxuUsN?origin=QRCode", "Lifting & Height"),
    TataQrSeed(2, "Floor-Wise Physical Fall Protection Compliance Tracker – Daily", "https://forms.office.com/r/PFqXEH89PZ?origin=QRCode", "Lifting & Height"),
    TataQrSeed(3, "Daily Scaffold Inspection", "https://forms.office.com/r/1PQu5KeVYk?origin=QRCode", "Lifting & Height"),
    TataQrSeed(4, "MEWP & Scissor Lift Inspection", "https://forms.office.com/r/yPHWAhHaiZ?origin=QRCode", "Lifting & Height"),
    TataQrSeed(5, "Safety Observation by Subcontractors", "https://forms.office.com/r/PUMtKKR95D?origin=QRCode", "Permits & Audits"),
    TataQrSeed(6, "ELCB / RCCB Inspection", "https://forms.office.com/r/aV9PfbcbXx?origin=QRCode", "Electrical & Tools"),
    TataQrSeed(7, "Power Tools Inspection Report", "https://forms.office.com/r/hCttQ19kHU?origin=QRCode", "Electrical & Tools"),
    TataQrSeed(8, "Gas Cutting Set Inspection", "https://forms.office.com/r/cG4K55btcN?origin=QRCode", "Electrical & Tools"),
    TataQrSeed(9, "Grinding & Welding Machines Inspection", "https://forms.office.com/r/XSG82RP97P?origin=QRCode", "Electrical & Tools"),
    TataQrSeed(10, "Lux and Noise Monitoring Register", "https://forms.office.com/r/FfHXhTy8en?origin=QRCode", "Environment & PPE"),
    TataQrSeed(11, "PPE Inspection", "https://forms.office.com/r/t9au6YBAqB?origin=QRCode", "Environment & PPE"),
    TataQrSeed(12, "Fire Extinguishers Inspection", "https://forms.office.com/r/jC3KtFhrYC?origin=QRCode", "Fire & Plant"),
    TataQrSeed(13, "Pump and Compressor Inspection", "https://forms.office.com/r/CY7rMMS7nG?origin=QRCode", "Fire & Plant"),
    TataQrSeed(14, "Ladder Inspection", "https://forms.office.com/r/SPGm2kSiCf?origin=QRCode", "Lifting & Height"),
    TataQrSeed(15, "Monthly Harness Inspection", "https://forms.office.com/r/tp7AANDtYH?origin=QRCode", "Environment & PPE"),
    TataQrSeed(
        16,
        "PTW Audit",
        "https://forms.office.com/Pages/ResponsePage.aspx?id=0VFMyVAyGkeb-XHl4WeiI3QVqvOdSwFMvv-vzN8eISJUMERNU1RBVENHNVU0QzhFWlBMSVNSMFhJMiQlQCN0PWcu&origin=QRCode",
        "Permits & Audits"
    )
)

data class QrImageDecodeResult(
    val decodedText: String?,
    val thumbnailBase64: String?
)

object TataQrCodeHelper {
    private val qrBitmapCache = LruCache<String, Bitmap>(24)

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    /**
     * Opens the target link directly in Google Chrome, gracefully falling back to the
     * default browser if Chrome is not installed on the device.
     */
    fun openLinkInChrome(context: Context, rawUrl: String): Boolean {
        val cleanUrl = normalizeUrl(rawUrl)
        if (cleanUrl.isBlank()) return false
        val uri = Uri.parse(cleanUrl)

        val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.android.chrome")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chromeIntent)
            true
        } catch (_: ActivityNotFoundException) {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun decodeQrFromUri(context: Context, uri: Uri): QrImageDecodeResult = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext QrImageDecodeResult(null, null)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            ?: return@withContext QrImageDecodeResult(null, null)

        val decodedText = decodeBitmapQr(bitmap)
        val thumbBase64 = compressThumbnailBase64(bitmap)
        if (!bitmap.isRecycled) bitmap.recycle()
        QrImageDecodeResult(decodedText = decodedText, thumbnailBase64 = thumbBase64)
    }

    private fun decodeBitmapQr(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
        }
        val reader = MultiFormatReader()
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        } catch (_: Exception) {
            try {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), hints).text
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun compressThumbnailBase64(bitmap: Bitmap): String? {
        return try {
            val maxDim = 420
            val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
            val scaled = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= 320_000) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = withContext(Dispatchers.Default) {
        val key = "gen_${content.hashCode()}_$sizePx"
        qrBitmapCache.get(key)?.let { return@withContext it }
        try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
                }
            }
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            qrBitmapCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeBase64Thumbnail(base64: String?): Bitmap? = withContext(Dispatchers.Default) {
        if (base64.isNullOrBlank()) return@withContext null
        val key = "b64_${base64.hashCode()}"
        qrBitmapCache.get(key)?.let { return@withContext it }
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) qrBitmapCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }
}

class TataQrCodeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val col = db.collection("tataQrCodes")

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google first.")

    fun observeWorkspaceQrCodes(workspaceId: String): Flow<List<TataQrCodeItem>> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || workspaceId.isBlank()) return flowOf(emptyList())
        return col.whereEqualTo("workspaceId", workspaceId)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(TataQrCodeItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }.sortedWith(compareBy<TataQrCodeItem> { it.sortOrder }.thenBy { it.title.lowercase() })
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "tataQrCodes")
                emit(emptyList())
            }
    }

    suspend fun seedDefaultsIfNeeded(
        context: Context,
        workspaceId: String,
        submittedByName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        if (workspaceId.isBlank()) return@runCatching
        val prefs = context.getSharedPreferences("sentinel_tata_qr_seed_prefs", Context.MODE_PRIVATE)
        val seedKey = "seeded_v1_$workspaceId"
        if (prefs.getBoolean(seedKey, false)) return@runCatching

        val existing = col.whereEqualTo("workspaceId", workspaceId).limit(1).get().await()
        if (!existing.isEmpty) {
            prefs.edit().putBoolean(seedKey, true).apply()
            return@runCatching
        }

        val batch = db.batch()
        val safeAuthor = submittedByName.trim().ifBlank { "EHS Team" }.take(150)
        DEFAULT_TATA_QR_SEEDS.forEach { seed ->
            val docId = "${workspaceId}_tata_qr_${seed.srNo.toString().padStart(2, '0')}"
            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to uid,
                "submittedByName" to safeAuthor,
                "sortOrder" to seed.srNo,
                "title" to seed.title,
                "url" to seed.url,
                "category" to seed.category,
                "sourceType" to TataQrSourceType.LINK.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(col.document(docId), payload)
        }
        batch.commit().await()
        prefs.edit().putBoolean(seedKey, true).apply()
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "tataQrCodes/seed")
    }

    suspend fun addQrCode(
        workspaceId: String,
        submittedByName: String,
        title: String,
        rawUrl: String,
        category: String,
        sourceType: TataQrSourceType,
        qrImageBase64: String?,
        nextSortOrder: Int
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanTitle = title.trim().take(200)
        val cleanUrl = TataQrCodeHelper.normalizeUrl(rawUrl).take(2000)
        require(cleanTitle.isNotEmpty()) { "Please enter a title for this QR code." }
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "Please provide a valid link starting with https:// or http://."
        }
        require(cleanUrl.length >= 8) { "Link URL is too short." }

        val docRef = col.document()
        val payload = hashMapOf<String, Any?>(
            "workspaceId" to workspaceId,
            "userId" to uid,
            "submittedByName" to submittedByName.trim().ifBlank { "EHS Team" }.take(150),
            "sortOrder" to nextSortOrder.coerceIn(0, 100000),
            "title" to cleanTitle,
            "url" to cleanUrl,
            "category" to category.trim().ifBlank { "Custom" }.take(80),
            "sourceType" to sourceType.name,
            "qrImageBase64" to qrImageBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        docRef.set(payload).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.CREATE, "tataQrCodes")
    }

    suspend fun updateQrCode(
        existing: TataQrCodeItem,
        title: String,
        rawUrl: String,
        category: String,
        sourceType: TataQrSourceType,
        qrImageBase64: String?
    ): Result<Unit> = runCatching {
        requireUid()
        val cleanTitle = title.trim().take(200)
        val cleanUrl = TataQrCodeHelper.normalizeUrl(rawUrl).take(2000)
        require(cleanTitle.isNotEmpty()) { "Please enter a title." }
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "Please enter a valid link starting with https:// or http://."
        }

        val updates = hashMapOf<String, Any>(
            "title" to cleanTitle,
            "url" to cleanUrl,
            "category" to category.trim().ifBlank { "Custom" }.take(80),
            "sourceType" to sourceType.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!qrImageBase64.isNullOrBlank() && qrImageBase64.length <= 350_000) {
            updates["qrImageBase64"] = qrImageBase64
        }
        col.document(existing.id).update(updates).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "tataQrCodes/${existing.id}")
    }

    suspend fun deleteQrCode(itemId: String): Result<Unit> = runCatching {
        requireUid()
        col.document(itemId).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "tataQrCodes/$itemId")
    }
}
