package com.example.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ApkShareHelper {
    const val MIME_APK = "application/vnd.android.package-archive"

    fun todayIsoLabel(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    fun todayHumanLabel(): String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())

    /**
     * Copies the installed base APK into the FileProvider-backed cache/shared_apks folder
     * stamped with today's date, then opens the Android Share Sheet.
     * Requires ZERO storage or install permissions.
     */
    suspend fun prepareAndShareApk(context: Context): Result<String> {
        val copyResult = withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo.sourceDir
                    ?: throw IllegalStateException("Installed APK source path is unavailable.")
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || !sourceFile.canRead()) {
                    throw IllegalStateException("Cannot read installed application package.")
                }

                val outDir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
                // Clean old cached APKs to prevent cache bloat
                outDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

                val safeVersion = BuildConfig.VERSION_NAME.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val dateIso = todayIsoLabel()
                val fileName = "SENTRIX_v${safeVersion}_${dateIso}.apk"
                val destFile = File(outDir, fileName)
                sourceFile.copyTo(destFile, overwrite = true)
                destFile
            }
        }

        val apkFile = copyResult.getOrElse { return Result.failure(it) }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val humanDate = todayHumanLabel()
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = MIME_APK
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SENTRIX APK (v${BuildConfig.VERSION_NAME}) — As on $humanDate")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "SENTRIX EHS App (v${BuildConfig.VERSION_NAME}) shared as on $humanDate."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share SENTRIX APK ($humanDate)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            apkFile.name
        }
    }
}
