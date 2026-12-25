package com.example.data.references

import android.content.Context
import com.example.data.certificates.CertificateChunkCodec
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.EhsDateFormatter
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

class SiteReferenceRepository(private val appContext: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(appContext)
    private val docsCol = db.collection("siteReferenceDocuments")
    private val chunksCol = db.collection("siteReferenceFileChunks")
    private val notifRepo = WorkspaceNotificationRepository(appContext)
    private val cacheDir = File(appContext.cacheDir, "site_references").apply { mkdirs() }

    fun observeDocuments(workspaceId: String): Flow<List<SiteReferenceDocument>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = docsCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "siteReferenceDocuments")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseDoc(it) }.orEmpty()
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun uploadDocument(
        workspaceId: String,
        userId: String,
        uploadedBy: String,
        category: SiteReferenceCategory,
        title: String,
        documentNumber: String,
        revisionNumber: String,
        activityOrArea: String,
        effectiveDateIso: String,
        notes: String,
        validatedPdf: ValidatedReferencePdf
    ): Result<String> {
        return try {
            val docId = "ref_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val revisionId = UUID.randomUUID().toString().replace("-", "").take(16)
            val base64Chunks = withContext(Dispatchers.Default) {
                CertificateChunkCodec.splitIntoBase64Chunks(validatedPdf.bytes)
            }
            if (base64Chunks.size > 20) {
                return Result.failure(IllegalArgumentException("PDF file is too large for chunked cloud storage."))
            }

            // Write ordered PDF chunks first so document is immediately readable once metadata lands
            base64Chunks.forEachIndexed { idx, chunkB64 ->
                val chunkDocId = "${docId}_${revisionId}_$idx"
                val chunkPayload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "documentId" to docId,
                    "fileRevisionId" to revisionId,
                    "chunkIndex" to idx,
                    "totalChunks" to base64Chunks.size,
                    "dataBase64" to chunkB64,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                chunksCol.document(chunkDocId).set(chunkPayload).await()
            }

            val cleanTitle = title.trim().ifBlank { validatedPdf.fileName.removeSuffix(".pdf") }.take(200)
            val cleanRev = revisionNumber.trim().ifBlank { "Rev 00" }.take(40)
            val cleanDate = effectiveDateIso.trim().ifBlank { EhsDateFormatter.todayIso() }.take(20)

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "uploadedBy" to uploadedBy.trim().ifBlank { "Site Manager" }.take(150),
                "category" to category.storageValue,
                "title" to cleanTitle,
                "documentNumber" to documentNumber.trim().take(80),
                "revisionNumber" to cleanRev,
                "activityOrArea" to activityOrArea.trim().take(160),
                "effectiveDateIso" to cleanDate,
                "notes" to notes.trim().take(600),
                "fileName" to validatedPdf.fileName.take(220),
                "mimeType" to "application/pdf",
                "fileSizeBytes" to validatedPdf.bytes.size,
                "chunkCount" to base64Chunks.size,
                "fileRevisionId" to revisionId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docsCol.document(docId).set(payload).await()

            withContext(Dispatchers.IO) {
                cacheFileFor(docId, revisionId).writeBytes(validatedPdf.bytes)
            }

            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = uploadedBy,
                moduleKey = NotificationModuleKey.SITE_REFERENCE,
                actionType = NotificationActionType.UPLOADED,
                recordId = docId,
                recordTitle = "${category.shortLabel} · $cleanTitle",
                summaryText = "Uploaded ${category.shortLabel} PDF ($cleanRev)${if (activityOrArea.isNotBlank()) " — ${activityOrArea.trim()}" else ""}"
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "siteReferenceDocuments"))
        }
    }

    suspend fun updateDocumentMetadata(
        doc: SiteReferenceDocument,
        actorUid: String,
        actorName: String,
        category: SiteReferenceCategory,
        title: String,
        documentNumber: String,
        revisionNumber: String,
        activityOrArea: String,
        effectiveDateIso: String,
        notes: String,
        fileName: String? = null
    ): Result<Unit> {
        return try {
            val cleanTitle = title.trim().ifBlank { doc.title }.take(200)
            val updates = hashMapOf<String, Any>(
                "category" to category.storageValue,
                "title" to cleanTitle,
                "documentNumber" to documentNumber.trim().take(80),
                "revisionNumber" to revisionNumber.trim().ifBlank { doc.revisionNumber }.take(40),
                "activityOrArea" to activityOrArea.trim().take(160),
                "effectiveDateIso" to effectiveDateIso.trim().take(20),
                "notes" to notes.trim().take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!fileName.isNullOrBlank()) {
                val cleanPdfName = com.example.data.export.DocumentSaveHelper
                    .sanitizeDisplayShareFileName(fileName, "pdf")
                    .take(120)
                updates["fileName"] = cleanPdfName
            }
            docsCol.document(doc.id).update(updates).await()

            notifRepo.broadcast(
                workspaceId = doc.workspaceId,
                actorUid = actorUid,
                actorName = actorName,
                moduleKey = NotificationModuleKey.SITE_REFERENCE,
                actionType = NotificationActionType.UPDATED,
                recordId = doc.id,
                recordTitle = "${category.shortLabel} · $cleanTitle",
                summaryText = "Updated ${category.shortLabel} reference (${revisionNumber.trim().ifBlank { doc.revisionNumber }})"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "siteReferenceDocuments/${doc.id}"))
        }
    }

    suspend fun fetchPdfFile(doc: SiteReferenceDocument): Result<File> {
        return try {
            val cached = cacheFileFor(doc.id, doc.fileRevisionId)
            if (cached.exists() && cached.length() > 0L) {
                return Result.success(cached)
            }

            val snap = chunksCol
                .whereEqualTo("workspaceId", doc.workspaceId)
                .whereEqualTo("documentId", doc.id)
                .get()
                .await()

            val ordered = snap.documents
                .filter { (it.getString("fileRevisionId") ?: "") == doc.fileRevisionId }
                .sortedBy { (it.getLong("chunkIndex") ?: 0L).toInt() }

            if (ordered.isEmpty()) {
                return Result.failure(IllegalStateException("PDF file chunks could not be found in cloud storage."))
            }

            val b64Chunks = ordered.mapNotNull { it.getString("dataBase64") }
            val bytes = withContext(Dispatchers.Default) {
                CertificateChunkCodec.reassembleBase64Chunks(b64Chunks)
            }
            withContext(Dispatchers.IO) {
                cached.parentFile?.mkdirs()
                cached.writeBytes(bytes)
            }
            Result.success(cached)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, "siteReferenceFileChunks/${doc.id}"))
        }
    }

    suspend fun deleteDocument(doc: SiteReferenceDocument): Result<Unit> {
        return try {
            val chunkSnap = chunksCol
                .whereEqualTo("workspaceId", doc.workspaceId)
                .whereEqualTo("documentId", doc.id)
                .get()
                .await()
            chunkSnap.documents.forEach { d ->
                runCatching { d.reference.delete().await() }
            }
            docsCol.document(doc.id).delete().await()
            notifRepo.deleteByRecordId(doc.workspaceId, doc.id)
            runCatching { cacheFileFor(doc.id, doc.fileRevisionId).delete() }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "siteReferenceDocuments/${doc.id}"))
        }
    }

    private fun cacheFileFor(docId: String, revisionId: String): File =
        File(cacheDir, "${docId}_${revisionId}.pdf")

    private fun parseDoc(snap: DocumentSnapshot): SiteReferenceDocument? {
        if (!snap.exists()) return null
        return SiteReferenceDocument(
            id = snap.id,
            workspaceId = snap.getString("workspaceId").orEmpty(),
            userId = snap.getString("userId").orEmpty(),
            uploadedBy = snap.getString("uploadedBy").orEmpty(),
            category = snap.getString("category").orEmpty(),
            title = snap.getString("title").orEmpty(),
            documentNumber = snap.getString("documentNumber").orEmpty(),
            revisionNumber = snap.getString("revisionNumber").orEmpty(),
            activityOrArea = snap.getString("activityOrArea").orEmpty(),
            effectiveDateIso = snap.getString("effectiveDateIso").orEmpty(),
            notes = snap.getString("notes").orEmpty(),
            fileName = snap.getString("fileName").orEmpty(),
            mimeType = snap.getString("mimeType") ?: "application/pdf",
            fileSizeBytes = (snap.get("fileSizeBytes") as? Number)?.toInt() ?: 0,
            chunkCount = (snap.get("chunkCount") as? Number)?.toInt() ?: 1,
            fileRevisionId = snap.getString("fileRevisionId").orEmpty(),
            createdAt = snap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
