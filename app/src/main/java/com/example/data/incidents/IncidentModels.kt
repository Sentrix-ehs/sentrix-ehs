package com.example.data.incidents

import com.example.data.model.EhsDateFormatter
import org.json.JSONArray
import org.json.JSONObject

enum class IncidentSubTab(val label: String) {
    NEAR_MISS("Near Miss"),
    CAPA("CAPA")
}

enum class IncidentSeverity(val key: String, val label: String) {
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High"),
    CRITICAL("critical", "Critical");

    companion object {
        fun fromKey(raw: String?): IncidentSeverity =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            } ?: MEDIUM
    }
}

enum class IncidentStatus(val key: String, val label: String) {
    OPEN("open", "Open"),
    IN_PROGRESS("in_progress", "In Progress"),
    CLOSED("closed", "Closed");

    companion object {
        fun fromKey(raw: String?): IncidentStatus =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            } ?: OPEN
    }
}

enum class ControlHierarchy(val key: String, val label: String) {
    ELIMINATION("elimination", "Elimination"),
    SUBSTITUTION("substitution", "Substitution"),
    ENGINEERING("engineering", "Engineering"),
    ADMINISTRATIVE("administrative", "Administrative"),
    PPE("ppe", "PPE");

    companion object {
        fun fromKey(raw: String?): ControlHierarchy =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            } ?: ADMINISTRATIVE
    }
}

enum class FirstAidOutcome(val key: String, val label: String) {
    ON_SITE_ONLY("on_site", "On-Site First Aid Only"),
    CLINIC_VISIT("clinic", "Sent to Clinic"),
    HOSPITAL_REFERRAL("hospital", "Hospital Referral");

    companion object {
        fun fromKey(raw: String?): FirstAidOutcome =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            } ?: ON_SITE_ONLY
    }
}

object IncidentCatalog {
    const val PREFIX_NEAR_MISS = "NM"
    const val PREFIX_CAPA = "CAPA"
    const val PREFIX_FIRST_AID = "FA"
    const val MAX_FIRST_AID_PHOTOS_PER_SECTION = 4

    val INJURY_TYPES = listOf(
        "Cut / Laceration",
        "Abrasion / Scrape",
        "Burn / Thermal",
        "Bruise / Contusion",
        "Sprain / Strain",
        "Eye Irritation / Foreign Body",
        "Chemical Splash / Exposure",
        "Heat Exhaustion / Dehydration",
        "Other"
    )

    val RETURN_TO_WORK_OPTIONS = listOf(
        "Returned to Normal Duty",
        "Restricted / Light Duty",
        "Sent Home for Rest",
        "Medical Leave / Hospital Care"
    )
}

data class CorrectiveActionItem(
    val action: String = "",
    val responsiblePerson: String = "",
    val targetDate: String = "",
    val status: IncidentStatus = IncidentStatus.OPEN
)

data class PreventiveActionItem(
    val action: String = "",
    val controlLevel: ControlHierarchy = ControlHierarchy.ADMINISTRATIVE,
    val responsiblePerson: String = "",
    val targetDate: String = "",
    val status: IncidentStatus = IncidentStatus.OPEN
)

data class NearMissDetails(
    val hazards: List<String> = emptyList(),
    val contributingFactors: List<String> = emptyList(),
    val immediateContainment: String = "",
    val fiveWhys: List<String> = emptyList(),
    val rootCauseSummary: String = "",
    val correctiveActions: List<CorrectiveActionItem> = emptyList(),
    val preventiveActions: List<PreventiveActionItem> = emptyList()
)

data class NearMissRecord(
    val id: String,
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long,
    val customSerial: String? = null,
    val date: String,
    val time: String = "",
    val title: String,
    val location: String,
    val department: String = "",
    val reportedBy: String = "",
    val severity: IncidentSeverity = IncidentSeverity.MEDIUM,
    val status: IncidentStatus = IncidentStatus.OPEN,
    val description: String,
    val details: NearMissDetails = NearMissDetails(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val autoSerial: String get() = "${IncidentCatalog.PREFIX_NEAR_MISS}-${serialNumber.toString().padStart(4, '0')}"
    val formattedSerial: String get() = customSerial?.trim()?.takeIf { it.isNotEmpty() } ?: autoSerial
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(date)
}

data class CapaDetails(
    val hazards: List<String> = emptyList(),
    val contributingFactors: List<String> = emptyList(),
    val immediateContainment: String = "",
    val fiveWhys: List<String> = emptyList(),
    val rootCauseSummary: String = "",
    val correctiveActions: List<CorrectiveActionItem> = emptyList(),
    val preventiveActions: List<PreventiveActionItem> = emptyList(),
    val verificationNotes: String = ""
)

data class CapaRecord(
    val id: String,
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long,
    val customSerial: String? = null,
    val linkedSourceType: String = "",
    val linkedSourceId: String = "",
    val linkedSourceSerial: String = "",
    val title: String,
    val dateRaised: String,
    val location: String,
    val severity: IncidentSeverity = IncidentSeverity.MEDIUM,
    val status: IncidentStatus = IncidentStatus.OPEN,
    val problemStatement: String,
    val details: CapaDetails = CapaDetails(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val autoSerial: String get() = "${IncidentCatalog.PREFIX_CAPA}-${serialNumber.toString().padStart(4, '0')}"
    val formattedSerial: String get() = customSerial?.trim()?.takeIf { it.isNotEmpty() } ?: autoSerial
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(dateRaised)
    val totalActionsCount: Int get() = details.correctiveActions.size + details.preventiveActions.size
    val openActionsCount: Int
        get() = details.correctiveActions.count { it.status != IncidentStatus.CLOSED } +
            details.preventiveActions.count { it.status != IncidentStatus.CLOSED }
}

data class FirstAidRecord(
    val id: String,
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long,
    val customSerial: String? = null,
    val date: String,
    val time: String = "",
    val location: String,
    val injuredPersonName: String,
    val companyTeam: String = "",
    val workerRole: String = "",
    val injuryType: String,
    val bodyPart: String,
    val incidentDescription: String,
    val treatmentGiven: String,
    val firstAiderName: String,
    val referralOutcome: FirstAidOutcome = FirstAidOutcome.ON_SITE_ONLY,
    val returnToWorkStatus: String = IncidentCatalog.RETURN_TO_WORK_OPTIONS.first(),
    val followUpNotes: String = "",
    val beforePhotoIds: List<String> = emptyList(),
    val afterPhotoIds: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val autoSerial: String get() = "${IncidentCatalog.PREFIX_FIRST_AID}-${serialNumber.toString().padStart(4, '0')}"
    val formattedSerial: String get() = customSerial?.trim()?.takeIf { it.isNotEmpty() } ?: autoSerial
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(date)
}

object IncidentJsonCodec {
    fun encodeNearMissDetails(d: NearMissDetails): String = JSONObject().apply {
        put("hazards", JSONArray(d.hazards))
        put("contributingFactors", JSONArray(d.contributingFactors))
        put("immediateContainment", d.immediateContainment)
        put("fiveWhys", JSONArray(d.fiveWhys))
        put("rootCauseSummary", d.rootCauseSummary)
        put("correctiveActions", encodeCa(d.correctiveActions))
        put("preventiveActions", encodePa(d.preventiveActions))
    }.toString()

    fun decodeNearMissDetails(raw: String?): NearMissDetails {
        if (raw.isNullOrBlank()) return NearMissDetails()
        return runCatching {
            val o = JSONObject(raw)
            NearMissDetails(
                hazards = readStrings(o.optJSONArray("hazards")),
                contributingFactors = readStrings(o.optJSONArray("contributingFactors")),
                immediateContainment = o.optString("immediateContainment"),
                fiveWhys = readStrings(o.optJSONArray("fiveWhys")),
                rootCauseSummary = o.optString("rootCauseSummary"),
                correctiveActions = readCa(o.optJSONArray("correctiveActions")),
                preventiveActions = readPa(o.optJSONArray("preventiveActions"))
            )
        }.getOrDefault(NearMissDetails())
    }

    fun encodeCapaDetails(d: CapaDetails): String = JSONObject().apply {
        put("hazards", JSONArray(d.hazards))
        put("contributingFactors", JSONArray(d.contributingFactors))
        put("immediateContainment", d.immediateContainment)
        put("fiveWhys", JSONArray(d.fiveWhys))
        put("rootCauseSummary", d.rootCauseSummary)
        put("correctiveActions", encodeCa(d.correctiveActions))
        put("preventiveActions", encodePa(d.preventiveActions))
        put("verificationNotes", d.verificationNotes)
    }.toString()

    fun decodeCapaDetails(raw: String?): CapaDetails {
        if (raw.isNullOrBlank()) return CapaDetails()
        return runCatching {
            val o = JSONObject(raw)
            CapaDetails(
                hazards = readStrings(o.optJSONArray("hazards")),
                contributingFactors = readStrings(o.optJSONArray("contributingFactors")),
                immediateContainment = o.optString("immediateContainment"),
                fiveWhys = readStrings(o.optJSONArray("fiveWhys")),
                rootCauseSummary = o.optString("rootCauseSummary"),
                correctiveActions = readCa(o.optJSONArray("correctiveActions")),
                preventiveActions = readPa(o.optJSONArray("preventiveActions")),
                verificationNotes = o.optString("verificationNotes")
            )
        }.getOrDefault(CapaDetails())
    }

    private fun encodeCa(items: List<CorrectiveActionItem>): JSONArray = JSONArray().apply {
        items.forEach {
            put(JSONObject().apply {
                put("action", it.action)
                put("responsiblePerson", it.responsiblePerson)
                put("targetDate", it.targetDate)
                put("status", it.status.key)
            })
        }
    }

    private fun encodePa(items: List<PreventiveActionItem>): JSONArray = JSONArray().apply {
        items.forEach {
            put(JSONObject().apply {
                put("action", it.action)
                put("controlLevel", it.controlLevel.key)
                put("responsiblePerson", it.responsiblePerson)
                put("targetDate", it.targetDate)
                put("status", it.status.key)
            })
        }
    }

    private fun readStrings(arr: JSONArray?): List<String> = buildList {
        if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
    }.filter { it.isNotBlank() }

    private fun readCa(arr: JSONArray?): List<CorrectiveActionItem> = buildList {
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    CorrectiveActionItem(
                        action = o.optString("action"),
                        responsiblePerson = o.optString("responsiblePerson"),
                        targetDate = o.optString("targetDate"),
                        status = IncidentStatus.fromKey(o.optString("status"))
                    )
                )
            }
        }
    }

    private fun readPa(arr: JSONArray?): List<PreventiveActionItem> = buildList {
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PreventiveActionItem(
                        action = o.optString("action"),
                        controlLevel = ControlHierarchy.fromKey(o.optString("controlLevel")),
                        responsiblePerson = o.optString("responsiblePerson"),
                        targetDate = o.optString("targetDate"),
                        status = IncidentStatus.fromKey(o.optString("status"))
                    )
                )
            }
        }
    }
}
