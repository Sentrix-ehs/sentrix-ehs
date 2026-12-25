package com.example.data.references

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.Keep
import com.example.data.certificates.CertificateCatalog
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.io.ByteArrayOutputStream

enum class SiteReferenceCategory(
    val storageValue: String,
    val shortLabel: String,
    val fullTitle: String,
    val emptyHint: String
) {
    HIRA(
        storageValue = "HIRA",
        shortLabel = "HIRA",
        fullTitle = "Hazard Identification & Risk Assessment",
        emptyHint = "Upload approved site HIRA PDF documents for instant field reference."
    ),
    JSA(
        storageValue = "JSA",
        shortLabel = "JSA",
        fullTitle = "Job Safety Analysis",
        emptyHint = "Upload step-by-step Job Safety Analysis PDFs for critical site trades."
    ),
    WMS(
        storageValue = "WMS",
        shortLabel = "WMS",
        fullTitle = "Work Method Statement",
        emptyHint = "Upload approved Work Method Statement PDFs so teams can review controls in-app."
    );

    companion object {
        fun fromStorage(raw: String?): SiteReferenceCategory =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: HIRA
    }
}

@Keep
@IgnoreExtraProperties
data class SiteReferenceDocument(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val uploadedBy: String = "",
    val category: String = SiteReferenceCategory.HIRA.storageValue,
    val title: String = "",
    val documentNumber: String = "",
    val revisionNumber: String = "",
    val activityOrArea: String = "",
    val effectiveDateIso: String = "",
    val notes: String = "",
    val fileName: String = "",
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Int = 0,
    val chunkCount: Int = 1,
    val fileRevisionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val categoryEnum: SiteReferenceCategory
        get() = SiteReferenceCategory.fromStorage(category)

    @get:Exclude
    val formattedFileSize: String
        get() {
            val kb = fileSizeBytes / 1024.0
            return if (kb >= 1024.0) {
                String.format(java.util.Locale.US, "%.2f MB", kb / 1024.0)
            } else {
                String.format(java.util.Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
            }
        }
}

data class ValidatedReferencePdf(
    val fileName: String,
    val bytes: ByteArray
)

object ReferencePdfValidator {
    const val MAX_PDF_BYTES = CertificateCatalog.MAX_FILE_SIZE_BYTES // 8 MB

    fun validateFromUri(context: Context, uri: Uri): Result<ValidatedReferencePdf> {
        return try {
            val fileName = resolveDisplayName(context, uri)
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            if (mime.isNotBlank() && mime != "application/pdf" && !fileName.lowercase().endsWith(".pdf")) {
                return Result.failure(IllegalArgumentException("Only PDF files (.pdf) are allowed for HIRA, JSA & WMS documents."))
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_PDF_BYTES) {
                        return Result.failure(IllegalArgumentException("PDF exceeds the 8 MB upload limit. Please compress and try again."))
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return Result.failure(IllegalStateException("Could not read selected PDF file."))

            if (bytes.size < 5) {
                return Result.failure(IllegalArgumentException("Selected PDF file is empty or corrupted."))
            }

            // Strict PDF magic header check (%PDF-)
            val header = String(bytes.copyOfRange(0, 5), Charsets.US_ASCII)
            if (header != "%PDF-") {
                return Result.failure(IllegalArgumentException("Invalid file format. Please choose a valid PDF document (.pdf)."))
            }

            val cleanName = fileName.ifBlank { "reference_document.pdf" }
                .let { if (it.lowercase().endsWith(".pdf")) it else "$it.pdf" }
                .take(220)

            Result.success(ValidatedReferencePdf(fileName = cleanName, bytes = bytes))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Unable to read selected PDF."))
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    return cursor.getString(idx).orEmpty().trim()
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
    }
}
