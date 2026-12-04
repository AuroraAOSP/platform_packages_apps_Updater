/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.uwuaosp.updater

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.uwuaosp.updater.data.Update
import org.uwuaosp.updater.data.OfficialRelease
import org.uwuaosp.updater.updatescheck.UpdatesCheckModel
import org.uwuaosp.updater.updatescheck.UpdatesCheckState
import org.uwuaosp.updater.util.StringUtil

private const val TAG = "UpdatesViewModel"

enum class LocalImportState { IDLE, IMPORTING, FAILED }

class UpdatesViewModel(
    application: Application,
) : AndroidViewModel(application) {
    data class UiState(
        val updates: List<Update> = emptyList(),
        val isCheckingForUpdates: Boolean = false,
        val isOnline: Boolean = true,
        val lastCheckedTimestamp: Long = 0L,
        val hasUpdateCheckFailed: Boolean = false,
        val officialRelease: OfficialRelease? = null,
        val localImportState: LocalImportState = LocalImportState.IDLE,
    ) {
        val hasLocalUpdate = updates.any { it.downloadId == Update.LOCAL_ID }
        val updatesCheckModel = UpdatesCheckModel(
            state = when {
                hasLocalUpdate -> UpdatesCheckState.Idle
                isCheckingForUpdates -> UpdatesCheckState.Checking
                !isOnline -> UpdatesCheckState.NoInternet
                hasUpdateCheckFailed -> UpdatesCheckState.Error
                else -> UpdatesCheckState.Idle
            },
            lastCheckedTimestamp = lastCheckedTimestamp,
            canCheckForUpdates = !hasLocalUpdate && isOnline && !isCheckingForUpdates,
            officialRelease = officialRelease.takeUnless { hasLocalUpdate },
        )
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()
    val uiStateLive: LiveData<UiState> = _uiState.asLiveData()
    private val snackbarChannel = Channel<String>(Channel.BUFFERED)
    val snackbarMessages = snackbarChannel.receiveAsFlow()

    private val updaterApplication = getApplication<UpdaterApplication>()
    private val repository = updaterApplication.updatesRepository
    private val appStateRepository = updaterApplication.appStateRepository
    private val networkMonitor = updaterApplication.networkMonitor

    init {
        viewModelScope.launch {
            repository.officialRelease.collect { release ->
                _uiState.update { it.copy(officialRelease = release) }
            }
        }
        viewModelScope.launch {
            appStateRepository.lastCheckedTimestampFlow.collect { ts ->
                _uiState.update { it.copy(lastCheckedTimestamp = ts) }
            }
        }

        viewModelScope.launch {
            repository.observeLocalUpdates().collect { updates ->
                _uiState.update { it.copy(updates = updates) }
            }
        }

        viewModelScope.launch {
            networkMonitor.networkState
                .distinctUntilChangedBy { it.isOnline }
                .onEach { networkState ->
                    _uiState.update { it.copy(isOnline = networkState.isOnline) }
                }
                .filter { it.isOnline }
                .collect { fetchUpdates() }
        }
    }

    fun showSnackbar(message: String) {
        snackbarChannel.trySend(message)
    }

    fun onLocalImportStarted() {
        _uiState.update { it.copy(localImportState = LocalImportState.IMPORTING) }
    }

    fun onLocalImportCompleted(update: Update?) {
        _uiState.update {
            it.copy(localImportState = if (update == null) LocalImportState.FAILED else LocalImportState.IDLE)
        }
        if (update != null) {
            showSnackbar(updaterApplication.getString(
                R.string.local_update_import_success_snackbar,
                StringUtil.formatBuildDate(updaterApplication, update.timestamp),
            ))
        }
    }

    fun fetchUpdates() {
        if (!_uiState.value.updatesCheckModel.canCheckForUpdates) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingForUpdates = true,
                    hasUpdateCheckFailed = false,
                )
            }
            try {
                val fetchedAt = repository.fetchUpdates()
                fetchedAt?.let { fetchedAt ->
                    appStateRepository.setLastCheckedTimestamp(fetchedAt)
                }
                _uiState.update { it.copy(isCheckingForUpdates = false) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch updates", e)
                _uiState.update {
                    it.copy(
                        isCheckingForUpdates = false,
                        hasUpdateCheckFailed = true,
                    )
                }
            }
        }
    }
}
