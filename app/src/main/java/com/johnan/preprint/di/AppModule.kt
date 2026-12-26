package com.johnan.preprint.di

import com.johnan.preprint.data.media.AndroidMediaImporter
import com.johnan.preprint.data.media.MediaImporter
import com.johnan.preprint.data.preferences.AppPreferences
import com.johnan.preprint.data.repository.PreferencesRepositoryImpl
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.presentation.editor.EditorViewModel
import com.johnan.preprint.presentation.onboarding.OnboardingViewModel
import com.johnan.preprint.presentation.settings.SettingsViewModel
import com.johnan.preprint.print.ExactScalePdfGenerator
import com.johnan.preprint.print.PdfExportHelper
import com.johnan.preprint.print.PrintJobLauncher
import com.johnan.preprint.service.PrintServiceStatusHelper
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
