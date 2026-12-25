package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.certificates.CertificateCategorySummary
import com.example.data.certificates.CertificateDashboardSummary
import com.example.data.certificates.CertificateDocument
import com.example.data.certificates.CertificateFileValidator
import com.example.data.certificates.CertificateModuleType
import com.example.data.certificates.CertificateRepository
import com.example.data.certificates.CertificateStatusEvaluator
import com.example.data.certificates.PredefinedCertificateCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CertificateViewModel(
    application: Application,
    private val workspaceId: String,
    private val currentUid: String,
    private val uploadedByName: String
) : AndroidViewModel(application) {

    private val repo = CertificateRepository(application)

    val allCertificates: StateFlow<List<CertificateDocument>> = repo.observeCertificates(workspaceId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dashboardSummary: StateFlow<CertificateDashboardSummary> = allCertificates
        .map { CertificateStatusEvaluator.buildDashboardSummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CertificateDashboardSummary())

    val tpiSummaries: StateFlow<List<CertificateCategorySummary>> = allCertificates
        .map { CertificateStatusEvaluator.buildCategorySummaries(CertificateModuleType.TPI, it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CertificateStatusEvaluator.buildCategorySummaries(CertificateModuleType.TPI, emptyList())
        )

    val ppeSummaries: StateFlow<List<CertificateCategorySummary>> = allCertificates
        .map { CertificateStatusEvaluator.buildCategorySummaries(CertificateModuleType.PPE, it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CertificateStatusEvaluator.buildCategorySummaries(CertificateModuleType.PPE, emptyList())
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun uploadFromUri(
        uri: Uri,
        category: PredefinedCertificateCategory,
        documentNameOverride: String,
        contractorName: String,
        expiryDateIso: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val context = getApplication<Application>()
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = context.contentResolver.getType(uri)
                    var displayName: String? = null
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) displayName = c.getString(0)
                    }
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Unable to read selected file.")
                    Triple(displayName, mime, bytes)
                }
            }
            val (rawName, rawMime, rawBytes) = readResult.getOrElse { err ->
                _isBusy.value = false
                _message.value = err.message ?: "Failed to read file."
                return@launch
            }
            val validated = CertificateFileValidator.validate(rawName, rawMime, rawBytes).getOrElse { err ->
                _isBusy.value = false
                _message.value = err.message ?: "Invalid file."
                return@launch
            }
            val res = repo.uploadCertificate(
                workspaceId = workspaceId,
                userId = currentUid,
                uploadedBy = uploadedByName,
                category = category,
                documentNameOverride = documentNameOverride,
                contractorName = contractorName,
                expiryDateIso = expiryDateIso,
                validatedFile = validated
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = "${category.name} certificate uploaded."
                    onDone()
                },
                onFailure = { _message.value = it.message ?: "Upload failed." }
            )
        }
    }

    fun updateMetadata(
        cert: CertificateDocument,
        documentName: String,
        contractorName: String,
        expiryDateIso: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.updateCertificateMetadata(cert, currentUid, uploadedByName, documentName, contractorName, expiryDateIso)
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _message.value = "Certificate updated."
                    onDone()
                },
                onFailure = { _message.value = it.message ?: "Update failed." }
            )
        }
    }

    fun deleteCertificate(cert: CertificateDocument) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.deleteCertificate(cert)
            _isBusy.value = false
            _message.value = res.fold(
                onSuccess = { "Certificate deleted." },
                onFailure = { it.message ?: "Delete failed." }
            )
        }
    }

    fun openCertificateFile(cert: CertificateDocument, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.fetchCertificateFile(cert)
            _isBusy.value = false
            res.fold(
                onSuccess = { onReady(it) },
                onFailure = { _message.value = it.message ?: "Could not download certificate." }
            )
        }
    }
}
