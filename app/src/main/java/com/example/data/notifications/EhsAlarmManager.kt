package com.example.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ShiftAlarmSlot(
    val id: String,
    val requestCode: Int,
    val title: String,
    val subtitle: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean
) {
    fun formattedTime(): String {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
    }
}

data class OverdueEhsSnapshot(
    val openObservations: Int = 0,
    val highRiskOpen: Int = 0,
    val overdueTpiCount: Int = 0,
    val expiringPermitsCount: Int = 0,
    val siteName: String = ""
) {
    val totalCriticalCount: Int
        get() = highRiskOpen + overdueTpiCount + expiringPermitsCount

    fun buildSummaryLine(): String {
        val parts = buildList {
            if (highRiskOpen > 0) add("$highRiskOpen high-risk open")
            else if (openObservations > 0) add("$openObservations open observations")
            if (overdueTpiCount > 0) add("$overdueTpiCount TPI due/expired")
            if (expiringPermitsCount > 0) add("$expiringPermitsCount permits expiring")
        }
        return if (parts.isEmpty()) {
            "All tracked hazards, TPIs & permits are currently under control."
        } else {
            "Attention needed: ${parts.joinToString(" · ")}."
        }
    }
}

data class EhsAlarmSettings(
    val masterEnabled: Boolean = false,
    val alarmSoundEnabled: Boolean = true,
    val overdueAlertsEnabled: Boolean = true,
    val activeDaysOfWeek: Set<Int> = DEFAULT_WORK_DAYS,
    val slots: List<ShiftAlarmSlot> = defaultShiftSlots(),
    val overdueSnapshot: OverdueEhsSnapshot = OverdueEhsSnapshot()
)

val DEFAULT_WORK_DAYS: Set<Int> = setOf(
    Calendar.MONDAY,
    Calendar.TUESDAY,
    Calendar.WEDNESDAY,
    Calendar.THURSDAY,
    Calendar.FRIDAY,
    Calendar.SATURDAY
)

fun defaultShiftSlots(): List<ShiftAlarmSlot> = listOf(
    ShiftAlarmSlot(
        id = "morning_ppe",
        requestCode = 6101,
        title = "Morning PPE & Toolbox Talk",
        subtitle = "Check mandatory PPE compliance & log daily TBT attendance",
        hour = 8,
        minute = 30,
        enabled = true
    ),
    ShiftAlarmSlot(
        id = "midshift_permits",
        requestCode = 6102,
        title = "Mid-Shift Site Walk & Permits",
        subtitle = "Verify active work permits (PTW) & walk high-risk zones",
        hour = 14,
        minute = 0,
        enabled = true
    ),
    ShiftAlarmSlot(
        id = "shift_handover",
        requestCode = 6103,
        title = "Shift Handover & Hazard Closure",
        subtitle = "Close resolved observations & brief incoming shift team",
        hour = 17,
        minute = 30,
        enabled = true
    )
)

object EhsAlarmController {
    private const val PREFS_NAME = "sentinel_ehs_shift_alarms"
    private const val KEY_MASTER = "master_enabled"
    private const val KEY_SOUND = "alarm_sound_enabled"
    private const val KEY_OVERDUE = "overdue_alerts_enabled"
    private const val KEY_DAYS = "active_days_csv"
    private const val KEY_SNAP_OPEN = "snap_open_obs"
    private const val KEY_SNAP_HIGH = "snap_high_obs"
    private const val KEY_SNAP_TPI = "snap_overdue_tpi"
    private const val KEY_SNAP_PERMITS = "snap_expiring_permits"
    private const val KEY_SNAP_SITE = "snap_site_name"
    private const val KEY_LAST_OVERDUE_DAY = "last_overdue_alert_day_sig"

    const val ACTION_SHIFT_ALARM = "com.example.action.EHS_SHIFT_ALARM"
    const val EXTRA_SLOT_ID = "extra_slot_id"

    private val _state = MutableStateFlow(EhsAlarmSettings())
    val state: StateFlow<EhsAlarmSettings> = _state.asStateFlow()

    fun initialize(context: Context) {
        val loaded = loadFromPrefs(context)
        _state.value = loaded
        EhsNotificationHelper.ensureChannel(context)
        if (loaded.masterEnabled) {
            rescheduleAll(context, loaded)
        }
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        val updated = _state.value.copy(masterEnabled = enabled)
        persistAndApply(context, updated)
    }

    fun setAlarmSoundEnabled(context: Context, enabled: Boolean) {
        val updated = _state.value.copy(alarmSoundEnabled = enabled)
        persistAndApply(context, updated)
    }

    fun setOverdueAlertsEnabled(context: Context, enabled: Boolean) {
        val updated = _state.value.copy(overdueAlertsEnabled = enabled)
        persistAndApply(context, updated)
    }

    fun toggleWeekday(context: Context, calendarDay: Int) {
        val current = _state.value.activeDaysOfWeek
        val nextDays = if (calendarDay in current) {
            if (current.size > 1) current - calendarDay else current
        } else {
            current + calendarDay
        }
        val updated = _state.value.copy(activeDaysOfWeek = nextDays)
        persistAndApply(context, updated)
    }

    fun updateSlot(
        context: Context,
        slotId: String,
        enabled: Boolean? = null,
        hour: Int? = null,
        minute: Int? = null
    ) {
        val nextSlots = _state.value.slots.map { slot ->
            if (slot.id == slotId) {
                slot.copy(
                    enabled = enabled ?: slot.enabled,
                    hour = (hour ?: slot.hour).coerceIn(0, 23),
                    minute = (minute ?: slot.minute).coerceIn(0, 59)
                )
            } else {
                slot
            }
        }
        val updated = _state.value.copy(slots = nextSlots)
        persistAndApply(context, updated)
    }

    fun updateOverdueSnapshot(context: Context, snapshot: OverdueEhsSnapshot) {
        val current = _state.value
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_SNAP_OPEN, snapshot.openObservations)
            .putInt(KEY_SNAP_HIGH, snapshot.highRiskOpen)
            .putInt(KEY_SNAP_TPI, snapshot.overdueTpiCount)
            .putInt(KEY_SNAP_PERMITS, snapshot.expiringPermitsCount)
            .putString(KEY_SNAP_SITE, snapshot.siteName)
            .apply()
        _state.value = current.copy(overdueSnapshot = snapshot)

        // Fire at most once per calendar day when critical overdue items exist & user enabled alerts
        if (current.masterEnabled && current.overdueAlertsEnabled && snapshot.totalCriticalCount > 0) {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val sig = "$todayKey|${snapshot.highRiskOpen}|${snapshot.overdueTpiCount}|${snapshot.expiringPermitsCount}"
            val lastSig = prefs.getString(KEY_LAST_OVERDUE_DAY, null)
            if (lastSig != sig) {
                val sitePrefix = snapshot.siteName.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                val posted = EhsNotificationHelper.postShiftAlarmNotification(
                    context = context,
                    title = "${sitePrefix}Overdue EHS Action Required",
                    body = snapshot.buildSummaryLine(),
                    useAlarmTone = current.alarmSoundEnabled,
                    notificationId = 6299
                )
                if (posted) {
                    prefs.edit().putString(KEY_LAST_OVERDUE_DAY, sig).apply()
                }
            }
        }
    }

    fun fireTestAlarm(context: Context): Boolean {
        val current = _state.value
        val siteLabel = current.overdueSnapshot.siteName.ifBlank { "SENTRIX" }
        return EhsNotificationHelper.postShiftAlarmNotification(
            context = context,
            title = "EHS Shift Alarm Test · $siteLabel",
            body = "Alarm sound & vibration active. ${current.overdueSnapshot.buildSummaryLine()}",
            useAlarmTone = current.alarmSoundEnabled,
            notificationId = 6290
        )
    }

    fun nextScheduledAlarmLabel(settings: EhsAlarmSettings = _state.value): String {
        if (!settings.masterEnabled) return "Shift alarms are paused"
        val enabledSlots = settings.slots.filter { it.enabled }
        if (enabledSlots.isEmpty()) return "No shift slots enabled"
        val now = System.currentTimeMillis()
        val earliest = enabledSlots.mapNotNull { slot ->
            computeNextTriggerMillis(slot.hour, slot.minute, settings.activeDaysOfWeek, now)
                ?.let { triggerMs -> slot to triggerMs }
        }.minByOrNull { it.second } ?: return "No active shift days selected"

        val fmt = SimpleDateFormat("EEE, hh:mm a", Locale.US)
        return "Next: ${fmt.format(Date(earliest.second))} · ${earliest.first.title}"
    }

    internal fun handleAlarmTriggered(context: Context, slotId: String) {
        val settings = loadFromPrefs(context)
        _state.value = settings
        if (!settings.masterEnabled) return
        val slot = settings.slots.firstOrNull { it.id == slotId } ?: return
        if (!slot.enabled) return

        val sitePrefix = settings.overdueSnapshot.siteName
            .takeIf { it.isNotBlank() }
            ?.let { "$it · " }
            .orEmpty()
        val body = "${slot.subtitle}\n${settings.overdueSnapshot.buildSummaryLine()}"

        EhsNotificationHelper.postShiftAlarmNotification(
            context = context,
            title = "${sitePrefix}${slot.title}",
            body = body,
            useAlarmTone = settings.alarmSoundEnabled,
            notificationId = slot.requestCode
        )

        // Schedule next matching occurrence (offset +61s so it never re-fires immediately)
        scheduleSingleSlot(
            context = context,
            slot = slot,
            activeDays = settings.activeDaysOfWeek,
            referenceMillis = System.currentTimeMillis() + 61_000L
        )
    }

    internal fun rescheduleAll(context: Context, settings: EhsAlarmSettings = loadFromPrefs(context)) {
        val now = System.currentTimeMillis()
        settings.slots.forEach { slot ->
            if (settings.masterEnabled && slot.enabled) {
                scheduleSingleSlot(context, slot, settings.activeDaysOfWeek, now)
            } else {
                cancelSlot(context, slot)
            }
        }
    }

    private fun persistAndApply(context: Context, updated: EhsAlarmSettings) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putBoolean(KEY_MASTER, updated.masterEnabled)
            .putBoolean(KEY_SOUND, updated.alarmSoundEnabled)
            .putBoolean(KEY_OVERDUE, updated.overdueAlertsEnabled)
            .putString(KEY_DAYS, updated.activeDaysOfWeek.sorted().joinToString(","))

        updated.slots.forEach { slot ->
            editor.putBoolean("slot_${slot.id}_enabled", slot.enabled)
            editor.putInt("slot_${slot.id}_hour", slot.hour)
            editor.putInt("slot_${slot.id}_minute", slot.minute)
        }
        editor.apply()

        _state.value = updated
        rescheduleAll(context, updated)
    }

    private fun loadFromPrefs(context: Context): EhsAlarmSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val master = prefs.getBoolean(KEY_MASTER, false)
        val sound = prefs.getBoolean(KEY_SOUND, true)
        val overdue = prefs.getBoolean(KEY_OVERDUE, true)
        val rawDays = prefs.getString(KEY_DAYS, null)
        val parsedDays = rawDays
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_WORK_DAYS

        val slots = defaultShiftSlots().map { def ->
            def.copy(
                enabled = prefs.getBoolean("slot_${def.id}_enabled", def.enabled),
                hour = prefs.getInt("slot_${def.id}_hour", def.hour).coerceIn(0, 23),
                minute = prefs.getInt("slot_${def.id}_minute", def.minute).coerceIn(0, 59)
            )
        }

        val snap = OverdueEhsSnapshot(
            openObservations = prefs.getInt(KEY_SNAP_OPEN, 0),
            highRiskOpen = prefs.getInt(KEY_SNAP_HIGH, 0),
            overdueTpiCount = prefs.getInt(KEY_SNAP_TPI, 0),
            expiringPermitsCount = prefs.getInt(KEY_SNAP_PERMITS, 0),
            siteName = prefs.getString(KEY_SNAP_SITE, "").orEmpty()
        )

        return EhsAlarmSettings(
            masterEnabled = master,
            alarmSoundEnabled = sound,
            overdueAlertsEnabled = overdue,
            activeDaysOfWeek = parsedDays,
            slots = slots,
            overdueSnapshot = snap
        )
    }

    private fun scheduleSingleSlot(
        context: Context,
        slot: ShiftAlarmSlot,
        activeDays: Set<Int>,
        referenceMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = computeNextTriggerMillis(slot.hour, slot.minute, activeDays, referenceMillis) ?: return
        val pendingIntent = buildPendingIntent(context, slot)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    private fun cancelSlot(context: Context, slot: ShiftAlarmSlot) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.cancel(buildPendingIntent(context, slot))
        }
    }

    private fun buildPendingIntent(context: Context, slot: ShiftAlarmSlot): PendingIntent {
        val intent = Intent(context.applicationContext, EhsAlarmReceiver::class.java).apply {
            action = ACTION_SHIFT_ALARM
            putExtra(EXTRA_SLOT_ID, slot.id)
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            slot.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        activeDays: Set<Int>,
        referenceMillis: Long
    ): Long? {
        if (activeDays.isEmpty()) return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        if (cal.timeInMillis <= referenceMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        for (offset in 0..7) {
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek in activeDays) {
                return cal.timeInMillis
            }
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }
}

class EhsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            EhsAlarmController.ACTION_SHIFT_ALARM -> {
                val slotId = intent.getStringExtra(EhsAlarmController.EXTRA_SLOT_ID).orEmpty()
                if (slotId.isNotBlank()) {
                    EhsAlarmController.handleAlarmTriggered(context, slotId)
                }
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                EhsAlarmController.initialize(context)
            }
        }
    }
}
