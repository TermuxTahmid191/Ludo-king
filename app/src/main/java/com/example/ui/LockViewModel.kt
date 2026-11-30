package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ConfigSyncStatus
import com.example.data.LockPreferencesRepository
import com.example.data.RemoteKeyConfigService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class LockErrorType {
    EMPTY_KEY,
    INVALID_KEY,
}

data class LockUiState(
    val isLoading: Boolean = true,
    val isVerifying: Boolean = false,
    val isUnlocked: Boolean = false,
    val onlineKey: String = "1234",
    val onlineHours: Int = 24,
    val expiryMs: Long = 0L,
    val remainingTimeFormatted: String = "",
    val keyInput: String = "",
    val errorType: LockErrorType? = null,
    val syncStatus: ConfigSyncStatus = ConfigSyncStatus.SYNCING,
)

class LockViewModel(
    private val repository: LockPreferencesRepository,
    private val configService: RemoteKeyConfigService,
    private val clock: () -> Long = System::currentTimeMillis,
    private val enableCountdownTicker: Boolean = true,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LockUiState())
    val uiState: StateFlow<LockUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null

    init {
        initLockSystem()
    }

    fun initLockSystem() {
        viewModelScope.launch {
            val cachedKey = repository.getSavedKey()
            val cachedHours = repository.getSavedHours()
            val expiryMs = repository.getExpiryMs()

            _uiState.update {
                it.copy(
                    isLoading = true,
                    onlineKey = cachedKey,
                    onlineHours = cachedHours,
                    expiryMs = expiryMs,
                    syncStatus = ConfigSyncStatus.SYNCING,
                )
            }

            fetchLatestConfigInternal()

            val nowMs = clock()
            val unlocked = nowMs < expiryMs
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isUnlocked = unlocked,
                    remainingTimeFormatted = if (unlocked) formatRemaining(expiryMs - nowMs) else "",
                )
            }

            if (unlocked) {
                startCountdownTicker()
            }
        }
    }

    fun onKeyInputChanged(newValue: String) {
        _uiState.update {
            it.copy(
                keyInput = newValue,
                errorType = null,
            )
        }
    }

    fun refreshConfig() {
        if (_uiState.value.isVerifying) return
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = ConfigSyncStatus.SYNCING) }
            fetchLatestConfigInternal()
        }
    }

    fun onUnlockClicked() {
        val currentInput = _uiState.value.keyInput.trim()
        if (currentInput.isEmpty()) {
            _uiState.update { it.copy(errorType = LockErrorType.EMPTY_KEY) }
            return
        }
        if (_uiState.value.isVerifying) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isVerifying = true,
                    errorType = null,
                    syncStatus = ConfigSyncStatus.SYNCING,
                )
            }

            fetchLatestConfigInternal()

            val state = _uiState.value
            if (currentInput == state.onlineKey) {
                val nowMs = clock()
                val newExpiryMs = nowMs + TimeUnit.HOURS.toMillis(state.onlineHours.toLong())
                repository.saveExpiryMs(newExpiryMs)
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        isUnlocked = true,
                        expiryMs = newExpiryMs,
                        remainingTimeFormatted = formatRemaining(newExpiryMs - nowMs),
                        errorType = null,
                    )
                }
                startCountdownTicker()
            } else {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorType = LockErrorType.INVALID_KEY,
                    )
                }
            }
        }
    }

    fun onLockSessionClicked() {
        tickerJob?.cancel()
        tickerJob = null
        repository.clearExpiry()
        _uiState.update {
            it.copy(
                isUnlocked = false,
                expiryMs = 0L,
                remainingTimeFormatted = "",
                keyInput = "",
                errorType = null,
            )
        }
    }

    private suspend fun fetchLatestConfigInternal() {
        val result = configService.fetchLatestConfig(nowMs = clock())
        result.fold(
            onSuccess = { remote ->
                repository.saveConfig(remote.key, remote.hours)
                _uiState.update {
                    it.copy(
                        onlineKey = remote.key,
                        onlineHours = remote.hours,
                        syncStatus = ConfigSyncStatus.SYNCED,
                    )
                }
            },
            onFailure = {
                _uiState.update {
                    it.copy(
                        syncStatus = ConfigSyncStatus.OFFLINE_CACHED,
                    )
                }
            },
        )
    }

    private fun startCountdownTicker() {
        if (!enableCountdownTicker) return
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val expiry = _uiState.value.expiryMs
                val remaining = expiry - clock()
                if (remaining <= 0L) {
                    onLockSessionClicked()
                    break
                } else {
                    _uiState.update {
                        it.copy(remainingTimeFormatted = formatRemaining(remaining))
                    }
                }
                delay(1_000L)
            }
        }
    }

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun formatRemaining(remainingMs: Long): String {
            val totalSeconds = (remainingMs / 1_000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3_600L
            val minutes = (totalSeconds % 3_600L) / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }

        fun provideFactory(
            repository: LockPreferencesRepository,
            configService: RemoteKeyConfigService,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LockViewModel(repository, configService) as T
            }
        }
    }
}
