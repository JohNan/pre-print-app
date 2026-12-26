package com.johnan.preprint.domain.repository

import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.domain.model.AppThemeMode
import com.johnan.preprint.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val themeModeFlow: Flow<AppThemeMode>
    val themeMode: Flow<AppThemeMode>
        get() = themeModeFlow

    val userSettingsFlow: Flow<UserSettings>

    suspend fun setThemeMode(mode: AppThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setPaperSize(paperSize: PaperSize)

    suspend fun setPaperOrientation(orientation: PaperOrientation)

    suspend fun setMeasurementUnit(unit: MeasurementUnit)

    suspend fun setSafeMarginMm(marginMm: Float)

    suspend fun setOutputDpi(outputDpi: OutputDpi)

    suspend fun setAutoTrimIncomingPdf(enabled: Boolean)

    suspend fun setOnboardingCompleted(completed: Boolean)
}
