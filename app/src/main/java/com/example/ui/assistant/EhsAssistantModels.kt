package com.example.ui.assistant

import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.certificates.CertificateCategorySummary
import com.example.data.certificates.CertificateStatus
import com.example.data.dailyops.DailyManpowerRow
import com.example.data.dailyops.DailyPermitLog
import com.example.data.incidents.CapaRecord
import com.example.data.incidents.FirstAidRecord
import com.example.data.incidents.IncidentStatus
import com.example.data.incidents.NearMissRecord
import com.example.data.model.ChecklistRecord
import com.example.data.model.EhsObservation
import com.example.data.model.KyRecord
import com.example.data.model.ObservationStatus
import com.example.data.model.PermitRecord
import com.example.data.model.TbtRecord
import com.example.data.references.SiteReferenceCategory
import com.example.data.references.SiteReferenceDocument
import com.example.ui.screens.SentinelRoute

/**
 * 7 Interactive Expression States for the permanent iCLEAN Takasago Green-Helmet EHS Assistant.
 * Every drawable strictly preserves the mandatory GREEN safety helmet & official iCLEAN Takasago logo.
 */
enum class MascotExpression(
    val statusBadge: String,
    @DrawableRes val drawableRes: Int
) {
    WELCOME(
        statusBadge = "EHS Assistant",
        drawableRes = R.drawable.iclean_mascot_welcome_hd_1796810097574
    ),
    UPLOAD_REQUIRED(
        statusBadge = "Upload Required",
        drawableRes = R.drawable.iclean_mascot_point_hd_1796810099119
    ),
    PENDING_UPDATE(
        statusBadge = "Pending Update",
        drawableRes = R.drawable.iclean_mascot_clipboard_hd_1796810100070
    ),
    OVERDUE(
        statusBadge = "Overdue",
        drawableRes = R.drawable.iclean_mascot_alert_hd_1796810100472
    ),
    SUCCESS(
        statusBadge = "Up to Date",
        drawableRes = R.drawable.iclean_mascot_verified_hd_1796810102092
    ),
    DOCUMENT_VERIFIED(
        statusBadge = "Verified",
        drawableRes = R.drawable.iclean_mascot_verified_hd_1796810102092
    ),
    IMPORTANT_ALERT(
        statusBadge = "Action Required",
        drawableRes = R.drawable.iclean_mascot_alert_hd_1796810100472
    );

    companion object {
        @DrawableRes
        val STATIC_FALLBACK_RES: Int = R.drawable.iclean_mascot_welcome_hd_1796810097574
    }
}

enum class AssistantQuickActionType {
    NONE,
    NAVIGATE_ROUTE,
    TRIGGER_MODULE_CREATE
}

enum class HubTileTone {
    ALERT,
    PENDING,
    OK
}

enum class HubTileIconKey {
    PPE,
    TPI,
    HIRA,
    PERMITS,
    TRAINING,
    TBT,
    INCIDENT,
    CHECKLISTS
}

data class DashboardHubTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val statusLabel: String,
    val tone: HubTileTone,
    val iconKey: HubTileIconKey,
    val targetRoute: SentinelRoute,
    val targetTab: Int? = null,
    val openCreateOnUploadTap: Boolean = true
)

data class EhsDashboardHubState(
    val expression: MascotExpression,
    val headline: String,
    val subheadline: String,
    val summaryPill: String,
    val tiles: List<DashboardHubTile>,
    val openObservationsCount: Int
)

data class EhsAssistantState(
    val expression: MascotExpression,
    val moduleLabel: String,
    val message: String,
    val detailHint: String? = null,
    val missingItems: List<String> = emptyList(),
    val actionLabel: String? = null,
    val actionType: AssistantQuickActionType = AssistantQuickActionType.NONE,
    val actionTargetRoute: SentinelRoute? = null,
    val actionTargetTab: Int? = null
)

/**
 * Pure, live-data-driven context engine for the iCLEAN Takasago EHS Assistant.
 * NEVER reports a document as uploaded, verified, or complete unless live Firestore records confirm it.
 */
object EhsAssistantEngine {

    fun buildDashboardHubState(
        isManager: Boolean,
        todayIso: String,
        observations: List<EhsObservation>,
        tbts: List<TbtRecord>,
        permits: List<PermitRecord>,
        checklists: List<ChecklistRecord>,
        kyRecords: List<KyRecord>,
        manpowerRows: List<DailyManpowerRow>,
        dailyPermitLogs: List<DailyPermitLog>,
        nearMisses: List<NearMissRecord>,
        capas: List<CapaRecord>,
        tpiSummaries: List<CertificateCategorySummary>,
        ppeSummaries: List<CertificateCategorySummary>,
        siteReferences: List<SiteReferenceDocument>
    ): EhsDashboardHubState {
        val expiredPpe = ppeSummaries.count { it.status == CertificateStatus.EXPIRED }
        val missingPpe = ppeSummaries.count { it.status == CertificateStatus.NOT_UPLOADED }
        val validPpe = ppeSummaries.count { it.status.isGreen }

        val expiredTpi = tpiSummaries.count { it.status == CertificateStatus.EXPIRED }
        val missingTpi = tpiSummaries.count { it.status == CertificateStatus.NOT_UPLOADED }
        val validTpi = tpiSummaries.count { it.status.isGreen }

        val hiraCount = siteReferences.count { it.categoryEnum == SiteReferenceCategory.HIRA }
        val jsaCount = siteReferences.count { it.categoryEnum == SiteReferenceCategory.JSA }
        val wmsCount = siteReferences.count { it.categoryEnum == SiteReferenceCategory.WMS }
        val missingHiraCats = listOf(hiraCount, jsaCount, wmsCount).count { it == 0 }

        val todayPermitLogged = dailyPermitLogs.any { it.dateIso == todayIso } || permits.any { it.date == todayIso }
        val todayManpowerLogged = manpowerRows.any { it.log.dateIso == todayIso }
        val todayTbtLogged = tbts.any { it.date == todayIso }
        val openIncidents = nearMisses.count { it.status != IncidentStatus.CLOSED } + capas.count { it.status != IncidentStatus.CLOSED }
        val todayChecklistOrKy = checklists.any { it.date == todayIso } || kyRecords.any { it.date == todayIso }
        val openObsCount = observations.count { it.statusEnum != ObservationStatus.CLOSED }

        val ppeTile = DashboardHubTile(
            id = "ppe",
            title = "PPE",
            subtitle = "Shoes, Helmet, Gloves, Harness & Respirator certs ($validPpe/${ppeSummaries.size})",
            statusLabel = when {
                expiredPpe > 0 -> "$expiredPpe Expired"
                missingPpe > 0 -> "Update Required"
                ppeSummaries.isNotEmpty() -> "Up to Date"
                else -> "Update Required"
            },
            tone = when {
                expiredPpe > 0 || missingPpe > 0 || ppeSummaries.isEmpty() -> HubTileTone.ALERT
                else -> HubTileTone.OK
            },
            iconKey = HubTileIconKey.PPE,
            targetRoute = SentinelRoute.CERTIFICATES,
            targetTab = 1,
            openCreateOnUploadTap = true
        )

        val tpiTile = DashboardHubTile(
            id = "tpi",
            title = "TPI / Equipment",
            subtitle = "Lifting, Scaffolding, Electrical & Power Tool TPI ($validTpi/${tpiSummaries.size})",
            statusLabel = when {
                expiredTpi > 0 -> "$expiredTpi Expired"
                missingTpi > 0 -> "Update Required"
                tpiSummaries.isNotEmpty() -> "Up to Date"
                else -> "Update Required"
            },
            tone = when {
                expiredTpi > 0 || missingTpi > 0 || tpiSummaries.isEmpty() -> HubTileTone.ALERT
                else -> HubTileTone.OK
            },
            iconKey = HubTileIconKey.TPI,
            targetRoute = SentinelRoute.CERTIFICATES,
            targetTab = 0,
            openCreateOnUploadTap = true
        )

        val hiraTile = DashboardHubTile(
            id = "hira",
            title = "HIRA / JSA / WMS",
            subtitle = "HIRA: $hiraCount · JSA: $jsaCount · WMS: $wmsCount approved PDFs",
            statusLabel = when {
                hiraCount == 0 -> "Update Required"
                missingHiraCats > 0 -> "Pending Update"
                else -> "Up to Date"
            },
            tone = when {
                hiraCount == 0 -> HubTileTone.ALERT
                missingHiraCats > 0 -> HubTileTone.PENDING
                else -> HubTileTone.OK
            },
            iconKey = HubTileIconKey.HIRA,
            targetRoute = SentinelRoute.HIRA_JSA_WMS,
            targetTab = 0,
            openCreateOnUploadTap = isManager
        )

        val ptwTile = DashboardHubTile(
            id = "ptw",
            title = "PTW / Permits",
            subtitle = "Hot Work, Height & Cold Work permits (${permits.size} logged)",
            statusLabel = if (todayPermitLogged) "Up to Date" else "Pending Update",
            tone = if (todayPermitLogged) HubTileTone.OK else HubTileTone.PENDING,
            iconKey = HubTileIconKey.PERMITS,
            targetRoute = SentinelRoute.PERMITS_TBT_CHECKLIST,
            targetTab = 1,
            openCreateOnUploadTap = true
        )

        val trainingTile = DashboardHubTile(
            id = "training",
            title = "Training & Shift",
            subtitle = "Daily manpower hours, attendance & competency logs",
            statusLabel = if (todayManpowerLogged) "Up to Date" else "Pending Update",
            tone = if (todayManpowerLogged) HubTileTone.OK else HubTileTone.PENDING,
            iconKey = HubTileIconKey.TRAINING,
            targetRoute = SentinelRoute.DAILY_MANPOWER,
            targetTab = 0,
            openCreateOnUploadTap = true
        )

        val tbtTile = DashboardHubTile(
            id = "tbt",
            title = "Toolbox Talk (TBT)",
            subtitle = "Upload today's TBT topic, attendance & photos (${tbts.size})",
            statusLabel = if (todayTbtLogged) "Up to Date" else "Update Required",
            tone = if (todayTbtLogged) HubTileTone.OK else HubTileTone.ALERT,
            iconKey = HubTileIconKey.TBT,
            targetRoute = SentinelRoute.PERMITS_TBT_CHECKLIST,
            targetTab = 0,
            openCreateOnUploadTap = true
        )

        val incidentTile = DashboardHubTile(
            id = "incident",
            title = "Incident / Near Miss",
            subtitle = if (openIncidents > 0) "$openIncidents open Near Miss / CAPA awaiting closure" else "Report incidents, 5-Why RCA & CAPA",
            statusLabel = if (openIncidents > 0) "Action Required" else "Up to Date",
            tone = if (openIncidents > 0) HubTileTone.ALERT else HubTileTone.OK,
            iconKey = HubTileIconKey.INCIDENT,
            targetRoute = SentinelRoute.NEAR_MISS_CAPA,
            targetTab = 0,
            openCreateOnUploadTap = true
        )

        val checklistsTile = DashboardHubTile(
            id = "checklists",
            title = "Checklists & K.Y.",
            subtitle = "Site inspection checklists (${checklists.size}) & K.Y. sheets (${kyRecords.size})",
            statusLabel = if (todayChecklistOrKy) "Up to Date" else "Pending Update",
            tone = if (todayChecklistOrKy) HubTileTone.OK else HubTileTone.PENDING,
            iconKey = HubTileIconKey.CHECKLISTS,
            targetRoute = SentinelRoute.KY_SHEETS,
            targetTab = null,
            openCreateOnUploadTap = true
        )

        val tiles = listOf(ppeTile, tpiTile, hiraTile, ptwTile, trainingTile, tbtTile, incidentTile, checklistsTile)
        val alertCount = tiles.count { it.tone == HubTileTone.ALERT }
        val pendingCount = tiles.count { it.tone == HubTileTone.PENDING }
        val okCount = tiles.count { it.tone == HubTileTone.OK }

        val overallExpression = when {
            expiredPpe > 0 || expiredTpi > 0 -> MascotExpression.OVERDUE
            openIncidents > 0 -> MascotExpression.IMPORTANT_ALERT
            alertCount > 0 -> MascotExpression.UPLOAD_REQUIRED
            pendingCount > 0 -> MascotExpression.PENDING_UPDATE
            else -> MascotExpression.SUCCESS
        }

        val headline = when (overallExpression) {
            MascotExpression.OVERDUE -> "Expired Certificates Need Immediate Renewal!"
            MascotExpression.IMPORTANT_ALERT -> "Open Incidents / CAPA Need Your Attention!"
            MascotExpression.UPLOAD_REQUIRED -> "Hello Team! Select any module below to upload or update records."
            MascotExpression.PENDING_UPDATE -> "Great progress! Complete today's remaining shift updates."
            else -> "All 8 EHS Modules Up to Date — Zero Harm!"
        }

        val summaryPill = if (alertCount + pendingCount == 0) {
            "8/8 Up to Date"
        } else {
            "${alertCount + pendingCount} Need Action · $okCount Ready"
        }

        return EhsDashboardHubState(
            expression = overallExpression,
            headline = headline,
            subheadline = "Tap any tile to review, or tap the upload icon to log immediately.",
            summaryPill = summaryPill,
            tiles = tiles,
            openObservationsCount = openObsCount
        )
    }

    fun evaluate(
        route: SentinelRoute,
        isManager: Boolean,
        todayIso: String,
        observations: List<EhsObservation>,
        tbts: List<TbtRecord>,
        permits: List<PermitRecord>,
        checklists: List<ChecklistRecord>,
        kyRecords: List<KyRecord>,
        manpowerRows: List<DailyManpowerRow>,
        dailyPermitLogs: List<DailyPermitLog>,
        nearMisses: List<NearMissRecord>,
        capas: List<CapaRecord>,
        firstAids: List<FirstAidRecord>,
        tpiSummaries: List<CertificateCategorySummary>,
        ppeSummaries: List<CertificateCategorySummary>,
        siteReferences: List<SiteReferenceDocument>
    ): EhsAssistantState {
        val expiredTpi = tpiSummaries.filter { it.status == CertificateStatus.EXPIRED }
        val missingTpi = tpiSummaries.filter { it.status == CertificateStatus.NOT_UPLOADED }
        val expiringTpi = tpiSummaries.filter { it.status == CertificateStatus.EXPIRING_SOON }

        val expiredPpe = ppeSummaries.filter { it.status == CertificateStatus.EXPIRED }
        val missingPpe = ppeSummaries.filter { it.status == CertificateStatus.NOT_UPLOADED }
        val expiringPpe = ppeSummaries.filter { it.status == CertificateStatus.EXPIRING_SOON }

        val openObs = observations.filter { it.statusEnum != ObservationStatus.CLOSED }
        val openNearMiss = nearMisses.filter { it.status != IncidentStatus.CLOSED }
        val openCapas = capas.filter { it.status != IncidentStatus.CLOSED }
        val todayTbtExists = tbts.any { it.date == todayIso }
        val todayManpowerExists = manpowerRows.any { it.log.dateIso == todayIso }
        val todayKyExists = kyRecords.any { it.date == todayIso }
        val todayDailyPermitExists = dailyPermitLogs.any { it.dateIso == todayIso }

        val hiraCount = siteReferences.count { it.categoryEnum == SiteReferenceCategory.HIRA }
        val jsaCount = siteReferences.count { it.categoryEnum == SiteReferenceCategory.JSA }
        val wmsCount = siteReferences.count { it.categoryEnum == SiteReferenceCategory.WMS }

        return when (route) {
            SentinelRoute.DASHBOARD -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "iCLEAN EHS Assistant",
                message = "Use the interactive EHS Assistant Hub below to track and upload across every module."
            )

            SentinelRoute.CERTIFICATES -> {
                val allExpired = expiredTpi + expiredPpe
                val allExpiring = expiringTpi + expiringPpe
                val totalCategories = tpiSummaries.size + ppeSummaries.size
                val allValidCount = (tpiSummaries + ppeSummaries).count { it.status.isGreen }
                val focusPpe = if (expiredPpe.isNotEmpty() || expiredTpi.isNotEmpty()) {
                    expiredPpe.size >= expiredTpi.size
                } else {
                    missingPpe.size >= missingTpi.size
                }
                val targetTab = if (focusPpe) 1 else 0

                when {
                    allExpired.isNotEmpty() -> EhsAssistantState(
                        expression = MascotExpression.OVERDUE,
                        moduleLabel = if (focusPpe) "PPE Management" else "TPI / Equipment",
                        message = if (expiredTpi.isNotEmpty() && !focusPpe) {
                            "Please upload valid third-party inspection certificates. ${expiredTpi.size} TPI & ${expiredPpe.size} PPE expired."
                        } else {
                            "Please upload the latest PPE inspection and test certificates. ${expiredPpe.size} PPE & ${expiredTpi.size} TPI expired."
                        },
                        missingItems = allExpired.take(4).map { "${it.category.name} (Expired)" },
                        actionLabel = if (focusPpe) "Upload PPE Cert" else "Upload TPI Cert",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.CERTIFICATES,
                        actionTargetTab = targetTab
                    )
                    missingPpe.isNotEmpty() || missingTpi.isNotEmpty() -> EhsAssistantState(
                        expression = MascotExpression.UPLOAD_REQUIRED,
                        moduleLabel = if (focusPpe) "PPE Management" else "TPI / Equipment Management",
                        message = if (focusPpe) {
                            "Please upload the latest PPE inspection and test certificates."
                        } else {
                            "Please upload valid third-party inspection certificates."
                        },
                        detailHint = "${missingPpe.size} PPE & ${missingTpi.size} TPI categories still need valid uploads.",
                        missingItems = (if (focusPpe) missingPpe else missingTpi).take(4).map { it.category.name },
                        actionLabel = if (focusPpe) "Upload PPE Cert" else "Upload TPI Cert",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.CERTIFICATES,
                        actionTargetTab = targetTab
                    )
                    allExpiring.isNotEmpty() -> EhsAssistantState(
                        expression = MascotExpression.PENDING_UPDATE,
                        moduleLabel = "Expiring Soon",
                        message = "${allExpiring.size} certificate(s) expire within 30 days. Schedule renewal inspections now.",
                        missingItems = allExpiring.take(3).map { it.category.name },
                        actionLabel = "Renew Cert",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.CERTIFICATES,
                        actionTargetTab = targetTab
                    )
                    totalCategories > 0 && allValidCount == totalCategories -> EhsAssistantState(
                        expression = MascotExpression.DOCUMENT_VERIFIED,
                        moduleLabel = "TPI & PPE Verified",
                        message = "All $totalCategories TPI and PPE test certificates are uploaded and currently valid in Firestore.",
                        actionLabel = "Upload New",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.CERTIFICATES,
                        actionTargetTab = 0
                    )
                    else -> EhsAssistantState(
                        expression = MascotExpression.UPLOAD_REQUIRED,
                        moduleLabel = "PPE & TPI Management",
                        message = "Please upload the latest PPE inspection and valid third-party inspection certificates.",
                        actionLabel = "Upload Cert",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.CERTIFICATES,
                        actionTargetTab = 0
                    )
                }
            }

            SentinelRoute.HIRA_JSA_WMS -> {
                val missingCats = buildList {
                    if (hiraCount == 0) add("HIRA Document")
                    if (jsaCount == 0) add("JSA Document")
                    if (wmsCount == 0) add("WMS Document")
                }
                when {
                    missingCats.isNotEmpty() -> EhsAssistantState(
                        expression = MascotExpression.UPLOAD_REQUIRED,
                        moduleLabel = "HIRA / JSA / WMS Reference",
                        message = "Please upload or update the approved HIRA document.",
                        detailHint = "Synced PDFs — HIRA: $hiraCount · JSA: $jsaCount · WMS: $wmsCount",
                        missingItems = missingCats,
                        actionLabel = if (isManager) "Upload PDF" else null,
                        actionType = if (isManager) AssistantQuickActionType.TRIGGER_MODULE_CREATE else AssistantQuickActionType.NONE,
                        actionTargetRoute = SentinelRoute.HIRA_JSA_WMS
                    )
                    else -> EhsAssistantState(
                        expression = MascotExpression.DOCUMENT_VERIFIED,
                        moduleLabel = "HIRA / JSA / WMS Verified",
                        message = "${siteReferences.size} approved site PDF(s) ready for in-app viewing (HIRA: $hiraCount · JSA: $jsaCount · WMS: $wmsCount).",
                        actionLabel = if (isManager) "Add PDF" else null,
                        actionType = if (isManager) AssistantQuickActionType.TRIGGER_MODULE_CREATE else AssistantQuickActionType.NONE,
                        actionTargetRoute = SentinelRoute.HIRA_JSA_WMS
                    )
                }
            }

            SentinelRoute.PERMITS_TBT_CHECKLIST -> {
                when {
                    !todayTbtExists -> EhsAssistantState(
                        expression = MascotExpression.UPLOAD_REQUIRED,
                        moduleLabel = "Toolbox Talk (TBT)",
                        message = "Have you uploaded today's Toolbox Talk attendance and photographs?",
                        detailHint = "Also verify active permits (${permits.size}) and checklists (${checklists.size}).",
                        missingItems = listOf("Today's TBT ($todayIso)"),
                        actionLabel = "Log Today's TBT",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.PERMITS_TBT_CHECKLIST,
                        actionTargetTab = 0
                    )
                    permits.isEmpty() -> EhsAssistantState(
                        expression = MascotExpression.PENDING_UPDATE,
                        moduleLabel = "PTW / Permits",
                        message = "Check your permit records and update the current status.",
                        missingItems = listOf("Work Permit Record"),
                        actionLabel = "Add Permit",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.PERMITS_TBT_CHECKLIST,
                        actionTargetTab = 1
                    )
                    checklists.isEmpty() -> EhsAssistantState(
                        expression = MascotExpression.PENDING_UPDATE,
                        moduleLabel = "Inspection Checklists",
                        message = "Complete your inspection checklist and upload the latest records.",
                        missingItems = listOf("Equipment / Area Checklist"),
                        actionLabel = "Log Checklist",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.PERMITS_TBT_CHECKLIST,
                        actionTargetTab = 2
                    )
                    else -> EhsAssistantState(
                        expression = MascotExpression.SUCCESS,
                        moduleLabel = "Permits, TBTs & Checklists",
                        message = "Today's TBT is logged! Keep checking active permits (${permits.size}) and checklists (${checklists.size}).",
                        actionLabel = "New Permit",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.PERMITS_TBT_CHECKLIST,
                        actionTargetTab = 1
                    )
                }
            }

            SentinelRoute.DAILY_PERMITS -> {
                if (!todayDailyPermitExists) {
                    EhsAssistantState(
                        expression = MascotExpression.PENDING_UPDATE,
                        moduleLabel = "PTW / Daily Permits",
                        message = "Check your permit records and update the current status.",
                        detailHint = "No daily permit tally recorded for $todayIso yet.",
                        missingItems = listOf("Daily Permit Tally ($todayIso)"),
                        actionLabel = "Log Permit Tally",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.DAILY_PERMITS,
                        actionTargetTab = 1
                    )
                } else {
                    EhsAssistantState(
                        expression = MascotExpression.DOCUMENT_VERIFIED,
                        moduleLabel = "Daily Permits Logged",
                        message = "Today's Work Permit summary ($todayIso) is saved and synced.",
                        actionLabel = "Add Entry",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.DAILY_PERMITS,
                        actionTargetTab = 1
                    )
                }
            }

            SentinelRoute.DAILY_MANPOWER -> {
                if (!todayManpowerExists) {
                    EhsAssistantState(
                        expression = MascotExpression.PENDING_UPDATE,
                        moduleLabel = "Manpower & Training",
                        message = "Please update training attendance and competency records along with today's manpower hours.",
                        missingItems = listOf("Today's Shift Log ($todayIso)"),
                        actionLabel = "Log Today's Shift",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.DAILY_MANPOWER,
                        actionTargetTab = 0
                    )
                } else {
                    EhsAssistantState(
                        expression = MascotExpression.SUCCESS,
                        moduleLabel = "Daily Manpower Synced",
                        message = "Today's shift manpower & safe man-hours are updated. Remember to keep training competency logs current.",
                        actionLabel = "Add Shift Log",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.DAILY_MANPOWER,
                        actionTargetTab = 0
                    )
                }
            }

            SentinelRoute.NEAR_MISS_CAPA -> {
                val totalOpen = openNearMiss.size + openCapas.size
                if (totalOpen > 0) {
                    EhsAssistantState(
                        expression = MascotExpression.IMPORTANT_ALERT,
                        moduleLabel = "Incident Management",
                        message = "Please update incident details, investigation findings and corrective actions.",
                        detailHint = "${openNearMiss.size} open Near Miss · ${openCapas.size} open CAPA awaiting closure.",
                        missingItems = buildList {
                            if (openNearMiss.isNotEmpty()) add("${openNearMiss.size} Open Near Miss")
                            if (openCapas.isNotEmpty()) add("${openCapas.size} Pending CAPA")
                        },
                        actionLabel = "Report Near Miss",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.NEAR_MISS_CAPA,
                        actionTargetTab = 0
                    )
                } else {
                    EhsAssistantState(
                        expression = MascotExpression.SUCCESS,
                        moduleLabel = "Incident Management",
                        message = "Zero open Near Miss or CAPA actions right now. Report any hazard or near miss immediately.",
                        actionLabel = "Report Near Miss",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.NEAR_MISS_CAPA,
                        actionTargetTab = 0
                    )
                }
            }

            SentinelRoute.FIRST_AID -> EhsAssistantState(
                expression = if (firstAids.isEmpty()) MascotExpression.WELCOME else MascotExpression.PENDING_UPDATE,
                moduleLabel = "First Aid Reporting",
                message = "Record every minor injury, treatment given, and before/after care details promptly (${firstAids.size} logged).",
                actionLabel = "Log First Aid",
                actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                actionTargetRoute = SentinelRoute.FIRST_AID
            )

            SentinelRoute.OBSERVATIONS -> {
                when {
                    openObs.isNotEmpty() -> EhsAssistantState(
                        expression = MascotExpression.IMPORTANT_ALERT,
                        moduleLabel = "Safety Observations",
                        message = "${openObs.size} open safety observation(s) require corrective action and closure photos.",
                        missingItems = openObs.take(3).map { it.areaLocation.ifBlank { it.category }.take(28) },
                        actionLabel = "Log Observation",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.OBSERVATIONS
                    )
                    observations.isNotEmpty() -> EhsAssistantState(
                        expression = MascotExpression.SUCCESS,
                        moduleLabel = "Observations Closed",
                        message = "Great work! All ${observations.size} logged site observations have been closed with verified actions.",
                        actionLabel = "Log Observation",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.OBSERVATIONS
                    )
                    else -> EhsAssistantState(
                        expression = MascotExpression.UPLOAD_REQUIRED,
                        moduleLabel = "Safety Observations",
                        message = "Spot an unsafe act or condition on site? Log it with before & after photos right away.",
                        actionLabel = "Log Observation",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.OBSERVATIONS
                    )
                }
            }

            SentinelRoute.KY_SHEETS -> {
                if (!todayKyExists) {
                    EhsAssistantState(
                        expression = MascotExpression.PENDING_UPDATE,
                        moduleLabel = "K.Y. Hazard Assessment",
                        message = "Complete your inspection checklist and K.Y. pre-work hazard sheet before starting shift activities.",
                        missingItems = listOf("Today's K.Y. Sheet ($todayIso)"),
                        actionLabel = "New K.Y. Sheet",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.KY_SHEETS
                    )
                } else {
                    EhsAssistantState(
                        expression = MascotExpression.DOCUMENT_VERIFIED,
                        moduleLabel = "K.Y. Sheet Ready",
                        message = "Today's K.Y. Pre-Work Hazard Assessment is recorded and ready for A4 PDF export.",
                        actionLabel = "New K.Y. Sheet",
                        actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                        actionTargetRoute = SentinelRoute.KY_SHEETS
                    )
                }
            }

            SentinelRoute.SAFETY_LIBRARY -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "Document Library",
                message = "Access the latest safety documents, SOPs, guidelines and reference materials."
            )

            SentinelRoute.ICLEAN_EHS_DOCUMENTS -> EhsAssistantState(
                expression = MascotExpression.DOCUMENT_VERIFIED,
                moduleLabel = "ICLEAN EHS DOCUMENTS",
                message = "Share PDF, Excel, Image, and Word (.docx) files live with every logged-in teammate in this workspace."
            )

            SentinelRoute.GOOD_PRACTICES -> EhsAssistantState(
                expression = MascotExpression.SUCCESS,
                moduleLabel = "Good Practices",
                message = "Recognize positive safe behaviors and cleanroom excellence with before/after site photos.",
                actionLabel = "Log Good Practice",
                actionType = AssistantQuickActionType.TRIGGER_MODULE_CREATE,
                actionTargetRoute = SentinelRoute.GOOD_PRACTICES
            )

            SentinelRoute.REPORTS -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "Reports & Exports",
                message = "Export audit-ready Excel registers and branded A4 PDF reports directly from live site records."
            )

            SentinelRoute.TEAM_CONSOLE -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "Team & Auto-Approval",
                message = "Manage pre-approved team emails and site invite codes so iCLEAN staff onboard seamlessly."
            )

            SentinelRoute.EHS_TEAM_CONTACTS -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "EHS Team Contacts",
                message = "Reach synced site teammates in one tap via WhatsApp safety templates, direct call, or save to phone contacts."
            )

            SentinelRoute.SITE_PROFILE -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "Site Profile & Shortcuts",
                message = "Configure Fingerprint Lock, 3-Hour Shift Reminders, and pin 1-tap Home Screen widgets & shortcuts."
            )

            SentinelRoute.PLATFORM_ADMIN_CONSOLE -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "Platform Governance",
                message = "Register multi-company tenants and delegate Company Admins while keeping tenant EHS records isolated."
            )

            SentinelRoute.COMPANY_ADMIN_CONSOLE -> EhsAssistantState(
                expression = MascotExpression.WELCOME,
                moduleLabel = "Company Admin Console",
                message = "Manage company sites, expiring non-admin invites, pre-approvals, First-Aider flags, and read-only Viewers."
            )

            SentinelRoute.AUDIT_AND_RECOVERY -> EhsAssistantState(
                expression = MascotExpression.DOCUMENT_VERIFIED,
                moduleLabel = "Audit & Recovery Hub",
                message = "Inspect immutable audit entries and perform audited restoration of soft-deleted multi-company EHS records."
            )
        }
    }
}
