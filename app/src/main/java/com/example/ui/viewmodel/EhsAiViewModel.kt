package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiDraftMode
import com.example.data.ai.AiReportSnapshot
import com.example.data.ai.AiSafetyAnalysis
import com.example.data.ai.EhsAiAssistant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "EhsAiViewModel"

sealed interface AiPhotoUiState {
    data object Idle : AiPhotoUiState
    data object Analyzing : AiPhotoUiState
    data class Success(val analysis: AiSafetyAnalysis) : AiPhotoUiState
    data class Error(val message: String) : AiPhotoUiState
}

sealed interface AiDraftUiState {
    data object Idle : AiDraftUiState
    data object Loading : AiDraftUiState
    data class Streaming(val mode: AiDraftMode, val text: String) : AiDraftUiState
    data class Success(val mode: AiDraftMode, val text: String) : AiDraftUiState
    data class Error(val message: String) : AiDraftUiState
}

class EhsAiViewModel : ViewModel() {

    private val _photoState = MutableStateFlow<AiPhotoUiState>(AiPhotoUiState.Idle)
    val photoState: StateFlow<AiPhotoUiState> = _photoState.asStateFlow()

    private val _draftState = MutableStateFlow<AiDraftUiState>(AiDraftUiState.Idle)
    val draftState: StateFlow<AiDraftUiState> = _draftState.asStateFlow()

    private var draftJob: Job? = null

    fun analyzePhoto(bitmap: Bitmap, locationHint: String = "", extraContext: String = "") {
        viewModelScope.launch {
            _photoState.value = AiPhotoUiState.Analyzing
            try {
                val result = EhsAiAssistant.analyzeSafetyPhoto(
                    bitmap = bitmap,
                    locationHint = locationHint,
                    extraContext = extraContext
                )
                result.fold(
                    onSuccess = { analysis -> _photoState.value = AiPhotoUiState.Success(analysis) },
                    onFailure = { err ->
                        Log.e(TAG, "Photo analysis error", err)
                        _photoState.value = AiPhotoUiState.Error(
                            err.localizedMessage ?: "AI photo analysis failed. Please retry."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected photo analysis error", e)
                _photoState.value = AiPhotoUiState.Error(
                    e.localizedMessage ?: "AI photo analysis failed. Please retry."
                )
            }
        }
    }

    fun resetPhotoState() {
        _photoState.value = AiPhotoUiState.Idle
    }

    fun generateReportDraft(mode: AiDraftMode, snapshot: AiReportSnapshot, customFocus: String = "") {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            _draftState.value = AiDraftUiState.Loading
            try {
                var latest = ""
                EhsAiAssistant.streamReportDraft(mode, snapshot, customFocus).collect { partial ->
                    latest = partial
                    _draftState.value = AiDraftUiState.Streaming(mode, partial)
                }
                if (latest.isNotBlank()) {
                    _draftState.value = AiDraftUiState.Success(mode, latest)
                } else {
                    _draftState.value = AiDraftUiState.Error("AI returned an empty draft. Please retry.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Report draft timed out", e)
                _draftState.value = AiDraftUiState.Error("Report generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Report draft failed", e)
                _draftState.value = AiDraftUiState.Error(
                    e.localizedMessage ?: "Could not generate AI report draft."
                )
            }
        }
    }

    fun resetDraftState() {
        draftJob?.cancel()
        _draftState.value = AiDraftUiState.Idle
    }
}
