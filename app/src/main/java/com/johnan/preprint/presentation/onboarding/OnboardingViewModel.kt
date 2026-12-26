package com.johnan.preprint.presentation.onboarding

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.service.PrintServiceState
import com.johnan.preprint.service.PrintServiceStatusHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep {
    WELCOME,
    PRINT_SERVICE,
    PERMISSIONS,
}

data class OnboardingUiState(
    val currentStep: OnboardingStep = OnboardingStep.WELCOME,
    val printServiceState: PrintServiceState = PrintServiceState.UNKNOWN,
    val areNotificationsEnabled: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val hasRequestedNotificationPermission: Boolean = false,
)

class OnboardingViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val printServiceStatusHelper: PrintServiceStatusHelper,
) : ViewModel() {
    private val _uiState =
        MutableStateFlow(
            OnboardingUiState(
                printServiceState = printServiceStatusHelper.getPrintServiceState(),
                areNotificationsEnabled = printServiceStatusHelper.areNotificationsEnabled(),
                canDrawOverlays = printServiceStatusHelper.canDrawOverlays(),
            ),
        )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun nextStep() {
        _uiState.update { current ->
            val next =
                when (current.currentStep) {
                    OnboardingStep.WELCOME -> OnboardingStep.PRINT_SERVICE
                    OnboardingStep.PRINT_SERVICE -> OnboardingStep.PERMISSIONS
                    OnboardingStep.PERMISSIONS -> OnboardingStep.PERMISSIONS
                }
            current.copy(currentStep = next)
        }
    }

    fun previousStep() {
        _uiState.update { current ->
            val previous =
                when (current.currentStep) {
                    OnboardingStep.WELCOME -> OnboardingStep.WELCOME
                    OnboardingStep.PRINT_SERVICE -> OnboardingStep.WELCOME
                    OnboardingStep.PERMISSIONS -> OnboardingStep.PRINT_SERVICE
                }
            current.copy(currentStep = previous)
        }
    }

    fun refreshStatuses() {
        _uiState.update { current ->
            current.copy(
                printServiceState = printServiceStatusHelper.getPrintServiceState(),
                areNotificationsEnabled = printServiceStatusHelper.areNotificationsEnabled(),
                canDrawOverlays = printServiceStatusHelper.canDrawOverlays(),
            )
        }
    }

    fun markNotificationPermissionRequested() {
        _uiState.update { it.copy(hasRequestedNotificationPermission = true) }
    }

    private var isCompleting = false

    fun completeOnboarding(onCompleted: () -> Unit) {
        if (isCompleting) return
        isCompleting = true
        viewModelScope.launch {
            try {
                preferencesRepository.setOnboardingCompleted(true)
                onCompleted()
            } finally {
                isCompleting = false
            }
        }
    }

    fun printSettingsIntent(): Intent = printServiceStatusHelper.createPrintSettingsIntent()

    fun overlayPermissionIntent(): Intent = printServiceStatusHelper.createOverlayPermissionIntent()

    fun notificationSettingsIntent(): Intent = printServiceStatusHelper.createNotificationSettingsIntent()
}
