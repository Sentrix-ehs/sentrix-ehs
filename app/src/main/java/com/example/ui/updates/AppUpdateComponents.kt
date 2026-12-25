package com.example.ui.updates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.ui.assistant.MascotExpression
import com.example.ui.theme.SentinelColors

/**
 * Compact live banner shown at the top of the app shell whenever a new parallel release
 * is broadcast via Firestore or a Google Play In-App Update is ready / downloaded.
 */
@Composable
fun LiveAppUpdateBanner(
    state: AppUpdateUiState,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SentinelColors.current
    val isDownloaded = state.playUpdateDownloaded
    val liveTitle = state.liveRelease?.releaseTitle?.takeIf { it.isNotBlank() }
    val title = when {
        isDownloaded -> "Update Downloaded — Restart to Apply"
        liveTitle != null && state.isBroadcastUpdateAvailable -> liveTitle
        else -> "New SENTRIX Update Available"
    }
    val subtitle = when {
        isDownloaded -> "Tap Restart so all new EHS tools & fixes go live immediately."
        state.isBroadcastUpdateAvailable ->
            "Live ${state.latestKnownVersionLabel} • Installed v${state.installedVersionName}"
        else -> "Play Store ${state.latestKnownVersionLabel} is ready."
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("live_app_update_banner"),
        shape = MaterialTheme.shapes.medium,
        color = colors.emeraldSoft,
        border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = MascotExpression.PENDING_UPDATE.drawableRes),
                contentDescription = "iCLEAN Green-Helmet Update Assistant",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, colors.emeraldHeader, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.emeraldHeader,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onUpdateNow,
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                modifier = Modifier.testTag("live_update_banner_action_button")
            ) {
                Text(
                    text = if (isDownloaded) "Restart" else "Update",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!state.isMandatoryUpdate) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("live_update_banner_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss update banner",
                        tint = colors.emeraldHeader
                    )
                }
            }
        }
    }
}

/**
 * Non-dismissible blocking gate shown on field devices when Super-Admin marks a release
 * as mandatory (forceUpdate = true or installedVersionCode < minSupportedVersionCode).
 * Features the mandatory green-helmet iCLEAN mascot.
 */
@Composable
fun MandatoryUpdateGateDialog(
    state: AppUpdateUiState,
    onUpdateNow: () -> Unit
) {
    val colors = SentinelColors.current
    val release = state.liveRelease

    AlertDialog(
        onDismissRequest = { /* Mandatory update — intentionally non-dismissible */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        icon = {
            Image(
                painter = painterResource(id = MascotExpression.IMPORTANT_ALERT.drawableRes),
                contentDescription = "iCLEAN Green-Helmet Mandatory Update Notice",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, colors.emeraldHeader, CircleShape)
            )
        },
        title = {
            Text(
                text = release?.releaseTitle?.ifBlank { "Mandatory App Update Required" }
                    ?: "Mandatory App Update Required",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = colors.emeraldSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Installed: v${state.installedVersionName} (Build ${state.installedVersionCode})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Required: ${state.latestKnownVersionLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.emeraldHeader
                        )
                    }
                }
                Text(
                    text = release?.releaseNotes?.ifBlank {
                        "A critical SENTRIX update has been published for all site teams. Please update now to continue logging EHS records in sync."
                    } ?: "A new version of SENTRIX is required to continue.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("mandatory_update_now_button")
            ) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.playUpdateDownloaded) "Restart & Apply Update" else "Update Now",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

/**
 * Shown inside Site Profile & Security for all users (version check + 1-tap update),
 * with an expandable Live Parallel Release Broadcaster restricted exclusively to Super-Admin.
 */
@Composable
fun SiteProfileAppUpdateCard(
    state: AppUpdateUiState,
    isSuperAdmin: Boolean,
    onCheckForUpdates: () -> Unit,
    onTriggerUpdate: () -> Unit,
    onPublishRelease: (
        latestVersionCode: Int,
        latestVersionName: String,
        minSupportedVersionCode: Int,
        releaseTitle: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ) -> Unit
) {
    val colors = SentinelColors.current
    val live = state.liveRelease

    var showBroadcaster by remember { mutableStateOf(false) }
    var versionCodeText by remember { mutableStateOf((maxOf(state.installedVersionCode, live?.latestVersionCode ?: 1) + 1).toString()) }
    var versionNameText by remember { mutableStateOf(live?.latestVersionName?.ifBlank { "1.1" } ?: "1.1") }
    var minSupportedText by remember { mutableStateOf((live?.minSupportedVersionCode ?: state.installedVersionCode).toString()) }
    var releaseTitle by remember { mutableStateOf(live?.releaseTitle?.ifBlank { "SENTRIX New Release" } ?: "SENTRIX New Release") }
    var releaseNotes by remember { mutableStateOf(live?.releaseNotes.orEmpty()) }
    var updateUrl by remember {
        mutableStateOf(
            live?.updateUrl?.ifBlank { ApkSignatureInspector.DEFAULT_GITHUB_RELEASE_APK_URL }
                ?: ApkSignatureInspector.DEFAULT_GITHUB_RELEASE_APK_URL
        )
    }
    var forceUpdate by remember { mutableStateOf(live?.forceUpdate ?: false) }

    LaunchedEffect(live?.latestVersionCode, live?.updatedAtMillis) {
        if (live != null) {
            versionCodeText = live.latestVersionCode.toString()
            versionNameText = live.latestVersionName
            minSupportedText = live.minSupportedVersionCode.toString()
            releaseTitle = live.releaseTitle.ifBlank { "SENTRIX v${live.latestVersionName}" }
            releaseNotes = live.releaseNotes
            updateUrl = live.updateUrl.ifBlank { ApkSignatureInspector.DEFAULT_GITHUB_RELEASE_APK_URL }
            forceUpdate = live.forceUpdate
        }
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("site_profile_app_update_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.emeraldSoft,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (state.isAnyUpdateAvailable) Icons.Filled.SystemUpdate else Icons.Filled.Verified,
                        contentDescription = "App Version and Live Updates",
                        tint = colors.emeraldHeader,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App Version & Parallel Updates",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Installed: v${state.installedVersionName} (Build ${state.installedVersionCode})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (state.isAnyUpdateAvailable) {
                            "Latest Live: ${state.latestKnownVersionLabel}"
                        } else {
                            "Up to date • Synced with Play & Live Release Channel"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.isAnyUpdateAvailable) colors.wipAmber else colors.emeraldHeader,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (live != null && live.releaseNotes.isNotBlank() && state.isBroadcastUpdateAvailable) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = colors.emeraldSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = live.releaseTitle.ifBlank { "What's New" },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.emeraldHeader
                        )
                        Text(
                            text = live.releaseNotes,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !state.isChecking,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("check_app_updates_button")
                ) {
                    if (state.isChecking) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Check Now")
                }

                if (state.isAnyUpdateAvailable) {
                    Button(
                        onClick = onTriggerUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_update_now_button")
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.playUpdateDownloaded) "Restart" else "Update Now",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!state.statusMessage.isNullOrBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.emeraldHeader,
                    fontWeight = FontWeight.Medium
                )
            }
            if (!state.errorMessage.isNullOrBlank()) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.openRed,
                    fontWeight = FontWeight.Medium
                )
            }

            ApkSignatureVerificationSection(
                versionName = state.installedVersionName,
                versionCode = state.installedVersionCode
            )

            // Super-Admin Live Parallel Release Broadcaster
            if (isSuperAdmin) {
                HorizontalDivider(color = colors.cardBorder)
                OutlinedButton(
                    onClick = { showBroadcaster = !showBroadcaster },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_release_broadcaster_button")
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showBroadcaster) "Hide Live Release Broadcaster" else "Super-Admin: Broadcast App Update Live",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (showBroadcaster) {
                    Text(
                        text = "Publish a new version announcement immediately to every connected device in real time. Leave Update Link empty to send users to Google Play Store.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = versionCodeText,
                            onValueChange = { versionCodeText = it.filter(Char::isDigit) },
                            label = { Text("Version Code") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("release_version_code_input")
                        )
                        OutlinedTextField(
                            value = versionNameText,
                            onValueChange = { versionNameText = it },
                            label = { Text("Version Name") },
                            placeholder = { Text("1.1.0") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("release_version_name_input")
                        )
                    }
                    OutlinedTextField(
                        value = minSupportedText,
                        onValueChange = { minSupportedText = it.filter(Char::isDigit) },
                        label = { Text("Minimum Supported Version Code") },
                        supportingText = { Text("Devices below this build code receive a mandatory update prompt.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = releaseTitle,
                        onValueChange = { releaseTitle = it },
                        label = { Text("Release Headline") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("release_title_input")
                    )
                    OutlinedTextField(
                        value = releaseNotes,
                        onValueChange = { releaseNotes = it },
                        label = { Text("What's New / Release Notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("release_notes_input")
                    )
                    OutlinedTextField(
                        value = updateUrl,
                        onValueChange = { updateUrl = it },
                        label = { Text("Play Store or HTTPS Release Link (Optional)") },
                        placeholder = { Text("https://play.google.com/store/apps/details?id=...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Force Mandatory Update",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Requires older field builds to update before continuing (Super-Admin is never locked out).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = forceUpdate,
                            onCheckedChange = { forceUpdate = it },
                            modifier = Modifier.testTag("release_force_update_switch")
                        )
                    }

                    Button(
                        onClick = {
                            val parsedCode = versionCodeText.toIntOrNull() ?: (state.installedVersionCode + 1)
                            val parsedMin = (minSupportedText.toIntOrNull() ?: 1).coerceIn(1, parsedCode)
                            onPublishRelease(
                                parsedCode,
                                versionNameText.ifBlank { "1.$parsedCode" },
                                parsedMin,
                                releaseTitle.ifBlank { "SENTRIX v$versionNameText" },
                                releaseNotes,
                                updateUrl,
                                forceUpdate
                            )
                        },
                        enabled = !state.isPublishing,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("broadcast_release_live_button")
                    ) {
                        if (state.isPublishing) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Broadcast Update Live", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
