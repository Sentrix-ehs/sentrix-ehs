package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.export.DocumentSaveHelper
import com.example.data.incidents.CapaDetails
import com.example.data.incidents.CapaRecord
import com.example.data.incidents.FirstAidOutcome
import com.example.data.incidents.FirstAidRecord
import com.example.data.incidents.FirestoreIncidentRepository
import com.example.data.incidents.IncidentExporter
import com.example.data.incidents.IncidentSeverity
import com.example.data.incidents.IncidentStatus
import com.example.data.incidents.NearMissDetails
import com.example.data.incidents.NearMissRecord
import com.example.data.media.EncodedPhoto
import com.example.data.model.EhsPhoto
import com.example.data.model.SiteProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IncidentSafetyViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val submittedByName: String,
    private val siteProfileProvider: () -> SiteProfile?
) : AndroidViewModel(application) {

    private val repo = FirestoreIncidentRepository(application)

    val nearMisses: StateFlow<List<NearMissRecord>> = repo.observeNearMisses(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val capas: StateFlow<List<CapaRecord>> = repo.observeCapas(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val firstAids: StateFlow<List<FirstAidRecord>> = repo.observeFirstAids(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    suspend fun loadPhotos(ids: List<String>): Map<String, EhsPhoto> = repo.getPhotosByIds(ids)

    fun saveNearMiss(
        existing: NearMissRecord?,
        customSerial: String,
        date: String,
        time: String,
        title: String,
        location: String,
        department: String,
        reportedBy: String,
        severity: IncidentSeverity,
        status: IncidentStatus,
        description: String,
        details: NearMissDetails,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (nearMisses.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val res = repo.saveNearMiss(
                existing, workspaceId, currentUid, submittedByName, nextSerial,
                customSerial, date, time, title, location, department, reportedBy,
                severity, status, description, details
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = if (existing == null) "Near Miss logged." else "Near Miss updated."
                    onSaved()
                },
                onFailure = { _message.value = it.message ?: "Failed to save Near Miss." }
            )
        }
    }

    fun saveCapa(
        existing: CapaRecord?,
        customSerial: String,
        linkedSourceType: String,
        linkedSourceId: String,
        linkedSourceSerial: String,
        title: String,
        dateRaised: String,
        location: String,
        severity: IncidentSeverity,
        status: IncidentStatus,
        problemStatement: String,
        details: CapaDetails,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (capas.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val res = repo.saveCapa(
                existing, workspaceId, currentUid, submittedByName, nextSerial,
                customSerial, linkedSourceType, linkedSourceId, linkedSourceSerial,
                title, dateRaised, location, severity, status, problemStatement, details
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = if (existing == null) "CAPA created." else "CAPA updated."
                    onSaved()
                },
                onFailure = { _message.value = it.message ?: "Failed to save CAPA." }
            )
        }
    }

    fun saveFirstAid(
        existing: FirstAidRecord?,
        customSerial: String,
        date: String,
        time: String,
        location: String,
        injuredPersonName: String,
        companyTeam: String,
        workerRole: String,
        injuryType: String,
        bodyPart: String,
        incidentDescription: String,
        treatmentGiven: String,
        firstAiderName: String,
        referralOutcome: FirstAidOutcome,
        returnToWorkStatus: String,
        followUpNotes: String,
        keptBeforeIds: List<String>,
        newBeforePhotos: List<EncodedPhoto>,
        keptAfterIds: List<String>,
        newAfterPhotos: List<EncodedPhoto>,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (firstAids.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val res = repo.saveFirstAid(
                existing, workspaceId, currentUid, submittedByName, nextSerial,
                customSerial, date, time, location, injuredPersonName, companyTeam, workerRole,
                injuryType, bodyPart, incidentDescription, treatmentGiven, firstAiderName,
                referralOutcome, returnToWorkStatus, followUpNotes,
                keptBeforeIds, newBeforePhotos, keptAfterIds, newAfterPhotos
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = if (existing == null) "First Aid case recorded." else "First Aid case updated."
                    onSaved()
                },
                onFailure = { _message.value = it.message ?: "Failed to save First Aid case." }
            )
        }
    }

    fun deleteNearMiss(id: String) = viewModelScope.launch {
        _isBusy.value = true
        val res = repo.deleteNearMiss(id, workspaceId)
        _isBusy.value = false
        _message.value = res.fold(onSuccess = { "Near Miss deleted." }, onFailure = { it.message ?: "Delete failed." })
    }

    fun deleteCapa(id: String) = viewModelScope.launch {
        _isBusy.value = true
        val res = repo.deleteCapa(id, workspaceId)
        _isBusy.value = false
        _message.value = res.fold(onSuccess = { "CAPA deleted." }, onFailure = { it.message ?: "Delete failed." })
    }

    fun deleteFirstAid(id: String) = viewModelScope.launch {
        _isBusy.value = true
        val res = repo.deleteFirstAid(id, workspaceId)
        _isBusy.value = false
        _message.value = res.fold(onSuccess = { "First Aid case deleted." }, onFailure = { it.message ?: "Delete failed." })
    }

    fun exportNearMissXlsx(uri: Uri) = viewModelScope.launch {
        _isBusy.value = true
        val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
            IncidentExporter.writeNearMissXlsx(nearMisses.value, siteProfileProvider(), out)
        }
        _isBusy.value = false
        _message.value = res.fold(onSuccess = { "Near Miss Excel saved to device." }, onFailure = { it.message ?: "Export failed." })
    }

    fun shareNearMissXlsx(context: android.content.Context, fileName: String) = viewModelScope.launch {
        _isBusy.value = true
        val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
            IncidentExporter.writeNearMissXlsx(nearMisses.value, siteProfileProvider(), out)
        }
        _isBusy.value = false
        res.onSuccess { file ->
            DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share Near Miss Excel")
                .onSuccess { _message.value = "Ready to share $fileName" }
                .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
        }.onFailure { _message.value = it.message ?: "Export failed." }
    }

    fun exportCapaXlsx(uri: Uri) = viewModelScope.launch {
        _isBusy.value = true
        val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
            IncidentExporter.writeCapaXlsx(capas.value, siteProfileProvider(), out)
        }
        _isBusy.value = false
        _message.value = res.fold(onSuccess = { "CAPA Excel saved to device." }, onFailure = { it.message ?: "Export failed." })
    }

    fun shareCapaXlsx(context: android.content.Context, fileName: String) = viewModelScope.launch {
        _isBusy.value = true
        val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
            IncidentExporter.writeCapaXlsx(capas.value, siteProfileProvider(), out)
        }
        _isBusy.value = false
        res.onSuccess { file ->
            DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share CAPA Excel")
                .onSuccess { _message.value = "Ready to share $fileName" }
                .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
        }.onFailure { _message.value = it.message ?: "Export failed." }
    }

    fun exportFirstAidXlsx(uri: Uri) = viewModelScope.launch {
        _isBusy.value = true
        val list = firstAids.value
        val allIds = list.flatMap { it.beforePhotoIds + it.afterPhotoIds }.distinct()
        val photos = repo.getPhotosByIds(allIds)
        var stats: com.example.data.excel.ExportPhotoStats? = null
        val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
            stats = IncidentExporter.writeFirstAidXlsx(list, photos, siteProfileProvider(), out)
        }
        _isBusy.value = false
        _message.value = res.fold(
            onSuccess = { stats?.formatSummary("First Aid Excel", "saved") ?: "First Aid Excel saved to device." },
            onFailure = { it.message ?: "Export failed." }
        )
    }

    fun shareFirstAidXlsx(context: android.content.Context, fileName: String) = viewModelScope.launch {
        _isBusy.value = true
        val list = firstAids.value
        val allIds = list.flatMap { it.beforePhotoIds + it.afterPhotoIds }.distinct()
        val photos = repo.getPhotosByIds(allIds)
        var stats: com.example.data.excel.ExportPhotoStats? = null
        val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
            stats = IncidentExporter.writeFirstAidXlsx(list, photos, siteProfileProvider(), out)
        }
        _isBusy.value = false
        res.onSuccess { file ->
            DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share First Aid Excel")
                .onSuccess { _message.value = stats?.formatSummary("First Aid Excel", "ready to share") ?: "Ready to share $fileName" }
                .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
        }.onFailure { _message.value = it.message ?: "Export failed." }
    }

    fun exportFirstAidPdf(uri: Uri, subset: List<FirstAidRecord>? = null) = viewModelScope.launch {
        _isBusy.value = true
        val target = subset ?: firstAids.value
        val allIds = target.flatMap { it.beforePhotoIds + it.afterPhotoIds }.distinct()
        val photos = repo.getPhotosByIds(allIds)
        var stats: com.example.data.excel.ExportPhotoStats? = null
        val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
            stats = IncidentExporter.writeFirstAidPdf(target, photos, siteProfileProvider(), out)
        }
        _isBusy.value = false
        _message.value = res.fold(
            onSuccess = { stats?.formatSummary("First Aid PDF", "saved") ?: "First Aid PDF saved to device." },
            onFailure = { it.message ?: "Export failed." }
        )
    }

    fun shareFirstAidPdf(context: android.content.Context, fileName: String, subset: List<FirstAidRecord>? = null) = viewModelScope.launch {
        _isBusy.value = true
        val target = subset ?: firstAids.value
        val allIds = target.flatMap { it.beforePhotoIds + it.afterPhotoIds }.distinct()
        val photos = repo.getPhotosByIds(allIds)
        var stats: com.example.data.excel.ExportPhotoStats? = null
        val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
            stats = IncidentExporter.writeFirstAidPdf(target, photos, siteProfileProvider(), out)
        }
        _isBusy.value = false
        res.onSuccess { file ->
            DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share First Aid PDF")
                .onSuccess { _message.value = stats?.formatSummary("First Aid PDF", "ready to share") ?: "Ready to share $fileName" }
                .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
        }.onFailure { _message.value = it.message ?: "Export failed." }
    }
}
