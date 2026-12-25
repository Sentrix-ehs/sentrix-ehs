package com.example.data.dailyops

import android.content.Context
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.notifications.NotificationActionType
import com.example.data.notifications.NotificationModuleKey
import com.example.data.notifications.WorkspaceNotificationRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class DailyOperationsRepository(context: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(context)
    private val manpowerCol = db.collection("dailyManpowerLogs")
    private val permitCol = db.collection("dailyPermitLogs")
    private val notifRepo = WorkspaceNotificationRepository(context)

    fun observeManpowerLogs(workspaceId: String): Flow<List<DailyManpowerLog>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = manpowerCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "dailyManpowerLogs")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc -> parseManpower(doc) }.orEmpty()
                .sortedByDescending { it.dateIso }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeDailyPermitLogs(workspaceId: String): Flow<List<DailyPermitLog>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = permitCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "dailyPermitLogs")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc -> parsePermitLog(doc) }.orEmpty()
                .sortedByDescending { it.dateIso }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveManpowerLog(
        workspaceId: String,
        actorUid: String,
        actorName: String,
        dateIso: String,
        dayStaff: Int,
        dayWorkers: Int,
        dayWorkingHours: Double,
        nightStaff: Int,
        nightWorkers: Int,
        nightWorkingHours: Double,
        remarks: String,
        auditReason: String = ""
    ): Result<Unit> {
        val docId = DailyManpowerCalculator.deterministicDocId(workspaceId, dateIso)
        return try {
            val existingSnap = manpowerCol.document(docId).get().await()
            val calc = DailyManpowerCalculator.calculate(
                dayStaff, dayWorkers, dayWorkingHours, nightStaff, nightWorkers, nightWorkingHours
            )
            if (!existingSnap.exists()) {
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to actorUid,
                    "submittedByName" to actorName.take(150),
                    "dateIso" to dateIso,
                    "dayStaff" to dayStaff.coerceAtLeast(0),
                    "dayWorkers" to dayWorkers.coerceAtLeast(0),
                    "dayWorkingHours" to dayWorkingHours.coerceIn(0.0, 24.0),
                    "dayManHours" to calc.dayManHours,
                    "nightStaff" to nightStaff.coerceAtLeast(0),
                    "nightWorkers" to nightWorkers.coerceAtLeast(0),
                    "nightWorkingHours" to nightWorkingHours.coerceIn(0.0, 24.0),
                    "nightManHours" to calc.nightManHours,
                    "manDaysPerDay" to calc.manDaysPerDay,
                    "workingHoursPerDay" to calc.workingHoursPerDay,
                    "totalManHoursPerDay" to calc.totalManHoursPerDay,
                    "remarks" to remarks.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastEditedByUid" to "",
                    "lastEditedByName" to "",
                    "lastEditReason" to "",
                    "editHistoryJson" to "[]"
                )
                manpowerCol.document(docId).set(payload).await()
                notifRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = actorUid,
                    actorName = actorName,
                    moduleKey = NotificationModuleKey.DAILY_MANPOWER,
                    actionType = NotificationActionType.UPLOADED,
                    recordId = docId,
                    recordTitle = "Manpower · $dateIso",
                    summaryText = "${calc.manDaysPerDay} personnel · ${DailyManpowerCalculator.formatNumber(calc.totalManHoursPerDay)} man-hours"
                )
            } else {
                val existing = parseManpower(existingSnap)
                val history = existing?.editHistory.orEmpty().toMutableList()
                val cleanReason = auditReason.trim().take(500)
                if (cleanReason.isNotBlank()) {
                    history.add(
                        AuditEditEntry(
                            editedByUid = actorUid,
                            editedByName = actorName,
                            editedAtMillis = System.currentTimeMillis(),
                            reason = cleanReason,
                            summary = "Updated to ${calc.manDaysPerDay} headcount / ${DailyManpowerCalculator.formatPlainNumber(calc.totalManHoursPerDay)} hrs"
                        )
                    )
                }
                val updates = hashMapOf<String, Any>(
                    "dayStaff" to dayStaff.coerceAtLeast(0),
                    "dayWorkers" to dayWorkers.coerceAtLeast(0),
                    "dayWorkingHours" to dayWorkingHours.coerceIn(0.0, 24.0),
                    "dayManHours" to calc.dayManHours,
                    "nightStaff" to nightStaff.coerceAtLeast(0),
                    "nightWorkers" to nightWorkers.coerceAtLeast(0),
                    "nightWorkingHours" to nightWorkingHours.coerceIn(0.0, 24.0),
                    "nightManHours" to calc.nightManHours,
                    "manDaysPerDay" to calc.manDaysPerDay,
                    "workingHoursPerDay" to calc.workingHoursPerDay,
                    "totalManHoursPerDay" to calc.totalManHoursPerDay,
                    "remarks" to remarks.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastEditedByUid" to actorUid,
                    "lastEditedByName" to actorName.take(150),
                    "lastEditReason" to cleanReason,
                    "editHistoryJson" to AuditHistorySerializer.encode(history)
                )
                manpowerCol.document(docId).update(updates).await()
                notifRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = actorUid,
                    actorName = actorName,
                    moduleKey = NotificationModuleKey.DAILY_MANPOWER,
                    actionType = NotificationActionType.UPDATED,
                    recordId = docId,
                    recordTitle = "Manpower · $dateIso",
                    summaryText = if (cleanReason.isNotBlank()) "Manager audit edit: $cleanReason" else "Updated to ${calc.manDaysPerDay} headcount"
                )
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "dailyManpowerLogs/$docId"))
        }
    }

    suspend fun deleteManpowerLog(docId: String, workspaceId: String = ""): Result<Unit> {
        return try {
            manpowerCol.document(docId).delete().await()
            if (workspaceId.isNotBlank()) {
                notifRepo.deleteByRecordId(workspaceId, docId)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "dailyManpowerLogs/$docId"))
        }
    }

    suspend fun saveDailyPermitLog(
        workspaceId: String,
        actorUid: String,
        actorName: String,
        nextSerial: Int,
        customSerial: String,
        dateIso: String,
        dayHotWork: Int,
        dayGeneralCold: Int,
        dayLifting: Int,
        dayHeight: Int,
        dayOtherPermits: Int,
        nightHotWork: Int,
        nightGeneralCold: Int,
        nightLifting: Int,
        nightHeight: Int,
        nightOtherPermits: Int,
        remarks: String,
        customCategoriesJson: String = "",
        auditReason: String = ""
    ): Result<Unit> {
        val docId = DailyPermitCalculator.deterministicDocId(workspaceId, dateIso)
        return try {
            val existingSnap = permitCol.document(docId).get().await()
            val cleanCustomJson = customCategoriesJson.trim().take(30_000)
            val customConfig = DailyPermitCustomSerializer.decode(cleanCustomJson)
            val (dayTotal, nightTotal, grandTotal) = DailyPermitCalculator.computeTotals(
                dayHotWork, dayGeneralCold, dayLifting, dayHeight, dayOtherPermits,
                nightHotWork, nightGeneralCold, nightLifting, nightHeight, nightOtherPermits,
                extraDay = customConfig.extraDayTotal,
                extraNight = customConfig.extraNightTotal
            )
            if (!existingSnap.exists()) {
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to actorUid,
                    "submittedByName" to actorName.take(150),
                    "serialNumber" to nextSerial.coerceAtLeast(1),
                    "customSerial" to customSerial.trim().take(80),
                    "dateIso" to dateIso,
                    "dayHotWork" to dayHotWork.coerceAtLeast(0),
                    "dayGeneralCold" to dayGeneralCold.coerceAtLeast(0),
                    "dayLifting" to dayLifting.coerceAtLeast(0),
                    "dayHeight" to dayHeight.coerceAtLeast(0),
                    "dayOtherPermits" to dayOtherPermits.coerceAtLeast(0),
                    "totalDayPermits" to dayTotal,
                    "nightHotWork" to nightHotWork.coerceAtLeast(0),
                    "nightGeneralCold" to nightGeneralCold.coerceAtLeast(0),
                    "nightLifting" to nightLifting.coerceAtLeast(0),
                    "nightHeight" to nightHeight.coerceAtLeast(0),
                    "nightOtherPermits" to nightOtherPermits.coerceAtLeast(0),
                    "totalNightPermits" to nightTotal,
                    "grandTotal" to grandTotal,
                    "remarks" to remarks.trim().take(1000),
                    "customCategoriesJson" to cleanCustomJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastEditedByUid" to "",
                    "lastEditedByName" to "",
                    "lastEditReason" to "",
                    "editHistoryJson" to "[]"
                )
                permitCol.document(docId).set(payload).await()
                notifRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = actorUid,
                    actorName = actorName,
                    moduleKey = NotificationModuleKey.DAILY_PERMIT,
                    actionType = NotificationActionType.UPLOADED,
                    recordId = docId,
                    recordTitle = "Daily Permits · $dateIso",
                    summaryText = "Day: $dayTotal · Night: $nightTotal · Total: $grandTotal permits"
                )
            } else {
                val existing = parsePermitLog(existingSnap)
                val history = existing?.editHistory.orEmpty().toMutableList()
                val cleanReason = auditReason.trim().take(500)
                if (cleanReason.isNotBlank()) {
                    history.add(
                        AuditEditEntry(
                            editedByUid = actorUid,
                            editedByName = actorName,
                            editedAtMillis = System.currentTimeMillis(),
                            reason = cleanReason,
                            summary = "Updated permit total to $grandTotal"
                        )
                    )
                }
                val updates = hashMapOf<String, Any>(
                    "customSerial" to customSerial.trim().take(80),
                    "dayHotWork" to dayHotWork.coerceAtLeast(0),
                    "dayGeneralCold" to dayGeneralCold.coerceAtLeast(0),
                    "dayLifting" to dayLifting.coerceAtLeast(0),
                    "dayHeight" to dayHeight.coerceAtLeast(0),
                    "dayOtherPermits" to dayOtherPermits.coerceAtLeast(0),
                    "totalDayPermits" to dayTotal,
                    "nightHotWork" to nightHotWork.coerceAtLeast(0),
                    "nightGeneralCold" to nightGeneralCold.coerceAtLeast(0),
                    "nightLifting" to nightLifting.coerceAtLeast(0),
                    "nightHeight" to nightHeight.coerceAtLeast(0),
                    "nightOtherPermits" to nightOtherPermits.coerceAtLeast(0),
                    "totalNightPermits" to nightTotal,
                    "grandTotal" to grandTotal,
                    "remarks" to remarks.trim().take(1000),
                    "customCategoriesJson" to cleanCustomJson,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastEditedByUid" to actorUid,
                    "lastEditedByName" to actorName.take(150),
                    "lastEditReason" to cleanReason,
                    "editHistoryJson" to AuditHistorySerializer.encode(history)
                )
                permitCol.document(docId).update(updates).await()
                notifRepo.broadcast(
                    workspaceId = workspaceId,
                    actorUid = actorUid,
                    actorName = actorName,
                    moduleKey = NotificationModuleKey.DAILY_PERMIT,
                    actionType = NotificationActionType.UPDATED,
                    recordId = docId,
                    recordTitle = "Daily Permits · $dateIso",
                    summaryText = if (cleanReason.isNotBlank()) "Manager audit edit: $cleanReason" else "Total updated to $grandTotal permits"
                )
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "dailyPermitLogs/$docId"))
        }
    }

    suspend fun deleteDailyPermitLog(docId: String, workspaceId: String = ""): Result<Unit> {
        return try {
            permitCol.document(docId).delete().await()
            if (workspaceId.isNotBlank()) {
                notifRepo.deleteByRecordId(workspaceId, docId)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "dailyPermitLogs/$docId"))
        }
    }

    private fun parseManpower(doc: DocumentSnapshot): DailyManpowerLog? {
        if (!doc.exists()) return null
        return runCatching {
            val createdMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            val updatedMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            DailyManpowerLog(
                id = doc.id,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                submittedByName = doc.getString("submittedByName").orEmpty(),
                dateIso = doc.getString("dateIso").orEmpty(),
                dayStaff = (doc.getLong("dayStaff") ?: 0L).toInt(),
                dayWorkers = (doc.getLong("dayWorkers") ?: 0L).toInt(),
                dayWorkingHours = doc.getDouble("dayWorkingHours") ?: 0.0,
                dayManHours = doc.getDouble("dayManHours") ?: 0.0,
                nightStaff = (doc.getLong("nightStaff") ?: 0L).toInt(),
                nightWorkers = (doc.getLong("nightWorkers") ?: 0L).toInt(),
                nightWorkingHours = doc.getDouble("nightWorkingHours") ?: 0.0,
                nightManHours = doc.getDouble("nightManHours") ?: 0.0,
                manDaysPerDay = (doc.getLong("manDaysPerDay") ?: 0L).toInt(),
                workingHoursPerDay = doc.getDouble("workingHoursPerDay") ?: 0.0,
                totalManHoursPerDay = doc.getDouble("totalManHoursPerDay") ?: 0.0,
                remarks = doc.getString("remarks").orEmpty(),
                createdAtMillis = createdMs,
                updatedAtMillis = updatedMs,
                lastEditedByUid = doc.getString("lastEditedByUid").orEmpty(),
                lastEditedByName = doc.getString("lastEditedByName").orEmpty(),
                lastEditReason = doc.getString("lastEditReason").orEmpty(),
                editHistory = AuditHistorySerializer.decode(doc.getString("editHistoryJson"))
            )
        }.getOrNull()
    }

    private fun parsePermitLog(doc: DocumentSnapshot): DailyPermitLog? {
        if (!doc.exists()) return null
        return runCatching {
            val createdMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            val updatedMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            DailyPermitLog(
                id = doc.id,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                submittedByName = doc.getString("submittedByName").orEmpty(),
                serialNumber = (doc.getLong("serialNumber") ?: 1L).toInt(),
                customSerial = doc.getString("customSerial").orEmpty(),
                dateIso = doc.getString("dateIso").orEmpty(),
                dayHotWork = (doc.getLong("dayHotWork") ?: 0L).toInt(),
                dayGeneralCold = (doc.getLong("dayGeneralCold") ?: 0L).toInt(),
                dayLifting = (doc.getLong("dayLifting") ?: 0L).toInt(),
                dayHeight = (doc.getLong("dayHeight") ?: 0L).toInt(),
                dayOtherPermits = (doc.getLong("dayOtherPermits") ?: 0L).toInt(),
                totalDayPermits = (doc.getLong("totalDayPermits") ?: 0L).toInt(),
                nightHotWork = (doc.getLong("nightHotWork") ?: 0L).toInt(),
                nightGeneralCold = (doc.getLong("nightGeneralCold") ?: 0L).toInt(),
                nightLifting = (doc.getLong("nightLifting") ?: 0L).toInt(),
                nightHeight = (doc.getLong("nightHeight") ?: 0L).toInt(),
                nightOtherPermits = (doc.getLong("nightOtherPermits") ?: 0L).toInt(),
                totalNightPermits = (doc.getLong("totalNightPermits") ?: 0L).toInt(),
                grandTotal = (doc.getLong("grandTotal") ?: 0L).toInt(),
                remarks = doc.getString("remarks").orEmpty(),
                customCategoriesJson = doc.getString("customCategoriesJson").orEmpty(),
                createdAtMillis = createdMs,
                updatedAtMillis = updatedMs,
                lastEditedByUid = doc.getString("lastEditedByUid").orEmpty(),
                lastEditedByName = doc.getString("lastEditedByName").orEmpty(),
                lastEditReason = doc.getString("lastEditReason").orEmpty(),
                editHistory = AuditHistorySerializer.decode(doc.getString("editHistoryJson"))
            )
        }.getOrNull()
    }
}
