package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ObservationType(val storageValue: String, val displayLabel: String) {
    UNSAFE_ACT("UNSAFE_ACT", "Unsafe Act"),
    UNSAFE_CONDITION("UNSAFE_CONDITION", "Unsafe Condition");

    companion object {
        fun fromStorage(raw: String?): ObservationType =
            entries.firstOrNull { it.storageValue == raw } ?: UNSAFE_CONDITION
    }
}

enum class ObservationStatus(val storageValue: String, val displayLabel: String) {
    OPEN("OPEN", "Open"),
    WORK_IN_PROGRESS("WORK_IN_PROGRESS", "Work in Progress"),
    CLOSED("CLOSED", "Closed");

    companion object {
        fun fromStorage(raw: String?): ObservationStatus =
            entries.firstOrNull { it.storageValue == raw } ?: OPEN
    }
}

enum class PhotoKind(val storageValue: String) {
    OPEN("OPEN"),
    CLOSING("CLOSING"),
    GOOD_PRACTICE("GOOD_PRACTICE"),
    PERMIT_PHOTO("PERMIT_PHOTO"),
    FIRST_AID_BEFORE("FIRST_AID_BEFORE"),
    FIRST_AID_AFTER("FIRST_AID_AFTER");

    companion object {
        fun fromStorage(raw: String?): PhotoKind =
            entries.firstOrNull { it.storageValue == raw } ?: OPEN
    }
}

object EhsCatalog {
    const val MAX_PHOTOS_PER_SECTION = 6

    val categories: List<String> = listOf(
        "Work at Height",
        "Electrical Safety",
        "Housekeeping",
        "PPE Compliance",
        "Scaffolding & Ladders",
        "Barricading & Signage",
        "Tools & Equipment",
        "Lifting & Rigging",
        "Hot Work & Fire Safety",
        "Cleanroom & Chemical Safety",
        "Material Handling & Ergonomics",
        "Excavation & Civil Works",
        "Other"
    )
}

@Keep
@IgnoreExtraProperties
data class EhsObservation(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long = 1L,
    val observationDate: String = "",
    val observationType: String = ObservationType.UNSAFE_CONDITION.storageValue,
    val openPhotoIds: List<String> = emptyList(),
    val description: String = "",
    val category: String = EhsCatalog.categories.first(),
    val areaLocation: String = "",
    val subcontractorName: String = "",
    val responsiblePerson: String = "",
    val correctiveMeasure: String = "",
    val closingPhotoIds: List<String> = emptyList(),
    val complianceDate: String = "",
    val status: String = ObservationStatus.OPEN.storageValue,
    val reportedBy: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val typeEnum: ObservationType get() = ObservationType.fromStorage(observationType)

    @get:Exclude
    val statusEnum: ObservationStatus get() = ObservationStatus.fromStorage(status)

    @get:Exclude
    val formattedSerial: String get() = "OBS-${serialNumber.toString().padStart(4, '0')}"

    @get:Exclude
    val displayObservationDate: String get() = EhsDateFormatter.isoToDisplay(observationDate)

    @get:Exclude
    val displayComplianceDate: String get() = EhsDateFormatter.isoToDisplay(complianceDate)
}

@Keep
@IgnoreExtraProperties
data class GoodPractice(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long = 1L,
    val practiceDate: String = "",
    val description: String = "",
    val photoIds: List<String> = emptyList(),
    val observedBy: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val formattedSerial: String get() = "GP-${serialNumber.toString().padStart(4, '0')}"

    @get:Exclude
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(practiceDate)
}

@Keep
@IgnoreExtraProperties
data class EhsPhoto(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val parentCollection: String = "",
    val parentId: String = "",
    val kind: String = PhotoKind.OPEN.storageValue,
    val mimeType: String = "image/jpeg",
    val width: Long = 0L,
    val height: Long = 0L,
    val dataBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object EhsDateFormatter {
    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private val displayFormat: SimpleDateFormat
        get() = SimpleDateFormat("dd-MMM-yyyy", Locale.US)

    fun todayIso(): String = isoFormat.format(Date())

    fun millisToIso(millis: Long): String = isoFormat.format(Date(millis))

    fun isoToMillis(iso: String): Long? {
        if (iso.isBlank()) return null
        return runCatching { isoFormat.parse(iso)?.time }.getOrNull()
    }

    fun isoToDisplay(iso: String): String {
        if (iso.isBlank()) return "-"
        return runCatching {
            val parsed = isoFormat.parse(iso)
            if (parsed != null) displayFormat.format(parsed) else iso
        }.getOrDefault(iso)
    }

    fun daysAgoIso(days: Int): String {
        val ms = System.currentTimeMillis() - days.toLong() * 24L * 60L * 60L * 1000L
        return millisToIso(ms)
    }
}
