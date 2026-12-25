package com.example.data.analytics

import com.example.data.dailyops.DailyManpowerRow
import com.example.data.dailyops.DailyPermitLog
import com.example.data.icleandocs.IcleanEhsDocument
import com.example.data.incidents.CapaRecord
import com.example.data.incidents.FirstAidRecord
import com.example.data.incidents.NearMissRecord
import com.example.data.model.ChecklistRecord
import com.example.data.model.EhsObservation
import com.example.data.model.GoodPractice
import com.example.data.model.ObservationStatus
import com.example.data.model.PermitRecord
import com.example.data.model.TbtRecord
import com.example.data.workspace.WorkspaceMember
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

enum class ProgressTimeframe(val label: String, val windowDescription: String) {
    DAY("Day", "Today"),
    WEEK("Week", "Last 7 Days"),
    MONTH("Month", "Last 30 Days")
}

enum class TrendKpiTab(val label: String) {
    OBSERVATIONS("Obs"),
    MAN_HOURS("Man-Hours"),
    INCIDENTS("Incidents"),
    PERMITS("Permits")
}

data class TeammateProgressRow(
    val uid: String,
    val name: String,
    val designation: String = "",
    val photoBase64: String? = null,
    val obsLogged: Int = 0,
    val obsClosed: Int = 0,
    val goodPractices: Int = 0,
    val permitsAndChecks: Int = 0,
    val incidents: Int = 0,
    val docsShared: Int = 0
) {
    val totalActions: Int
        get() = obsLogged + goodPractices + permitsAndChecks + incidents + docsShared
}

data class WeeklyKpiBucket(
    val weekStartIso: String,
    val axisLabel: String,
    val rangeLabel: String,
    val obsLogged: Int = 0,
    val obsClosed: Int = 0,
    val manHours: Long = 0L,
    val nearMissCount: Int = 0,
    val capaCount: Int = 0,
    val firstAidCount: Int = 0,
    val dailyPermitsCount: Int = 0,
    val tbtChecklistCount: Int = 0
) {
    val totalIncidents: Int get() = nearMissCount + capaCount + firstAidCount
    val totalPermitActivity: Int get() = dailyPermitsCount + tbtChecklistCount
}

data class WeeklyTrendSourceData(
    val observations: List<EhsObservation> = emptyList(),
    val manpowerRows: List<DailyManpowerRow> = emptyList(),
    val dailyPermitLogs: List<DailyPermitLog> = emptyList(),
    val permitRecordDates: List<String> = emptyList(),
    val tbtAndChecklistDates: List<String> = emptyList(),
    val nearMisses: List<NearMissRecord> = emptyList(),
    val capas: List<CapaRecord> = emptyList(),
    val firstAids: List<FirstAidRecord> = emptyList(),
    val teamMembers: List<WorkspaceMember> = emptyList(),
    val goodPractices: List<GoodPractice> = emptyList(),
    val permits: List<PermitRecord> = emptyList(),
    val tbts: List<TbtRecord> = emptyList(),
    val checklists: List<ChecklistRecord> = emptyList(),
    val icleanDocs: List<IcleanEhsDocument> = emptyList()
)

object WeeklySafetyTrendAggregator {

    private val utcTz: TimeZone = TimeZone.getTimeZone("UTC")
    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    private const val ONE_WEEK_MS = 7L * ONE_DAY_MS

    private fun isoFormat(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = utcTz
        isLenient = false
    }

    private fun shortDayMonthFormat(): SimpleDateFormat = SimpleDateFormat("dd MMM", Locale.US).apply {
        timeZone = utcTz
    }

    private fun monthYearFormat(): SimpleDateFormat = SimpleDateFormat("MMM yy", Locale.US).apply {
        timeZone = utcTz
    }

    private fun dayOnlyFormat(): SimpleDateFormat = SimpleDateFormat("dd", Locale.US).apply {
        timeZone = utcTz
    }

    private fun startOfDayUtc(epochMillis: Long): Long {
        val cal = Calendar.getInstance(utcTz, Locale.US).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun startOfMonthUtc(epochMillis: Long): Long {
        val cal = Calendar.getInstance(utcTz, Locale.US).apply {
            timeInMillis = epochMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun parseIsoToUtcDayStartMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val trimmed = iso.trim().take(10)
        return runCatching { isoFormat().parse(trimmed)?.time }.getOrNull()
    }

    private fun epochToDayStart(epochMillis: Long?): Long? {
        if (epochMillis == null || epochMillis <= 0L) return null
        return startOfDayUtc(epochMillis)
    }

    /**
     * Normalizes any UTC epoch millisecond timestamp to Monday 00:00:00.000 UTC of its ISO week.
     */
    fun mondayStartOfWeekUtc(epochMillis: Long): Long {
        val cal = Calendar.getInstance(utcTz, Locale.US).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2, ..., Sat=7
        val daysSinceMonday = (dow + 5) % 7
        cal.add(Calendar.DAY_OF_MONTH, -daysSinceMonday)
        return cal.timeInMillis
    }

    /**
     * Builds per-teammate safety progress rows for the whole site team within the selected
     * Day (today), Week (last 7 days), or Month (last 30 days) window.
     */
    fun buildTeamProgress(
        source: WeeklyTrendSourceData,
        timeframe: ProgressTimeframe,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<TeammateProgressRow> {
        val todayStart = startOfDayUtc(referenceMillis)
        val windowStart = when (timeframe) {
            ProgressTimeframe.DAY -> todayStart
            ProgressTimeframe.WEEK -> todayStart - 6L * ONE_DAY_MS
            ProgressTimeframe.MONTH -> todayStart - 29L * ONE_DAY_MS
        }
        val windowEnd = todayStart + ONE_DAY_MS // inclusive of today (and slight timezone skew)

        fun inWindow(dayMs: Long?): Boolean {
            if (dayMs == null) return false
            return dayMs in windowStart..windowEnd
        }

        class MutableStats(
            val uid: String,
            var name: String,
            var designation: String = "",
            var photoBase64: String? = null,
            var obsLogged: Int = 0,
            var obsClosed: Int = 0,
            var goodPractices: Int = 0,
            var permitsAndChecks: Int = 0,
            var incidents: Int = 0,
            var docsShared: Int = 0
        )

        val statsByKey = linkedMapOf<String, MutableStats>()

        // Seed every approved teammate so the entire team appears on the graph
        source.teamMembers.forEach { member ->
            val key = member.effectiveUid.ifBlank { member.email.lowercase(Locale.US) }
            if (key.isNotBlank()) {
                statsByKey[key] = MutableStats(
                    uid = member.effectiveUid,
                    name = member.displayName.ifBlank { member.email.substringBefore("@").ifBlank { "Teammate" } },
                    designation = member.designation.ifBlank { member.department },
                    photoBase64 = member.profilePhotoBase64
                )
            }
        }

        fun resolveBucket(uid: String?, fallbackName: String?): MutableStats? {
            val cleanUid = uid?.trim().orEmpty()
            val cleanName = fallbackName?.trim().orEmpty()
            if (cleanUid.isNotBlank()) {
                val existing = statsByKey[cleanUid]
                if (existing != null) return existing
                val label = cleanName.ifBlank { "Teammate" }
                return MutableStats(uid = cleanUid, name = label).also { statsByKey[cleanUid] = it }
            }
            if (cleanName.isNotBlank()) {
                val existingByName = statsByKey.values.firstOrNull {
                    it.name.equals(cleanName, ignoreCase = true)
                }
                if (existingByName != null) return existingByName
                val nameKey = "name:${cleanName.lowercase(Locale.US)}"
                return statsByKey.getOrPut(nameKey) {
                    MutableStats(uid = nameKey, name = cleanName)
                }
            }
            return null
        }

        source.observations.forEach { obs ->
            val dayMs = parseIsoToUtcDayStartMillis(obs.observationDate)
                ?: epochToDayStart(obs.createdAt?.toDate()?.time)
            if (inWindow(dayMs)) {
                val actor = resolveBucket(obs.userId, obs.submittedByName.ifBlank { obs.reportedBy })
                actor?.let { it.obsLogged++ }
            }
            if (obs.statusEnum == ObservationStatus.CLOSED) {
                val closeDayMs = parseIsoToUtcDayStartMillis(obs.complianceDate.ifBlank { obs.observationDate })
                    ?: epochToDayStart(obs.updatedAt?.toDate()?.time)
                if (inWindow(closeDayMs)) {
                    val actor = resolveBucket(obs.userId, obs.submittedByName.ifBlank { obs.reportedBy })
                    actor?.let { it.obsClosed++ }
                }
            }
        }

        source.goodPractices.forEach { gp ->
            val dayMs = parseIsoToUtcDayStartMillis(gp.practiceDate)
                ?: epochToDayStart(gp.createdAt?.toDate()?.time)
            if (inWindow(dayMs)) {
                resolveBucket(gp.userId, gp.submittedByName.ifBlank { gp.observedBy })?.let {
                    it.goodPractices++
                }
            }
        }

        source.dailyPermitLogs.forEach { dp ->
            val dayMs = parseIsoToUtcDayStartMillis(dp.dateIso)
                ?: epochToDayStart(dp.updatedAtMillis)
            if (inWindow(dayMs)) {
                resolveBucket(dp.userId, dp.submittedByName)?.let { it.permitsAndChecks++ }
            }
        }
        source.manpowerRows.forEach { row ->
            val dayMs = parseIsoToUtcDayStartMillis(row.log.dateIso)
                ?: epochToDayStart(row.log.updatedAtMillis)
            if (inWindow(dayMs)) {
                resolveBucket(row.log.userId, row.log.submittedByName)?.let { it.permitsAndChecks++ }
            }
        }
        source.permits.forEach { p ->
            val dayMs = parseIsoToUtcDayStartMillis(p.date)
                ?: epochToDayStart(p.createdAt?.toDate()?.time)
            if (inWindow(dayMs)) {
                resolveBucket(p.userId, p.submittedByName.ifBlank { p.verifiedByEhs })?.let {
                    it.permitsAndChecks++
                }
            }
        }
        source.tbts.forEach { t ->
            val dayMs = parseIsoToUtcDayStartMillis(t.date)
                ?: epochToDayStart(t.createdAt?.toDate()?.time)
            if (inWindow(dayMs)) {
                resolveBucket(t.userId, t.submittedByName)?.let { it.permitsAndChecks++ }
            }
        }
        source.checklists.forEach { c ->
            val dayMs = parseIsoToUtcDayStartMillis(c.date)
                ?: epochToDayStart(c.createdAt?.toDate()?.time)
            if (inWindow(dayMs)) {
                resolveBucket(c.userId, c.submittedByName)?.let { it.permitsAndChecks++ }
            }
        }

        source.nearMisses.forEach { nm ->
            val dayMs = parseIsoToUtcDayStartMillis(nm.date) ?: epochToDayStart(nm.createdAt)
            if (inWindow(dayMs)) {
                resolveBucket(nm.userId, nm.submittedByName.ifBlank { nm.reportedBy })?.let { it.incidents++ }
            }
        }
        source.capas.forEach { cp ->
            val dayMs = parseIsoToUtcDayStartMillis(cp.dateRaised) ?: epochToDayStart(cp.createdAt)
            if (inWindow(dayMs)) {
                resolveBucket(cp.userId, cp.submittedByName)?.let { it.incidents++ }
            }
        }
        source.firstAids.forEach { fa ->
            val dayMs = parseIsoToUtcDayStartMillis(fa.date) ?: epochToDayStart(fa.createdAt)
            if (inWindow(dayMs)) {
                resolveBucket(fa.userId, fa.submittedByName)?.let { it.incidents++ }
            }
        }

        source.icleanDocs.forEach { doc ->
            val dayMs = epochToDayStart(doc.createdAt?.toDate()?.time ?: doc.updatedAt?.toDate()?.time)
            if (inWindow(dayMs)) {
                resolveBucket(doc.userId, doc.uploadedByName)?.let { it.docsShared++ }
            }
        }

        return statsByKey.values
            .map { s ->
                TeammateProgressRow(
                    uid = s.uid,
                    name = s.name,
                    designation = s.designation,
                    photoBase64 = s.photoBase64,
                    obsLogged = s.obsLogged,
                    obsClosed = s.obsClosed,
                    goodPractices = s.goodPractices,
                    permitsAndChecks = s.permitsAndChecks,
                    incidents = s.incidents,
                    docsShared = s.docsShared
                )
            }
            .sortedWith(
                compareByDescending<TeammateProgressRow> { it.totalActions }
                    .thenByDescending { it.obsClosed }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
    }

    /**
     * Builds Day-wise (last 7 days), Week-wise (last 6 weeks), or Month-wise (last 6 months)
     * KPI buckets for the Site Trend Chart view.
     */
    fun buildPeriodBuckets(
        source: WeeklyTrendSourceData,
        timeframe: ProgressTimeframe,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<WeeklyKpiBucket> = when (timeframe) {
        ProgressTimeframe.DAY -> buildDailyBuckets(source, daysCount = 7, referenceMillis = referenceMillis)
        ProgressTimeframe.WEEK -> buildWeeklyBuckets(source, weeksCount = 6, referenceMillis = referenceMillis)
        ProgressTimeframe.MONTH -> buildMonthlyBuckets(source, monthsCount = 6, referenceMillis = referenceMillis)
    }

    private fun buildDailyBuckets(
        source: WeeklyTrendSourceData,
        daysCount: Int = 7,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<WeeklyKpiBucket> {
        val safeDays = daysCount.coerceIn(5, 14)
        val todayStart = startOfDayUtc(referenceMillis)
        val firstDay = todayStart - (safeDays - 1).toLong() * ONE_DAY_MS
        val isoFmt = isoFormat()
        val shortFmt = shortDayMonthFormat()

        val obsLogged = IntArray(safeDays)
        val obsClosed = IntArray(safeDays)
        val manHours = DoubleArray(safeDays)
        val nearMiss = IntArray(safeDays)
        val capa = IntArray(safeDays)
        val firstAid = IntArray(safeDays)
        val dailyPermits = IntArray(safeDays)
        val tbtChecklists = IntArray(safeDays)

        fun dayIndexForIso(iso: String?): Int? {
            val ms = parseIsoToUtcDayStartMillis(iso) ?: return null
            if (ms < firstDay || ms > todayStart) return null
            val idx = ((ms - firstDay) / ONE_DAY_MS).toInt()
            return idx.takeIf { it in 0 until safeDays }
        }

        accumulateIntoBuckets(
            source = source,
            bucketIndexForIso = ::dayIndexForIso,
            obsLogged = obsLogged,
            obsClosed = obsClosed,
            manHours = manHours,
            nearMiss = nearMiss,
            capa = capa,
            firstAid = firstAid,
            dailyPermits = dailyPermits,
            tbtChecklists = tbtChecklists
        )

        return List(safeDays) { idx ->
            val dayMs = firstDay + idx.toLong() * ONE_DAY_MS
            val date = Date(dayMs)
            val label = shortFmt.format(date)
            WeeklyKpiBucket(
                weekStartIso = isoFmt.format(date),
                axisLabel = label,
                rangeLabel = label,
                obsLogged = obsLogged[idx],
                obsClosed = obsClosed[idx],
                manHours = manHours[idx].roundToLong(),
                nearMissCount = nearMiss[idx],
                capaCount = capa[idx],
                firstAidCount = firstAid[idx],
                dailyPermitsCount = dailyPermits[idx],
                tbtChecklistCount = tbtChecklists[idx]
            )
        }
    }

    private fun buildMonthlyBuckets(
        source: WeeklyTrendSourceData,
        monthsCount: Int = 6,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<WeeklyKpiBucket> {
        val safeMonths = monthsCount.coerceIn(3, 12)
        val currentMonthStart = startOfMonthUtc(referenceMillis)
        val isoFmt = isoFormat()
        val monthFmt = monthYearFormat()

        val monthStarts = LongArray(safeMonths)
        val cal = Calendar.getInstance(utcTz, Locale.US).apply {
            timeInMillis = currentMonthStart
            add(Calendar.MONTH, -(safeMonths - 1))
        }
        for (i in 0 until safeMonths) {
            monthStarts[i] = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
        }

        val obsLogged = IntArray(safeMonths)
        val obsClosed = IntArray(safeMonths)
        val manHours = DoubleArray(safeMonths)
        val nearMiss = IntArray(safeMonths)
        val capa = IntArray(safeMonths)
        val firstAid = IntArray(safeMonths)
        val dailyPermits = IntArray(safeMonths)
        val tbtChecklists = IntArray(safeMonths)

        fun monthIndexForIso(iso: String?): Int? {
            val ms = parseIsoToUtcDayStartMillis(iso) ?: return null
            val mStart = startOfMonthUtc(ms)
            val idx = monthStarts.indexOfFirst { it == mStart }
            return idx.takeIf { it >= 0 }
        }

        accumulateIntoBuckets(
            source = source,
            bucketIndexForIso = ::monthIndexForIso,
            obsLogged = obsLogged,
            obsClosed = obsClosed,
            manHours = manHours,
            nearMiss = nearMiss,
            capa = capa,
            firstAid = firstAid,
            dailyPermits = dailyPermits,
            tbtChecklists = tbtChecklists
        )

        return List(safeMonths) { idx ->
            val date = Date(monthStarts[idx])
            val label = monthFmt.format(date)
            WeeklyKpiBucket(
                weekStartIso = isoFmt.format(date),
                axisLabel = label,
                rangeLabel = label,
                obsLogged = obsLogged[idx],
                obsClosed = obsClosed[idx],
                manHours = manHours[idx].roundToLong(),
                nearMissCount = nearMiss[idx],
                capaCount = capa[idx],
                firstAidCount = firstAid[idx],
                dailyPermitsCount = dailyPermits[idx],
                tbtChecklistCount = tbtChecklists[idx]
            )
        }
    }

    fun buildWeeklyBuckets(
        source: WeeklyTrendSourceData,
        weeksCount: Int = 8,
        referenceMillis: Long = System.currentTimeMillis()
    ): List<WeeklyKpiBucket> {
        val safeWeeks = weeksCount.coerceIn(4, 16)
        val currentMonday = mondayStartOfWeekUtc(referenceMillis)
        val firstMonday = currentMonday - (safeWeeks - 1).toLong() * ONE_WEEK_MS

        val isoFmt = isoFormat()
        val shortFmt = shortDayMonthFormat()
        val dayFmt = dayOnlyFormat()

        val obsLogged = IntArray(safeWeeks)
        val obsClosed = IntArray(safeWeeks)
        val manHours = DoubleArray(safeWeeks)
        val nearMiss = IntArray(safeWeeks)
        val capa = IntArray(safeWeeks)
        val firstAid = IntArray(safeWeeks)
        val dailyPermits = IntArray(safeWeeks)
        val tbtChecklists = IntArray(safeWeeks)

        fun weekIndexForIso(iso: String?): Int? {
            val ms = parseIsoToUtcDayStartMillis(iso) ?: return null
            val mon = mondayStartOfWeekUtc(ms)
            if (mon < firstMonday || mon > currentMonday) return null
            val idx = ((mon - firstMonday) / ONE_WEEK_MS).toInt()
            return idx.takeIf { it in 0 until safeWeeks }
        }

        accumulateIntoBuckets(
            source = source,
            bucketIndexForIso = ::weekIndexForIso,
            obsLogged = obsLogged,
            obsClosed = obsClosed,
            manHours = manHours,
            nearMiss = nearMiss,
            capa = capa,
            firstAid = firstAid,
            dailyPermits = dailyPermits,
            tbtChecklists = tbtChecklists
        )

        return List(safeWeeks) { idx ->
            val startMs = firstMonday + idx.toLong() * ONE_WEEK_MS
            val endMs = startMs + 6L * ONE_DAY_MS
            val startDate = Date(startMs)
            val endDate = Date(endMs)
            val startLabel = shortFmt.format(startDate)
            val endLabel = shortFmt.format(endDate)
            val rangeLabel = if (startLabel.takeLast(3) == endLabel.takeLast(3)) {
                "${dayFmt.format(startDate)}–$endLabel"
            } else {
                "$startLabel–$endLabel"
            }
            WeeklyKpiBucket(
                weekStartIso = isoFmt.format(startDate),
                axisLabel = startLabel,
                rangeLabel = rangeLabel,
                obsLogged = obsLogged[idx],
                obsClosed = obsClosed[idx],
                manHours = manHours[idx].roundToLong(),
                nearMissCount = nearMiss[idx],
                capaCount = capa[idx],
                firstAidCount = firstAid[idx],
                dailyPermitsCount = dailyPermits[idx],
                tbtChecklistCount = tbtChecklists[idx]
            )
        }
    }

    private fun accumulateIntoBuckets(
        source: WeeklyTrendSourceData,
        bucketIndexForIso: (String?) -> Int?,
        obsLogged: IntArray,
        obsClosed: IntArray,
        manHours: DoubleArray,
        nearMiss: IntArray,
        capa: IntArray,
        firstAid: IntArray,
        dailyPermits: IntArray,
        tbtChecklists: IntArray
    ) {
        source.observations.forEach { obs ->
            bucketIndexForIso(obs.observationDate)?.let { obsLogged[it]++ }
            if (obs.statusEnum == ObservationStatus.CLOSED) {
                val closeIso = obs.complianceDate.ifBlank { obs.observationDate }
                bucketIndexForIso(closeIso)?.let { obsClosed[it]++ }
            }
        }

        source.manpowerRows.forEach { row ->
            bucketIndexForIso(row.log.dateIso)?.let { idx ->
                val hrs = if (row.log.totalManHoursPerDay > 0.0) {
                    row.log.totalManHoursPerDay
                } else {
                    row.log.dayManHours + row.log.nightManHours
                }
                manHours[idx] += hrs.coerceAtLeast(0.0)
            }
        }

        source.nearMisses.forEach { nm ->
            bucketIndexForIso(nm.date)?.let { nearMiss[it]++ }
        }
        source.capas.forEach { cp ->
            bucketIndexForIso(cp.dateRaised)?.let { capa[it]++ }
        }
        source.firstAids.forEach { fa ->
            bucketIndexForIso(fa.date)?.let { firstAid[it]++ }
        }

        source.dailyPermitLogs.forEach { dp ->
            bucketIndexForIso(dp.dateIso)?.let { idx ->
                val count = if (dp.grandTotal > 0) dp.grandTotal else (dp.totalDayPermits + dp.totalNightPermits)
                dailyPermits[idx] += count.coerceAtLeast(0)
            }
        }
        source.permitRecordDates.forEach { dateIso ->
            bucketIndexForIso(dateIso)?.let { dailyPermits[it]++ }
        }
        source.tbtAndChecklistDates.forEach { dateIso ->
            bucketIndexForIso(dateIso)?.let { tbtChecklists[it]++ }
        }
    }
}
