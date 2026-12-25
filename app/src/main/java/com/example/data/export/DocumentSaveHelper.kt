package com.example.data.export

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object DocumentSaveHelper {

    const val MIME_PDF = "application/pdf"
    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val MIME_JPEG = "image/jpeg"

    fun sanitizeFileName(rawName: String, requiredExtension: String): String {
        val ext = requiredExtension.trim().lowercase().removePrefix(".")
        val base = rawName.trim()
            .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .ifEmpty { "SENTRIX_Export" }
        val withoutDuplicateExt = if (base.lowercase().endsWith(".$ext")) {
            base.dropLast(ext.length + 1)
        } else {
            base
        }
        return "${withoutDuplicateExt.take(80)}.$ext"
    }

    /**
     * Produces a clean human-readable share filename (preserving spaces and hyphens from the
     * originally uploaded filename while stripping illegal filesystem characters).
     */
    fun sanitizeDisplayShareFileName(rawName: String, requiredExtension: String): String {
        val ext = requiredExtension.trim().lowercase().removePrefix(".")
        val base = rawName.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '.', '_')
            .ifEmpty { "SENTRIX_Document" }
        val withoutDuplicateExt = if (ext.isNotEmpty() && base.lowercase().endsWith(".$ext")) {
            base.dropLast(ext.length + 1).trimEnd(' ', '.')
        } else {
            base
        }.ifEmpty { "SENTRIX_Document" }
        val clamped = withoutDuplicateExt.take(100).trimEnd(' ', '.')
        return if (ext.isNotEmpty()) "$clamped.$ext" else clamped
    }

    /**
     * Copies an internally cached file (e.g. ref_07b694bf_rev.pdf) into cache/shared_documents/
     * under a clean human-readable filename so Android's share sheet, WhatsApp, Email, and Drive
     * display the uploaded or user-renamed filename instead of an internal cache ID.
     */
    suspend fun prepareNamedShareFile(
        context: Context,
        sourceFile: File,
        desiredName: String,
        defaultExtension: String = "pdf"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw IllegalStateException("Source file not found or empty")
            }
            val inferredExt = sourceFile.extension.ifBlank { defaultExtension }
            val cleanName = sanitizeDisplayShareFileName(desiredName, inferredExt)
            val dir = File(context.cacheDir, "shared_documents").apply { mkdirs() }
            // Keep cache tidy by removing stale copies older than 6 hours
            val cutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L
            dir.listFiles()?.forEach { old ->
                if (old.isFile && old.lastModified() < cutoff && old.name != cleanName) {
                    runCatching { old.delete() }
                }
            }
            val target = File(dir, cleanName)
            sourceFile.inputStream().use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }
            if (!target.exists() || target.length() == 0L) {
                throw IllegalStateException("Could not prepare shareable copy of $cleanName")
            }
            target
        }
    }

    suspend fun writeToUri(
        context: Context,
        uri: Uri,
        writer: (OutputStream) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Cannot open destination file for writing")
            stream.use { os ->
                writer(os)
                os.flush()
            }
        }
    }

    suspend fun createShareableExportFile(
        context: Context,
        fileName: String,
        writer: (OutputStream) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                writer(fos)
                fos.flush()
            }
            if (!outFile.exists() || outFile.length() == 0L) {
                throw IllegalStateException("Generated export file was empty")
            }
            outFile
        }
    }

    suspend fun createShareableImageFromBase64(
        context: Context,
        base64Data: String,
        fileNamePrefix: String = "EHS_Photo"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = base64Data.substringAfter("base64,", base64Data).trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            if (bytes.isEmpty()) throw IllegalStateException("Photo data is empty")
            val dir = File(context.cacheDir, "shared_photos").apply { mkdirs() }
            val safeName = sanitizeFileName("${fileNamePrefix}_${System.currentTimeMillis()}", "jpg")
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { fos ->
                fos.write(bytes)
                fos.flush()
            }
            outFile
        }
    }

    suspend fun createShareableImageFromBitmap(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String = "EHS_Photo"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_photos").apply { mkdirs() }
            val safeName = sanitizeFileName("${fileNamePrefix}_${System.currentTimeMillis()}", "jpg")
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                fos.flush()
            }
            outFile
        }
    }

    suspend fun writeBase64ImageToUri(
        context: Context,
        uri: Uri,
        base64Data: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = base64Data.substringAfter("base64,", base64Data).trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            if (bytes.isEmpty()) throw IllegalStateException("Photo data is empty")
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Cannot open destination photo file")
            stream.use { os ->
                os.write(bytes)
                os.flush()
            }
        }
    }

    /**
     * Shares any cached file reliably on Android 7 through Android 15+:
     * - Grants URI read permission via BOTH Intent flags AND ClipData (required by WhatsApp, Gmail, Drive on Android 10+).
     * - Returns Result<Unit> so callers can show a friendly snackbar instead of crashing.
     */
    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        if (!file.exists() || file.length() == 0L) {
            throw IllegalStateException("File not found or empty: ${file.name}")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val safeMime = mimeType.ifBlank { "*/*" }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = safeMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            putExtra(Intent.EXTRA_TITLE, file.name)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun openFile(
        context: Context,
        file: File,
        mimeType: String
    ): Result<Unit> = runCatching {
        if (!file.exists() || file.length() == 0L) {
            throw IllegalStateException("File not found or empty: ${file.name}")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val safeMime = mimeType.ifBlank { "*/*" }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, safeMime)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val chooser = Intent.createChooser(viewIntent, "Open ${file.name}").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }
}
