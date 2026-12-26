package com.johnan.toscale.di

import com.johnan.toscale.data.media.AndroidMediaImporter
import com.johnan.toscale.data.media.MediaImporter
import com.johnan.toscale.data.preferences.AppPreferences
import com.johnan.toscale.data.repository.PreferencesRepositoryImpl
import com.johnan.toscale.domain.repository.PreferencesRepository
import com.johnan.toscale.presentation.editor.EditorViewModel
import com.johnan.toscale.presentation.onboarding.OnboardingViewModel
import com.johnan.toscale.presentation.settings.SettingsViewModel
import com.johnan.toscale.print.ExactScalePdfGenerator
import com.johnan.toscale.print.PdfExportHelper
import com.johnan.toscale.print.PrintJobLauncher
import com.johnan.toscale.service.PrintServiceStatusHelper
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule =
    module {
        single { AppPreferences(androidContext()) }

        single<PreferencesRepository> {
            PreferencesRepositoryImpl(appPreferences = get())
        }

        single<MediaImporter> {
            AndroidMediaImporter(context = androidContext())
        }

        single { ExactScalePdfGenerator() }

        single {
            PrintJobLauncher(
                context = androidContext(),
                pdfGenerator = get(),
            )
        }

        single {
            PdfExportHelper(
                context = androidContext(),
                pdfGenerator = get(),
            )
        }

        single {
            PrintServiceStatusHelper(context = androidContext())
        }

        viewModel {
            EditorViewModel(
                preferencesRepository = get(),
                mediaImporter = get(),
                printJobLauncher = get(),
                pdfExportHelper = get(),
                printServiceStatusHelper = get(),
            )
        }

        viewModel {
            SettingsViewModel(
                preferencesRepository = get(),
                printServiceStatusHelper = get(),
            )
        }

        viewModel {
            OnboardingViewModel(
                preferencesRepository = get(),
                printServiceStatusHelper = get(),
            )
        }
    }
