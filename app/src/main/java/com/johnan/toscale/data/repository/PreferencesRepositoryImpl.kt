package com.johnan.toscale.data.repository

import com.johnan.toscale.core.MeasurementUnit
import com.johnan.toscale.core.OutputDpi
import com.johnan.toscale.core.PaperOrientation
import com.johnan.toscale.core.PaperSize
import com.johnan.toscale.data.preferences.AppPreferences
import com.johnan.toscale.domain.model.AppThemeMode
import com.johnan.toscale.domain.model.UserSettings
import com.johnan.toscale.domain.repository.PreferencesRepository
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
