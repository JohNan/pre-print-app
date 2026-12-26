package com.johnan.toscale.domain.repository

import com.johnan.toscale.core.MeasurementUnit
import com.johnan.toscale.core.OutputDpi
import com.johnan.toscale.core.PaperOrientation
import com.johnan.toscale.core.PaperSize
import com.johnan.toscale.domain.model.AppThemeMode
import com.johnan.toscale.domain.model.UserSettings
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
