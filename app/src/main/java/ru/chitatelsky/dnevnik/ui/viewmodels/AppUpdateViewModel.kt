package ru.chitatelsky.dnevnik.ui.viewmodels

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.data.update.AppUpdateInfo
import ru.chitatelsky.dnevnik.data.update.AppUpdater
import ru.chitatelsky.dnevnik.data.update.UpdateException
import ru.chitatelsky.dnevnik.data.update.UpdateFailure
import javax.inject.Inject

enum class AppUpdatePhase { HIDDEN, AVAILABLE, DOWNLOADING, READY, NEEDS_PERMISSION, FAILED }

data class AppUpdateUiState(
    val phase: AppUpdatePhase = AppUpdatePhase.HIDDEN,
    val info: AppUpdateInfo? = null,
    val progress: Int = 0,
    val failure: UpdateFailure? = null,
)

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val updater: AppUpdater,
) : ViewModel() {
    private val _state = MutableStateFlow(AppUpdateUiState())
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()
    private val _manualChecking = MutableStateFlow(false)
    val manualChecking: StateFlow<Boolean> = _manualChecking.asStateFlow()
    private val _manualMessage = MutableStateFlow<String?>(null)
    val manualMessage: StateFlow<String?> = _manualMessage.asStateFlow()

    private var lastCheckAt: Long? = null
    private var dismissedVersion: Int? = null
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    /** Called on app start and on ON_RESUME; checks at most once per 15 minutes while idle. */
    fun onAppResumed() {
        val current = _state.value
        if (current.phase == AppUpdatePhase.NEEDS_PERMISSION && updater.canRequestPackageInstalls()) {
            install()
            return
        }
        if (current.phase != AppUpdatePhase.HIDDEN) return
        val now = SystemClock.elapsedRealtime()
        if (lastCheckAt?.let { now - it < CHECK_INTERVAL_MS } == true) return
        lastCheckAt = now
        checkForUpdate()
    }

    private fun checkForUpdate() {
        if (checkJob?.isActive == true) return
        checkJob = viewModelScope.launch {
            val info = try {
                updater.checkForUpdate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                null
            } ?: return@launch
            if (info.versionCode == dismissedVersion) return@launch
            val cached = try {
                updater.cachedUpdateFile(info) != null
            } catch (e: Throwable) {
                false
            }
            _state.update { current ->
                if (current.phase == AppUpdatePhase.HIDDEN) {
                    AppUpdateUiState(
                        phase = if (cached) AppUpdatePhase.READY else AppUpdatePhase.AVAILABLE,
                        info = info,
                        progress = if (cached) 100 else 0,
                    )
                } else current
            }
        }
    }

    fun dismiss() {
        val current = _state.value
        val info = current.info ?: return
        if (info.required) return
        if (current.phase == AppUpdatePhase.DOWNLOADING) {
            downloadJob?.cancel()
            downloadJob = null
        }
        dismissedVersion = info.versionCode
        _state.value = AppUpdateUiState()
    }

    /** Explicit check from Profile → About: reports both "no update" and network failures. */
    fun checkManually() {
        if (_manualChecking.value || _state.value.info != null) return
        _manualChecking.value = true
        _manualMessage.value = null
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            try {
                val info = updater.checkForUpdate()
                if (info == null) {
                    _manualMessage.value = "Установлена последняя версия приложения."
                    return@launch
                }
                dismissedVersion = null
                val cached = try {
                    updater.cachedUpdateFile(info) != null
                } catch (e: Throwable) {
                    false
                }
                _state.value = AppUpdateUiState(
                    phase = if (cached) AppUpdatePhase.READY else AppUpdatePhase.AVAILABLE,
                    info = info,
                    progress = if (cached) 100 else 0,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _manualMessage.value = "Не удалось проверить обновления. Проверьте подключение к интернету и повторите попытку."
            } finally {
                _manualChecking.value = false
            }
        }
    }

    fun consumeManualMessage() {
        _manualMessage.value = null
    }

    fun download() {
        val current = _state.value
        val info = current.info ?: return
        if (downloadJob?.isActive == true) return
        _state.value = current.copy(phase = AppUpdatePhase.DOWNLOADING, progress = 0, failure = null)
        downloadJob = viewModelScope.launch {
            try {
                updater.download(info) { progress ->
                    _state.update { value ->
                        if (value.info?.versionCode == info.versionCode && value.phase == AppUpdatePhase.DOWNLOADING) {
                            value.copy(progress = progress.coerceIn(0, 100))
                        } else value
                    }
                }
                _state.update { value ->
                    if (value.info?.versionCode == info.versionCode) {
                        value.copy(phase = AppUpdatePhase.READY, progress = 100)
                    } else value
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                Log.w("ReaderDiaryUpdate", "Update download failed: ${e.failure}", e)
                _state.update { value ->
                    if (value.info?.versionCode == info.versionCode) {
                        value.copy(phase = AppUpdatePhase.FAILED, failure = e.failure)
                    } else value
                }
            } catch (e: Throwable) {
                Log.w("ReaderDiaryUpdate", "Update download failed", e)
                _state.update { value ->
                    if (value.info?.versionCode == info.versionCode) {
                        value.copy(phase = AppUpdatePhase.FAILED, failure = UpdateFailure.DOWNLOAD)
                    } else value
                }
            }
        }
    }

    fun retry() = download()

    fun install() {
        val current = _state.value
        val info = current.info ?: return
        if (current.phase != AppUpdatePhase.READY && current.phase != AppUpdatePhase.NEEDS_PERMISSION) return
        if (!updater.canRequestPackageInstalls()) {
            val opened = runCatching { updater.openInstallPermissionSettings() }.isSuccess
            _state.update {
                if (opened) it.copy(phase = AppUpdatePhase.NEEDS_PERMISSION)
                else it.copy(phase = AppUpdatePhase.FAILED, failure = UpdateFailure.INSTALL_FAILED)
            }
            return
        }
        val file = updater.downloadedFile(info)
        if (!file.isFile) {
            _state.update { it.copy(phase = AppUpdatePhase.FAILED, failure = UpdateFailure.STORAGE) }
            return
        }
        _state.update { if (it.phase == AppUpdatePhase.NEEDS_PERMISSION) it.copy(phase = AppUpdatePhase.READY) else it }
        runCatching { updater.startInstaller(file) }.onFailure {
            _state.update { it.copy(phase = AppUpdatePhase.FAILED, failure = UpdateFailure.INSTALL_FAILED) }
        }
    }

    companion object {
        private const val CHECK_INTERVAL_MS = 15 * 60 * 1000L
    }
}
