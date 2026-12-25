package com.example.data.certificates

import com.example.data.model.EhsDateFormatter
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

enum class CertificateModuleType(
    val storageValue: String,
    val title: String,
    val shortTitle: String
) {
    TPI("TPI", "TPI Certifications", "TPI"),
    PPE("PPE", "PPE Test Certificates", "PPE");

    companion object {
        fun fromStorage(raw: String?): CertificateModuleType =
            entries.firstOrNull { it.storageValue == raw } ?: TPI
    }
}

enum class CertificateDocumentType(val storageValue: String) {
    PDF("PDF"),
    IMAGE("IMAGE");

    companion object {
        fun fromStorage(raw: String?): CertificateDocumentType =
            entries.firstOrNull { it.storageValue == raw } ?: PDF
    }
}

enum class CertificateStatus(val label: String, val priority: Int) {
    EXPIRED("Expired", 4),
    EXPIRING_SOON("Expiring Soon", 3),
    VALID("Valid", 2),
    UPLOADED("Uploaded", 1),
    NOT_UPLOADED("Not Uploaded", 0);

    val isGreen: Boolean get() = this == VALID || this == UPLOADED
}

enum class CertificateStatusFilter(val label: String) {
    ALL("All"),
    VALID_OR_UPLOADED("Valid"),
    EXPIRING_SOON("Expiring Soon"),
    EXPIRED("Expired"),
    NOT_UPLOADED("Not Uploaded")
}

data class PredefinedCertificateCategory(
    val id: String,
    val name: String,
    val moduleType: CertificateModuleType,
    val orderIndex: Int
)

object CertificateCatalog {
    const val EXPIRING_SOON_DAYS = 30
    const val MAX_FILE_SIZE_BYTES = 8 * 1024 * 1024
    const val CHUNK_BINARY_SIZE_BYTES = 450_000

    val TPI_CATEGORIES: List<PredefinedCertificateCategory> = listOf(
        "tpi_webbing_sling" to "Webbing Sling",
        "tpi_wire_rope_sling" to "Wire Rope Sling",
        "tpi_d_shackle" to "D-Shackle",
        "tpi_bow_shackle" to "Bow Shackle",
        "tpi_chain_sling" to "Chain Sling",
        "tpi_chain_pulley_block" to "Chain Pulley Block",
        "tpi_lever_hoist" to "Lever Hoist",
        "tpi_lifting_hook" to "Lifting Hook",
        "tpi_forklift" to "Forklift",
        "tpi_hydra_crane" to "Hydra Crane",
        "tpi_mobile_crane" to "Mobile Crane",
        "tpi_scissor_lift" to "Scissor Lift",
        "tpi_boom_lift" to "Boom Lift",
        "tpi_material_hoist" to "Material Hoist",
        "tpi_air_compressor" to "Air Compressor",
        "tpi_air_receiver_tank" to "Air Receiver Tank"
    ).mapIndexed { idx, (id, name) ->
        PredefinedCertificateCategory(id = id, name = name, moduleType = CertificateModuleType.TPI, orderIndex = idx + 1)
    }

    val PPE_CATEGORIES: List<PredefinedCertificateCategory> = listOf(
        "ppe_safety_shoes" to "Safety Shoes",
        "ppe_safety_helmet" to "Safety Helmet",
        "ppe_cut_resistant_gloves" to "Cut-Resistant Gloves",
        "ppe_nitrile_gloves" to "Nitrile Gloves",
        "ppe_chemical_resistant_gloves" to "Chemical-Resistant Gloves",
        "ppe_safety_goggles" to "Safety Goggles",
        "ppe_face_shield" to "Face Shield",
        "ppe_ear_plugs" to "Ear Plugs",
        "ppe_ear_muffs" to "Ear Muffs",
        "ppe_respirator" to "Respirator",
        "ppe_full_body_harness" to "Full Body Harness",
        "ppe_double_lanyard" to "Double Lanyard"
    ).mapIndexed { idx, (id, name) ->
        PredefinedCertificateCategory(id = id, name = name, moduleType = CertificateModuleType.PPE, orderIndex = idx + 1)
    }

    fun categoriesFor(moduleType: CertificateModuleType): List<PredefinedCertificateCategory> =
        when (moduleType) {
            CertificateModuleType.TPI -> TPI_CATEGORIES
            CertificateModuleType.PPE -> PPE_CATEGORIES
        }

    fun findById(categoryId: String): PredefinedCertificateCategory? =
        TPI_CATEGORIES.firstOrNull { it.id == categoryId }
            ?: PPE_CATEGORIES.firstOrNull { it.id == categoryId }
}

data class CertificateDocument(
    val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val uploadedBy: String = "",
    val moduleType: CertificateModuleType = CertificateModuleType.TPI,
    val categoryId: String = "",
    val categoryName: String = "",
    val documentName: String = "",
    val contractorName: String = "",
    val documentType: CertificateDocumentType = CertificateDocumentType.PDF,
    val mimeType: String = "application/pdf",
    val fileExtension: String = "pdf",
    val fileSizeBytes: Int = 0,
    val chunkCount: Int = 1,
    val fileRevisionId: String = "",
    val uploadDateIso: String = EhsDateFormatter.todayIso(),
    val expiryDateIso: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val displayUploadDate: String get() = EhsDateFormatter.isoToDisplay(uploadDateIso)
    val displayExpiryDate: String get() = if (expiryDateIso.isBlank()) "" else EhsDateFormatter.isoToDisplay(expiryDateIso)
    val isPdf: Boolean get() = documentType == CertificateDocumentType.PDF || mimeType.equals("application/pdf", ignoreCase = true)
    val formattedFileSize: String
        get() = when {
            fileSizeBytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", fileSizeBytes / (1024.0 * 1024.0))
            fileSizeBytes >= 1024 -> "${(fileSizeBytes / 1024).coerceAtLeast(1)} KB"
            else -> "$fileSizeBytes B"
        }

    fun evaluateStatus(todayIso: String = EhsDateFormatter.todayIso()): CertificateStatus =
        CertificateStatusEvaluator.evaluateDocumentStatus(expiryDateIso, todayIso)
}

data class CertificateCategorySummary(
    val category: PredefinedCertificateCategory,
    val documents: List<CertificateDocument>,
    val status: CertificateStatus
) {
    val isUploaded: Boolean get() = documents.isNotEmpty()
    val documentCount: Int get() = documents.size
}

data class CertificateDashboardSummary(
    val totalTpiCategories: Int = CertificateCatalog.TPI_CATEGORIES.size,
    val totalPpeCategories: Int = CertificateCatalog.PPE_CATEGORIES.size,
    val totalDocumentsUploaded: Int = 0,
    val uploadedTpiCategories: Int = 0,
    val uploadedPpeCategories: Int = 0,
    val pendingDocuments: Int = CertificateCatalog.TPI_CATEGORIES.size + CertificateCatalog.PPE_CATEGORIES.size,
    val expiringSoonDocuments: Int = 0,
    val expiredDocuments: Int = 0
) {
    val totalCategories: Int get() = totalTpiCategories + totalPpeCategories
    val uploadedCategories: Int get() = uploadedTpiCategories + uploadedPpeCategories
    val progressFraction: Float
        get() = if (totalCategories == 0) 0f else (uploadedCategories.toFloat() / totalCategories.toFloat()).coerceIn(0f, 1f)
    val progressPercent: Int get() = (progressFraction * 100f).toInt()
}

object CertificateStatusEvaluator {
    private val utcFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    fun evaluateDocumentStatus(expiryDateIso: String?, todayIso: String = EhsDateFormatter.todayIso()): CertificateStatus {
        val cleanExpiry = expiryDateIso?.trim().orEmpty()
        if (cleanExpiry.isEmpty()) return CertificateStatus.UPLOADED
        val days = daysBetweenIso(todayIso, cleanExpiry) ?: return CertificateStatus.UPLOADED
        return when {
            days < 0 -> CertificateStatus.EXPIRED
            days <= CertificateCatalog.EXPIRING_SOON_DAYS -> CertificateStatus.EXPIRING_SOON
            else -> CertificateStatus.VALID
        }
    }

    fun evaluateCategoryStatus(documents: List<CertificateDocument>, todayIso: String = EhsDateFormatter.todayIso()): CertificateStatus {
        if (documents.isEmpty()) return CertificateStatus.NOT_UPLOADED
        return documents.map { evaluateDocumentStatus(it.expiryDateIso, todayIso) }.maxBy { it.priority }
    }

    fun daysBetweenIso(fromIso: String, toIso: String): Int? {
        if (fromIso.length != 10 || toIso.length != 10) return null
        return runCatching {
            val fmt = utcFormat.get()!!
            val d1: Date = fmt.parse(fromIso) ?: return null
            val d2: Date = fmt.parse(toIso) ?: return null
            ((d2.time - d1.time) / (24L * 60L * 60L * 1000L)).toInt()
        }.getOrNull()
    }

    fun buildDashboardSummary(allDocuments: List<CertificateDocument>, todayIso: String = EhsDateFormatter.todayIso()): CertificateDashboardSummary {
        val tpiCatIds = CertificateCatalog.TPI_CATEGORIES.map { it.id }.toSet()
        val ppeCatIds = CertificateCatalog.PPE_CATEGORIES.map { it.id }.toSet()
        val uploadedTpi = allDocuments.filter { it.moduleType == CertificateModuleType.TPI && it.categoryId in tpiCatIds }.map { it.categoryId }.toSet().size
        val uploadedPpe = allDocuments.filter { it.moduleType == CertificateModuleType.PPE && it.categoryId in ppeCatIds }.map { it.categoryId }.toSet().size
        val totalCats = CertificateCatalog.TPI_CATEGORIES.size + CertificateCatalog.PPE_CATEGORIES.size
        var expiring = 0
        var expired = 0
        allDocuments.forEach { doc ->
            when (evaluateDocumentStatus(doc.expiryDateIso, todayIso)) {
                CertificateStatus.EXPIRING_SOON -> expiring++
                CertificateStatus.EXPIRED -> expired++
                else -> Unit
            }
        }
        return CertificateDashboardSummary(
            totalTpiCategories = CertificateCatalog.TPI_CATEGORIES.size,
            totalPpeCategories = CertificateCatalog.PPE_CATEGORIES.size,
            totalDocumentsUploaded = allDocuments.size,
            uploadedTpiCategories = uploadedTpi,
            uploadedPpeCategories = uploadedPpe,
            pendingDocuments = (totalCats - (uploadedTpi + uploadedPpe)).coerceAtLeast(0),
            expiringSoonDocuments = expiring,
            expiredDocuments = expired
        )
    }

    fun buildCategorySummaries(moduleType: CertificateModuleType, allDocuments: List<CertificateDocument>, todayIso: String = EhsDateFormatter.todayIso()): List<CertificateCategorySummary> {
        val docsByCategory = allDocuments.filter { it.moduleType == moduleType }.groupBy { it.categoryId }
        return CertificateCatalog.categoriesFor(moduleType).map { category ->
            val docs = docsByCategory[category.id].orEmpty().sortedByDescending { it.updatedAtMillis.takeIf { ts -> ts > 0L } ?: it.createdAtMillis }
            CertificateCategorySummary(category, docs, evaluateCategoryStatus(docs, todayIso))
        }
    }
}

data class ValidatedCertificateFile(
    val documentName: String,
    val documentType: CertificateDocumentType,
    val mimeType: String,
    val fileExtension: String,
    val bytes: ByteArray
)

object CertificateFileValidator {
    private val ALLOWED_MIME_TO_EXT = mapOf(
        "application/pdf" to "pdf",
        "image/jpeg" to "jpg",
        "image/jpg" to "jpg",
        "image/png" to "png"
    )
    private val ALLOWED_EXT_TO_MIME = mapOf(
        "pdf" to "application/pdf",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png"
    )

    fun validate(filename: String?, rawMimeType: String?, bytes: ByteArray): Result<ValidatedCertificateFile> {
        if (bytes.isEmpty()) return Result.failure(IllegalArgumentException("The selected file is empty."))
        if (bytes.size > CertificateCatalog.MAX_FILE_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("File exceeds the 8 MB maximum size limit."))
        }
        val cleanName = (filename?.trim().orEmpty()).ifBlank { "certificate" }
        val extFromName = cleanName.substringAfterLast('.', "").lowercase(Locale.US)
        val normalizedMime = rawMimeType?.trim()?.lowercase(Locale.US).orEmpty()
        val resolvedExt = when {
            extFromName in ALLOWED_EXT_TO_MIME -> extFromName
            normalizedMime in ALLOWED_MIME_TO_EXT -> ALLOWED_MIME_TO_EXT[normalizedMime]!!
            else -> return Result.failure(IllegalArgumentException("Unsupported file format. Please upload PDF, JPG, JPEG, or PNG."))
        }
        val canonicalMime = ALLOWED_EXT_TO_MIME[resolvedExt]
            ?: return Result.failure(IllegalArgumentException("Unsupported MIME type."))
        if (resolvedExt == "pdf" && !(bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() && bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())) {
            return Result.failure(IllegalArgumentException("Selected PDF file appears invalid or corrupted."))
        }
        val docType = if (resolvedExt == "pdf") CertificateDocumentType.PDF else CertificateDocumentType.IMAGE
        val finalName = if (cleanName.contains('.')) cleanName.take(200) else "${cleanName.take(190)}.$resolvedExt"
        return Result.success(ValidatedCertificateFile(finalName, docType, canonicalMime, resolvedExt, bytes))
    }
}

object CertificateChunkCodec {
    private const val TABLE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val REVERSE = IntArray(128) { -1 }.apply {
        for (i in TABLE.indices) this[TABLE[i].code] = i
    }

    fun splitIntoBase64Chunks(bytes: ByteArray, chunkBinarySize: Int = CertificateCatalog.CHUNK_BINARY_SIZE_BYTES): List<String> {
        require(bytes.isNotEmpty()) { "Cannot chunk empty byte array." }
        val safeChunkSize = chunkBinarySize.coerceAtLeast(1024)
        val count = ceil(bytes.size.toDouble() / safeChunkSize.toDouble()).toInt()
        return List(count) { idx ->
            val start = idx * safeChunkSize
            val end = minOf(start + safeChunkSize, bytes.size)
            encodeBase64(bytes, start, end - start)
        }
    }

    fun reassembleBase64Chunks(chunks: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        chunks.forEach { out.write(decodeBase64(it)) }
        return out.toByteArray()
    }

    fun encodeBase64(data: ByteArray, offset: Int = 0, length: Int = data.size): String {
        val sb = StringBuilder(((length + 2) / 3) * 4)
        var i = offset
        val end = offset + length
        while (i < end) {
            val b0 = data[i++].toInt() and 0xFF
            val hasB1 = i < end
            val b1 = if (hasB1) data[i++].toInt() and 0xFF else 0
            val hasB2 = i < end
            val b2 = if (hasB2) data[i++].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(TABLE[(triple ushr 18) and 0x3F])
            sb.append(TABLE[(triple ushr 12) and 0x3F])
            sb.append(if (hasB1) TABLE[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) TABLE[triple and 0x3F] else '=')
        }
        return sb.toString()
    }

    fun decodeBase64(input: String): ByteArray {
        val out = ByteArrayOutputStream((input.length * 3) / 4)
        var buffer = 0
        var bits = 0
        for (ch in input) {
            if (ch == '=') break
            val code = ch.code
            if (code >= 128) continue
            val value = REVERSE[code]
            if (value < 0) continue
            buffer = (buffer shl 6) or value
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer ushr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}
