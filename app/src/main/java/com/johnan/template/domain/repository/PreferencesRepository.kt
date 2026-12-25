package com.johnan.template.domain.repository

import com.johnan.template.domain.model.AppThemeMode
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val themeMode: Flow<AppThemeMode>

    suspend fun setThemeMode(mode: AppThemeMode)
}
