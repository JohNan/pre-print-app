package com.johnan.preprint.presentation.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.domain.model.AppThemeMode
import com.johnan.preprint.domain.model.UserSettings
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.service.PrintServiceState
import com.johnan.preprint.service.PrintServiceStatusHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OnboardingGateState {
    LOADING,
    REQUIRED,
    COMPLETED,
}

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val printServiceStatusHelper: PrintServiceStatusHelper,
) : ViewModel() {
    val userSettings: StateFlow<UserSettings> =
        preferencesRepository.userSettingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettings(),
        )

    val onboardingGateState: StateFlow<OnboardingGateState> =
        preferencesRepository.userSettingsFlow
            .map { settings ->
                if (settings.hasCompletedOnboarding) {
                    OnboardingGateState.COMPLETED
                } else {
                    OnboardingGateState.REQUIRED
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = OnboardingGateState.LOADING,
            )

    private val _printServiceState = MutableStateFlow(printServiceStatusHelper.getPrintServiceState())
    val printServiceState: StateFlow<PrintServiceState> = _printServiceState.asStateFlow()

    private val _canDrawOverlays = MutableStateFlow(printServiceStatusHelper.canDrawOverlays())
    val canDrawOverlays: StateFlow<Boolean> = _canDrawOverlays.asStateFlow()

    private val _areNotificationsEnabled = MutableStateFlow(printServiceStatusHelper.areNotificationsEnabled())
    val areNotificationsEnabled: StateFlow<Boolean> = _areNotificationsEnabled.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColor(enabled)
        }
    }

    fun setDefaultPaperSize(size: PaperSize) {
        viewModelScope.launch {
            preferencesRepository.setPaperSize(size)
        }
    }

    fun setDefaultPaperOrientation(orientation: PaperOrientation) {
        viewModelScope.launch {
            preferencesRepository.setPaperOrientation(orientation)
        }
    }

    fun setDefaultMeasurementUnit(unit: MeasurementUnit) {
        viewModelScope.launch {
            preferencesRepository.setMeasurementUnit(unit)
        }
    }

    fun setDefaultSafeMarginMm(marginMm: Float) {
        viewModelScope.launch {
            preferencesRepository.setSafeMarginMm(marginMm.coerceIn(0f, 20f))
        }
    }

    fun setDefaultOutputDpi(dpi: OutputDpi) {
        viewModelScope.launch {
            preferencesRepository.setOutputDpi(dpi)
        }
    }

    fun setAutoTrimIncomingPdf(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoTrimIncomingPdf(enabled)
        }
    }

    fun refreshServiceStatus() {
        _printServiceState.value = printServiceStatusHelper.getPrintServiceState()
        _canDrawOverlays.value = printServiceStatusHelper.canDrawOverlays()
        _areNotificationsEnabled.value = printServiceStatusHelper.areNotificationsEnabled()
    }

    fun printSettingsIntent(): Intent = printServiceStatusHelper.createPrintSettingsIntent()

    fun overlayPermissionIntent(): Intent = printServiceStatusHelper.createOverlayPermissionIntent()

    fun notificationSettingsIntent(): Intent = printServiceStatusHelper.createNotificationSettingsIntent()
}
