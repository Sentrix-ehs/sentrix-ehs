package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.RiskHotspotRow
import com.example.data.analytics.SafetyExecutiveSnapshot
import com.example.ui.theme.SentinelColors
import kotlin.math.max

/**
 * Compact smooth sparkline curve rendered inside executive KPI cards.
 */
@Composable
fun CompactSparkline(
    values: List<Float>,
    strokeColor: Color,
    modifier: Modifier = Modifier,
    description: String = "Trend sparkline"
) {
    val safeValues = remember(values) {
        when {
            values.isEmpty() -> listOf(0f, 0f)
            values.size == 1 -> listOf(values.first(), values.first())
            else -> values
        }
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val padY = h * 0.16f
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val minVal = safeValues.minOrNull() ?: 0f
        val maxVal = safeValues.maxOrNull() ?: 1f
        val span = (maxVal - minVal).takeIf { it > 0.001f } ?: 1f

        val pts = safeValues.mapIndexed { idx, v ->
            val x = (idx.toFloat() / (safeValues.lastIndex).coerceAtLeast(1)) * w
            val norm = if (maxVal - minVal <= 0.001f) 0.5f else ((v - minVal) / span).coerceIn(0f, 1f)
            val y = h - padY - (norm * usableH)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.lastIndex) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, h)
            lineTo(pts.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.24f), strokeColor.copy(alpha = 0.02f)),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
        // Highlight current endpoint
        val last = pts.last()
        drawCircle(
            color = Color.White,
            radius = 3.8.dp.toPx(),
            center = last
        )
        drawCircle(
            color = strokeColor,
            radius = 2.5.dp.toPx(),
            center = last
        )
    }
}

/**
 * Actionable alert strip for overdue observations and expiring/expired TPI & PPE certificates.
 * Displays cleanly on Dashboard, Reports, Observations, and Certificates.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafetyAlertsStrip(
    overdueObservations: Int,
    expiredCerts: Int,
    expiringSoonCerts: Int,
    onOpenOverdueObservations: () -> Unit,
    onOpenExpiringCerts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    if (overdueObservations <= 0 && expiredCerts <= 0 && expiringSoonCerts <= 0) return

    val hasCritical = overdueObservations > 0 || expiredCerts > 0
    val borderTint = if (hasCritical) colors.openRed.copy(alpha = 0.45f) else colors.wipAmber.copy(alpha = 0.55f)
    val bgTint = if (hasCritical) colors.openRedSoft else colors.wipAmberSoft
    val iconTint = if (hasCritical) colors.openRed else colors.wipAmber

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgTint),
        border = BorderStroke(1.dp, borderTint),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("safety_alerts_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (hasCritical) Icons.Filled.ErrorOutline else Icons.Filled.WarningAmber,
                    contentDescription = "Safety compliance alerts",
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasCritical) "Action Needed · Compliance Alerts" else "Upcoming Renewals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = iconTint
                    )
                    Text(
                        text = "Tap an alert to jump straight to overdue items or expiring certificates.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (overdueObservations > 0) {
                    AlertActionPill(
                        icon = Icons.Filled.Schedule,
                        label = "$overdueObservations Overdue Obs",
                        containerColor = colors.openRed,
                        contentColor = Color.White,
                        testTag = "alert_pill_overdue_obs",
                        onClick = onOpenOverdueObservations
                    )
                }
                if (expiredCerts > 0) {
                    AlertActionPill(
                        icon = Icons.Filled.VerifiedUser,
                        label = "$expiredCerts Expired Cert${if (expiredCerts == 1) "" else "s"}",
                        containerColor = colors.danger,
                        contentColor = Color.White,
                        testTag = "alert_pill_expired_certs",
                        onClick = onOpenExpiringCerts
                    )
                }
                if (expiringSoonCerts > 0) {
                    AlertActionPill(
                        icon = Icons.Filled.WarningAmber,
                        label = "$expiringSoonCerts Expiring ≤30d",
                        containerColor = colors.wipAmber,
                        contentColor = Color.White,
                        testTag = "alert_pill_expiring_certs",
                        onClick = onOpenExpiringCerts
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "View $label",
                tint = contentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Compact executive Donut Chart showing Observation Closure Health (Closed / WIP / Open / Overdue).
 */
@Composable
fun ObservationRiskDonutCard(
    snapshot: SafetyExecutiveSnapshot,
    onOpenOverdue: () -> Unit,
    onOpenObservations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "donut_progress"
    )

    val segments = remember(snapshot, colors) {
        listOf(
            Triple("Closed", snapshot.closedObservations, colors.closedGreen),
            Triple("In Progress", snapshot.wipObservations, colors.wipAmber),
            Triple("Open (On Time)", snapshot.openOnTimeObservations, colors.infoBlue),
            Triple("Overdue", snapshot.overdueObservations, colors.openRed)
        )
    }
    val total = max(snapshot.totalObservations, 0)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("risk_donut_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.emeraldSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DonutLarge,
                            contentDescription = "Observation Closure Health",
                            tint = colors.emeraldHeader,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Observation Closure Health",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (total == 0) "No observations logged yet"
                            else "${snapshot.closedObservations} of $total hazards verified closed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (snapshot.overdueObservations > 0) colors.openRedSoft else colors.closedGreenSoft,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { if (snapshot.overdueObservations > 0) onOpenOverdue() else onOpenObservations() }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = if (snapshot.overdueObservations > 0) "${snapshot.overdueObservations} Overdue" else "On Track",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snapshot.overdueObservations > 0) colors.openRed else colors.closedGreen
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(98.dp)
                        .semantics { contentDescription = "Closure rate ${snapshot.closureRatePercent} percent" }
                ) {
                    Canvas(modifier = Modifier.size(98.dp)) {
                        val strokeW = 12.dp.toPx()
                        val inset = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        val topLeft = Offset(inset, inset)

                        if (total == 0) {
                            drawArc(
                                color = colors.cardBorder,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        } else {
                            var startAngle = -90f
                            segments.forEach { (_, count, segColor) ->
                                if (count > 0) {
                                    val sweep = (count.toFloat() / total.toFloat()) * 360f * animProgress
                                    val gap = if (segments.count { it.second > 0 } > 1) 2.5f else 0f
                                    drawArc(
                                        color = segColor,
                                        startAngle = startAngle + gap / 2f,
                                        sweepAngle = (sweep - gap).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweep
                                }
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${snapshot.closureRatePercent}%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snapshot.closureRatePercent >= 80) colors.closedGreen
                            else if (snapshot.overdueObservations > 0) colors.openRed else colors.wipAmber
                        )
                        Text(
                            text = "Closed",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    segments.forEach { (label, count, dotColor) ->
                        val pct = if (total > 0) (count * 100) / total else 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "$count ($pct%)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (label == "Overdue" && count > 0) colors.openRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Switchable horizontal stacked bar chart highlighting top risk Categories or Subcontractors.
 */
@Composable
fun RiskHotspotsCard(
    snapshot: SafetyExecutiveSnapshot,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    var mode by remember { mutableIntStateOf(0) } // 0 = Categories, 1 = Subcontractors
    val rows = if (mode == 0) snapshot.categoryHotspots else snapshot.subcontractorHotspots
    val maxTotal = remember(rows) { (rows.maxOfOrNull { it.totalCount } ?: 1).coerceAtLeast(1) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("risk_hotspots_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.safetyOrangeSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BarChart,
                            contentDescription = "Risk Hotspots",
                            tint = colors.safetyOrange,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Hazard Hotspots",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ranked by overdue & open risk",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Category vs Subcontractor pill toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.mutedSurface
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf("Category", "Contractor").forEachIndexed { idx, label ->
                            val selected = mode == idx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colors.emeraldHeader else Color.Transparent,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { mode = idx }
                                    .testTag(if (idx == 0) "hotspot_tab_category" else "hotspot_tab_contractor")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (rows.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "No hazard hotspots",
                        tint = colors.closedGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Log safety observations to see category and subcontractor risk rankings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Legend row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HotspotLegendDot("Overdue", colors.openRed)
                    HotspotLegendDot("Open", colors.wipAmber)
                    HotspotLegendDot("Closed", colors.closedGreen)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        HotspotBarRow(row = row, maxTotal = maxTotal)
                    }
                }
            }
        }
    }
}

@Composable
private fun HotspotLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HotspotBarRow(row: RiskHotspotRow, maxTotal: Int) {
    val colors = SentinelColors.current
    val fillFrac = (row.totalCount.toFloat() / maxTotal.toFloat()).coerceIn(0.06f, 1f)
    val overdueFrac = if (row.totalCount > 0) row.overdueCount.toFloat() / row.totalCount else 0f
    val openFrac = if (row.totalCount > 0) row.openOnTimeCount.toFloat() / row.totalCount else 0f
    val closedFrac = if (row.totalCount > 0) row.closedCount.toFloat() / row.totalCount else 0f

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildString {
                    if (row.overdueCount > 0) append("${row.overdueCount} overdue · ")
                    append("${row.activeCount} open / ${row.totalCount}")
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (row.overdueCount > 0) FontWeight.Bold else FontWeight.Medium,
                color = if (row.overdueCount > 0) colors.openRed else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.mutedSurface)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(fillFrac)
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
            ) {
                var x = 0f
                val w = size.width
                val h = size.height
                if (overdueFrac > 0f) {
                    val seg = w * overdueFrac
                    drawRect(color = colors.openRed, topLeft = Offset(x, 0f), size = Size(seg, h))
                    x += seg
                }
                if (openFrac > 0f) {
                    val seg = w * openFrac
                    drawRect(color = colors.wipAmber, topLeft = Offset(x, 0f), size = Size(seg, h))
                    x += seg
                }
                if (closedFrac > 0f) {
                    val seg = (w - x).coerceAtLeast(0f)
                    drawRect(color = colors.closedGreen, topLeft = Offset(x, 0f), size = Size(seg, h))
                }
            }
        }
    }
}
