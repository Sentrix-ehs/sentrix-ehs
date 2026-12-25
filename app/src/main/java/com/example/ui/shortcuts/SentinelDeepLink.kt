package com.example.ui.shortcuts

import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.ui.screens.SentinelRoute

/**
 * Unified deep-link & one-shot action trigger bus shared by:
 * - Dashboard All-Modules Mascot Hub
 * - Every Sub-Module Contextual Mascot Bar CTA
 * - Every-3-Hours Shift Reminder Notifications
 * - Home Screen Quick-Launch Widget
 * - Launcher Long-Press & Pinned Shortcuts
 * - Field Safety Meter "Log Unsafe Condition" handoff
 */
data class AssistantActionRequest(
    val id: Long = System.nanoTime(),
    val route: SentinelRoute,
    val targetTab: Int? = null,
    val openCreateDialog: Boolean = false,
    val prefillText: String = ""
)

object SentinelDeepLink {
    const val ACTION_QUICK_LAUNCH = "com.example.action.SENTINEL_QUICK_LAUNCH"
    const val EXTRA_TARGET_ROUTE = "extra_sentinel_target_route"
    const val EXTRA_TARGET_TAB = "extra_sentinel_target_tab"
    const val EXTRA_OPEN_CREATE = "extra_sentinel_open_create"
    const val EXTRA_PREFILL_TEXT = "extra_sentinel_prefill_text"

    fun buildIntent(
        context: Context,
        routeName: String,
        targetTab: Int = -1,
        openCreateDialog: Boolean = false,
        prefillText: String = ""
    ): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_QUICK_LAUNCH
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, routeName)
            if (targetTab >= 0) {
                putExtra(EXTRA_TARGET_TAB, targetTab)
            }
            putExtra(EXTRA_OPEN_CREATE, openCreateDialog)
            if (prefillText.isNotBlank()) {
                putExtra(EXTRA_PREFILL_TEXT, prefillText)
            }
        }
    }

    fun parseIntent(intent: Intent?): AssistantActionRequest? {
        if (intent == null) return null
        val rawRoute = intent.getStringExtra(EXTRA_TARGET_ROUTE) ?: return null
        val route = SentinelRoute.entries.firstOrNull { it.name == rawRoute } ?: return null
        val tabExtra = intent.getIntExtra(EXTRA_TARGET_TAB, -1)
        val openCreate = intent.getBooleanExtra(EXTRA_OPEN_CREATE, false)
        val prefill = intent.getStringExtra(EXTRA_PREFILL_TEXT).orEmpty()
        return AssistantActionRequest(
            id = System.nanoTime(),
            route = route,
            targetTab = tabExtra.takeIf { it >= 0 },
            openCreateDialog = openCreate,
            prefillText = prefill
        )
    }
}
