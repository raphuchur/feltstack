package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppUpdateManager
import com.example.core.InstallLaunchResult
import com.example.core.ReleaseInfo
import com.example.core.UpdateCheckFrequency
import com.example.core.UpdatePreferences
import com.example.core.UpdateStatus
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.Idle,
    val frequency: UpdateCheckFrequency = UpdateCheckFrequency.DAILY,
    val githubRepo: String = "",
    val lastCheckTimestamp: Long = 0L,
    val showPromptDialog: Boolean = false,
    val showSettingsDialog: Boolean = false
)

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = UpdatePreferences(appContext)

    private val _uiState = MutableStateFlow(
        UpdateUiState(
            frequency = prefs.getFrequency(),
            githubRepo = prefs.getGithubRepo(),
            lastCheckTimestamp = prefs.getLastCheckTimestamp()
        )
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        if (prefs.shouldAutoCheckNow()) {
            checkForUpdates(manual = false)
        }
    }

    fun openSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun closeSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun openPromptDialog() {
        _uiState.update { it.copy(showPromptDialog = true) }
    }

    fun dismissPromptDialog() {
        _uiState.update { it.copy(showPromptDialog = false) }
    }

    fun setFrequency(frequency: UpdateCheckFrequency) {
        prefs.setFrequency(frequency)
        _uiState.update { it.copy(frequency = frequency) }
    }

    fun saveGithubRepo(rawRepo: String) {
        val normalized = UpdatePreferences.normalizeRepoSlug(rawRepo)
        prefs.setGithubRepo(normalized)
        _uiState.update { it.copy(githubRepo = normalized) }
    }

    fun checkForUpdates(manual: Boolean) {
        val repo = _uiState.value.githubRepo.trim()
        if (repo.isBlank()) {
            if (manual) {
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.Error(
                            "Bitte zuerst dein GitHub-Repository (Benutzer/Repository) eintragen."
                        )
                    )
                }
            }
            return
        }

        if (_uiState.value.status is UpdateStatus.Checking || _uiState.value.status is UpdateStatus.Downloading) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(status = UpdateStatus.Checking) }
            val result = AppUpdateManager.fetchLatestRelease(repo)
            val now = System.currentTimeMillis()

            result.onSuccess { release ->
                prefs.setLastCheckTimestamp(now)
                if (release != null && AppUpdateManager.compareSemVer(release.version, AppUpdateManager.currentVersionName) > 0) {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.UpdateAvailable(release),
                            lastCheckTimestamp = now,
                            showPromptDialog = true
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.UpToDate(now),
                            lastCheckTimestamp = now
                        )
                    }
                }
            }.onFailure { err ->
                if (manual) {
                    _uiState.update {
                        it.copy(status = UpdateStatus.Error(err.message ?: "Update-Prüfung fehlgeschlagen"))
                    }
                } else {
                    // Stay unobtrusive on background check when offline at the card table
                    _uiState.update { it.copy(status = UpdateStatus.Idle) }
                }
            }
        }
    }

    fun downloadAndInstall(release: ReleaseInfo) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    status = UpdateStatus.Downloading(
                        release = release,
                        progressPercent = 0,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes
                    ),
                    showPromptDialog = true
                )
            }

            val downloadResult = AppUpdateManager.downloadReleaseApk(
                context = appContext,
                release = release
            ) { percent, downloaded, total ->
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.Downloading(
                            release = release,
                            progressPercent = percent,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    )
                }
            }

            downloadResult.onSuccess { apkFile ->
                triggerInstall(release, apkFile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(status = UpdateStatus.Error(err.message ?: "APK-Download fehlgeschlagen"))
                }
            }
        }
    }

    fun retryInstall(release: ReleaseInfo, apkFile: File) {
        triggerInstall(release, apkFile)
    }

    fun openInstallPermissionSettings() {
        runCatching {
            appContext.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(appContext))
        }
    }

    fun openReleaseInBrowser(htmlUrl: String) {
        if (!AppUpdateManager.isAllowedGithubDownloadUrl(htmlUrl)) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }
    }

    private fun triggerInstall(release: ReleaseInfo, apkFile: File) {
        when (AppUpdateManager.launchApkInstall(appContext, apkFile)) {
            InstallLaunchResult.LAUNCHED -> {
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.ReadyToInstall(release, apkFile),
                        showPromptDialog = true
                    )
                }
            }
            InstallLaunchResult.NEEDS_PERMISSION -> {
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.NeedsInstallPermission(release, apkFile),
                        showPromptDialog = true
                    )
                }
            }
            InstallLaunchResult.FAILED -> {
                _uiState.update {
                    it.copy(status = UpdateStatus.Error("Installation konnte nicht gestartet werden."))
                }
            }
        }
    }
}
