package com.example.data.analytics

import com.example.data.dailyops.DailyManpowerLog
import com.example.data.dailyops.DailyManpowerRow
import com.example.data.dailyops.DailyPermitLog
import com.example.data.incidents.CapaRecord
import com.example.data.incidents.FirstAidRecord
import com.example.data.incidents.NearMissRecord
import com.example.data.model.EhsObservation
import com.example.data.model.ObservationStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class WeeklySafetyTrendAggregatorTest {

    private fun utcMillis(iso: String): Long =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(iso)!!.time

    @Test
    fun aggregatesWeeklySafetyKpisAcross8WeeksAccurately() {
        // Reference date: Wednesday 2026-12-09 (Week starts Monday 2026-12-07)
        val refMs = utcMillis("2026-12-09")

        val source = WeeklyTrendSourceData(
            observations = listOf(
                EhsObservation(
                    id = "o1",
                    observationDate = "2026-12-08",
                    status = ObservationStatus.OPEN.storageValue
                ),
                EhsObservation(
                    id = "o2",
                    observationDate = "2026-12-01", // previous week (Mon 2026-11-30)
                    complianceDate = "2026-12-09",  // closed in current week
                    status = ObservationStatus.CLOSED.storageValue
                )
            ),
            manpowerRows = listOf(
                DailyManpowerRow(
                    log = DailyManpowerLog(dateIso = "2026-12-07", totalManHoursPerDay = 1200.0),
                    cumulativeManDays = 150,
                    cumulativeManHours = 1200.0,
                    cumulativeWorkingDays = 1
                ),
                DailyManpowerRow(
                    log = DailyManpowerLog(dateIso = "2026-12-08", totalManHoursPerDay = 800.0),
                    cumulativeManDays = 250,
                    cumulativeManHours = 2000.0,
                    cumulativeWorkingDays = 2
                )
            ),
            dailyPermitLogs = listOf(
                DailyPermitLog(dateIso = "2026-12-09", grandTotal = 14)
            ),
            permitRecordDates = listOf("2026-12-08"),
            tbtAndChecklistDates = listOf("2026-12-07", "2026-12-09"),
            nearMisses = listOf(
                NearMissRecord(id = "nm1", serialNumber = 1, date = "2026-12-09", title = "Slip", location = "Bay 1", description = "Wet floor")
            ),
            capas = listOf(
                CapaRecord(id = "cp1", serialNumber = 1, title = "Fix mat", dateRaised = "2026-12-02", location = "Bay 1", problemStatement = "Drain")
            ),
            firstAids = listOf(
                FirstAidRecord(
                    id = "fa1", serialNumber = 1, date = "2026-12-08", location = "Bay 2",
                    injuredPersonName = "K", injuryType = "Cut", bodyPart = "Hand",
                    incidentDescription = "Cut", treatmentGiven = "Bandage", firstAiderName = "M"
                )
            )
        )

        val buckets8 = WeeklySafetyTrendAggregator.buildWeeklyBuckets(source, weeksCount = 8, referenceMillis = refMs)
        assertEquals(8, buckets8.size)

        val currentWeek = buckets8.last()
        val prevWeek = buckets8[buckets8.size - 2]

        assertEquals("2026-12-07", currentWeek.weekStartIso)
        assertEquals("2026-11-30", prevWeek.weekStartIso)

        // Observations: o1 logged in current week; o2 logged in prev week & closed in current week
        assertEquals(1, currentWeek.obsLogged)
        assertEquals(1, currentWeek.obsClosed)
        assertEquals(1, prevWeek.obsLogged)
        assertEquals(0, prevWeek.obsClosed)

        // Man-hours: 1200 + 800 = 2000 in current week
        assertEquals(2000L, currentWeek.manHours)
        assertEquals(0L, prevWeek.manHours)

        // Incidents: 1 NM + 1 FA in current week, 1 CAPA in previous week
        assertEquals(1, currentWeek.nearMissCount)
        assertEquals(0, currentWeek.capaCount)
        assertEquals(1, currentWeek.firstAidCount)
        assertEquals(1, prevWeek.capaCount)

        // Permits & TBTs: 14 daily + 1 permit = 15, 2 TBTs/checklists in current week
        assertEquals(15, currentWeek.dailyPermitsCount)
        assertEquals(2, currentWeek.tbtChecklistCount)

        // Check 4W and 12W window sizing
        assertEquals(4, WeeklySafetyTrendAggregator.buildWeeklyBuckets(source, weeksCount = 4, referenceMillis = refMs).size)
        assertEquals(12, WeeklySafetyTrendAggregator.buildWeeklyBuckets(source, weeksCount = 12, referenceMillis = refMs).size)
    }
}
