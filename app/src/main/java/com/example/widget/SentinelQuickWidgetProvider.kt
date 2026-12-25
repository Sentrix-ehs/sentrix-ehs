package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.example.R
import com.example.ui.shortcuts.SentinelDeepLink

/**
 * Play-compliant Android Home Screen Quick-Launch Widget for iCLEAN EHS (SENTRIX).
 * Gives field engineers instant 1-tap access from their phone Home Screen to log Observations,
 * Good Practices, Work Permits/TBT, or open HIRA/JSA/WMS Reference PDFs.
 */
class SentinelQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_sentinel_quick_launch)

            views.setOnClickPendingIntent(
                R.id.widget_root,
                createDeepLinkPendingIntent(context, 5001, "DASHBOARD", -1, false)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_observation,
                createDeepLinkPendingIntent(context, 5002, "OBSERVATIONS", -1, true)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_good_practice,
                createDeepLinkPendingIntent(context, 5003, "GOOD_PRACTICES", -1, true)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_permits,
                createDeepLinkPendingIntent(context, 5004, "PERMITS_TBT_CHECKLIST", 1, true)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_hira,
                createDeepLinkPendingIntent(context, 5005, "HIRA_JSA_WMS", -1, false)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun createDeepLinkPendingIntent(
            context: Context,
            requestCode: Int,
            routeName: String,
            targetTab: Int,
            openCreate: Boolean
        ): PendingIntent {
            val intent = SentinelDeepLink.buildIntent(
                context = context,
                routeName = routeName,
                targetTab = targetTab,
                openCreateDialog = openCreate
            )
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
