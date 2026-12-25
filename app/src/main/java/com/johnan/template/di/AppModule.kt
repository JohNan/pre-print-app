package com.johnan.template.di

import com.johnan.template.data.local.AppDatabase
import com.johnan.template.data.preferences.AppPreferences
import com.johnan.template.data.repository.PreferencesRepositoryImpl
import com.johnan.template.data.repository.SampleRepositoryImpl
import com.johnan.template.domain.repository.PreferencesRepository
import com.johnan.template.domain.repository.SampleRepository
import com.johnan.template.presentation.home.HomeViewModel
import com.johnan.template.presentation.settings.SettingsViewModel
import com.johnan.template.service.InAppUpdateController
import com.johnan.template.service.PlayInAppUpdateCoordinator
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule =
    module {
        single { AppDatabase.build(androidContext()) }
        single { get<AppDatabase>().sampleItemDao() }

        single { AppPreferences(androidContext()) }

        single<PreferencesRepository> {
            PreferencesRepositoryImpl(appPreferences = get())
        }

        single<SampleRepository> {
            SampleRepositoryImpl(sampleItemDao = get())
        }

        single<InAppUpdateController> {
            PlayInAppUpdateCoordinator(context = androidContext())
        }

        viewModel {
            HomeViewModel(sampleRepository = get())
        }

        viewModel {
            SettingsViewModel(
                preferencesRepository = get(),
                updateController = get(),
            )
        }
    }
