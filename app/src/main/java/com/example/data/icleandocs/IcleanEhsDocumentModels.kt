package com.example.data.icleandocs

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class IcleanDocFileType(
    val storageValue: String,
    val displayLabel: String,
    val shortBadge: String
) {
    PDF("PDF", "PDF", "PDF"),
    EXCEL("EXCEL", "Excel", "XLS"),
    IMAGE("IMAGE", "Images", "IMG"),
    DOCX("DOCX", "Word (DOCX)", "DOCX");

    companion object {
        fun fromStorage(raw: String?): IcleanDocFileType =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: PDF
    }
}

enum class IcleanDocCategory(
    val storageValue: String,
    val displayLabel: String
) {
    SOP_POLICY("SOP_POLICY", "SOP / Policy"),
    CHECKLIST_REGISTER("CHECKLIST_REGISTER", "Checklist / Register"),
    AUDIT_INSPECTION("AUDIT_INSPECTION", "Audit / Inspection"),
    TOOLBOX_TALK("TOOLBOX_TALK", "Toolbox Talk"),
    SITE_PHOTO_MAP("SITE_PHOTO_MAP", "Site Photo / Map"),
    GENERAL_EHS("GENERAL_EHS", "General EHS");

    companion object {
        fun fromStorage(raw: String?): IcleanDocCategory =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: GENERAL_EHS

        fun displayLabelFor(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            if (clean.isEmpty()) return GENERAL_EHS.displayLabel
            return entries.firstOrNull {
                it.storageValue.equals(clean, ignoreCase = true) ||
                    it.displayLabel.equals(clean, ignoreCase = true)
            }?.displayLabel ?: clean
        }
    }
}

@Keep
@IgnoreExtraProperties
data class IcleanEhsCategory(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val createdByName: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object IcleanDocTagCatalog {
    const val MAX_TAGS_PER_DOCUMENT = 10
    const val MAX_TAG_LENGTH = 32

    val presetTags: List<String> = listOf(
        "PPE",
        "Hot Work",
        "Work at Height",
        "Electrical",
        "Lifting",
        "Cleanroom",
        "Chemical",
        "Audit",
        "SOP",
        "TPI",
        "Emergency",
        "Monthly"
    )

    fun normalizeSingleTag(raw: String): String? {
        val cleaned = raw
            .trim()
            .removePrefix("#")
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(MAX_TAG_LENGTH)
        return cleaned.takeIf { it.isNotEmpty() }
    }

    fun normalizeTags(raw: Collection<String>): List<String> {
        val seen = LinkedHashSet<String>()
        val result = ArrayList<String>(MAX_TAGS_PER_DOCUMENT)
        for (item in raw) {
            val tag = normalizeSingleTag(item) ?: continue
            val key = tag.lowercase(Locale.US)
            if (seen.add(key)) {
                result.add(tag)
                if (result.size >= MAX_TAGS_PER_DOCUMENT) break
            }
        }
        return result
    }
}

@Keep
@IgnoreExtraProperties
data class IcleanEhsDocument(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val uploadedByName: String = "",
    val title: String = "",
    val category: String = IcleanDocCategory.GENERAL_EHS.storageValue,
    val notes: String = "",
    val tags: List<String> = emptyList(),
    val fileName: String = "",
    val fileType: String = IcleanDocFileType.PDF.storageValue,
    val fileExtension: String = "pdf",
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Int = 0,
    val chunkCount: Int = 1,
    val fileRevisionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val fileTypeEnum: IcleanDocFileType
        get() = IcleanDocFileType.fromStorage(fileType)

    @get:Exclude
    val categoryEnum: IcleanDocCategory
        get() = IcleanDocCategory.fromStorage(category)

    @get:Exclude
    val categoryDisplayLabel: String
        get() = IcleanDocCategory.displayLabelFor(category)

    @get:Exclude
    val formattedSize: String
        get() = when {
            fileSizeBytes >= 1024 * 1024 ->
                String.format(Locale.US, "%.2f MB", fileSizeBytes / (1024.0 * 1024.0))
            fileSizeBytes >= 1024 ->
                String.format(Locale.US, "%.1f KB", fileSizeBytes / 1024.0)
            else -> "$fileSizeBytes B"
        }
}

data class ValidatedIcleanFile(
    val fileName: String,
    val fileType: IcleanDocFileType,
    val fileExtension: String,
    val mimeType: String,
    val bytes: ByteArray
)

object IcleanDocumentValidator {

    const val MAX_FILE_SIZE_BYTES = 8 * 1024 * 1024 // 8 MB — matches firestore.rules 1:1

    val SUPPORTED_PICKER_MIMES: Array<String> = arrayOf(
        "application/pdf",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "image/jpeg",
        "image/png",
        "image/webp",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    )

    private data class ResolvedSpec(
        val fileType: IcleanDocFileType,
        val extension: String,
        val canonicalMime: String
    )

    suspend fun validateAndRead(
        context: Context,
        uri: Uri
    ): Result<ValidatedIcleanFile> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawName = resolveDisplayName(context, uri)
            val rawMime = resolver.getType(uri)?.lowercase(Locale.US)?.trim().orEmpty()
            val rawExt = rawName.substringAfterLast('.', "").lowercase(Locale.US).trim()

            val spec = resolveAllowedSpec(rawExt, rawMime)
                ?: throw IllegalArgumentException(
                    "Only PDF, Excel (.xls/.xlsx), Images (.jpg/.png/.webp), and Word (.docx) files are allowed in ICLEAN EHS DOCUMENTS."
                )

            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read the selected file.")

            if (bytes.isEmpty()) {
                throw IllegalArgumentException("The selected file is empty.")
            }
            if (bytes.size > MAX_FILE_SIZE_BYTES) {
                throw IllegalArgumentException("File exceeds the 8 MB limit. Please compress or split the document before sharing.")
            }

            val cleanBaseName = rawName
                .substringBeforeLast('.', rawName)
                .trim()
                .ifBlank { "EHS_Document" }
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), "_")
                .take(180)
            val finalFileName = "$cleanBaseName.${spec.extension}".take(220)

            ValidatedIcleanFile(
                fileName = finalFileName,
                fileType = spec.fileType,
                fileExtension = spec.extension,
                mimeType = spec.canonicalMime,
                bytes = bytes
            )
        }
    }

    private fun resolveAllowedSpec(ext: String, mime: String): ResolvedSpec? {
        return when {
            ext == "pdf" || mime == "application/pdf" ->
                ResolvedSpec(IcleanDocFileType.PDF, "pdf", "application/pdf")

            ext == "xlsx" || mime == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ->
                ResolvedSpec(
                    IcleanDocFileType.EXCEL,
                    "xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )

            ext == "xls" || mime == "application/vnd.ms-excel" ->
                ResolvedSpec(IcleanDocFileType.EXCEL, "xls", "application/vnd.ms-excel")

            ext == "docx" || mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
                ResolvedSpec(
                    IcleanDocFileType.DOCX,
                    "docx",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                )

            ext == "png" || mime == "image/png" ->
                ResolvedSpec(IcleanDocFileType.IMAGE, "png", "image/png")

            ext == "webp" || mime == "image/webp" ->
                ResolvedSpec(IcleanDocFileType.IMAGE, "webp", "image/webp")

            ext == "jpg" || ext == "jpeg" || mime == "image/jpeg" || mime == "image/jpg" ->
                ResolvedSpec(
                    IcleanDocFileType.IMAGE,
                    if (ext == "jpeg") "jpeg" else "jpg",
                    "image/jpeg"
                )

            else -> null
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "EHS_Document" } ?: "EHS_Document"
    }
}
