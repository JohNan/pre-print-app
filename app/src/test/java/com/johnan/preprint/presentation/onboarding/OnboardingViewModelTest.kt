package com.johnan.preprint.presentation.onboarding

import android.content.Intent
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.domain.model.AppThemeMode
import com.johnan.preprint.domain.model.UserSettings
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.service.PrintServiceState
import com.johnan.preprint.service.PrintServiceStatusHelper
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var preferencesRepository: FakePreferencesRepository
    private lateinit var statusHelper: PrintServiceStatusHelper
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        preferencesRepository = FakePreferencesRepository()
        statusHelper =
            mockk {
                every { getPrintServiceState() } returns PrintServiceState.DISABLED
                every { areNotificationsEnabled() } returns false
                every { canDrawOverlays() } returns false
                every { createPrintSettingsIntent() } returns Intent("android.settings.ACTION_PRINT_SETTINGS")
                every { createOverlayPermissionIntent() } returns Intent("android.settings.MANAGE_OVERLAY_PERMISSION")
                every { createNotificationSettingsIntent() } returns
                    Intent("android.settings.APP_NOTIFICATION_SETTINGS")
            }
        viewModel =
            OnboardingViewModel(
                preferencesRepository = preferencesRepository,
                printServiceStatusHelper = statusHelper,
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state reflects helper statuses and starts on welcome step`() {
        val state = viewModel.uiState.value
        assertEquals(OnboardingStep.WELCOME, state.currentStep)
        assertEquals(PrintServiceState.DISABLED, state.printServiceState)
        assertFalse(state.areNotificationsEnabled)
        assertFalse(state.canDrawOverlays)
        assertFalse(state.hasRequestedNotificationPermission)
    }

    @Test
    fun `nextStep and previousStep clamp at boundaries`() {
        viewModel.previousStep()
        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.currentStep)

        viewModel.nextStep()
        assertEquals(OnboardingStep.PRINT_SERVICE, viewModel.uiState.value.currentStep)

        viewModel.nextStep()
        assertEquals(OnboardingStep.PERMISSIONS, viewModel.uiState.value.currentStep)

        viewModel.nextStep()
        assertEquals(OnboardingStep.PERMISSIONS, viewModel.uiState.value.currentStep)

        viewModel.previousStep()
        assertEquals(OnboardingStep.PRINT_SERVICE, viewModel.uiState.value.currentStep)

        viewModel.previousStep()
        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.currentStep)
    }

    @Test
    fun `refreshStatuses updates print service, notification, and overlay states`() {
        every { statusHelper.getPrintServiceState() } returns PrintServiceState.ENABLED
        every { statusHelper.areNotificationsEnabled() } returns true
        every { statusHelper.canDrawOverlays() } returns true

        viewModel.refreshStatuses()

        val state = viewModel.uiState.value
        assertEquals(PrintServiceState.ENABLED, state.printServiceState)
        assertTrue(state.areNotificationsEnabled)
        assertTrue(state.canDrawOverlays)
    }

    @Test
    fun `markNotificationPermissionRequested sets flag`() {
        viewModel.markNotificationPermissionRequested()
        assertTrue(viewModel.uiState.value.hasRequestedNotificationPermission)
    }

    @Test
    fun `completeOnboarding persists completion flag and invokes callback`() =
        runTest(testDispatcher) {
            var completedCalled = false
            viewModel.completeOnboarding { completedCalled = true }
            advanceUntilIdle()

            assertTrue(preferencesRepository.userSettings.value.hasCompletedOnboarding)
            assertTrue(completedCalled)
        }

    @Test
    fun `completeOnboarding ignores duplicate concurrent calls`() =
        runTest(testDispatcher) {
            var invocationCount = 0
            viewModel.completeOnboarding { invocationCount++ }
            viewModel.completeOnboarding { invocationCount++ }
            advanceUntilIdle()

            assertTrue(preferencesRepository.userSettings.value.hasCompletedOnboarding)
            assertEquals(1, invocationCount)
        }

    private class FakePreferencesRepository : PreferencesRepository {
        val userSettings = MutableStateFlow(UserSettings(hasCompletedOnboarding = false))

        override val themeModeFlow: Flow<AppThemeMode> = userSettings.map { it.themeMode }
        override val userSettingsFlow: Flow<UserSettings> = userSettings

        override suspend fun setThemeMode(mode: AppThemeMode) {
            userSettings.value = userSettings.value.copy(themeMode = mode)
        }

        override suspend fun setDynamicColor(enabled: Boolean) {
            userSettings.value = userSettings.value.copy(dynamicColor = enabled)
        }

        override suspend fun setPaperSize(paperSize: PaperSize) {
            userSettings.value = userSettings.value.copy(paperSize = paperSize)
        }

        override suspend fun setPaperOrientation(orientation: PaperOrientation) {
            userSettings.value = userSettings.value.copy(paperOrientation = orientation)
        }

        override suspend fun setMeasurementUnit(unit: MeasurementUnit) {
            userSettings.value = userSettings.value.copy(measurementUnit = unit)
        }

        override suspend fun setSafeMarginMm(marginMm: Float) {
            userSettings.value = userSettings.value.copy(safeMarginMm = marginMm)
        }

        override suspend fun setOutputDpi(outputDpi: OutputDpi) {
            userSettings.value = userSettings.value.copy(outputDpi = outputDpi)
        }

        override suspend fun setAutoTrimIncomingPdf(enabled: Boolean) {
            userSettings.value = userSettings.value.copy(autoTrimIncomingPdf = enabled)
        }

        override suspend fun setOnboardingCompleted(completed: Boolean) {
            userSettings.value = userSettings.value.copy(hasCompletedOnboarding = completed)
        }
    }
}
