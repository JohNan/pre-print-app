package com.johnan.preprint.presentation.settings

import android.content.Intent
import app.cash.turbine.test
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
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var preferencesRepository: FakePreferencesRepository
    private lateinit var statusHelper: PrintServiceStatusHelper
    private lateinit var viewModel: SettingsViewModel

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
            SettingsViewModel(
                preferencesRepository = preferencesRepository,
                printServiceStatusHelper = statusHelper,
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `onboardingGateState starts LOADING and transitions to REQUIRED then COMPLETED`() =
        runTest(testDispatcher) {
            assertEquals(OnboardingGateState.LOADING, viewModel.onboardingGateState.value)

            viewModel.onboardingGateState.test {
                assertEquals(OnboardingGateState.LOADING, awaitItem())
                runCurrent()
                assertEquals(OnboardingGateState.REQUIRED, awaitItem())

                preferencesRepository.setOnboardingCompleted(true)
                runCurrent()
                assertEquals(OnboardingGateState.COMPLETED, awaitItem())
            }
        }

    @Test
    fun `refreshServiceStatus updates printServiceState, notifications, and overlay`() {
        assertEquals(PrintServiceState.DISABLED, viewModel.printServiceState.value)
        assertFalse(viewModel.areNotificationsEnabled.value)
        assertFalse(viewModel.canDrawOverlays.value)

        every { statusHelper.getPrintServiceState() } returns PrintServiceState.ENABLED
        every { statusHelper.areNotificationsEnabled() } returns true
        every { statusHelper.canDrawOverlays() } returns true

        viewModel.refreshServiceStatus()

        assertEquals(PrintServiceState.ENABLED, viewModel.printServiceState.value)
        assertTrue(viewModel.areNotificationsEnabled.value)
        assertTrue(viewModel.canDrawOverlays.value)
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
