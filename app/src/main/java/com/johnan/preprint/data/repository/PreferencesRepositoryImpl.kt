package com.johnan.preprint.data.repository

import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.data.preferences.AppPreferences
import com.johnan.preprint.domain.model.AppThemeMode
import com.johnan.preprint.domain.model.UserSettings
import com.johnan.preprint.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class PreferencesRepositoryImpl(
    private val appPreferences: AppPreferences,
) : PreferencesRepository {
    override val themeModeFlow: Flow<AppThemeMode> = appPreferences.themeModeFlow

    override val userSettingsFlow: Flow<UserSettings> = appPreferences.userSettingsFlow

    override suspend fun setThemeMode(mode: AppThemeMode) {
        appPreferences.setThemeMode(mode)
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        appPreferences.setDynamicColor(enabled)
    }

    override suspend fun setPaperSize(paperSize: PaperSize) {
        appPreferences.setPaperSize(paperSize)
    }

    override suspend fun setPaperOrientation(orientation: PaperOrientation) {
        appPreferences.setPaperOrientation(orientation)
    }

    override suspend fun setMeasurementUnit(unit: MeasurementUnit) {
        appPreferences.setMeasurementUnit(unit)
    }

    override suspend fun setSafeMarginMm(marginMm: Float) {
        appPreferences.setSafeMarginMm(marginMm)
    }

    override suspend fun setOutputDpi(outputDpi: OutputDpi) {
        appPreferences.setOutputDpi(outputDpi)
    }

    override suspend fun setAutoTrimIncomingPdf(enabled: Boolean) {
        appPreferences.setAutoTrimIncomingPdf(enabled)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        appPreferences.setOnboardingCompleted(completed)
    }
}
