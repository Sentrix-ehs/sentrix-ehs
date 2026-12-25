package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class EhsExtendedColors(
    val emeraldHeader: Color = SentrixNavy,
    val emeraldAccent: Color = SentrixElectricBlue,
    val emeraldSoft: Color = SentrixBlueSoft,
    val safetyOrange: Color = SentrixLime,
    val safetyOrangeSoft: Color = SentrixLimeSoft,
    val cardBorder: Color = SentrixBorder,
    val mutedSurface: Color = SentrixIceMuted,
    val closedGreen: Color = StatusGreen,
    val closedGreenSoft: Color = StatusGreenSoft,
    val wipAmber: Color = StatusAmber,
    val wipAmberSoft: Color = StatusAmberSoft,
    val openRed: Color = StatusRed,
    val openRedSoft: Color = StatusRedSoft,
    val infoBlue: Color = StatusBlue,
    val infoBlueSoft: Color = StatusBlueSoft,
    val ambientTop: Color = Color(0xFFE8F2FC),
    val ambientMid: Color = Color(0xFFF4F8FC),
    val ambientBottom: Color = Color(0xFFE2EEF9),
    val darkAmbientTop: Color = SentrixNavyDeep,
    val darkAmbientMid: Color = Color(0xFF04345C),
    val darkAmbientBottom: Color = Color(0xFF021426),
    val darkGlowAccent: Color = SentrixLimeBright,
    val activePreset: EhsThemePreset = EhsThemePreset.SENTRIX_NAVY_LIME
) {
    val danger: Color get() = openRed
    val dangerSoft: Color get() = openRedSoft
    val amberAccent: Color get() = wipAmber
    val amberSoft: Color get() = wipAmberSoft
}

val LocalEhsColors = staticCompositionLocalOf { EhsExtendedColors() }

private val SentinelShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

object SentrixDensity {
    val screenPad = 12.dp
    val sectionGap = 10.dp
    val itemGap = 8.dp
    val cardPad = 10.dp
    val cardPadWide = 12.dp
    val pillH = 8.dp
    val pillV = 3.dp
}

@Composable
fun SentinelSafeTheme(
    preset: EhsThemePreset = EhsThemePreset.SENTRIX_NAVY_LIME,
    content: @Composable () -> Unit
) {
    val animSpec = tween<Color>(durationMillis = 360)
    val headerPrimary by animateColorAsState(preset.headerPrimary, animSpec, label = "theme_primary")
    val headerAccent by animateColorAsState(preset.headerAccent, animSpec, label = "theme_accent")
    val softContainer by animateColorAsState(preset.softContainer, animSpec, label = "theme_soft")
    val secondaryAccent by animateColorAsState(preset.secondaryAccent, animSpec, label = "theme_secondary")
    val secondaryDark by animateColorAsState(preset.secondaryAccentDark, animSpec, label = "theme_secondary_dark")
    val secondarySoft by animateColorAsState(preset.secondarySoft, animSpec, label = "theme_secondary_soft")
    val bgSurface by animateColorAsState(preset.backgroundSurface, animSpec, label = "theme_bg")
    val mutedSurface by animateColorAsState(preset.mutedSurface, animSpec, label = "theme_muted")
    val borderColor by animateColorAsState(preset.borderColor, animSpec, label = "theme_border")

    val dynamicColorScheme = lightColorScheme(
        primary = headerPrimary,
        onPrimary = Color.White,
        primaryContainer = softContainer,
        onPrimaryContainer = headerPrimary,
        secondary = secondaryAccent,
        onSecondary = Color.White,
        secondaryContainer = secondarySoft,
        onSecondaryContainer = secondaryDark,
        tertiary = headerAccent,
        onTertiary = Color.White,
        background = bgSurface,
        onBackground = InkPrimary,
        surface = IvorySurface,
        onSurface = InkPrimary,
        surfaceVariant = mutedSurface,
        onSurfaceVariant = InkSecondary,
        outline = borderColor,
        outlineVariant = borderColor.copy(alpha = 0.85f),
        error = StatusRed,
        onError = Color.White,
        errorContainer = StatusRedSoft,
        onErrorContainer = StatusRed
    )

    val extendedColors = EhsExtendedColors(
        emeraldHeader = headerPrimary,
        emeraldAccent = headerAccent,
        emeraldSoft = softContainer,
        safetyOrange = secondaryAccent,
        safetyOrangeSoft = secondarySoft,
        cardBorder = borderColor,
        mutedSurface = mutedSurface,
        ambientTop = preset.ambientTop,
        ambientMid = preset.ambientMid,
        ambientBottom = preset.ambientBottom,
        darkAmbientTop = preset.darkAmbientTop,
        darkAmbientMid = preset.darkAmbientMid,
        darkAmbientBottom = preset.darkAmbientBottom,
        darkGlowAccent = preset.darkGlowAccent,
        activePreset = preset
    )

    CompositionLocalProvider(LocalEhsColors provides extendedColors) {
        MaterialTheme(
            colorScheme = dynamicColorScheme,
            typography = Typography,
            shapes = SentinelShapes,
            content = content
        )
    }
}

object SentinelColors {
    val current: EhsExtendedColors
        @Composable
        get() = LocalEhsColors.current
}
