package com.example.ui.updates

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.updates.AppReleaseConfig
import com.example.data.updates.AppReleaseRepository
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUpdateUiState(
    val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val liveRelease: AppReleaseConfig? = null,
    val playUpdateAvailable: Boolean = false,
    val playUpdateVersionCode: Int? = null,
    val playUpdateDownloaded: Boolean = false,
    val isChecking: Boolean = false,
    val isPublishing: Boolean = false,
    val bannerDismissedForVersionCode: Int? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val defaultPlayStoreUrl: String
        get() = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"

    val isBroadcastUpdateAvailable: Boolean
        get() = liveRelease != null && liveRelease.latestVersionCode > installedVersionCode

    val isAnyUpdateAvailable: Boolean
        get() = isBroadcastUpdateAvailable || playUpdateAvailable || playUpdateDownloaded

    val isMandatoryUpdate: Boolean
        get() {
            val rel = liveRelease ?: return false
            val belowMinimum = installedVersionCode < rel.minSupportedVersionCode
            val forcedNewer = rel.forceUpdate && rel.latestVersionCode > installedVersionCode
            return belowMinimum || forcedNewer
        }

    val latestKnownVersionLabel: String
        get() {
            val rel = liveRelease
            return when {
                rel != null && rel.latestVersionCode > installedVersionCode ->
                    "v${rel.latestVersionName} (Build ${rel.latestVersionCode})"
                playUpdateAvailable && playUpdateVersionCode != null ->
                    "Play Store Build $playUpdateVersionCode"
                rel != null ->
                    "v${rel.latestVersionName} (Build ${rel.latestVersionCode})"
                else -> "v$installedVersionName (Build $installedVersionCode)"
            }
        }

    val effectiveUpdateUrl: String
        get() = liveRelease?.updateUrl?.trim()?.takeIf { it.startsWith("https://") }
            ?: defaultPlayStoreUrl

    val shouldShowSoftBanner: Boolean
        get() {
            if (playUpdateDownloaded) return true
            if (!isAnyUpdateAvailable) return false
            val latestCode = maxOf(
                liveRelease?.latestVersionCode ?: 0,
                playUpdateVersionCode ?: 0
            )
            return bannerDismissedForVersionCode != latestCode
        }
}

class AppUpdateViewModel(
    application: Application,
    private val publisherEmail: String
) : AndroidViewModel(application) {

    private val repository = AppReleaseRepository(application)
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(application)

    private var cachedPlayUpdateInfo: AppUpdateInfo? = null

    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            _uiState.update {
                it.copy(
                    playUpdateDownloaded = true,
                    statusMessage = "Update downloaded. Tap Restart to finish installing."
                )
            }
        }
    }

    init {
        runCatching { appUpdateManager.registerListener(installStateListener) }
        observeLiveReleaseBroadcast()
        checkForUpdates(userInitiated = false)
    }

    private fun observeLiveReleaseBroadcast() {
        viewModelScope.launch {
            repository.observeCurrentRelease().collect { release ->
                _uiState.update { current ->
                    val resetDismiss = release != null &&
                        release.latestVersionCode != current.liveRelease?.latestVersionCode
                    current.copy(
                        liveRelease = release,
                        bannerDismissedForVersionCode = if (resetDismiss) null else current.bannerDismissedForVersionCode
                    )
                }
            }
        }
    }

    fun checkForUpdates(userInitiated: Boolean = true) {
        _uiState.update {
            it.copy(
                isChecking = true,
                statusMessage = if (userInitiated) "Checking for latest release..." else it.statusMessage,
                errorMessage = null
            )
        }

        // 1. Check live Firestore release broadcast
        viewModelScope.launch {
            val remoteResult = repository.fetchCurrentReleaseOnce()
            remoteResult.onSuccess { remote ->
                _uiState.update { current ->
                    val status = when {
                        !userInitiated -> current.statusMessage
                        remote != null && remote.latestVersionCode > current.installedVersionCode ->
                            "New release v${remote.latestVersionName} (Build ${remote.latestVersionCode}) is live!"
                        current.playUpdateAvailable -> "Google Play Store update is ready."
                        else -> "You are running the latest version (v${current.installedVersionName}, Build ${current.installedVersionCode})."
                    }
                    current.copy(
                        liveRelease = remote ?: current.liveRelease,
                        isChecking = false,
                        statusMessage = status
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isChecking = false) }
            }
        }

        // 2. Check Google Play In-App Updates (graceful no-op on sideloaded / emulator builds)
        runCatching {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    val availability = info.updateAvailability()
                    val downloaded = info.installStatus() == InstallStatus.DOWNLOADED
                    val available = availability == UpdateAvailability.UPDATE_AVAILABLE &&
                        (info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) ||
                            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE))

                    cachedPlayUpdateInfo = if (available) info else null
                    _uiState.update { current ->
                        current.copy(
                            playUpdateAvailable = available,
                            playUpdateVersionCode = if (available) info.availableVersionCode() else null,
                            playUpdateDownloaded = downloaded,
                            isChecking = false,
                            statusMessage = when {
                                downloaded -> "Play Store update downloaded. Tap Restart to apply."
                                available && userInitiated -> "Google Play update (Build ${info.availableVersionCode()}) is ready!"
                                else -> current.statusMessage
                            }
                        )
                    }
                }
                .addOnFailureListener { err ->
                    // Expected on sideloaded APKs / emulators without Play ownership
                    Log.d(TAG, "Play In-App Update check skipped: ${err.message}")
                    _uiState.update { it.copy(isChecking = false) }
                }
        }.onFailure {
            _uiState.update { it.copy(isChecking = false) }
        }
    }

    /**
     * Triggers the best Play-compliant update experience:
     * 1) If a Flexible Play update is already downloaded, installs it immediately.
     * 2) If Google Play In-App Update is available on this device, launches native Play Update flow.
     * 3) Otherwise, opens the Google Play Store listing or configured HTTPS release page.
     */
    fun triggerUpdate(
        context: Context,
        launcher: ActivityResultLauncher<IntentSenderRequest>?
    ) {
        val state = _uiState.value
        if (state.playUpdateDownloaded) {
            completeFlexibleUpdate()
            return
        }

        val playInfo = cachedPlayUpdateInfo
        if (playInfo != null && launcher != null) {
            val preferredType = if (state.isMandatoryUpdate && playInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                AppUpdateType.IMMEDIATE
            } else if (playInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                AppUpdateType.FLEXIBLE
            } else {
                AppUpdateType.IMMEDIATE
            }

            val launched = runCatching {
                appUpdateManager.startUpdateFlowForResult(
                    playInfo,
                    launcher,
                    AppUpdateOptions.newBuilder(preferredType).build()
                )
            }.getOrDefault(false)

            if (launched) {
                _uiState.update {
                    it.copy(statusMessage = "Google Play update flow started.")
                }
                return
            }
        }

        openUpdateUrl(context)
    }

    fun completeFlexibleUpdate() {
        runCatching {
            appUpdateManager.completeUpdate()
        }.onFailure { err ->
            _uiState.update { it.copy(errorMessage = "Could not complete update: ${err.message}") }
        }
    }

    fun openUpdateUrl(context: Context) {
        val targetUrl = _uiState.value.effectiveUpdateUrl
        val isPlayDefault = targetUrl == _uiState.value.defaultPlayStoreUrl

        val opened = if (isPlayDefault) {
            // Try Play Store app directly first, then fallback to HTTPS browser link
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=${BuildConfig.APPLICATION_ID}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(marketIntent) }.isSuccess ||
                openHttpsUrl(context, targetUrl)
        } else {
            openHttpsUrl(context, targetUrl)
        }

        if (!opened) {
            _uiState.update {
                it.copy(errorMessage = "No app found to open the update link ($targetUrl).")
            }
        }
    }

    private fun openHttpsUrl(context: Context, url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent) }.isSuccess
    }

    fun dismissSoftBanner() {
        val latestCode = maxOf(
            _uiState.value.liveRelease?.latestVersionCode ?: 0,
            _uiState.value.playUpdateVersionCode ?: 0
        )
        _uiState.update { it.copy(bannerDismissedForVersionCode = latestCode) }
    }

    fun publishReleaseBroadcast(
        latestVersionCode: Int,
        latestVersionName: String,
        minSupportedVersionCode: Int,
        releaseTitle: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPublishing = true, statusMessage = null, errorMessage = null) }
            val result = repository.publishRelease(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                minSupportedVersionCode = minSupportedVersionCode,
                releaseTitle = releaseTitle,
                releaseNotes = releaseNotes,
                updateUrl = updateUrl,
                forceUpdate = forceUpdate,
                publishedByEmail = publisherEmail
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isPublishing = false,
                        statusMessage = "Live update v$latestVersionName (Build $latestVersionCode) broadcast to all site devices!"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPublishing = false,
                        errorMessage = err.message ?: "Unable to publish live update broadcast."
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { appUpdateManager.unregisterListener(installStateListener) }
    }

    class Factory(
        private val application: Application,
        private val publisherEmail: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppUpdateViewModel(application, publisherEmail) as T
        }
    }

    companion object {
        private const val TAG = "AppUpdateViewModel"
    }
}
