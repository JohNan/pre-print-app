package com.johnan.toscale.domain.model

import com.johnan.toscale.core.MeasurementUnit
import com.johnan.toscale.core.OutputDpi
import com.johnan.toscale.core.PaperOrientation
import com.johnan.toscale.core.PaperSize
import java.util.Locale

private val defaultPaperAndUnit: Pair<PaperSize, MeasurementUnit>
    get() = PaperSize.defaultForCountry(Locale.getDefault().country)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val paperSize: PaperSize = defaultPaperAndUnit.first,
    val paperOrientation: PaperOrientation = PaperOrientation.PORTRAIT,
    val measurementUnit: MeasurementUnit = defaultPaperAndUnit.second,
    val safeMarginMm: Float = DEFAULT_SAFE_MARGIN_MM,
    val outputDpi: OutputDpi = OutputDpi.DPI_300,
    val autoTrimIncomingPdf: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
) {
    companion object {
        const val DEFAULT_SAFE_MARGIN_MM = 5f
        const val MIN_SAFE_MARGIN_MM = 0f
        const val MAX_SAFE_MARGIN_MM = 30f
    }
}
