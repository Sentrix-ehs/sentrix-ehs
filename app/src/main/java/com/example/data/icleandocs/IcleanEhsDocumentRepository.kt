package com.example.data.icleandocs

import android.content.Context
import com.example.data.certificates.CertificateChunkCodec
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
import java.util.Locale
import java.util.UUID

class IcleanEhsDocumentRepository(private val appContext: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(appContext)
    private val docsCol = db.collection("icleanEhsDocuments")
    private val chunksCol = db.collection("icleanEhsDocumentChunks")
    private val categoriesCol = db.collection("icleanEhsCategories")
    private val notifRepo = WorkspaceNotificationRepository(appContext)
    private val cacheDir = File(appContext.cacheDir, "iclean_ehs_docs").apply { mkdirs() }

    fun observeDocuments(workspaceId: String): Flow<List<IcleanEhsDocument>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = docsCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "icleanEhsDocuments")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseDoc(it) }.orEmpty()
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeCategories(workspaceId: String): Flow<List<IcleanEhsCategory>> = callbackFlow {
        if (workspaceId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = categoriesCol.whereEqualTo("workspaceId", workspaceId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "icleanEhsCategories")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { parseCategory(it) }.orEmpty()
                .sortedBy { it.name.lowercase(Locale.US) }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun createCategory(
        workspaceId: String,
        userId: String,
        createdByName: String,
        name: String
    ): Result<IcleanEhsCategory> {
        return try {
            val cleanName = name.trim().take(60)
            if (cleanName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter a category name."))
            }
            val catId = "icat_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val cleanCreator = createdByName.trim().ifBlank { "Team Member" }.take(150)
            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "createdByName" to cleanCreator,
                "name" to cleanName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            categoriesCol.document(catId).set(payload).await()
            Result.success(
                IcleanEhsCategory(
                    id = catId,
                    workspaceId = workspaceId,
                    userId = userId,
                    createdByName = cleanCreator,
                    name = cleanName
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "icleanEhsCategories"))
        }
    }

    suspend fun renameCategory(
        category: IcleanEhsCategory,
        newName: String
    ): Result<String> {
        return try {
            val cleanName = newName.trim().take(60)
            if (cleanName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Category name cannot be empty."))
            }
            categoriesCol.document(category.id).update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(cleanName)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "icleanEhsCategories/${category.id}"))
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        return try {
            categoriesCol.document(categoryId).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "icleanEhsCategories/$categoryId"))
        }
    }

    suspend fun renameDocument(
        doc: IcleanEhsDocument,
        newTitle: String,
        newCategory: String,
        newNotes: String,
        newTags: List<String> = doc.tags
    ): Result<Unit> {
        return try {
            val cleanTitle = newTitle.trim().take(200)
            if (cleanTitle.isEmpty()) {
                return Result.failure(IllegalArgumentException("Document title cannot be empty."))
            }
            val cleanCategory = newCategory.trim()
                .ifBlank { IcleanDocCategory.GENERAL_EHS.storageValue }
                .take(60)
            val cleanNotes = newNotes.trim().take(600)
            val cleanTags = IcleanDocTagCatalog.normalizeTags(newTags)
            docsCol.document(doc.id).update(
                mapOf(
                    "title" to cleanTitle,
                    "category" to cleanCategory,
                    "notes" to cleanNotes,
                    "tags" to cleanTags,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "icleanEhsDocuments/${doc.id}"))
        }
    }

    suspend fun uploadDocument(
        workspaceId: String,
        userId: String,
        uploadedByName: String,
        title: String,
        category: String,
        notes: String,
        tags: List<String> = emptyList(),
        validatedFile: ValidatedIcleanFile,
        onChunkProgress: (uploaded: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<String> {
        return try {
            val docId = "idoc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val revisionId = UUID.randomUUID().toString().replace("-", "").take(16)
            val base64Chunks = withContext(Dispatchers.Default) {
                CertificateChunkCodec.splitIntoBase64Chunks(validatedFile.bytes)
            }
            if (base64Chunks.isEmpty() || base64Chunks.size > 20) {
                return Result.failure(
                    IllegalArgumentException("File exceeds chunked storage capacity (max 8 MB / 20 chunks).")
                )
            }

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
                onChunkProgress(idx + 1, base64Chunks.size)
            }

            val cleanTitle = title.trim()
                .ifBlank { validatedFile.fileName.substringBeforeLast('.', validatedFile.fileName) }
                .take(200)
            val cleanUploader = uploadedByName.trim().ifBlank { "Team Member" }.take(150)
            val cleanCategory = category.trim()
                .ifBlank { IcleanDocCategory.GENERAL_EHS.storageValue }
                .take(60)
            val categoryLabel = IcleanDocCategory.displayLabelFor(cleanCategory)
            val cleanTags = IcleanDocTagCatalog.normalizeTags(tags)

            val payload = hashMapOf<String, Any>(
                "workspaceId" to workspaceId,
                "userId" to userId,
                "uploadedByName" to cleanUploader,
                "title" to cleanTitle,
                "category" to cleanCategory,
                "notes" to notes.trim().take(600),
                "tags" to cleanTags,
                "fileName" to validatedFile.fileName.take(220),
                "fileType" to validatedFile.fileType.storageValue,
                "fileExtension" to validatedFile.fileExtension,
                "mimeType" to validatedFile.mimeType,
                "fileSizeBytes" to validatedFile.bytes.size,
                "chunkCount" to base64Chunks.size,
                "fileRevisionId" to revisionId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docsCol.document(docId).set(payload).await()

            withContext(Dispatchers.IO) {
                cacheFileFor(docId, revisionId, validatedFile.fileExtension).writeBytes(validatedFile.bytes)
            }

            notifRepo.broadcast(
                workspaceId = workspaceId,
                actorUid = userId,
                actorName = cleanUploader,
                moduleKey = NotificationModuleKey.ICLEAN_DOCS,
                actionType = NotificationActionType.UPLOADED,
                recordId = docId,
                recordTitle = "${validatedFile.fileType.shortBadge} · $cleanTitle",
                summaryText = "Shared ${validatedFile.fileType.displayLabel} file in ICLEAN EHS DOCUMENTS ($categoryLabel)"
            )
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "icleanEhsDocuments"))
        }
    }

    suspend fun fetchDocumentFile(doc: IcleanEhsDocument): Result<File> {
        return try {
            val ext = doc.fileExtension.ifBlank { "pdf" }
            val cached = cacheFileFor(doc.id, doc.fileRevisionId, ext)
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
                .sortedBy { ((it.get("chunkIndex") as? Number)?.toInt()) ?: 0 }

            if (ordered.isEmpty()) {
                return Result.failure(IllegalStateException("Document file chunks could not be found in cloud storage."))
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
            Result.failure(handleFirestoreError(e, OperationType.GET, "icleanEhsDocumentChunks/${doc.id}"))
        }
    }

    suspend fun deleteDocument(doc: IcleanEhsDocument): Result<Unit> {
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
            runCatching { cacheFileFor(doc.id, doc.fileRevisionId, doc.fileExtension.ifBlank { "pdf" }).delete() }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "icleanEhsDocuments/${doc.id}"))
        }
    }

    private fun cacheFileFor(docId: String, revisionId: String, extension: String): File =
        File(cacheDir, "${docId}_${revisionId}.${extension.lowercase()}")

    private fun parseDoc(snap: DocumentSnapshot): IcleanEhsDocument? {
        if (!snap.exists()) return null
        val parsedTags = (snap.get("tags") as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .orEmpty()
        return IcleanEhsDocument(
            id = snap.id,
            workspaceId = snap.getString("workspaceId").orEmpty(),
            userId = snap.getString("userId").orEmpty(),
            uploadedByName = snap.getString("uploadedByName").orEmpty(),
            title = snap.getString("title").orEmpty(),
            category = snap.getString("category") ?: IcleanDocCategory.GENERAL_EHS.storageValue,
            notes = snap.getString("notes").orEmpty(),
            tags = IcleanDocTagCatalog.normalizeTags(parsedTags),
            fileName = snap.getString("fileName").orEmpty(),
            fileType = snap.getString("fileType") ?: IcleanDocFileType.PDF.storageValue,
            fileExtension = snap.getString("fileExtension") ?: "pdf",
            mimeType = snap.getString("mimeType") ?: "application/pdf",
            fileSizeBytes = (snap.get("fileSizeBytes") as? Number)?.toInt() ?: 0,
            chunkCount = (snap.get("chunkCount") as? Number)?.toInt() ?: 1,
            fileRevisionId = snap.getString("fileRevisionId").orEmpty(),
            createdAt = snap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseCategory(snap: DocumentSnapshot): IcleanEhsCategory? {
        if (!snap.exists()) return null
        val name = snap.getString("name")?.trim().orEmpty()
        if (name.isEmpty()) return null
        return IcleanEhsCategory(
            id = snap.id,
            workspaceId = snap.getString("workspaceId").orEmpty(),
            userId = snap.getString("userId").orEmpty(),
            createdByName = snap.getString("createdByName").orEmpty(),
            name = name,
            createdAt = snap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
