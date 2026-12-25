package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.dailyops.DailyManpowerCalculator
import com.example.data.dailyops.DailyManpowerLog
import com.example.data.dailyops.DailyManpowerRow
import com.example.data.dailyops.DailyOperationsExporter
import com.example.data.dailyops.DailyOperationsRepository
import com.example.data.dailyops.DailyPermitCategoryPrefs
import com.example.data.dailyops.DailyPermitCustomConfig
import com.example.data.dailyops.DailyPermitLog
import com.example.data.dailyops.ManpowerOpeningBaseline
import com.example.data.export.DocumentSaveHelper
import com.example.data.model.SiteProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DailyOperationsViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val submittedByName: String,
    private val isManager: Boolean,
    val isSuperAdmin: Boolean,
    private val baselineProvider: () -> ManpowerOpeningBaseline,
    private val siteProfileProvider: () -> SiteProfile?
) : AndroidViewModel(application) {

    private val repo = DailyOperationsRepository(application)

    private val _baseline = MutableStateFlow(baselineProvider())

    val manpowerLogs: StateFlow<List<DailyManpowerLog>> = repo.observeManpowerLogs(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val chronologicalManpowerRows: StateFlow<List<DailyManpowerRow>> =
        combine(manpowerLogs, _baseline) { logs, base ->
            DailyManpowerCalculator.computeChronologicalRows(logs, base)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyPermitLogs: StateFlow<List<DailyPermitLog>> = repo.observeDailyPermitLogs(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refreshBaseline() {
        _baseline.value = baselineProvider()
    }

    fun clearMessage() {
        _message.value = null
    }

    fun loadPermitCategoryTemplate(): DailyPermitCustomConfig {
        val saved = DailyPermitCategoryPrefs.loadTemplate(getApplication(), workspaceId)
        if (saved.hasCustomizations) return saved
        val latestFromCloud = dailyPermitLogs.value
            .firstOrNull { it.customCategoriesJson.isNotBlank() }
            ?.parsedCustomConfig
        return latestFromCloud?.copy(
            extraCategories = latestFromCloud.extraCategories.map { it.copy(dayCount = 0, nightCount = 0) }
        ) ?: DailyPermitCustomConfig()
    }

    fun savePermitCategoryTemplate(config: DailyPermitCustomConfig) {
        DailyPermitCategoryPrefs.saveTemplate(getApplication(), workspaceId, config)
    }

    fun saveManpower(
        dateIso: String,
        dayStaff: Int,
        dayWorkers: Int,
        dayWorkingHours: Double,
        nightStaff: Int,
        nightWorkers: Int,
        nightWorkingHours: Double,
        remarks: String,
        auditReason: String = "",
        onSaved: () -> Unit
    ) {
        if (!isSuperAdmin) {
            _message.value = "Only Super Admin can update Daily Manpower & Permit Summary."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.saveManpowerLog(
                workspaceId = workspaceId,
                actorUid = currentUid,
                actorName = submittedByName,
                dateIso = dateIso,
                dayStaff = dayStaff,
                dayWorkers = dayWorkers,
                dayWorkingHours = dayWorkingHours,
                nightStaff = nightStaff,
                nightWorkers = nightWorkers,
                nightWorkingHours = nightWorkingHours,
                remarks = remarks,
                auditReason = auditReason
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = "Daily manpower saved for $dateIso."
                    onSaved()
                },
                onFailure = { _message.value = it.message ?: "Failed to save manpower log." }
            )
        }
    }

    fun deleteManpower(docId: String) {
        if (!isSuperAdmin) {
            _message.value = "Only Super Admin can delete Daily Manpower logs."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.deleteManpowerLog(docId, workspaceId)
            _isBusy.value = false
            res.fold(
                onSuccess = { _message.value = "Manpower log deleted." },
                onFailure = { _message.value = it.message ?: "Delete failed." }
            )
        }
    }

    fun saveDailyPermits(
        dateIso: String,
        customSerial: String,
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
        auditReason: String = "",
        onSaved: () -> Unit
    ) {
        if (!isSuperAdmin) {
            _message.value = "Only Super Admin can update Daily Manpower & Permit Summary."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val nextSerial = (dailyPermitLogs.value.maxOfOrNull { it.serialNumber } ?: 0) + 1
            val res = repo.saveDailyPermitLog(
                workspaceId = workspaceId,
                actorUid = currentUid,
                actorName = submittedByName,
                nextSerial = nextSerial,
                customSerial = customSerial,
                dateIso = dateIso,
                dayHotWork = dayHotWork,
                dayGeneralCold = dayGeneralCold,
                dayLifting = dayLifting,
                dayHeight = dayHeight,
                dayOtherPermits = dayOtherPermits,
                nightHotWork = nightHotWork,
                nightGeneralCold = nightGeneralCold,
                nightLifting = nightLifting,
                nightHeight = nightHeight,
                nightOtherPermits = nightOtherPermits,
                remarks = remarks,
                customCategoriesJson = customCategoriesJson,
                auditReason = auditReason
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = "Daily permit summary saved for $dateIso."
                    onSaved()
                },
                onFailure = { _message.value = it.message ?: "Failed to save permit summary." }
            )
        }
    }

    fun deleteDailyPermit(docId: String) {
        if (!isSuperAdmin) {
            _message.value = "Only Super Admin can delete Daily Permit logs."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.deleteDailyPermitLog(docId, workspaceId)
            _isBusy.value = false
            res.fold(
                onSuccess = { _message.value = "Daily permit summary deleted." },
                onFailure = { _message.value = it.message ?: "Delete failed." }
            )
        }
    }

    fun exportManpowerXlsx(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val rows = DailyManpowerCalculator.computeChronologicalRows(manpowerLogs.value, baselineProvider())
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
                DailyOperationsExporter.writeManpowerXlsx(rows, siteProfileProvider(), out)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { "Daily Manpower Excel saved to device." },
                onFailure = { it.message ?: "Export failed." }
            )
        }
    }

    fun shareManpowerXlsx(context: android.content.Context, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val rows = DailyManpowerCalculator.computeChronologicalRows(manpowerLogs.value, baselineProvider())
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
                DailyOperationsExporter.writeManpowerXlsx(rows, siteProfileProvider(), out)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share Daily Manpower Excel")
                    .onSuccess { _message.value = "Ready to share $fileName" }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "Export failed." }
        }
    }

    fun exportManpowerPdf(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val rows = DailyManpowerCalculator.computeChronologicalRows(manpowerLogs.value, baselineProvider())
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
                DailyOperationsExporter.writeManpowerPdf(rows, siteProfileProvider(), out)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { "Daily Manpower PDF saved to device." },
                onFailure = { it.message ?: "Export failed." }
            )
        }
    }

    fun shareManpowerPdf(context: android.content.Context, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val rows = DailyManpowerCalculator.computeChronologicalRows(manpowerLogs.value, baselineProvider())
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
                DailyOperationsExporter.writeManpowerPdf(rows, siteProfileProvider(), out)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share Daily Manpower PDF")
                    .onSuccess { _message.value = "Ready to share $fileName" }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "Export failed." }
        }
    }

    fun exportDailyPermitsXlsx(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
                DailyOperationsExporter.writeDailyPermitsXlsx(dailyPermitLogs.value, siteProfileProvider(), out)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { "Daily Permits Excel saved to device." },
                onFailure = { it.message ?: "Export failed." }
            )
        }
    }

    fun shareDailyPermitsXlsx(context: android.content.Context, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
                DailyOperationsExporter.writeDailyPermitsXlsx(dailyPermitLogs.value, siteProfileProvider(), out)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_XLSX, "Share Daily Permits Excel")
                    .onSuccess { _message.value = "Ready to share $fileName" }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "Export failed." }
        }
    }

    fun exportDailyPermitsPdf(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = DocumentSaveHelper.writeToUri(getApplication(), uri) { out ->
                DailyOperationsExporter.writeDailyPermitsPdf(dailyPermitLogs.value, siteProfileProvider(), out)
            }
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { "Daily Permits PDF saved to device." },
                onFailure = { it.message ?: "Export failed." }
            )
        }
    }

    fun shareDailyPermitsPdf(context: android.content.Context, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = DocumentSaveHelper.createShareableExportFile(context, fileName) { out ->
                DailyOperationsExporter.writeDailyPermitsPdf(dailyPermitLogs.value, siteProfileProvider(), out)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                DocumentSaveHelper.shareFile(context, file, DocumentSaveHelper.MIME_PDF, "Share Daily Permits PDF")
                    .onSuccess { _message.value = "Ready to share $fileName" }
                    .onFailure { _message.value = it.message ?: "Unable to open share sheet." }
            }.onFailure { _message.value = it.message ?: "Export failed." }
        }
    }
}
