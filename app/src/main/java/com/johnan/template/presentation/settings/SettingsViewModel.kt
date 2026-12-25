package com.johnan.template.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.johnan.template.domain.model.AppThemeMode
import com.johnan.template.domain.repository.PreferencesRepository
import com.johnan.template.service.InAppUpdateController
import com.johnan.template.service.InAppUpdateState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val updateController: InAppUpdateController,
) : ViewModel() {
    val themeMode: StateFlow<AppThemeMode> =
        preferencesRepository.themeMode.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppThemeMode.SYSTEM,
        )

    val updateState: StateFlow<InAppUpdateState> = updateController.updateState

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            updateController.checkForUpdates(isManual = true)
        }
    }

    fun installDownloadedUpdate() {
        viewModelScope.launch {
            updateController.completeUpdate()
        }
    }
}
