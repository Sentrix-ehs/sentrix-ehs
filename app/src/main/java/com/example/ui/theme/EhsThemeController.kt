package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EhsThemePreset(
    val id: String,
    val displayName: String,
    val ehsTagline: String,
    val headerPrimary: Color,
    val headerAccent: Color,
    val softContainer: Color,
    val secondaryAccent: Color,
    val secondaryAccentDark: Color,
    val secondarySoft: Color,
    val backgroundSurface: Color,
    val mutedSurface: Color,
    val borderColor: Color,
    val ambientTop: Color,
    val ambientMid: Color,
    val ambientBottom: Color,
    val darkAmbientTop: Color,
    val darkAmbientMid: Color,
    val darkAmbientBottom: Color,
    val darkGlowAccent: Color
) {
    SENTRIX_NAVY_LIME(
        id = "sentrix_navy_lime",
        displayName = "SENTRIX Signature",
        ehsTagline = "Deep Navy · Electric Blue · Safety Lime",
        headerPrimary = SentrixNavy,
        headerAccent = SentrixElectricBlue,
        softContainer = SentrixBlueSoft,
        secondaryAccent = SentrixLime,
        secondaryAccentDark = SentrixLimeDark,
        secondarySoft = SentrixLimeSoft,
        backgroundSurface = SentrixIceBg,
        mutedSurface = SentrixIceMuted,
        borderColor = SentrixBorder,
        ambientTop = Color(0xFFE8F2FC),
        ambientMid = Color(0xFFF4F8FC),
        ambientBottom = Color(0xFFE2EEF9),
        darkAmbientTop = SentrixNavyDeep,
        darkAmbientMid = Color(0xFF04345C),
        darkAmbientBottom = Color(0xFF021426),
        darkGlowAccent = SentrixLimeBright
    ),
    ZERO_HARM_EMERALD(
        id = "zero_harm_emerald",
        displayName = "Zero-Harm Emerald",
        ehsTagline = "ISO 7010 Safety Green",
        headerPrimary = ForestEmeraldDark,
        headerAccent = ForestEmerald,
        softContainer = ForestEmeraldSoft,
        secondaryAccent = SafetyOrange,
        secondaryAccentDark = SafetyOrangeDark,
        secondarySoft = SafetyOrangeSoft,
        backgroundSurface = WarmIvory,
        mutedSurface = IvoryMuted,
        borderColor = StoneBorder,
        ambientTop = Color(0xFFEAF7F1),
        ambientMid = Color(0xFFF6FBF8),
        ambientBottom = Color(0xFFE6F3EE),
        darkAmbientTop = Color(0xFF062E22),
        darkAmbientMid = Color(0xFF0B4A35),
        darkAmbientBottom = Color(0xFF07241B),
        darkGlowAccent = Color(0xFF34D399)
    ),
    MANDATORY_PPE_COBALT(
        id = "mandatory_ppe_cobalt",
        displayName = "Mandatory PPE Cobalt",
        ehsTagline = "ISO Mandatory Action Blue",
        headerPrimary = Color(0xFF0F3D7A),
        headerAccent = Color(0xFF1D4ED8),
        softContainer = Color(0xFFE6F0FD),
        secondaryAccent = Color(0xFFD97706),
        secondaryAccentDark = Color(0xFFB45309),
        secondarySoft = Color(0xFFFEF3C7),
        backgroundSurface = Color(0xFFF5F8FC),
        mutedSurface = Color(0xFFEBF1FA),
        borderColor = Color(0xFFD5E1F2),
        ambientTop = Color(0xFFE8F1FD),
        ambientMid = Color(0xFFF5F9FF),
        ambientBottom = Color(0xFFE3EDFA),
        darkAmbientTop = Color(0xFF0B1F42),
        darkAmbientMid = Color(0xFF13366E),
        darkAmbientBottom = Color(0xFF0A1B38),
        darkGlowAccent = Color(0xFF60A5FA)
    ),
    HIGH_VIS_AMBER(
        id = "high_vis_amber",
        displayName = "High-Vis Amber",
        ehsTagline = "Site Caution & Hard-Hat Gold",
        headerPrimary = Color(0xFF9A3412),
        headerAccent = Color(0xFFC2410C),
        softContainer = Color(0xFFFFF3E6),
        secondaryAccent = Color(0xFF1E293B),
        secondaryAccentDark = Color(0xFF0F172A),
        secondarySoft = Color(0xFFE2E8F0),
        backgroundSurface = Color(0xFFFDF9F3),
        mutedSurface = Color(0xFFF6EFE4),
        borderColor = Color(0xFFE8DCCB),
        ambientTop = Color(0xFFFFF4E6),
        ambientMid = Color(0xFFFFFBF5),
        ambientBottom = Color(0xFFFDEBD6),
        darkAmbientTop = Color(0xFF431407),
        darkAmbientMid = Color(0xFF7C2D12),
        darkAmbientBottom = Color(0xFF361006),
        darkGlowAccent = Color(0xFFFB923C)
    ),
    CLEANROOM_ISO_TEAL(
        id = "cleanroom_iso_teal",
        displayName = "Cleanroom ISO Teal",
        ehsTagline = "Semiconductor & Lab Cleanroom",
        headerPrimary = Color(0xFF0F5257),
        headerAccent = Color(0xFF0D7A7E),
        softContainer = Color(0xFFE5F6F5),
        secondaryAccent = Color(0xFFEA580C),
        secondaryAccentDark = Color(0xFFC2410C),
        secondarySoft = Color(0xFFFFF2E8),
        backgroundSurface = Color(0xFFF4FAFA),
        mutedSurface = Color(0xFFE8F3F3),
        borderColor = Color(0xFFD2E5E5),
        ambientTop = Color(0xFFE6F7F6),
        ambientMid = Color(0xFFF5FCFC),
        ambientBottom = Color(0xFFDFF2F1),
        darkAmbientTop = Color(0xFF082E31),
        darkAmbientMid = Color(0xFF0F4C51),
        darkAmbientBottom = Color(0xFF062528),
        darkGlowAccent = Color(0xFF2DD4BF)
    ),
    FIRE_RESCUE_CRIMSON(
        id = "fire_rescue_crimson",
        displayName = "Fire & Rescue Crimson",
        ehsTagline = "Emergency Readiness Red",
        headerPrimary = Color(0xFF881337),
        headerAccent = Color(0xFFBE123C),
        softContainer = Color(0xFFFEEBEF),
        secondaryAccent = Color(0xFFD97706),
        secondaryAccentDark = Color(0xFFB45309),
        secondarySoft = Color(0xFFFEF3C7),
        backgroundSurface = Color(0xFFFDF7F8),
        mutedSurface = Color(0xFFF7ECEE),
        borderColor = Color(0xFFEBD6DA),
        ambientTop = Color(0xFFFDECEF),
        ambientMid = Color(0xFFFFF8F9),
        ambientBottom = Color(0xFFF9E2E7),
        darkAmbientTop = Color(0xFF3E0819),
        darkAmbientMid = Color(0xFF6E112D),
        darkAmbientBottom = Color(0xFF300613),
        darkGlowAccent = Color(0xFFFB7185)
    );

    companion object {
        fun fromIndex(index: Int): EhsThemePreset {
            val all = entries
            return all[Math.floorMod(index, all.size)]
        }
    }
}

@Immutable
data class EhsThemeState(
    val activePreset: EhsThemePreset = EhsThemePreset.SENTRIX_NAVY_LIME,
    val autoRotateOnLaunch: Boolean = false
)

object EhsThemeController {
    private const val PREFS_NAME = "sentrix_ehs_theme_prefs"
    private const val KEY_AUTO_ROTATE = "auto_rotate_on_launch_v2"
    private const val KEY_ACTIVE_INDEX = "active_theme_index_v2"
    private const val KEY_HAS_LAUNCHED_ONCE = "has_launched_once_v2"

    private val _state = MutableStateFlow(EhsThemeState())
    val state: StateFlow<EhsThemeState> = _state.asStateFlow()

    @Volatile
    private var initializedForProcess = false

    fun initAndRotateOnLaunch(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val autoRotate = prefs.getBoolean(KEY_AUTO_ROTATE, false)
        val savedIndex = prefs.getInt(KEY_ACTIVE_INDEX, 0)
        val hasLaunchedBefore = prefs.getBoolean(KEY_HAS_LAUNCHED_ONCE, false)

        if (!initializedForProcess) {
            initializedForProcess = true
            val nextIndex = if (autoRotate && hasLaunchedBefore) {
                (savedIndex + 1) % EhsThemePreset.entries.size
            } else {
                Math.floorMod(savedIndex, EhsThemePreset.entries.size)
            }
            prefs.edit()
                .putInt(KEY_ACTIVE_INDEX, nextIndex)
                .putBoolean(KEY_HAS_LAUNCHED_ONCE, true)
                .apply()
            _state.value = EhsThemeState(
                activePreset = EhsThemePreset.fromIndex(nextIndex),
                autoRotateOnLaunch = autoRotate
            )
        } else {
            _state.value = EhsThemeState(
                activePreset = EhsThemePreset.fromIndex(savedIndex),
                autoRotateOnLaunch = autoRotate
            )
        }
    }

    fun selectPreset(context: Context, preset: EhsThemePreset) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val idx = EhsThemePreset.entries.indexOf(preset).coerceAtLeast(0)
        prefs.edit()
            .putInt(KEY_ACTIVE_INDEX, idx)
            .putBoolean(KEY_HAS_LAUNCHED_ONCE, true)
            .apply()
        _state.value = _state.value.copy(activePreset = preset)
    }

    fun cycleNextPreset(context: Context) {
        val currentIdx = EhsThemePreset.entries.indexOf(_state.value.activePreset).coerceAtLeast(0)
        val next = EhsThemePreset.fromIndex(currentIdx + 1)
        selectPreset(context, next)
    }

    fun setAutoRotateOnLaunch(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_ROTATE, enabled).apply()
        _state.value = _state.value.copy(autoRotateOnLaunch = enabled)
    }
}
