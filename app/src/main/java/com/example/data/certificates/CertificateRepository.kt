package com.example.data.certificates

import android.content.Context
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

class CertificateRepository(private val appContext: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(appContext)
    private val docsCol = db.collection("certificateDocuments")
    private val chunksCol = db.collection("certificateFileChunks")
    private val notifRepo = WorkspaceNotificationRepository(appContext)
    private val cacheDir = File(appContext.cacheDir, "certificates").apply { mkdirs() }

    fun observeCertificates(workspaceId: String): Flow<List<CertificateDocument>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList()); close(); return@callbackFlow
        }
        val reg = docsCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "certificateDocuments")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseDoc(it) }.orEmpty()
                .sortedByDescending { it.updatedAtMillis.takeIf { ts -> ts > 0L } ?: it.createdAtMillis }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun uploadCertificate(
        workspaceId: String,
        userId: String,
        uploadedBy: String,
        category: PredefinedCertificateCategory,
        documentNameOverride: String,
        contractorName: String,
        expiryDateIso: String,
        validatedFile: ValidatedCertificateFile
    ): Result<String> {
        return try {
            val certId = "cert_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val revisionId = UUID.randomUUID().toString().replace("-", "").take(16)
            val base64Chunks = withContext(Dispatchers.Default) {
                CertificateChunkCodec.splitIntoBase64Chunks(validatedFile.bytes)
            }
            if (base64Chunks.size > 18) {
                return Result.failure(IllegalArgumentException("File too large for cloud chunked upload."))
            }

            // Write chunks first so document is immediately readable once metadata lands
            base64Chunks.forEachIndexed { idx, chunkB64 ->
                val chunkDocId = "${certId}_${revisionId}_$idx"
                val chunkPayload = hashMapOf<String, Any>(
                    "workspaceId" to workspaceId,
                    "userId" to userId,
                    "certificateId" to certId,
                    "fileRevisionId" to revisionId,
                    "chunkIndex" to idx,
                    "totalChunks" to base64Chunks.size,
                    "dataBase64" to chunkB64,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                chunksCol.document(chunkDocId).set(chunkPayload).await()
            }

            val finalDocName = documentNameOverride.trim().ifBlank { validatedFile.documentName }.take(200)
            val todayIso = EhsDateFormatter.todayIso()
            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "uploadedBy" to uploadedBy.trim().ifBlank { "Safety Officer" }.take(150),
                "moduleType" to category.moduleType.storageValue,
                "categoryId" to category.id,
                "categoryName" to category.name.take(120),
                "documentName" to finalDocName,
                "contractorName" to contractorName.trim().take(150),
                "documentType" to validatedFile.documentType.storageValue,
                "mimeType" to validatedFile.mimeType,
                "fileExtension" to validatedFile.fileExtension,
                "fileSizeBytes" to validatedFile.bytes.size,
                "chunkCount" to base64Chunks.size,
                "fileRevisionId" to revisionId,
                "uploadDateIso" to todayIso,
                "expiryDateIso" to expiryDateIso.trim().take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docsCol.document(certId).set(payload).await()

            // Prime local disk cache immediately
            withContext(Dispatchers.IO) {
                cacheFileFor(certId, revisionId, validatedFile.fileExtension).writeBytes(validatedFile.bytes)
            }

            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = uploadedBy,
                moduleKey = NotificationModuleKey.CERTIFICATE,
                actionType = NotificationActionType.UPLOADED,
                recordId = certId,
                recordTitle = "${category.moduleType.shortTitle} · ${category.name}",
                summaryText = "$finalDocName${if (expiryDateIso.isNotBlank()) " (Exp: $expiryDateIso)" else ""}"
            )
            Result.success(certId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "certificateDocuments"))
        }
    }

    suspend fun updateCertificateMetadata(
        cert: CertificateDocument,
        actorUid: String,
        actorName: String,
        documentName: String,
        contractorName: String,
        expiryDateIso: String
    ): Result<Unit> {
        return try {
            val updates = hashMapOf<String, Any>(
                "documentName" to documentName.trim().ifBlank { cert.documentName }.take(200),
                "contractorName" to contractorName.trim().take(150),
                "expiryDateIso" to expiryDateIso.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docsCol.document(cert.id).update(updates).await()
            notifRepo.broadcast(
                workspaceId = cert.workspaceId,
                actorUid = actorUid,
                actorName = actorName,
                moduleKey = NotificationModuleKey.CERTIFICATE,
                actionType = NotificationActionType.UPDATED,
                recordId = cert.id,
                recordTitle = "${cert.moduleType.shortTitle} · ${cert.categoryName}",
                summaryText = "Updated ${documentName.ifBlank { cert.documentName }}"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "certificateDocuments/${cert.id}"))
        }
    }

    suspend fun fetchCertificateFile(cert: CertificateDocument): Result<File> {
        return try {
            val cached = cacheFileFor(cert.id, cert.fileRevisionId, cert.fileExtension)
            if (cached.exists() && cached.length() > 0L) {
                return Result.success(cached)
            }
            val snap = chunksCol
                .whereEqualTo("workspaceId", cert.workspaceId)
                .whereEqualTo("certificateId", cert.id)
                .get()
                .await()

            val ordered = snap.documents
                .filter { (it.getString("fileRevisionId") ?: "") == cert.fileRevisionId }
                .sortedBy { (it.getLong("chunkIndex") ?: 0L).toInt() }

            if (ordered.isEmpty()) {
                return Result.failure(IllegalStateException("Certificate file chunks could not be found in cloud storage."))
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
            Result.failure(handleFirestoreError(e, OperationType.GET, "certificateFileChunks/${cert.id}"))
        }
    }

    suspend fun deleteCertificate(cert: CertificateDocument): Result<Unit> {
        return try {
            // Delete chunks first
            val chunkSnap = chunksCol
                .whereEqualTo("workspaceId", cert.workspaceId)
                .whereEqualTo("certificateId", cert.id)
                .get()
                .await()
            chunkSnap.documents.forEach { d ->
                runCatching { d.reference.delete().await() }
            }
            docsCol.document(cert.id).delete().await()
            notifRepo.deleteByRecordId(cert.workspaceId, cert.id)
            runCatching { cacheFileFor(cert.id, cert.fileRevisionId, cert.fileExtension).delete() }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "certificateDocuments/${cert.id}"))
        }
    }

    private fun cacheFileFor(certId: String, revId: String, ext: String): File {
        val safeExt = ext.lowercase().ifBlank { "pdf" }
        return File(cacheDir, "${certId}_${revId}.$safeExt")
    }

    private fun parseDoc(doc: DocumentSnapshot): CertificateDocument? {
        if (!doc.exists()) return null
        return runCatching {
            CertificateDocument(
                id = doc.id,
                workspaceId = doc.getString("workspaceId").orEmpty(),
                userId = doc.getString("userId").orEmpty(),
                uploadedBy = doc.getString("uploadedBy").orEmpty(),
                moduleType = CertificateModuleType.fromStorage(doc.getString("moduleType")),
                categoryId = doc.getString("categoryId").orEmpty(),
                categoryName = doc.getString("categoryName").orEmpty(),
                documentName = doc.getString("documentName").orEmpty(),
                contractorName = doc.getString("contractorName").orEmpty(),
                documentType = CertificateDocumentType.fromStorage(doc.getString("documentType")),
                mimeType = doc.getString("mimeType") ?: "application/pdf",
                fileExtension = doc.getString("fileExtension") ?: "pdf",
                fileSizeBytes = (doc.getLong("fileSizeBytes") ?: 0L).toInt(),
                chunkCount = (doc.getLong("chunkCount") ?: 1L).toInt(),
                fileRevisionId = doc.getString("fileRevisionId").orEmpty(),
                uploadDateIso = doc.getString("uploadDateIso").orEmpty(),
                expiryDateIso = doc.getString("expiryDateIso").orEmpty(),
                createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L,
                updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            )
        }.getOrNull()
    }
}
