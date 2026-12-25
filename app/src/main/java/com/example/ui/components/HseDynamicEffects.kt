package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.SentinelColors
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared dynamic industrial EHS gradient palette used across hero banners, sidebar header,
 * and highlighted ICLEAN EHS DOCUMENTS surfaces. Automatically adapts to the active EHS theme.
 */
object HseHeroGradients {
    val deepEmeraldHorizontal: Brush
        @Composable
        get() {
            val c = SentinelColors.current
            return Brush.horizontalGradient(
                colors = listOf(c.darkAmbientTop, c.emeraldHeader, c.emeraldAccent)
            )
        }

    val deepEmeraldVertical: Brush
        @Composable
        get() {
            val c = SentinelColors.current
            return Brush.verticalGradient(
                colors = listOf(c.darkAmbientTop, c.emeraldHeader, c.emeraldAccent)
            )
        }

    val sidebarHighlightCard: Brush
        @Composable
        get() {
            val c = SentinelColors.current
            return Brush.horizontalGradient(
                colors = listOf(c.emeraldHeader, c.emeraldAccent, c.darkAmbientMid)
            )
        }
}

/**
 * Smoothly counts up to [targetValue] using Material 3 easing so live KPI totals animate cleanly.
 */
@Composable
fun AnimatedKpiCounter(
    targetValue: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
    suffix: String = "",
    formatWithCommas: Boolean = true
) {
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "kpi_counter_int"
    )
    val nf = remember { NumberFormat.getNumberInstance(Locale.US) }
    val display = remember(animated, suffix, formatWithCommas) {
        val core = if (formatWithCommas) nf.format(animated) else animated.toString()
        "$core$suffix"
    }
    Text(
        text = display,
        style = style,
        fontWeight = FontWeight.ExtraBold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Crisp high-contrast dual-ring alert indicator for HSE priority badges.
 * Uses static layered circles (zero continuous 60fps animation loops) to keep scrolling butter-smooth.
 */
@Composable
fun PulsingRiskDot(
    color: Color,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size * 1.9f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size * 1.7f)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.24f))
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

data class CelebrationEvent(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val subtitle: String
)

private data class SparkParticle(
    val angleRad: Float,
    val speedFactor: Float,
    val radiusDp: Float,
    val color: Color
)

/**
 * Brief, joyful emerald-and-gold confetti burst + spring achievement toast shown when teammates
 * share a document, confirm Daily PPE readiness, or close a site hazard. Auto-dismisses in 2.4s.
 */
@Composable
fun HseCelebrationOverlay(
    event: CelebrationEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val particles = remember {
        val palette = listOf(
            Color(0xFF0070D1),
            Color(0xFF7ED900),
            Color(0xFF032340),
            Color(0xFF49A800),
            Color(0xFF38BDF8),
            Color(0xFFFFFFFF)
        )
        List(28) { idx ->
            val angle = (idx.toFloat() / 28f) * (2f * Math.PI.toFloat())
            SparkParticle(
                angleRad = angle,
                speedFactor = 0.55f + (idx % 5) * 0.14f,
                radiusDp = 3.5f + (idx % 3) * 1.6f,
                color = palette[idx % palette.size]
            )
        }
    }

    val burstProgress = remember(event?.id) { Animatable(0f) }

    LaunchedEffect(event?.id) {
        if (event != null) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
            delay(1200)
            onDismiss()
        }
    }

    if (event != null) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(220)) + scaleIn(
                    initialScale = 0.82f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ),
                exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.92f),
                modifier = modifier
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onDismiss() }
                        .testTag("hse_celebration_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(320.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxDist = size.minDimension * 0.46f
                        val p = burstProgress.value
                        val fadeAlpha = (1f - p).coerceIn(0f, 1f)
                        particles.forEach { sp ->
                            val dist = maxDist * sp.speedFactor * p
                            val dx = cos(sp.angleRad) * dist
                            val dy = sin(sp.angleRad) * dist + (p * p * 26.dp.toPx())
                            drawCircle(
                                color = sp.color.copy(alpha = fadeAlpha),
                                radius = sp.radiusDp.dp.toPx() * (1f - p * 0.35f),
                                center = Offset(center.x + dx, center.y + dy)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 14.dp,
                        border = BorderStroke(1.5.dp, Color(0xFFFBBF24).copy(alpha = 0.85f)),
                        color = Color.Transparent,
                        modifier = Modifier
                            .padding(horizontal = 32.dp)
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .background(HseHeroGradients.deepEmeraldHorizontal)
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF59E0B),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "Safety Achievement",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = event.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Local SharedPreferences helper ensuring the Daily HSE Tip & PPE Quick-Check auto-pops
 * at most once per calendar day per signed-in user (while remaining replayable anytime).
 */
object DailyPpePrefs {
    private const val PREF_NAME = "sentinel_daily_ppe_prefs"

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun shouldAutoPromptToday(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val lastShown = prefs.getString("last_shown_$uid", null)
        return lastShown != todayKey()
    }

    fun isPpeConfirmedToday(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString("last_confirmed_$uid", null) == todayKey()
    }

    fun markPromptHandledToday(context: Context, uid: String, confirmed: Boolean) {
        if (uid.isBlank()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("last_shown_$uid", todayKey())
            if (confirmed) putString("last_confirmed_$uid", todayKey())
        }.apply()
    }
}

private data class DailyHseTip(
    val category: String,
    val tip: String
)

private val DAILY_HSE_TIPS = listOf(
    DailyHseTip(
        "Work at Height · ISO 45001",
        "Inspect harness webbing, D-rings, and anchor points before every climb above 1.8m. Never tie off to unverified conduits or piping."
    ),
    DailyHseTip(
        "Electrical & LOTO",
        "Always Test-Before-Touch after applying Lockout/Tagout. Confirm zero stored energy before removing any panel guard."
    ),
    DailyHseTip(
        "Lifting & Rigging",
        "Check TPI color codes on slings and shackles before lifting. Maintain an exclusion barricade under every suspended load."
    ),
    DailyHseTip(
        "Housekeeping & Access",
        "Keep emergency exits, fire extinguishers, and cleanroom walkways 100% clear of cables, pallets, and scrap material."
    ),
    DailyHseTip(
        "Hot Work & Fire Watch",
        "Clear combustibles within 11m, keep a charged extinguisher on hand, and maintain a minimum 30-minute post-work fire watch."
    ),
    DailyHseTip(
        "Line of Fire & Hand Safety",
        "Use push sticks and tag lines—never place hands or fingers inside pinch points, rotating guards, or rigging bights."
    ),
    DailyHseTip(
        "Pre-Shift Stop-Work Authority",
        "Every team member has 100% Stop-Work Authority. If a task feels unsafe or undocumented, pause immediately and escalate."
    )
)

private val PPE_CHECK_ITEMS = listOf(
    "Safety Helmet",
    "Safety Glasses",
    "Hi-Vis Vest",
    "Safety Boots",
    "Gloves / Harness"
)

/**
 * Interactive Daily HSE Safety Tip & Pre-Shift PPE Quick-Check pop-up dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyHseTipAndPpeDialog(
    userName: String,
    onConfirmPpeReady: () -> Unit,
    onDismiss: () -> Unit
) {
    val tip = remember {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        DAILY_HSE_TIPS[dayOfYear % DAILY_HSE_TIPS.size]
    }
    val selectedPpe = remember {
        mutableStateListOf("Safety Helmet", "Safety Glasses", "Hi-Vis Vest", "Safety Boots", "Gloves / Harness")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("daily_hse_ppe_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Deep emerald gradient header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HseHeroGradients.deepEmeraldHorizontal)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = "Daily HSE Readiness",
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily HSE Briefing & PPE Check",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Stay safe on shift, ${userName.substringBefore(" ").ifBlank { "Team" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF7ED900)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Rotating Safety Tip Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = "Daily Safety Tip",
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = tip.category.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFB45309)
                                )
                                Text(
                                    text = tip.tip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF451A03)
                                )
                            }
                        }
                    }

                    // Pre-Shift PPE Quick-Check Toggles
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pre-Shift PPE Quick-Check",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedPpe.size}/${PPE_CHECK_ITEMS.size} Ready",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedPpe.size == PPE_CHECK_ITEMS.size) Color(0xFF49A800) else Color(0xFFD97706)
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PPE_CHECK_ITEMS.forEach { item ->
                                val isChecked = item in selectedPpe
                                val bgColor by animateColorAsState(
                                    targetValue = if (isChecked) Color(0xFFECF8DF) else MaterialTheme.colorScheme.surfaceVariant,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "ppe_bg_$item"
                                )
                                val borderColor by animateColorAsState(
                                    targetValue = if (isChecked) Color(0xFF49A800) else MaterialTheme.colorScheme.outlineVariant,
                                    label = "ppe_border_$item"
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = bgColor,
                                    border = BorderStroke(1.2.dp, borderColor),
                                    modifier = Modifier
                                        .clickable {
                                            if (isChecked) selectedPpe.remove(item) else selectedPpe.add(item)
                                        }
                                        .testTag("ppe_chip_${item.lowercase().replace(" ", "_").replace("/", "_")}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isChecked) Icons.Filled.CheckCircle else Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = if (isChecked) Color(0xFF49A800) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isChecked) Color(0xFF032340) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    Button(
                        onClick = onConfirmPpeReady,
                        enabled = selectedPpe.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF032340),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("daily_ppe_confirm_button")
                    ) {
                        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Confirm Shift PPE Ready (${selectedPpe.size}/${PPE_CHECK_ITEMS.size})",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("daily_ppe_skip_button")
                    ) {
                        Text("Skip for Now")
                    }
                }
            }
        }
    }
}
