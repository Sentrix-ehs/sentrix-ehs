package com.example.data.cache

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONObject

/**
 * Tiny pre-aggregated snapshot cached per workspace in SharedPreferences so the
 * SENTRIX Dashboard renders real last-known executive KPIs instantly on cold start
 * before Firestore's live collection listeners finish connecting.
 */
@Immutable
data class DashboardSnapshot(
    val workspaceId: String,
    val openCount: Int = 0,
    val wipCount: Int = 0,
    val closedCount: Int = 0,
    val goodPracticeCount: Int = 0,
    val overdueCount: Int = 0,
    val expiringCertsCount: Int = 0,
    val certValidPercent: Int = 0,
    val activePermitsCount: Int = 0,
    val safeManHours: Long = 0L,
    val manpowerTotal: Int = 0,
    val updatedAtMillis: Long = 0L
) {
    val totalCount: Int get() = openCount + wipCount + closedCount
    val hasData: Boolean get() = updatedAtMillis > 0L
}

object DashboardSnapshotCache {
    private const val PREFS_NAME = "sentrix_dashboard_snapshot_cache"

    private fun keyFor(workspaceId: String): String = "ws_snapshot_${workspaceId.take(64)}"

    fun read(context: Context, workspaceId: String): DashboardSnapshot? {
        if (workspaceId.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(keyFor(workspaceId), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            DashboardSnapshot(
                workspaceId = workspaceId,
                openCount = obj.optInt("open", 0),
                wipCount = obj.optInt("wip", 0),
                closedCount = obj.optInt("closed", 0),
                goodPracticeCount = obj.optInt("good", 0),
                overdueCount = obj.optInt("overdue", 0),
                expiringCertsCount = obj.optInt("expiringCerts", 0),
                certValidPercent = obj.optInt("certPct", 0),
                activePermitsCount = obj.optInt("permits", 0),
                safeManHours = obj.optLong("safeHours", 0L),
                manpowerTotal = obj.optInt("manpower", 0),
                updatedAtMillis = obj.optLong("updatedAt", 0L)
            )
        }.getOrNull()
    }

    fun write(context: Context, snapshot: DashboardSnapshot) {
        if (snapshot.workspaceId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject().apply {
            put("open", snapshot.openCount)
            put("wip", snapshot.wipCount)
            put("closed", snapshot.closedCount)
            put("good", snapshot.goodPracticeCount)
            put("overdue", snapshot.overdueCount)
            put("expiringCerts", snapshot.expiringCertsCount)
            put("certPct", snapshot.certValidPercent)
            put("permits", snapshot.activePermitsCount)
            put("safeHours", snapshot.safeManHours)
            put("manpower", snapshot.manpowerTotal)
            put("updatedAt", snapshot.updatedAtMillis)
        }
        prefs.edit().putString(keyFor(snapshot.workspaceId), obj.toString()).apply()
    }
}
