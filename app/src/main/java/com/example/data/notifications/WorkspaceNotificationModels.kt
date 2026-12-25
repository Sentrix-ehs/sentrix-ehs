package com.example.data.notifications

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NotificationModuleKey(val storageValue: String, val displayLabel: String) {
    OBSERVATION("OBSERVATION", "Observations"),
    GOOD_PRACTICE("GOOD_PRACTICE", "Good Practices"),
    TBT("TBT", "Toolbox Talks"),
    PERMIT("PERMIT", "Work Permits"),
    CHECKLIST("CHECKLIST", "Checklists"),
    DAILY_MANPOWER("DAILY_MANPOWER", "Daily Manpower"),
    DAILY_PERMIT("DAILY_PERMIT", "Daily Permits"),
    KY("KY", "K.Y. Sheets"),
    NEAR_MISS("NEAR_MISS", "Near Miss"),
    CAPA("CAPA", "CAPA"),
    FIRST_AID("FIRST_AID", "First Aid"),
    CERTIFICATE("CERTIFICATE", "Certificates"),
    SAFETY_LIBRARY("SAFETY_LIBRARY", "Safety Library"),
    ORG_CHART("ORG_CHART", "Org Chart"),
    SITE_REFERENCE("SITE_REFERENCE", "HIRA / JSA / WMS"),
    ICLEAN_DOCS("ICLEAN_DOCS", "ICLEAN EHS DOCUMENTS"),
    WORKSPACE("WORKSPACE", "Team & Site");

    companion object {
        fun fromStorage(raw: String?): NotificationModuleKey =
            entries.firstOrNull { it.storageValue == raw } ?: WORKSPACE
    }
}

enum class NotificationActionType(val storageValue: String, val verb: String) {
    UPLOADED("UPLOADED", "uploaded"),
    UPDATED("UPDATED", "updated"),
    STATUS_CHANGED("STATUS_CHANGED", "changed status on");

    companion object {
        fun fromStorage(raw: String?): NotificationActionType =
            entries.firstOrNull { it.storageValue == raw } ?: UPDATED
    }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceNotification(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val moduleKey: String = NotificationModuleKey.WORKSPACE.storageValue,
    val actionType: String = NotificationActionType.UPLOADED.storageValue,
    val recordId: String = "",
    val recordTitle: String = "",
    val summaryText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    @get:Exclude
    val moduleEnum: NotificationModuleKey
        get() = NotificationModuleKey.fromStorage(moduleKey)

    @get:Exclude
    val actionEnum: NotificationActionType
        get() = NotificationActionType.fromStorage(actionType)
}
