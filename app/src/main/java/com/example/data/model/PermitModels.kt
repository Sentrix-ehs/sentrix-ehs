package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PermitModuleType(
    val moduleKey: String,
    val collectionName: String,
    val serialPrefix: String,
    val tabLabel: String,
    val displayTitle: String,
    val filenameToken: String,
    val mergeOrder: Int
) {
    TBT(
        moduleKey = "tbt",
        collectionName = "tbtRecords",
        serialPrefix = "TBT",
        tabLabel = "TBT",
        displayTitle = "Toolbox Talk (TBT)",
        filenameToken = "TBT",
        mergeOrder = 0
    ),
    PERMIT(
        moduleKey = "permit",
        collectionName = "permitRecords",
        serialPrefix = "PERM",
        tabLabel = "PERMITS",
        displayTitle = "Work Permits",
        filenameToken = "PERMIT",
        mergeOrder = 1
    ),
    CHECKLIST(
        moduleKey = "checklist",
        collectionName = "checklistRecords",
        serialPrefix = "CHK",
        tabLabel = "CHECKLISTS",
        displayTitle = "Checklists",
        filenameToken = "CHECKLIST",
        mergeOrder = 2
    );

    companion object {
        fun fromModuleKey(raw: String): PermitModuleType =
            entries.firstOrNull { it.moduleKey == raw } ?: PERMIT
    }
}

object PermitCatalog {
    const val MAX_PHOTOS_PER_RECORD = 10
}

@Keep
@IgnoreExtraProperties
data class TbtRecord(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long = 1L,
    val customSerial: String = "",
    val date: String = "",
    val description: String = "",
    val location: String = "",
    val photoIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val autoSerial: String get() = "TBT-${serialNumber.toString().padStart(4, '0')}"

    @get:Exclude
    val formattedSerial: String get() = customSerial.trim().ifBlank { autoSerial }

    @get:Exclude
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(date)
}

@Keep
@IgnoreExtraProperties
data class PermitRecord(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long = 1L,
    val customSerial: String = "",
    val permitRequester: String = "",
    val permitIssued: String = "",
    val verifiedByEhs: String = "",
    val location: String = "",
    val date: String = "",
    val photoIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val autoSerial: String get() = "PERM-${serialNumber.toString().padStart(4, '0')}"

    @get:Exclude
    val formattedSerial: String get() = customSerial.trim().ifBlank { autoSerial }

    @get:Exclude
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(date)
}

@Keep
@IgnoreExtraProperties
data class ChecklistRecord(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val submittedByName: String = "",
    val serialNumber: Long = 1L,
    val customSerial: String = "",
    val date: String = "",
    val description: String = "",
    val location: String = "",
    val photoIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val autoSerial: String get() = "CHK-${serialNumber.toString().padStart(4, '0')}"

    @get:Exclude
    val formattedSerial: String get() = customSerial.trim().ifBlank { autoSerial }

    @get:Exclude
    val displayDate: String get() = EhsDateFormatter.isoToDisplay(date)
}

data class MergeablePermitRecord(
    val id: String,
    val module: PermitModuleType,
    val serialNumber: Long,
    val formattedSerial: String,
    val date: String,
    val summary: String,
    val location: String,
    val photoIds: List<String>,
    val userId: String = "",
    val submittedByName: String = ""
)

fun TbtRecord.toMergeable(): MergeablePermitRecord = MergeablePermitRecord(
    id = id,
    module = PermitModuleType.TBT,
    serialNumber = serialNumber,
    formattedSerial = formattedSerial,
    date = date,
    summary = description,
    location = location,
    photoIds = photoIds,
    userId = userId,
    submittedByName = submittedByName
)

fun PermitRecord.toMergeable(): MergeablePermitRecord = MergeablePermitRecord(
    id = id,
    module = PermitModuleType.PERMIT,
    serialNumber = serialNumber,
    formattedSerial = formattedSerial,
    date = date,
    summary = "Req: $permitRequester | Issued: $permitIssued | EHS: $verifiedByEhs",
    location = location,
    photoIds = photoIds,
    userId = userId,
    submittedByName = submittedByName
)

fun ChecklistRecord.toMergeable(): MergeablePermitRecord = MergeablePermitRecord(
    id = id,
    module = PermitModuleType.CHECKLIST,
    serialNumber = serialNumber,
    formattedSerial = formattedSerial,
    date = date,
    summary = description,
    location = location,
    photoIds = photoIds,
    userId = userId,
    submittedByName = submittedByName
)
