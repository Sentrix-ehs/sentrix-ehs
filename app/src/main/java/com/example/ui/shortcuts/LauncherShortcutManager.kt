package com.example.ui.shortcuts

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.R
import com.example.widget.SentinelQuickWidgetProvider

enum class SentinelShortcutPreset(
    val shortcutId: String,
    val shortLabel: String,
    val longLabel: String,
    val routeName: String,
    val targetTab: Int,
    val openCreate: Boolean
) {
    LOG_OBSERVATION(
        shortcutId = "sentinel_quick_obs",
        shortLabel = "Log Obs",
        longLabel = "Log Safety Observation",
        routeName = "OBSERVATIONS",
        targetTab = -1,
        openCreate = true
    ),
    GOOD_PRACTICE(
        shortcutId = "sentinel_quick_gp",
        shortLabel = "Good Practice",
        longLabel = "Log Good Practice",
        routeName = "GOOD_PRACTICES",
        targetTab = -1,
        openCreate = true
    ),
    PERMITS_TBT(
        shortcutId = "sentinel_quick_permits",
        shortLabel = "Permits & TBT",
        longLabel = "Log Permit or Toolbox Talk",
        routeName = "PERMITS_TBT_CHECKLIST",
        targetTab = 1,
        openCreate = true
    ),
    HIRA_JSA_WMS(
        shortcutId = "sentinel_quick_hira",
        shortLabel = "HIRA / JSA",
        longLabel = "Open HIRA, JSA & WMS PDFs",
        routeName = "HIRA_JSA_WMS",
        targetTab = -1,
        openCreate = false
    )
}

/**
 * Registers Play-compliant Android Launcher Long-Press Shortcuts and enables 1-tap Pinned
 * Home Screen icons and Widget pinning directly from Site Profile & Security.
 */
object LauncherShortcutManager {

    fun registerDynamicShortcuts(context: Context) {
        runCatching {
            val presets = listOf(
                SentinelShortcutPreset.LOG_OBSERVATION,
                SentinelShortcutPreset.GOOD_PRACTICE,
                SentinelShortcutPreset.PERMITS_TBT,
                SentinelShortcutPreset.HIRA_JSA_WMS
            )
            val shortcuts = presets.map { buildShortcutInfo(context, it) }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    fun isPinShortcutSupported(context: Context): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun requestPinShortcut(context: Context, preset: SentinelShortcutPreset): Boolean {
        if (!isPinShortcutSupported(context)) return false
        return runCatching {
            val info = buildShortcutInfo(context, preset)
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }.getOrDefault(false)
    }

    fun isPinWidgetSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val mgr = AppWidgetManager.getInstance(context)
        return mgr.isRequestPinAppWidgetSupported
    }

    fun requestPinWidget(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val mgr = AppWidgetManager.getInstance(context)
            if (!mgr.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, SentinelQuickWidgetProvider::class.java)
            mgr.requestPinAppWidget(provider, null, null)
        }.getOrDefault(false)
    }

    private fun buildShortcutInfo(
        context: Context,
        preset: SentinelShortcutPreset
    ): ShortcutInfoCompat {
        val intent = SentinelDeepLink.buildIntent(
            context = context,
            routeName = preset.routeName,
            targetTab = preset.targetTab,
            openCreateDialog = preset.openCreate
        )
        return ShortcutInfoCompat.Builder(context, preset.shortcutId)
            .setShortLabel(preset.shortLabel)
            .setLongLabel(preset.longLabel)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
    }
}
