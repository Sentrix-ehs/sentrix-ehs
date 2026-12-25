package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.ProgressTimeframe
import com.example.data.analytics.TeammateProgressRow
import com.example.data.analytics.TrendKpiTab
import com.example.data.analytics.WeeklySafetyTrendAggregator
import com.example.data.analytics.WeeklyTrendSourceData
import com.example.ui.theme.SentinelColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

private enum class SafetyChartMode(val label: String) {
    TEAM_GRAPH("Team Graph"),
    SITE_TREND("Site Trend")
}

private data class ChartSeriesSpec(
    val label: String,
    val color: Color,
    val values: List<Double>
)

/**
 * Whole-Team Safety Progress & Site Trend Graph for the Dashboard.
 * Supports Day / Week / Month granularity and switches between:
 *  - Team Graph (default): Whole-team stacked progress bar graph with every teammate's name + tap breakdown
 *  - Site Trend: Smooth Recharts-style trend curve / bar chart across Day, Week, or Month periods
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklySafetyTrendCard(
    sourceData: WeeklyTrendSourceData,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    val nf = remember { NumberFormat.getNumberInstance(Locale.US) }

    var selectedTimeframe by remember { mutableStateOf(ProgressTimeframe.WEEK) }
    var chartMode by remember { mutableStateOf(SafetyChartMode.TEAM_GRAPH) }
    var expandedTeammateUid by remember { mutableStateOf<String?>(null) }

    var selectedTab by remember { mutableStateOf(TrendKpiTab.OBSERVATIONS) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val teamRows = remember(sourceData, selectedTimeframe) {
        WeeklySafetyTrendAggregator.buildTeamProgress(sourceData, selectedTimeframe)
    }
    val totalTeamActions = remember(teamRows) { teamRows.sumOf { it.totalActions } }
    val activeTeammatesCount = remember(teamRows) { teamRows.count { it.totalActions > 0 } }
    val maxTeammateScore = remember(teamRows) { (teamRows.maxOfOrNull { it.totalActions } ?: 0).coerceAtLeast(1) }

    val buckets = remember(sourceData, selectedTimeframe) {
        WeeklySafetyTrendAggregator.buildPeriodBuckets(sourceData, selectedTimeframe)
    }

    LaunchedEffect(selectedTab, selectedTimeframe, chartMode) {
        selectedIndex = null
    }

    val seriesList = remember(buckets, selectedTab, colors) {
        when (selectedTab) {
            TrendKpiTab.OBSERVATIONS -> listOf(
                ChartSeriesSpec("Logged", colors.safetyOrange, buckets.map { it.obsLogged.toDouble() }),
                ChartSeriesSpec("Closed", colors.closedGreen, buckets.map { it.obsClosed.toDouble() })
            )
            TrendKpiTab.MAN_HOURS -> listOf(
                ChartSeriesSpec("Safe Hours", colors.emeraldHeader, buckets.map { it.manHours.toDouble() })
            )
            TrendKpiTab.INCIDENTS -> listOf(
                ChartSeriesSpec("Near Miss", colors.wipAmber, buckets.map { it.nearMissCount.toDouble() }),
                ChartSeriesSpec("CAPA", colors.infoBlue, buckets.map { it.capaCount.toDouble() }),
                ChartSeriesSpec("First Aid", colors.openRed, buckets.map { it.firstAidCount.toDouble() })
            )
            TrendKpiTab.PERMITS -> listOf(
                ChartSeriesSpec("Daily Permits", Color(0xFF0369A1), buckets.map { it.dailyPermitsCount.toDouble() }),
                ChartSeriesSpec("TBTs & Checks", Color(0xFF49A800), buckets.map { it.tbtChecklistCount.toDouble() })
            )
        }
    }

    val headlineSummary = remember(chartMode, teamRows, totalTeamActions, activeTeammatesCount, selectedTimeframe, buckets, selectedTab) {
        if (chartMode == SafetyChartMode.TEAM_GRAPH) {
            "$totalTeamActions actions · $activeTeammatesCount/${teamRows.size} active · ${selectedTimeframe.windowDescription}"
        } else {
            when (selectedTab) {
                TrendKpiTab.OBSERVATIONS -> {
                    val logged = buckets.sumOf { it.obsLogged }
                    val closed = buckets.sumOf { it.obsClosed }
                    val pct = if (logged > 0) ((closed * 100.0) / logged).roundToInt().coerceAtMost(100) else 0
                    "$logged logged · $closed closed ($pct%)"
                }
                TrendKpiTab.MAN_HOURS -> {
                    val total = buckets.sumOf { it.manHours }
                    "${nf.format(total)} safe hrs (${selectedTimeframe.label}-wise)"
                }
                TrendKpiTab.INCIDENTS -> {
                    val nm = buckets.sumOf { it.nearMissCount }
                    val cp = buckets.sumOf { it.capaCount }
                    val fa = buckets.sumOf { it.firstAidCount }
                    "$nm NM · $cp CAPA · $fa FA"
                }
                TrendKpiTab.PERMITS -> {
                    val pt = buckets.sumOf { it.dailyPermitsCount }
                    val tb = buckets.sumOf { it.tbtChecklistCount }
                    "$pt permits · $tb TBTs/checks"
                }
            }
        }
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_safety_trend_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row + Day / Week / Month Range Toggle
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
                            imageVector = if (chartMode == SafetyChartMode.TEAM_GRAPH) {
                                Icons.Filled.Groups
                            } else {
                                Icons.AutoMirrored.Filled.ShowChart
                            },
                            contentDescription = "Team Safety Progress",
                            tint = colors.emeraldHeader,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Team Safety Progress",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = headlineSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Day / Week / Month Segmented Switcher
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.mutedSurface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        ProgressTimeframe.entries.forEach { tf ->
                            val active = selectedTimeframe == tf
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) colors.emeraldHeader else Color.Transparent)
                                    .clickable { selectedTimeframe = tf }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                                    .testTag("trend_range_${tf.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tf.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Mode Switcher: Team Progress Graph (with names) vs Site Trend Chart
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SafetyChartMode.entries.forEach { mode ->
                    val active = chartMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) colors.emeraldSoft else colors.mutedSurface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (active) colors.emeraldHeader.copy(alpha = 0.5f) else colors.cardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { chartMode = mode }
                            .testTag("safety_chart_mode_${mode.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = if (mode == SafetyChartMode.TEAM_GRAPH) {
                                    Icons.Filled.BarChart
                                } else {
                                    Icons.AutoMirrored.Filled.ShowChart
                                },
                                contentDescription = null,
                                tint = if (active) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (chartMode == SafetyChartMode.TEAM_GRAPH) {
                // Color Legend for Stacked Teammate Progress Bars
                val obsColor = colors.safetyOrange
                val gpColor = colors.closedGreen
                val permitColor = colors.infoBlue
                val incidentColor = colors.wipAmber
                val docsColor = Color(0xFF7C3AED)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegendDotItem("Obs", obsColor)
                    LegendDotItem("Good Practice", gpColor)
                    LegendDotItem("Permits/Checks", permitColor)
                    LegendDotItem("Incidents", incidentColor)
                    LegendDotItem("Docs", docsColor)
                }

                if (teamRows.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.mutedSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No team members or safety activity logged yet for ${selectedTimeframe.windowDescription.lowercase()}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_progress_bar_graph")
                    ) {
                        teamRows.forEachIndexed { idx, row ->
                            val isExpanded = expandedTeammateUid == row.uid
                            TeammateProgressBarItem(
                                rank = idx + 1,
                                row = row,
                                maxScore = maxTeammateScore,
                                isExpanded = isExpanded,
                                obsColor = obsColor,
                                gpColor = gpColor,
                                permitColor = permitColor,
                                incidentColor = incidentColor,
                                docsColor = docsColor,
                                onClick = {
                                    expandedTeammateUid = if (isExpanded) null else row.uid
                                }
                            )
                        }
                    }
                    Text(
                        text = "Tap any teammate bar to inspect their ${selectedTimeframe.label.lowercase()}-wise breakdown",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Site Trend Chart Mode (Day / Week / Month buckets)
                SiteTrendPlotSection(
                    buckets = buckets,
                    seriesList = seriesList,
                    selectedTab = selectedTab,
                    selectedTimeframe = selectedTimeframe,
                    selectedIndex = selectedIndex,
                    nf = nf,
                    onSelectTab = { selectedTab = it },
                    onSelectIndex = { selectedIndex = it }
                )
            }
        }
    }
}

@Composable
private fun LegendDotItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeammateProgressBarItem(
    rank: Int,
    row: TeammateProgressRow,
    maxScore: Int,
    isExpanded: Boolean,
    obsColor: Color,
    gpColor: Color,
    permitColor: Color,
    incidentColor: Color,
    docsColor: Color,
    onClick: () -> Unit
) {
    val colors = SentinelColors.current
    val targetFill = if (row.totalActions > 0) {
        (row.totalActions.toFloat() / maxScore.toFloat()).coerceIn(0.08f, 1f)
    } else {
        0f
    }
    val animatedFill by animateFloatAsState(
        targetValue = targetFill,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "teammate_bar_${row.uid}"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isExpanded) colors.emeraldSoft.copy(alpha = 0.45f) else colors.mutedSurface.copy(alpha = 0.6f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) colors.emeraldHeader.copy(alpha = 0.45f) else colors.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("teammate_progress_row_${row.uid}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserAvatar(
                    displayName = row.name,
                    photoBase64 = row.photoBase64,
                    size = 30.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (row.designation.isNotBlank()) {
                        Text(
                            text = row.designation,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Rank & Total Actions Badge
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (row.totalActions > 0) colors.emeraldHeader else colors.cardBorder
                ) {
                    Text(
                        text = if (row.totalActions > 0) "#$rank · ${row.totalActions}" else "0",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (row.totalActions > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Stacked horizontal progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(11.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.cardBorder.copy(alpha = 0.55f))
            ) {
                if (row.totalActions > 0 && animatedFill > 0f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(animatedFill)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                    ) {
                        val total = row.totalActions.toFloat()
                        if (row.obsLogged > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(row.obsLogged / total)
                                    .fillMaxHeight()
                                    .background(obsColor)
                            )
                        }
                        if (row.goodPractices > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(row.goodPractices / total)
                                    .fillMaxHeight()
                                    .background(gpColor)
                            )
                        }
                        if (row.permitsAndChecks > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(row.permitsAndChecks / total)
                                    .fillMaxHeight()
                                    .background(permitColor)
                            )
                        }
                        if (row.incidents > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(row.incidents / total)
                                    .fillMaxHeight()
                                    .background(incidentColor)
                            )
                        }
                        if (row.docsShared > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(row.docsShared / total)
                                    .fillMaxHeight()
                                    .background(docsColor)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    BreakdownPill("Obs: ${row.obsLogged}", obsColor)
                    BreakdownPill("Closed: ${row.obsClosed}", colors.emeraldHeader)
                    BreakdownPill("Good Practices: ${row.goodPractices}", gpColor)
                    BreakdownPill("Permits/Checks: ${row.permitsAndChecks}", permitColor)
                    BreakdownPill("Incidents: ${row.incidents}", incidentColor)
                    BreakdownPill("Docs: ${row.docsShared}", docsColor)
                }
            }
        }
    }
}

@Composable
private fun BreakdownPill(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SiteTrendPlotSection(
    buckets: List<com.example.data.analytics.WeeklyKpiBucket>,
    seriesList: List<ChartSeriesSpec>,
    selectedTab: TrendKpiTab,
    selectedTimeframe: ProgressTimeframe,
    selectedIndex: Int?,
    nf: NumberFormat,
    onSelectTab: (TrendKpiTab) -> Unit,
    onSelectIndex: (Int?) -> Unit
) {
    val colors = SentinelColors.current
    val isBarMode = selectedTab == TrendKpiTab.INCIDENTS
    val rawMax = remember(seriesList) {
        seriesList.flatMap { it.values }.maxOrNull() ?: 0.0
    }
    val hasAnyData = rawMax > 0.0
    val yMax = remember(rawMax) { computeNiceCeil(rawMax) }

    // 4 KPI Switcher Tabs
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TrendKpiTab.entries.forEach { tab ->
            val active = selectedTab == tab
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (active) colors.emeraldSoft else colors.mutedSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (active) colors.emeraldHeader.copy(alpha = 0.45f) else colors.cardBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTab(tab) }
                    .testTag("trend_tab_${tab.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    // Interactive Recharts-style Plot Area
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
    ) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val leftPadPx = with(density) { 36.dp.toPx() }
        val rightPadPx = with(density) { 12.dp.toPx() }
        val topPadPx = with(density) { 14.dp.toPx() }
        val bottomPadPx = with(density) { 26.dp.toPx() }
        val plotW = (totalWidthPx - leftPadPx - rightPadPx).coerceAtLeast(1f)
        val plotH = (totalHeightPx - topPadPx - bottomPadPx).coerceAtLeast(1f)
        val count = buckets.size.coerceAtLeast(1)

        fun xForIndex(i: Int): Float {
            if (isBarMode || count == 1) {
                val slot = plotW / count
                return leftPadPx + slot * i + slot / 2f
            }
            return leftPadPx + (plotW * i / (count - 1).coerceAtLeast(1))
        }

        fun indexForTouchX(touchX: Float): Int {
            val clamped = (touchX - leftPadPx).coerceIn(0f, plotW)
            return if (isBarMode || count == 1) {
                ((clamped / plotW) * count).toInt().coerceIn(0, count - 1)
            } else {
                ((clamped / plotW) * (count - 1)).roundToInt().coerceIn(0, count - 1)
            }
        }

        val gridColor = colors.cardBorder
        val crosshairColor = colors.emeraldHeader.copy(alpha = 0.5f)
        val surfaceWhite = MaterialTheme.colorScheme.surface

        val yTicks = remember(yMax) {
            listOf(yMax, yMax * 2.0 / 3.0, yMax / 3.0, 0.0)
        }

        val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }
        val linePath = remember { Path() }
        val fillPath = remember { Path() }
        val lineStrokePx = with(density) { 2.6.dp.toPx() }
        val activeRingStrokePx = with(density) { 1.8.dp.toPx() }
        val lineStroke = remember(lineStrokePx) {
            Stroke(width = lineStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        }
        val activeRingStroke = remember(activeRingStrokePx) {
            Stroke(width = activeRingStrokePx)
        }
        val areaBrushes = remember(seriesList, topPadPx, plotH) {
            seriesList.map { series ->
                Brush.verticalGradient(
                    colors = listOf(
                        series.color.copy(alpha = 0.22f),
                        series.color.copy(alpha = 0.02f)
                    ),
                    startY = topPadPx,
                    endY = topPadPx + plotH
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(buckets, isBarMode) {
                    detectTapGestures { offset ->
                        val idx = indexForTouchX(offset.x)
                        onSelectIndex(if (selectedIndex == idx) null else idx)
                    }
                }
                .pointerInput(buckets, isBarMode) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            onSelectIndex(indexForTouchX(change.position.x))
                        }
                    )
                }
                .testTag("weekly_trend_canvas")
        ) {
            yTicks.forEachIndexed { tIdx, _ ->
                val frac = tIdx.toFloat() / (yTicks.size - 1).coerceAtLeast(1)
                val yPos = topPadPx + plotH * frac
                drawLine(
                    color = if (tIdx == yTicks.lastIndex) gridColor else gridColor.copy(alpha = 0.7f),
                    start = Offset(leftPadPx, yPos),
                    end = Offset(leftPadPx + plotW, yPos),
                    strokeWidth = if (tIdx == yTicks.lastIndex) 1.5f else 1f,
                    pathEffect = if (tIdx == yTicks.lastIndex) null else dashEffect
                )
            }

            val activeIdx = selectedIndex
            if (activeIdx != null && activeIdx in buckets.indices) {
                val cx = xForIndex(activeIdx)
                drawLine(
                    color = crosshairColor,
                    start = Offset(cx, topPadPx),
                    end = Offset(cx, topPadPx + plotH),
                    strokeWidth = 1.6f,
                    pathEffect = dashEffect
                )
            }

            if (isBarMode) {
                val slotW = plotW / count
                val groupW = (slotW * 0.74f).coerceAtMost(54f)
                val seriesCount = seriesList.size.coerceAtLeast(1)
                val gapPx = 3f
                val singleBarW = ((groupW - gapPx * (seriesCount - 1)) / seriesCount).coerceAtLeast(4f)
                val corner = CornerRadius(4f, 4f)

                for (i in 0 until count) {
                    val centerX = xForIndex(i)
                    val groupStart = centerX - groupW / 2f
                    seriesList.forEachIndexed { sIdx, series ->
                        val rawVal = series.values.getOrElse(i) { 0.0 }
                        val barH = ((rawVal / yMax) * plotH).toFloat().coerceAtLeast(0f)
                        if (barH > 0.5f) {
                            val bx = groupStart + sIdx * (singleBarW + gapPx)
                            val by = topPadPx + plotH - barH
                            drawRoundRect(
                                color = if (activeIdx == null || activeIdx == i) series.color else series.color.copy(alpha = 0.45f),
                                topLeft = Offset(bx, by),
                                size = Size(singleBarW, barH),
                                cornerRadius = corner
                            )
                        }
                    }
                }
            } else {
                val outerActiveR = 5.5.dp.toPx()
                val outerIdleR = 3.2.dp.toPx()
                val innerActiveR = 3.2.dp.toPx()
                val innerIdleR = 1.8.dp.toPx()

                seriesList.forEachIndexed { sIdx, series ->
                    val points = List(count) { i ->
                        val v = series.values.getOrElse(i) { 0.0 }
                        val yNorm = (v / yMax).toFloat().coerceIn(0f, 1f)
                        Offset(xForIndex(i), topPadPx + plotH * (1f - yNorm))
                    }

                    if (points.size >= 2) {
                        linePath.reset()
                        linePath.moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val ctrlX = (p0.x + p1.x) / 2f
                            linePath.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                        }
                        fillPath.reset()
                        fillPath.addPath(linePath)
                        fillPath.lineTo(points.last().x, topPadPx + plotH)
                        fillPath.lineTo(points.first().x, topPadPx + plotH)
                        fillPath.close()

                        drawPath(path = fillPath, brush = areaBrushes[sIdx])
                        drawPath(path = linePath, color = series.color, style = lineStroke)
                    }

                    points.forEachIndexed { idx, pt ->
                        val isActive = activeIdx == idx
                        val outerR = if (isActive) outerActiveR else outerIdleR
                        val innerR = if (isActive) innerActiveR else innerIdleR
                        drawCircle(color = surfaceWhite, radius = outerR, center = pt)
                        drawCircle(color = series.color, radius = innerR, center = pt)
                        if (isActive) {
                            drawCircle(
                                color = series.color,
                                radius = outerR,
                                center = pt,
                                style = activeRingStroke
                            )
                        }
                    }
                }
            }
        }

        // Y-Axis ticks
        yTicks.forEachIndexed { idx, tickVal ->
            val yOffsetDp = with(density) {
                val frac = idx.toFloat() / (yTicks.size - 1).coerceAtLeast(1)
                (topPadPx + plotH * frac).toDp() - 7.dp
            }
            Text(
                text = formatCompactAxis(tickVal),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .offset(x = 0.dp, y = yOffsetDp)
                    .width(32.dp)
            )
        }

        // X-Axis labels
        val labelStep = if (count <= 6) 1 else 2
        buckets.forEachIndexed { idx, bucket ->
            val showLabel = idx == 0 || idx == buckets.lastIndex || idx % labelStep == 0
            if (showLabel) {
                val cxPx = xForIndex(idx)
                val labelW = 46.dp
                val labelWPx = with(density) { labelW.toPx() }
                val xPx = (cxPx - labelWPx / 2f).coerceIn(leftPadPx - 6f, totalWidthPx - labelWPx)
                Text(
                    text = bucket.axisLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (selectedIndex == idx) colors.emeraldHeader else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier.offset {
                        IntOffset(
                            x = xPx.roundToInt(),
                            y = (topPadPx + plotH + 6f).roundToInt()
                        )
                    }
                )
            }
        }

        if (!hasAnyData) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.mutedSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = 24.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "No ${selectedTab.label.lowercase()} logged in this ${selectedTimeframe.label.lowercase()} window",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        val activeIdx = selectedIndex
        if (activeIdx != null && activeIdx in buckets.indices) {
            val activeBucket = buckets[activeIdx]
            val anchorXPx = xForIndex(activeIdx)
            val tooltipWidthPx = with(density) { 148.dp.toPx() }
            val clampedXPx = (anchorXPx - tooltipWidthPx / 2f)
                .coerceIn(leftPadPx, (totalWidthPx - tooltipWidthPx - 4f).coerceAtLeast(leftPadPx))

            val periodTitle = when (selectedTimeframe) {
                ProgressTimeframe.DAY -> activeBucket.rangeLabel
                ProgressTimeframe.WEEK -> "Week of ${activeBucket.rangeLabel}"
                ProgressTimeframe.MONTH -> activeBucket.rangeLabel
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xF5032340),
                border = BorderStroke(1.dp, Color(0xFF0070D1).copy(alpha = 0.6f)),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .offset { IntOffset(clampedXPx.roundToInt(), 4) }
                    .widthIn(min = 128.dp, max = 160.dp)
                    .testTag("weekly_trend_tooltip")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = periodTitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1
                    )
                    seriesList.forEach { s ->
                        val v = s.values.getOrElse(activeIdx) { 0.0 }.roundToInt()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(s.color)
                            )
                            Text(
                                text = "${s.label}: ${nf.format(v)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            seriesList.forEach { s ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(s.color)
                    )
                    Text(
                        text = s.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            text = "Tap chart to inspect",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun computeNiceCeil(maxVal: Double): Double {
    if (maxVal <= 0.0) return 4.0
    val exp = kotlin.math.floor(kotlin.math.log10(maxVal))
    val base = 10.0.pow(exp)
    val frac = maxVal / base
    val niceFrac = when {
        frac <= 1.0 -> 1.0
        frac <= 2.0 -> 2.0
        frac <= 3.0 -> 3.0
        frac <= 5.0 -> 5.0
        else -> 10.0
    }
    return max(3.0, ceil(niceFrac * base))
}

private fun formatCompactAxis(v: Double): String {
    val n = v.roundToInt()
    return when {
        n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
        n >= 10_000 -> "${n / 1_000}k"
        n >= 1_000 -> String.format(Locale.US, "%.1fk", n / 1_000.0)
        else -> n.toString()
    }
}
