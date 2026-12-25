package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class KyCheckAnswer(val code: String, val label: String) {
    YES("YES", "Yes"),
    NO("NO", "No"),
    NA("NA", "N/A");

    companion object {
        fun fromCode(raw: String?): KyCheckAnswer =
            entries.firstOrNull { it.code == raw } ?: NA
    }
}

data class KyHazardMeasureRow(
    val hazard: String = "",
    val safetyMeasure: String = ""
)

data class KyApprovalRow(
    val role: String = "",
    val company: String = "",
    val name: String = "",
    val signature: String = "",
    val dateTime: String = ""
)

data class KyContent(
    val readinessAnswers: List<KyCheckAnswer> = List(KyCatalog.readinessItems.size) { KyCheckAnswer.YES },
    val kyPoints: List<KyHazardMeasureRow> = listOf(KyHazardMeasureRow(), KyHazardMeasureRow(), KyHazardMeasureRow()),
    val workers: List<String> = List(12) { "" },
    val approvals: List<KyApprovalRow> = listOf(
        KyApprovalRow(role = "Supervisor / Foreman"),
        KyApprovalRow(role = "Work Permit Approver"),
        KyApprovalRow(role = "Site EHS Officer")
    )
) {
    val hasStopWorkCondition: Boolean
        get() = readinessAnswers.any { it == KyCheckAnswer.NO }

    val noCount: Int
        get() = readinessAnswers.count { it == KyCheckAnswer.NO }
}

object KyCatalog {
    val readinessItems: List<String> = listOf(
        "Floor / access route is clear and safe",
        "Adequate lighting is provided (Reference: 200 lx)",
        "No loose materials / debris in work area",
        "Barricade / warning signs are installed where required",
        "All floor / ceiling openings are closed or protected",
        "Work platform / scaffold is inspected and stable",
        "Required lifeline / anchor point is available (100% tie-off)",
        "No overhead work directly above the team",
        "Safe access / ladder / scaffold is available",
        "Temporary power cables are protected and undamaged",
        "Tools / materials are secured against falling",
        "Fire extinguisher / fire protection is available where hot work is involved",
        "Electrical tools have proper earthing / ELCB / RCCB protection",
        "Full body harness, lanyard and connectors are inspected before use",
        "Emergency access / exit is not obstructed"
    )
}

object KyContentJson {
    fun encode(content: KyContent): String {
        val obj = JSONObject()
        val ansArr = JSONArray()
        content.readinessAnswers.forEach { ansArr.put(it.code) }
        obj.put("readinessAnswers", ansArr)

        val ptsArr = JSONArray()
        content.kyPoints.forEach { pt ->
            ptsArr.put(JSONObject().apply {
                put("hazard", pt.hazard)
                put("safetyMeasure", pt.safetyMeasure)
            })
        }
        obj.put("kyPoints", ptsArr)

        val workersArr = JSONArray()
        content.workers.forEach { workersArr.put(it) }
        obj.put("workers", workersArr)

        val approvalsArr = JSONArray()
        content.approvals.forEach { ap ->
            approvalsArr.put(JSONObject().apply {
                put("role", ap.role)
                put("company", ap.company)
                put("name", ap.name)
                put("signature", ap.signature)
                put("dateTime", ap.dateTime)
            })
        }
        obj.put("approvals", approvalsArr)
        return obj.toString()
    }

    fun decode(raw: String?): KyContent {
        if (raw.isNullOrBlank()) return KyContent()
        return runCatching {
            val obj = JSONObject(raw)
            val ansArr = obj.optJSONArray("readinessAnswers")
            val answers = List(KyCatalog.readinessItems.size) { idx ->
                KyCheckAnswer.fromCode(ansArr?.optString(idx, "YES"))
            }
            val ptsArr = obj.optJSONArray("kyPoints")
            val points = buildList {
                if (ptsArr != null) {
                    for (i in 0 until ptsArr.length()) {
                        val o = ptsArr.optJSONObject(i) ?: continue
                        add(
                            KyHazardMeasureRow(
                                hazard = o.optString("hazard", ""),
                                safetyMeasure = o.optString("safetyMeasure", "")
                            )
                        )
                    }
                }
            }.ifEmpty { listOf(KyHazardMeasureRow()) }

            val wArr = obj.optJSONArray("workers")
            val workers = List(12) { idx -> wArr?.optString(idx, "") ?: "" }

            val aArr = obj.optJSONArray("approvals")
            val approvals = buildList {
                if (aArr != null) {
                    for (i in 0 until aArr.length()) {
                        val o = aArr.optJSONObject(i) ?: continue
                        add(
                            KyApprovalRow(
                                role = o.optString("role", ""),
                                company = o.optString("company", ""),
                                name = o.optString("name", ""),
                                signature = o.optString("signature", ""),
                                dateTime = o.optString("dateTime", "")
                            )
                        )
                    }
                }
            }.ifEmpty { KyContent().approvals }

            KyContent(
                readinessAnswers = answers,
                kyPoints = points,
                workers = workers,
                approvals = approvals
            )
        }.getOrDefault(KyContent())
    }
}

@Keep
@IgnoreExtraProperties
data class KyRecord(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long = 1L,
    val customSerial: String = "",
    val date: String = "",
    val project: String = "",
    val workActivity: String = "",
    val location: String = "",
    val companyTeam: String = "",
    val workerCount: String = "",
    val supervisor: String = "",
    val permitNo: String = "",
    val contentJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val autoSerial: String get() = "KY-${serialNumber.toString().padStart(4, '0')}"

    @get:Exclude
    val formattedSerial: String get() = customSerial.trim().ifBlank { autoSerial }

    @get:Exclude
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(date)

    @get:Exclude
    val content: KyContent get() = KyContentJson.decode(contentJson)
}
