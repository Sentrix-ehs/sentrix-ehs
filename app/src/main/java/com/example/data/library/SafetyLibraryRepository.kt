package com.example.data.library

import android.content.Context
import com.example.data.certificates.CertificateChunkCodec
import com.example.data.certificates.CertificateDocumentType
import com.example.data.certificates.ValidatedCertificateFile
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class SafetyLibraryRepository(private val appContext: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(appContext)
    private val itemsCol = db.collection("safetyLibraryItems")
    private val chunksCol = db.collection("safetyLibraryFileChunks")
    private val notifRepo = WorkspaceNotificationRepository(appContext)
    private val cacheDir = File(appContext.cacheDir, "safety_library").apply { mkdirs() }

    fun observeCloudItems(workspaceId: String): Flow<List<SafetyLibraryItem>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = itemsCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "safetyLibraryItems")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseItem(it) }.orEmpty()
                .sortedByDescending { it.updatedAtMillis }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveCustomItem(
        existing: SafetyLibraryItem?,
        workspaceId: String,
        actorUid: String,
        actorName: String,
        category: SafetyLibraryCategory,
        contentType: LibraryContentType,
        workActivity: String,
        titleEn: String,
        titleHi: String,
        shortDescriptionEn: String,
        shortDescriptionHi: String,
        safetyMessageEn: String,
        safetyMessageHi: String,
        details: SafetyLibraryDetails,
        attachment: ValidatedCertificateFile? = null
    ): Result<String> {
        return try {
            val isOverrideOfBundled = existing != null && !existing.isCloudBacked
            val docId = when {
                existing != null && existing.isCloudBacked -> existing.id
                else -> "lib_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            }
            val overrideBundledId = when {
                existing != null && !existing.isCloudBacked -> existing.id
                existing != null -> existing.overrideBundledId
                else -> ""
            }

            var attType = existing?.attachmentType ?: LibraryAttachmentType.NONE
            var attName = existing?.attachmentFileName.orEmpty()
            var attMime = existing?.attachmentMimeType.orEmpty()
            var attSize = existing?.attachmentSizeBytes ?: 0
            var attChunks = existing?.attachmentChunkCount ?: 0
            var attRev = existing?.attachmentRevisionId.orEmpty()

            if (attachment != null) {
                val revisionId = UUID.randomUUID().toString().replace("-", "").take(16)
                val b64Chunks = withContext(Dispatchers.Default) {
                    CertificateChunkCodec.splitIntoBase64Chunks(attachment.bytes)
                }
                if (b64Chunks.size > 18) {
                    return Result.failure(IllegalArgumentException("Attachment exceeds 8 MB limit."))
                }
                b64Chunks.forEachIndexed { idx, chunk ->
                    val chunkId = "${docId}_${revisionId}_$idx"
                    chunksCol.document(chunkId).set(
                        hashMapOf<String, Any>(
                            "workspaceId" to workspaceId,
                            "userId" to actorUid,
                            "itemId" to docId,
                            "fileRevisionId" to revisionId,
                            "chunkIndex" to idx,
                            "totalChunks" to b64Chunks.size,
                            "dataBase64" to chunk,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                attType = if (attachment.documentType == CertificateDocumentType.PDF) LibraryAttachmentType.PDF else LibraryAttachmentType.IMAGE
                attName = attachment.documentName
                attMime = attachment.mimeType
                attSize = attachment.bytes.size
                attChunks = b64Chunks.size
                attRev = revisionId
                withContext(Dispatchers.IO) {
                    cacheFileFor(docId, revisionId, attachment.fileExtension).writeBytes(attachment.bytes)
                }
            }

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to actorUid,
                "createdByName" to actorName.trim().ifBlank { "Safety Manager" }.take(150),
                "overrideBundledId" to overrideBundledId,
                "categoryId" to category.id,
                "contentType" to contentType.storageValue,
                "originType" to LibraryOriginType.ADMIN.storageValue,
                "languageSupport" to LibraryLanguageSupport.BILINGUAL.storageValue,
                "workActivity" to workActivity.trim().ifBlank { "General Site Work" }.take(150),
                "titleEn" to titleEn.trim().take(250),
                "titleHi" to titleHi.trim().take(250),
                "shortDescriptionEn" to shortDescriptionEn.trim().take(2000),
                "shortDescriptionHi" to shortDescriptionHi.trim().take(2000),
                "safetyMessageEn" to safetyMessageEn.trim().take(500),
                "safetyMessageHi" to safetyMessageHi.trim().take(500),
                "sourceDocument" to "Site Published Guide",
                "sourcePages" to "",
                "verificationNote" to "",
                "detailsJson" to SafetyLibraryDetails.toJson(details).take(58_000),
                "attachmentType" to attType.storageValue,
                "attachmentFileName" to attName.take(200),
                "attachmentMimeType" to attMime.take(100),
                "attachmentSizeBytes" to attSize,
                "attachmentChunkCount" to attChunks,
                "attachmentRevisionId" to attRev,
                "archived" to (existing?.archived ?: false),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing == null || !existing.isCloudBacked) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                itemsCol.document(docId).set(payload).await()
            } else {
                itemsCol.document(docId).update(payload).await()
            }

            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = actorUid,
                actorName = actorName,
                moduleKey = NotificationModuleKey.SAFETY_LIBRARY,
                actionType = if (existing == null) NotificationActionType.UPLOADED else NotificationActionType.UPDATED,
                recordId = docId,
                recordTitle = titleEn.trim().take(120),
                summaryText = "${category.shortLabel} · ${contentType.labelEn}"
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "safetyLibraryItems"))
        }
    }

    suspend fun setArchived(
        item: SafetyLibraryItem,
        workspaceId: String,
        actorUid: String,
        actorName: String,
        archived: Boolean
    ): Result<Unit> {
        return try {
            if (item.isCloudBacked) {
                itemsCol.document(item.id).update(
                    mapOf("archived" to archived, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            } else {
                val docId = "lib_ov_${item.id.take(40)}"
                val payload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to actorUid,
                    "createdByName" to actorName.take(150),
                    "overrideBundledId" to item.id,
                    "categoryId" to item.category.id,
                    "contentType" to item.contentType.storageValue,
                    "originType" to item.originType.storageValue,
                    "languageSupport" to item.languageSupport.storageValue,
                    "workActivity" to item.workActivity,
                    "titleEn" to item.titleEn,
                    "titleHi" to item.titleHi,
                    "shortDescriptionEn" to item.shortDescriptionEn,
                    "shortDescriptionHi" to item.shortDescriptionHi,
                    "safetyMessageEn" to item.safetyMessageEn,
                    "safetyMessageHi" to item.safetyMessageHi,
                    "sourceDocument" to item.sourceDocument,
                    "sourcePages" to item.sourcePages,
                    "verificationNote" to item.verificationNote,
                    "detailsJson" to SafetyLibraryDetails.toJson(item.details),
                    "attachmentType" to item.attachmentType.storageValue,
                    "attachmentFileName" to item.attachmentFileName,
                    "attachmentMimeType" to item.attachmentMimeType,
                    "attachmentSizeBytes" to item.attachmentSizeBytes,
                    "attachmentChunkCount" to item.attachmentChunkCount,
                    "attachmentRevisionId" to item.attachmentRevisionId,
                    "archived" to archived,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                itemsCol.document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "safetyLibraryItems"))
        }
    }

    suspend fun fetchAttachment(item: SafetyLibraryItem): Result<File> {
        return try {
            val ext = item.attachmentFileName.substringAfterLast('.', if (item.attachmentType == LibraryAttachmentType.PDF) "pdf" else "jpg")
            val cached = cacheFileFor(item.id, item.attachmentRevisionId, ext)
            if (cached.exists() && cached.length() > 0L) return Result.success(cached)

            val snap = chunksCol
                .whereEqualTo("workspaceId", item.workspaceId)
                .whereEqualTo("itemId", item.id)
                .get()
                .await()
            val ordered = snap.documents
                .filter { (it.getString("fileRevisionId") ?: "") == item.attachmentRevisionId }
                .sortedBy { (it.getLong("chunkIndex") ?: 0L).toInt() }
            if (ordered.isEmpty()) return Result.failure(IllegalStateException("Attachment chunks not found."))

            val bytes = withContext(Dispatchers.Default) {
                CertificateChunkCodec.reassembleBase64Chunks(ordered.mapNotNull { it.getString("dataBase64") })
            }
            withContext(Dispatchers.IO) {
                cached.parentFile?.mkdirs()
                cached.writeBytes(bytes)
            }
            Result.success(cached)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, "safetyLibraryFileChunks/${item.id}"))
        }
    }

    private fun cacheFileFor(itemId: String, revId: String, ext: String): File =
        File(cacheDir, "${itemId}_${revId}.${ext.lowercase().ifBlank { "pdf" }}")

    private fun parseItem(doc: DocumentSnapshot): SafetyLibraryItem? {
        if (!doc.exists()) return null
        return runCatching {
            SafetyLibraryItem(
                id = doc.id,
                overrideBundledId = doc.getString("overrideBundledId").orEmpty(),
                isCloudBacked = true,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                createdByName = doc.getString("createdByName").orEmpty(),
                category = SafetyLibraryCategory.fromId(doc.getString("categoryId")),
                contentType = LibraryContentType.fromStorage(doc.getString("contentType")),
                originType = LibraryOriginType.fromStorage(doc.getString("originType")),
                languageSupport = LibraryLanguageSupport.fromStorage(doc.getString("languageSupport")),
                workActivity = doc.getString("workActivity").orEmpty(),
                titleEn = doc.getString("titleEn").orEmpty(),
                titleHi = doc.getString("titleHi").orEmpty(),
                shortDescriptionEn = doc.getString("shortDescriptionEn").orEmpty(),
                shortDescriptionHi = doc.getString("shortDescriptionHi").orEmpty(),
                safetyMessageEn = doc.getString("safetyMessageEn").orEmpty(),
                safetyMessageHi = doc.getString("safetyMessageHi").orEmpty(),
                sourceDocument = doc.getString("sourceDocument").orEmpty(),
                sourcePages = doc.getString("sourcePages").orEmpty(),
                verificationNote = doc.getString("verificationNote").orEmpty(),
                details = SafetyLibraryDetails.fromJson(doc.getString("detailsJson")),
                attachmentType = LibraryAttachmentType.fromStorage(doc.getString("attachmentType")),
                attachmentFileName = doc.getString("attachmentFileName").orEmpty(),
                attachmentMimeType = doc.getString("attachmentMimeType").orEmpty(),
                attachmentSizeBytes = (doc.getLong("attachmentSizeBytes") ?: 0L).toInt(),
                attachmentChunkCount = (doc.getLong("attachmentChunkCount") ?: 0L).toInt(),
                attachmentRevisionId = doc.getString("attachmentRevisionId").orEmpty(),
                archived = doc.getBoolean("archived") ?: false,
                updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            )
        }.getOrNull()
    }
}
