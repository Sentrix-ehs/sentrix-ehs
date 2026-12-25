package com.example.data.analytics

import com.example.data.certificates.CertificateDocument
import com.example.data.certificates.CertificateStatus
import com.example.data.certificates.CertificateStatusEvaluator
import com.example.data.model.EhsObservation
import com.example.data.model.ObservationStatus
import com.example.data.model.EhsDateFormatter
import kotlin.math.roundToInt

/**
 * Aggregated open/overdue/closed counts for a hazard category or subcontractor.
 */
data class RiskHotspotRow(
    val label: String,
    val openOnTimeCount: Int,
    val overdueCount: Int,
    val closedCount: Int
) {
    val activeCount: Int get() = openOnTimeCount + overdueCount
    val totalCount: Int get() = activeCount + closedCount
}

/**
 * Full executive snapshot combining overdue observations, expiring/expired TPI & PPE certs,
 * sparkline trends, closure rate, and category/subcontractor risk hotspots.
 */
data class SafetyExecutiveSnapshot(
    val totalObservations: Int = 0,
    val closedObservations: Int = 0,
    val wipObservations: Int = 0,
    val openOnTimeObservations: Int = 0,
    val overdueObservations: Int = 0,
    val expiredCertsCount: Int = 0,
    val expiringSoonCertsCount: Int = 0,
    val validCertsCount: Int = 0,
    val certAlertsTotal: Int = 0,
    val overdueObsList: List<EhsObservation> = emptyList(),
    val alertCertList: List<CertificateDocument> = emptyList(),
    val obsActiveSparkline: List<Float> = emptyList(),
    val obsClosedSparkline: List<Float> = emptyList(),
    val manHoursSparkline: List<Float> = emptyList(),
    val incidentsSparkline: List<Float> = emptyList(),
    val certComplianceSparkline: List<Float> = emptyList(),
    val categoryHotspots: List<RiskHotspotRow> = emptyList(),
    val subcontractorHotspots: List<RiskHotspotRow> = emptyList()
) {
    val closureRatePercent: Int
        get() = if (totalObservations == 0) 100 else ((closedObservations * 100.0) / totalObservations).roundToInt().coerceIn(0, 100)

    val hasAnyAlert: Boolean
        get() = overdueObservations > 0 || certAlertsTotal > 0

    val totalAlertItems: Int
        get() = overdueObservations + certAlertsTotal
}

object SafetyAlertEvaluator {

    fun isObservationOverdue(
        obs: EhsObservation,
        todayIso: String = EhsDateFormatter.todayIso()
    ): Boolean {
        if (obs.statusEnum == ObservationStatus.CLOSED) return false
        val due = obs.complianceDate.trim()
        if (due.length != 10 || todayIso.length != 10) return false
        return due < todayIso
    }

    /**
     * Positive integer when overdue (> 0), 0 when due today, negative when due in future,
     * null when closed or no valid compliance date is set.
     */
    fun observationDaysOverdue(
        obs: EhsObservation,
        todayIso: String = EhsDateFormatter.todayIso()
    ): Int? {
        if (obs.statusEnum == ObservationStatus.CLOSED) return null
        val due = obs.complianceDate.trim()
        if (due.length != 10) return null
        val diff = CertificateStatusEvaluator.daysBetweenIso(due, todayIso) ?: return null
        return diff
    }

    fun certificateDaysUntilExpiry(
        doc: CertificateDocument,
        todayIso: String = EhsDateFormatter.todayIso()
    ): Int? {
        val exp = doc.expiryDateIso.trim()
        if (exp.length != 10) return null
        return CertificateStatusEvaluator.daysBetweenIso(todayIso, exp)
    }

    fun certificateCountdownLabel(
        doc: CertificateDocument,
        todayIso: String = EhsDateFormatter.todayIso()
    ): String? {
        val days = certificateDaysUntilExpiry(doc, todayIso) ?: return null
        return when {
            days < -1 -> "Expired ${-days}d ago"
            days == -1 -> "Expired yesterday"
            days == 0 -> "Expires today"
            days == 1 -> "Expires tomorrow"
            days <= 30 -> "Expires in ${days}d"
            else -> null
        }
    }

    fun buildExecutiveSnapshot(
        observations: List<EhsObservation>,
        certificates: List<CertificateDocument>,
        weeklyBuckets: List<WeeklyKpiBucket>,
        todayIso: String = EhsDateFormatter.todayIso()
    ): SafetyExecutiveSnapshot {
        val overdueObs = observations
            .filter { isObservationOverdue(it, todayIso) }
            .sortedBy { it.complianceDate }

        val closedCount = observations.count { it.statusEnum == ObservationStatus.CLOSED }
        val wipCount = observations.count {
            it.statusEnum == ObservationStatus.WORK_IN_PROGRESS && !isObservationOverdue(it, todayIso)
        }
        val openOnTimeCount = observations.count {
            it.statusEnum == ObservationStatus.OPEN && !isObservationOverdue(it, todayIso)
        }

        val expiredCerts = mutableListOf<CertificateDocument>()
        val expiringSoonCerts = mutableListOf<CertificateDocument>()
        var validCerts = 0

        certificates.forEach { doc ->
            when (CertificateStatusEvaluator.evaluateDocumentStatus(doc.expiryDateIso, todayIso)) {
                CertificateStatus.EXPIRED -> expiredCerts.add(doc)
                CertificateStatus.EXPIRING_SOON -> expiringSoonCerts.add(doc)
                CertificateStatus.VALID, CertificateStatus.UPLOADED -> validCerts++
                CertificateStatus.NOT_UPLOADED -> Unit
            }
        }

        val sortedAlerts = (expiredCerts + expiringSoonCerts).sortedBy {
            it.expiryDateIso.ifBlank { "9999-12-31" }
        }

        val catHotspots = buildHotspots(observations, todayIso) {
            it.category.trim().ifBlank { "General Safety" }
        }
        val subHotspots = buildHotspots(observations, todayIso) {
            it.subcontractorName.trim().ifBlank { "In-House / Unassigned" }
        }

        val obsActiveSeries = weeklyBuckets.map { (it.obsLogged - it.obsClosed).coerceAtLeast(0).toFloat() }
        val obsClosedSeries = weeklyBuckets.map { it.obsClosed.toFloat() }
        val manHoursSeries = weeklyBuckets.map { it.manHours.toFloat() }
        val incidentsSeries = weeklyBuckets.map { it.totalIncidents.toFloat() }

        val certSparkline = if (certificates.isEmpty()) {
            listOf(0f, 0f)
        } else {
            val total = certificates.size.toFloat()
            val compliantNow = ((total - expiredCerts.size).coerceAtLeast(0f) / total) * 100f
            val projected30d = ((total - expiredCerts.size - expiringSoonCerts.size).coerceAtLeast(0f) / total) * 100f
            val healthyShare = ((validCerts.toFloat()) / total) * 100f
            listOf(
                healthyShare.coerceIn(0f, 100f),
                compliantNow.coerceIn(0f, 100f),
                ((compliantNow + projected30d) / 2f).coerceIn(0f, 100f),
                projected30d.coerceIn(0f, 100f)
            )
        }

        return SafetyExecutiveSnapshot(
            totalObservations = observations.size,
            closedObservations = closedCount,
            wipObservations = wipCount,
            openOnTimeObservations = openOnTimeCount,
            overdueObservations = overdueObs.size,
            expiredCertsCount = expiredCerts.size,
            expiringSoonCertsCount = expiringSoonCerts.size,
            validCertsCount = validCerts,
            certAlertsTotal = expiredCerts.size + expiringSoonCerts.size,
            overdueObsList = overdueObs,
            alertCertList = sortedAlerts,
            obsActiveSparkline = obsActiveSeries.ifEmpty { listOf(0f, 0f) },
            obsClosedSparkline = obsClosedSeries.ifEmpty { listOf(0f, 0f) },
            manHoursSparkline = manHoursSeries.ifEmpty { listOf(0f, 0f) },
            incidentsSparkline = incidentsSeries.ifEmpty { listOf(0f, 0f) },
            certComplianceSparkline = certSparkline,
            categoryHotspots = catHotspots,
            subcontractorHotspots = subHotspots
        )
    }

    private fun buildHotspots(
        observations: List<EhsObservation>,
        todayIso: String,
        keySelector: (EhsObservation) -> String
    ): List<RiskHotspotRow> {
        return observations
            .groupBy(keySelector)
            .map { (label, list) ->
                var openOnTime = 0
                var overdue = 0
                var closed = 0
                list.forEach { obs ->
                    when {
                        obs.statusEnum == ObservationStatus.CLOSED -> closed++
                        isObservationOverdue(obs, todayIso) -> overdue++
                        else -> openOnTime++
                    }
                }
                RiskHotspotRow(
                    label = label,
                    openOnTimeCount = openOnTime,
                    overdueCount = overdue,
                    closedCount = closed
                )
            }
            .sortedWith(
                compareByDescending<RiskHotspotRow> { it.overdueCount }
                    .thenByDescending { it.activeCount }
                    .thenByDescending { it.totalCount }
            )
            .take(5)
    }
}
