package com.johnan.template.data.repository

import com.johnan.template.data.preferences.AppPreferences
import com.johnan.template.domain.model.AppThemeMode
import com.johnan.template.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class PreferencesRepositoryImpl(
    private val appPreferences: AppPreferences,
) : PreferencesRepository {
    override val themeMode: Flow<AppThemeMode> = appPreferences.themeModeFlow

    override suspend fun setThemeMode(mode: AppThemeMode) {
        appPreferences.setThemeMode(mode)
    }
}
