package com.johnan.preprint.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.domain.model.AppThemeMode
import com.johnan.preprint.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale

val Context.appPreferencesStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_preferences",
)

class AppPreferences(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.appPreferencesStore)

    private val safePreferencesData: Flow<Preferences> =
        dataStore.data.catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val themeModeFlow: Flow<AppThemeMode> =
        safePreferencesData.map { preferences ->
            AppThemeMode.fromString(preferences[KEY_THEME_MODE])
        }

    val userSettingsFlow: Flow<UserSettings> =
        safePreferencesData.map { preferences ->
            val (defaultPaper, defaultUnit) = PaperSize.defaultForCountry(Locale.getDefault().country)
            val rawMargin = preferences[KEY_SAFE_MARGIN_MM]
            val clampedMargin =
                if (rawMargin != null && rawMargin.isFinite()) {
                    rawMargin.coerceIn(
                        UserSettings.MIN_SAFE_MARGIN_MM,
                        UserSettings.MAX_SAFE_MARGIN_MM,
                    )
                } else {
                    UserSettings.DEFAULT_SAFE_MARGIN_MM
                }
            UserSettings(
                themeMode = AppThemeMode.fromString(preferences[KEY_THEME_MODE]),
                dynamicColor = preferences[KEY_DYNAMIC_COLOR] ?: true,
                paperSize =
                    preferences[KEY_PAPER_SIZE]?.let { PaperSize.fromName(it) } ?: defaultPaper,
                paperOrientation =
                    preferences[KEY_PAPER_ORIENTATION]?.let { PaperOrientation.fromName(it) }
                        ?: PaperOrientation.PORTRAIT,
                measurementUnit =
                    preferences[KEY_MEASUREMENT_UNIT]?.let { MeasurementUnit.fromName(it) }
                        ?: defaultUnit,
                safeMarginMm = clampedMargin,
                outputDpi =
                    preferences[KEY_OUTPUT_DPI]?.let { OutputDpi.fromName(it) }
                        ?: OutputDpi.DPI_300,
                autoTrimIncomingPdf = preferences[KEY_AUTO_TRIM_INCOMING_PDF] ?: true,
                hasCompletedOnboarding = preferences[KEY_ONBOARDING_COMPLETED] ?: false,
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setPaperSize(paperSize: PaperSize) {
        dataStore.edit { preferences ->
            preferences[KEY_PAPER_SIZE] = paperSize.name
        }
    }

    suspend fun setPaperOrientation(orientation: PaperOrientation) {
        dataStore.edit { preferences ->
            preferences[KEY_PAPER_ORIENTATION] = orientation.name
        }
    }

    suspend fun setMeasurementUnit(unit: MeasurementUnit) {
        dataStore.edit { preferences ->
            preferences[KEY_MEASUREMENT_UNIT] = unit.name
        }
    }

    suspend fun setSafeMarginMm(marginMm: Float) {
        val clamped =
            if (marginMm.isFinite()) {
                marginMm.coerceIn(
                    UserSettings.MIN_SAFE_MARGIN_MM,
                    UserSettings.MAX_SAFE_MARGIN_MM,
                )
            } else {
                UserSettings.DEFAULT_SAFE_MARGIN_MM
            }
        dataStore.edit { preferences ->
            preferences[KEY_SAFE_MARGIN_MM] = clamped
        }
    }

    suspend fun setOutputDpi(outputDpi: OutputDpi) {
        dataStore.edit { preferences ->
            preferences[KEY_OUTPUT_DPI] = outputDpi.name
        }
    }

    suspend fun setAutoTrimIncomingPdf(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_AUTO_TRIM_INCOMING_PDF] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val KEY_PAPER_SIZE = stringPreferencesKey("paper_size")
        val KEY_PAPER_ORIENTATION = stringPreferencesKey("paper_orientation")
        val KEY_MEASUREMENT_UNIT = stringPreferencesKey("measurement_unit")
        val KEY_SAFE_MARGIN_MM = floatPreferencesKey("safe_margin_mm")
        val KEY_OUTPUT_DPI = stringPreferencesKey("output_dpi")
        val KEY_AUTO_TRIM_INCOMING_PDF = booleanPreferencesKey("auto_trim_incoming_pdf")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
