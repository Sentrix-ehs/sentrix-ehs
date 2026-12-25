package com.example.ui.updates

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SentinelColors
import kotlinx.coroutines.delay
import java.security.MessageDigest

/**
 * Snapshot of the currently installed APK's signing identity and release build posture,
 * allowing owners and field admins to confirm signature alignment directly on the device.
 */
data class InstalledApkSignatureInfo(
    val packageName: String,
    val isDebuggable: Boolean,
    val sha1Fingerprint: String,
    val sha256Fingerprint: String,
    val signerCount: Int
)

object ApkSignatureInspector {

    const val DEFAULT_GITHUB_RELEASE_APK_URL =
        "https://github.com/rhsingh114/Sentinel-Safe/releases/latest/download/SentinelSafe.apk"

    fun inspect(context: Context): InstalledApkSignatureInfo {
        val pkgName = context.packageName
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val certBytesList = readSigningCertificateBytes(context, pkgName)
        val primaryCert = certBytesList.firstOrNull()

        return InstalledApkSignatureInfo(
            packageName = pkgName,
            isDebuggable = isDebuggable,
            sha1Fingerprint = primaryCert?.let { digestHex(it, "SHA-1") } ?: "Unavailable",
            sha256Fingerprint = primaryCert?.let { digestHex(it, "SHA-256") } ?: "Unavailable",
            signerCount = certBytesList.size
        )
    }

    @Suppress("DEPRECATION")
    private fun readSigningCertificateBytes(context: Context, packageName: String): List<ByteArray> {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return@runCatching emptyList()
                val signatures = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signatures?.map { it.toByteArray() }.orEmpty()
            } else {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.map { it.toByteArray() }.orEmpty()
            }
        }.getOrDefault(emptyList())
    }

    private fun digestHex(bytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString(":") { byte -> "%02X".format(byte) }
    }
}

/**
 * Compact collapsible panel inside Site Profile & Security displaying the live installed
 * Release/Debug status and signing SHA-1 fingerprint with 1-tap copy for signature alignment checks.
 */
@Composable
fun ApkSignatureVerificationSection(
    versionName: String,
    versionCode: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = SentinelColors.current
    val info = remember(context) { ApkSignatureInspector.inspect(context) }

    var expanded by remember { mutableStateOf(false) }
    var copiedSha1 by remember { mutableStateOf(false) }

    LaunchedEffect(copiedSha1) {
        if (copiedSha1) {
            delay(2000L)
            copiedSha1 = false
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("apk_signature_verification_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("toggle_apk_signature_info_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (info.isDebuggable) Icons.Filled.Shield else Icons.Filled.VerifiedUser,
                    contentDescription = stringResource(R.string.apk_signature_section_title),
                    tint = if (info.isDebuggable) colors.wipAmber else colors.emeraldHeader,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.apk_signature_section_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (info.isDebuggable) {
                            stringResource(R.string.apk_build_mode_debug)
                        } else {
                            stringResource(R.string.apk_build_mode_release)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (info.isDebuggable) colors.wipAmber else colors.emeraldHeader,
                        fontWeight = FontWeight.Medium
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) {
                        stringResource(R.string.apk_signature_collapse_cd)
                    } else {
                        stringResource(R.string.apk_signature_expand_cd)
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Package: ${info.packageName} • v$versionName (Build $versionCode)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.apk_signature_sha1_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.emeraldHeader
                                )
                                Text(
                                    text = info.sha1Fingerprint,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("installed_apk_sha1_text")
                                )
                            }
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("SENTRIX Signing SHA-1", info.sha1Fingerprint)
                                    )
                                    copiedSha1 = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_apk_sha1_button")
                            ) {
                                Icon(
                                    imageVector = if (copiedSha1) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.apk_signature_copy_sha1_cd),
                                    tint = if (copiedSha1) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (copiedSha1) {
                            stringResource(R.string.apk_signature_copied_confirmation)
                        } else {
                            stringResource(R.string.apk_signature_alignment_tip)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (copiedSha1) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
