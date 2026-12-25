package com.example.data.dailyops

import com.example.data.model.EhsDateFormatter
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

const val TWENTY_FOUR_HOURS_MS: Long = 24L * 60L * 60L * 1000L

data class ManpowerOpeningBaseline(
    val openingManDays: Int = 0,
    val openingManHours: Double = 0.0,
    val openingWorkingDays: Int = 0,
    val companyDisplayName: String = ""
)

data class AuditEditEntry(
    val editedByUid: String,
    val editedByName: String,
    val editedAtMillis: Long,
    val reason: String,
    val summary: String = ""
)

object AuditHistorySerializer {
    fun encode(entries: List<AuditEditEntry>): String {
        val arr = JSONArray()
        entries.takeLast(30).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("editedByUid", entry.editedByUid)
                    put("editedByName", entry.editedByName)
                    put("editedAtMillis", entry.editedAtMillis)
                    put("reason", entry.reason)
                    put("summary", entry.summary)
                }
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<AuditEditEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        AuditEditEntry(
                            editedByUid = obj.optString("editedByUid"),
                            editedByName = obj.optString("editedByName"),
                            editedAtMillis = obj.optLong("editedAtMillis", 0L),
                            reason = obj.optString("reason"),
                            summary = obj.optString("summary")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

sealed interface DailyEditWindowState {
    data class EditableWithinWindow(val remainingMillis: Long) : DailyEditWindowState
    data object ManagerAuditOverrideRequired : DailyEditWindowState
    data object LockedAfter24Hours : DailyEditWindowState
    data object ReadOnlyOtherMember : DailyEditWindowState

    val canEdit: Boolean
        get() = this is EditableWithinWindow || this is ManagerAuditOverrideRequired

    val requiresAuditReason: Boolean
        get() = this is ManagerAuditOverrideRequired
}

object DailyLockPolicy {
    fun evaluate(
        createdAtMillis: Long,
        ownerUid: String,
        currentUid: String,
        isManager: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyEditWindowState {
        val effectiveCreatedAt = if (createdAtMillis <= 0L) nowMillis else createdAtMillis
        val elapsed = (nowMillis - effectiveCreatedAt).coerceAtLeast(0L)
        val remaining = (TWENTY_FOUR_HOURS_MS - elapsed).coerceAtLeast(0L)
        val isWithin24h = elapsed < TWENTY_FOUR_HOURS_MS
        val isCreator = ownerUid.isNotBlank() && ownerUid == currentUid

        return when {
            isCreator && isWithin24h -> DailyEditWindowState.EditableWithinWindow(remaining)
            isManager && isWithin24h -> DailyEditWindowState.EditableWithinWindow(remaining)
            isManager && !isWithin24h -> DailyEditWindowState.ManagerAuditOverrideRequired
            !isCreator -> DailyEditWindowState.ReadOnlyOtherMember
            else -> DailyEditWindowState.LockedAfter24Hours
        }
    }

    fun formatRemaining(remainingMillis: Long): String {
        val totalMinutes = (remainingMillis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m left"
            minutes > 0L -> "${minutes}m left"
            else -> "<1m left"
        }
    }
}

data class DailyManpowerLog(
    val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val dateIso: String = EhsDateFormatter.todayIso(),
    val dayStaff: Int = 0,
    val dayWorkers: Int = 0,
    val dayWorkingHours: Double = 0.0,
    val dayManHours: Double = 0.0,
    val nightStaff: Int = 0,
    val nightWorkers: Int = 0,
    val nightWorkingHours: Double = 0.0,
    val nightManHours: Double = 0.0,
    val manDaysPerDay: Int = 0,
    val workingHoursPerDay: Double = 0.0,
    val totalManHoursPerDay: Double = 0.0,
    val remarks: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val lastEditedByUid: String = "",
    val lastEditedByName: String = "",
    val lastEditReason: String = "",
    val editHistory: List<AuditEditEntry> = emptyList()
) {
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(dateIso)
    val wasManagerAudited: Boolean get() = lastEditReason.isNotBlank() || editHistory.isNotEmpty()
}

data class DailyManpowerRow(
    val log: DailyManpowerLog,
    val cumulativeManDays: Int,
    val cumulativeManHours: Double,
    val cumulativeWorkingDays: Int
)

data class DailyManpowerCalculated(
    val dayManHours: Double,
    val nightManHours: Double,
    val manDaysPerDay: Int,
    val workingHoursPerDay: Double,
    val totalManHoursPerDay: Double
)

object DailyManpowerCalculator {
    fun deterministicDocId(workspaceId: String, dateIso: String): String =
        "${workspaceId}_$dateIso"

    fun calculate(
        dayStaff: Int,
        dayWorkers: Int,
        dayWorkingHours: Double,
        nightStaff: Int,
        nightWorkers: Int,
        nightWorkingHours: Double
    ): DailyManpowerCalculated {
        val a = dayStaff.coerceAtLeast(0)
        val b = dayWorkers.coerceAtLeast(0)
        val e = dayWorkingHours.coerceIn(0.0, 24.0)
        val c = nightStaff.coerceAtLeast(0)
        val d = nightWorkers.coerceAtLeast(0)
        val g = nightWorkingHours.coerceIn(0.0, 24.0)

        val dayManHours = (a + b) * e
        val nightManHours = (c + d) * g
        val manDaysPerDay = a + b + c + d
        val workingHoursPerDay = max(e, g)
        val totalManHoursPerDay = dayManHours + nightManHours

        return DailyManpowerCalculated(
            dayManHours = dayManHours,
            nightManHours = nightManHours,
            manDaysPerDay = manDaysPerDay,
            workingHoursPerDay = workingHoursPerDay,
            totalManHoursPerDay = totalManHoursPerDay
        )
    }

    fun computeChronologicalRows(
        logs: List<DailyManpowerLog>,
        baseline: ManpowerOpeningBaseline
    ): List<DailyManpowerRow> {
        val sorted = logs.sortedBy { it.dateIso }
        var runningManDays = baseline.openingManDays.coerceAtLeast(0)
        var runningManHours = baseline.openingManHours.coerceAtLeast(0.0)
        var runningWorkingDays = baseline.openingWorkingDays.coerceAtLeast(0)

        return sorted.map { log ->
            val calc = calculate(
                dayStaff = log.dayStaff,
                dayWorkers = log.dayWorkers,
                dayWorkingHours = log.dayWorkingHours,
                nightStaff = log.nightStaff,
                nightWorkers = log.nightWorkers,
                nightWorkingHours = log.nightWorkingHours
            )
            runningManDays += calc.manDaysPerDay
            runningManHours += calc.totalManHoursPerDay
            runningWorkingDays += 1
            DailyManpowerRow(
                log = log.copy(
                    dayManHours = calc.dayManHours,
                    nightManHours = calc.nightManHours,
                    manDaysPerDay = calc.manDaysPerDay,
                    workingHoursPerDay = calc.workingHoursPerDay,
                    totalManHoursPerDay = calc.totalManHoursPerDay
                ),
                cumulativeManDays = runningManDays,
                cumulativeManHours = runningManHours,
                cumulativeWorkingDays = runningWorkingDays
            )
        }
    }

    fun formatNumber(value: Double): String {
        val rounded = value.roundToLong()
        return if (kotlin.math.abs(value - rounded.toDouble()) < 0.005) {
            String.format(java.util.Locale.US, "%,d", rounded)
        } else {
            String.format(java.util.Locale.US, "%,.1f", value)
        }
    }

    fun formatPlainNumber(value: Double): String {
        val rounded = value.roundToLong()
        return if (kotlin.math.abs(value - rounded.toDouble()) < 0.005) {
            rounded.toString()
        } else {
            String.format(java.util.Locale.US, "%.1f", value)
        }
    }
}

data class DailyPermitCustomCategory(
    val id: String,
    val name: String,
    val dayCount: Int = 0,
    val nightCount: Int = 0
)

data class DailyPermitCustomConfig(
    val hotWorkLabel: String = "Hot Work",
    val generalColdLabel: String = "Gen/Cold",
    val liftingLabel: String = "Lifting",
    val heightLabel: String = "Height",
    val otherLabel: String = "Other",
    val extraCategories: List<DailyPermitCustomCategory> = emptyList()
) {
    val extraDayTotal: Int get() = extraCategories.sumOf { it.dayCount.coerceAtLeast(0) }
    val extraNightTotal: Int get() = extraCategories.sumOf { it.nightCount.coerceAtLeast(0) }
    val hasCustomizations: Boolean
        get() = hotWorkLabel != "Hot Work" ||
            generalColdLabel != "Gen/Cold" ||
            liftingLabel != "Lifting" ||
            heightLabel != "Height" ||
            otherLabel != "Other" ||
            extraCategories.isNotEmpty()
}

object DailyPermitCustomSerializer {
    fun encode(config: DailyPermitCustomConfig): String {
        if (!config.hasCustomizations) return ""
        val root = JSONObject()
        val labels = JSONObject().apply {
            put("hotWork", config.hotWorkLabel.trim().ifEmpty { "Hot Work" }.take(32))
            put("generalCold", config.generalColdLabel.trim().ifEmpty { "Gen/Cold" }.take(32))
            put("lifting", config.liftingLabel.trim().ifEmpty { "Lifting" }.take(32))
            put("height", config.heightLabel.trim().ifEmpty { "Height" }.take(32))
            put("other", config.otherLabel.trim().ifEmpty { "Other" }.take(32))
        }
        root.put("labels", labels)
        val extras = JSONArray()
        config.extraCategories.take(20).forEach { cat ->
            val cleanName = cat.name.trim().take(40)
            if (cleanName.isNotEmpty()) {
                extras.put(
                    JSONObject().apply {
                        put("id", cat.id.take(40))
                        put("name", cleanName)
                        put("day", cat.dayCount.coerceAtLeast(0))
                        put("night", cat.nightCount.coerceAtLeast(0))
                    }
                )
            }
        }
        root.put("extras", extras)
        return root.toString()
    }

    fun decode(raw: String?): DailyPermitCustomConfig {
        if (raw.isNullOrBlank()) return DailyPermitCustomConfig()
        return runCatching {
            val root = JSONObject(raw)
            val labels = root.optJSONObject("labels")
            val extrasArr = root.optJSONArray("extras")
            val extras = buildList {
                if (extrasArr != null) {
                    for (i in 0 until extrasArr.length()) {
                        val obj = extrasArr.optJSONObject(i) ?: continue
                        val name = obj.optString("name").trim()
                        if (name.isEmpty()) continue
                        add(
                            DailyPermitCustomCategory(
                                id = obj.optString("id").ifBlank { "custom_$i" },
                                name = name,
                                dayCount = obj.optInt("day", 0).coerceAtLeast(0),
                                nightCount = obj.optInt("night", 0).coerceAtLeast(0)
                            )
                        )
                    }
                }
            }
            DailyPermitCustomConfig(
                hotWorkLabel = labels?.optString("hotWork").orEmpty().ifBlank { "Hot Work" },
                generalColdLabel = labels?.optString("generalCold").orEmpty().ifBlank { "Gen/Cold" },
                liftingLabel = labels?.optString("lifting").orEmpty().ifBlank { "Lifting" },
                heightLabel = labels?.optString("height").orEmpty().ifBlank { "Height" },
                otherLabel = labels?.optString("other").orEmpty().ifBlank { "Other" },
                extraCategories = extras
            )
        }.getOrDefault(DailyPermitCustomConfig())
    }
}

object DailyPermitCategoryPrefs {
    private const val PREFS_NAME = "sentinel_daily_permit_categories"

    fun loadTemplate(context: android.content.Context, workspaceId: String): DailyPermitCustomConfig {
        if (workspaceId.isBlank()) return DailyPermitCustomConfig()
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val raw = prefs.getString("tpl_$workspaceId", null)
        val decoded = DailyPermitCustomSerializer.decode(raw)
        return decoded.copy(
            extraCategories = decoded.extraCategories.map { it.copy(dayCount = 0, nightCount = 0) }
        )
    }

    fun saveTemplate(
        context: android.content.Context,
        workspaceId: String,
        config: DailyPermitCustomConfig
    ) {
        if (workspaceId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val template = config.copy(
            extraCategories = config.extraCategories.map { it.copy(dayCount = 0, nightCount = 0) }
        )
        prefs.edit().putString("tpl_$workspaceId", DailyPermitCustomSerializer.encode(template)).apply()
    }
}

data class DailyPermitLog(
    val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Int = 1,
    val customSerial: String = "",
    val dateIso: String = EhsDateFormatter.todayIso(),
    val dayHotWork: Int = 0,
    val dayGeneralCold: Int = 0,
    val dayLifting: Int = 0,
    val dayHeight: Int = 0,
    val dayOtherPermits: Int = 0,
    val totalDayPermits: Int = 0,
    val nightHotWork: Int = 0,
    val nightGeneralCold: Int = 0,
    val nightLifting: Int = 0,
    val nightHeight: Int = 0,
    val nightOtherPermits: Int = 0,
    val totalNightPermits: Int = 0,
    val grandTotal: Int = 0,
    val remarks: String = "",
    val customCategoriesJson: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val lastEditedByUid: String = "",
    val lastEditedByName: String = "",
    val lastEditReason: String = "",
    val editHistory: List<AuditEditEntry> = emptyList()
) {
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(dateIso)
    val formattedSerial: String get() = customSerial.trim().ifEmpty { serialNumber.toString() }
    val wasManagerAudited: Boolean get() = lastEditReason.isNotBlank() || editHistory.isNotEmpty()
    val parsedCustomConfig: DailyPermitCustomConfig get() = DailyPermitCustomSerializer.decode(customCategoriesJson)
}

object DailyPermitCalculator {
    fun deterministicDocId(workspaceId: String, dateIso: String): String =
        "${workspaceId}_$dateIso"

    fun computeTotals(
        dayHotWork: Int,
        dayGeneralCold: Int,
        dayLifting: Int,
        dayHeight: Int,
        dayOtherPermits: Int,
        nightHotWork: Int,
        nightGeneralCold: Int,
        nightLifting: Int,
        nightHeight: Int,
        nightOtherPermits: Int,
        extraDay: Int = 0,
        extraNight: Int = 0
    ): Triple<Int, Int, Int> {
        val dayTotal = dayHotWork.coerceAtLeast(0) +
            dayGeneralCold.coerceAtLeast(0) +
            dayLifting.coerceAtLeast(0) +
            dayHeight.coerceAtLeast(0) +
            dayOtherPermits.coerceAtLeast(0) +
            extraDay.coerceAtLeast(0)
        val nightTotal = nightHotWork.coerceAtLeast(0) +
            nightGeneralCold.coerceAtLeast(0) +
            nightLifting.coerceAtLeast(0) +
            nightHeight.coerceAtLeast(0) +
            nightOtherPermits.coerceAtLeast(0) +
            extraNight.coerceAtLeast(0)
        return Triple(dayTotal, nightTotal, dayTotal + nightTotal)
    }
}
