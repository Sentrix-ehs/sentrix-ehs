package com.example.ui.assistant

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.screens.SentinelRoute
import com.example.ui.shortcuts.AssistantActionRequest

private val HubNavy = Color(0xFF141536)
private val HubPurple = Color(0xFF3E1D7A)
private val HubLime = Color(0xFF84CC16)
private val HubRed = Color(0xFFDC2626)
private val HubRedBg = Color(0xFFFEE2E2)
private val HubAmber = Color(0xFFD97706)
private val HubAmberBg = Color(0xFFFEF3C7)
private val HubGreen = Color(0xFF15803D)
private val HubGreenBg = Color(0xFFDCFCE7)
private val HubTileBg = Color(0xFFF8FAFC)

/**
 * Interactive All-Modules iCLEAN Takasago Green-Helmet EHS Assistant Hub for the Dashboard.
 * Displays ALL 9 EHS compliance modules simultaneously with live Firestore status badges
 * and 1-tap direct upload / log action triggers.
 */
@Composable
fun EhsAssistantHubCard(
    hubState: EhsDashboardHubState,
    onAction: (AssistantActionRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val bgBrush = remember {
        Brush.verticalGradient(colors = listOf(HubNavy, HubPurple, Color(0xFF1E1B4B)))
    }
    val accentBrush = remember {
        Brush.horizontalGradient(listOf(HubLime, Color(0xFF22C55E), HubLime))
    }
    val tilePairs = remember(hubState.tiles) { hubState.tiles.chunked(2) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 4.dp,
        border = BorderStroke(1.3.dp, HubLime.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_ehs_assistant_hub")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
        ) {
            // Lime accent strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(accentBrush)
            )

            // Mascot Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = hubState.expression,
                        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))) },
                        label = "hub_mascot_expr"
                    ) { expr ->
                        val safeRes = if (expr.drawableRes != 0) expr.drawableRes else MascotExpression.STATIC_FALLBACK_RES
                        Image(
                            painter = painterResource(id = safeRes),
                            contentDescription = "iCLEAN Takasago Green-Helmet EHS Assistant",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(2.dp, HubLime, RoundedCornerShape(16.dp))
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = HubLime.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, HubLime.copy(alpha = 0.75f))
                        ) {
                            Text(
                                text = "iCLEAN EHS ASSISTANT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = HubLime,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = hubState.summaryPill,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = hubState.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = hubState.subheadline,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE9D5FF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("hub_toggle_expand_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse EHS Assistant Hub" else "Expand EHS Assistant Hub",
                        tint = Color.White
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 2-Column Grid of All 8 Live EHS Compliance Modules
                    tilePairs.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { tile ->
                                HubModuleTileCard(
                                    tile = tile,
                                    modifier = Modifier.weight(1f),
                                    onOpenModule = {
                                        onAction(
                                            AssistantActionRequest(
                                                route = tile.targetRoute,
                                                targetTab = tile.targetTab,
                                                openCreateDialog = false
                                            )
                                        )
                                    },
                                    onQuickUpload = {
                                        onAction(
                                            AssistantActionRequest(
                                                route = tile.targetRoute,
                                                targetTab = tile.targetTab,
                                                openCreateDialog = tile.openCreateOnUploadTap
                                            )
                                        )
                                    }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // Full-Width Document Library Banner Card (9th Domain)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = HubTileBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAction(
                                    AssistantActionRequest(
                                        route = SentinelRoute.SAFETY_LIBRARY,
                                        openCreateDialog = false
                                    )
                                )
                            }
                            .testTag("hub_tile_document_library")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF4338CA)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.FolderOpen,
                                    contentDescription = "Document Library",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Document Library",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = HubNavy
                                )
                                Text(
                                    text = "Access SOPs, EN/हिंदी safety posters, 18 TBTs & 30-page handbook",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF475569),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Document Library",
                                tint = HubPurple,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Quick Strip: Observations + Live Field Lux/dB Safety Meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onAction(
                                        AssistantActionRequest(
                                            route = SentinelRoute.OBSERVATIONS,
                                            openCreateDialog = true
                                        )
                                    )
                                }
                                .testTag("hub_quick_log_observation")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ReportProblem,
                                    contentDescription = null,
                                    tint = if (hubState.openObservationsCount > 0) Color(0xFFFCA5A5) else HubLime,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (hubState.openObservationsCount > 0) {
                                        "${hubState.openObservationsCount} Open Obs · + Log"
                                    } else {
                                        "+ Log Observation"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = HubLime.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, HubLime.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onAction(
                                        AssistantActionRequest(
                                            route = SentinelRoute.REPORTS,
                                            openCreateDialog = false
                                        )
                                    )
                                }
                                .testTag("hub_quick_reports")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Assessment,
                                    contentDescription = null,
                                    tint = HubLime,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Reports & Exports",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubModuleTileCard(
    tile: DashboardHubTile,
    modifier: Modifier = Modifier,
    onOpenModule: () -> Unit,
    onQuickUpload: () -> Unit
) {
    val (statusFg, statusBg, statusIcon) = when (tile.tone) {
        HubTileTone.ALERT -> Triple(HubRed, HubRedBg, Icons.Filled.Error)
        HubTileTone.PENDING -> Triple(HubAmber, HubAmberBg, Icons.Filled.Schedule)
        HubTileTone.OK -> Triple(HubGreen, HubGreenBg, Icons.Filled.CheckCircle)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = HubTileBg,
        modifier = modifier
            .clickable(onClick = onOpenModule)
            .testTag("hub_tile_${tile.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(hubTileAccentColor(tile.iconKey)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = hubTileIcon(tile.iconKey),
                        contentDescription = tile.title,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tile.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = HubNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tile.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF475569),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = tile.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = HubPurple,
                    modifier = Modifier
                        .size(30.dp)
                        .clickable(onClick = onQuickUpload)
                        .testTag("hub_upload_${tile.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = "Quick upload for ${tile.title}",
                            tint = HubLime,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Sleek, compact Green-Helmet iCLEAN Takasago welcome greeting pill for Login & Biometric Lock.
 * Preserves the minimalist Login layout with zero bulky feature lists.
 */
@Composable
fun CompactMascotWelcomePill(
    title: String,
    subtitle: String,
    darkVariant: Boolean,
    modifier: Modifier = Modifier
) {
    val containerBg = if (darkVariant) Color(0xCC141536) else Color.White.copy(alpha = 0.94f)
    val borderCol = if (darkVariant) HubLime.copy(alpha = 0.65f) else HubPurple.copy(alpha = 0.25f)
    val titleCol = if (darkVariant) Color.White else HubNavy
    val subtitleCol = if (darkVariant) Color(0xFFD8B4FE) else Color(0xFF475569)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerBg,
        border = BorderStroke(1.2.dp, borderCol),
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("mascot_welcome_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = MascotExpression.WELCOME.drawableRes),
                contentDescription = "iCLEAN Takasago Green-Helmet EHS Assistant",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .border(2.dp, HubLime, CircleShape)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleCol,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleCol,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun hubTileIcon(key: HubTileIconKey): ImageVector = when (key) {
    HubTileIconKey.PPE -> Icons.Filled.HealthAndSafety
    HubTileIconKey.TPI -> Icons.Filled.Build
    HubTileIconKey.HIRA -> Icons.Filled.Description
    HubTileIconKey.PERMITS -> Icons.Filled.AssignmentTurnedIn
    HubTileIconKey.TRAINING -> Icons.Filled.Groups
    HubTileIconKey.TBT -> Icons.Filled.RecordVoiceOver
    HubTileIconKey.INCIDENT -> Icons.Filled.Warning
    HubTileIconKey.CHECKLISTS -> Icons.AutoMirrored.Filled.FactCheck
}

private fun hubTileAccentColor(key: HubTileIconKey): Color = when (key) {
    HubTileIconKey.PPE -> Color(0xFF4338CA)
    HubTileIconKey.TPI -> Color(0xFF0369A1)
    HubTileIconKey.HIRA -> Color(0xFF6D28D9)
    HubTileIconKey.PERMITS -> Color(0xFF0F766E)
    HubTileIconKey.TRAINING -> Color(0xFF1D4ED8)
    HubTileIconKey.TBT -> Color(0xFF7E22CE)
    HubTileIconKey.INCIDENT -> Color(0xFFBE123C)
    HubTileIconKey.CHECKLISTS -> Color(0xFF047857)
}
