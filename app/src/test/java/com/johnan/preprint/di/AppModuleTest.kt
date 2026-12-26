package com.johnan.preprint.di

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.johnan.preprint.data.media.MediaImporter
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.presentation.editor.EditorViewModel
import com.johnan.preprint.presentation.onboarding.OnboardingViewModel
import com.johnan.preprint.presentation.settings.SettingsViewModel
import com.johnan.preprint.print.ExactScalePdfGenerator
import com.johnan.preprint.print.PdfExportHelper
import com.johnan.preprint.print.PrintJobLauncher
import com.johnan.preprint.service.PrintServiceStatusHelper
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AppModuleTest {
    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `appModule resolves repositories, print services, and viewModels`() {
        stopKoin()
        val application = ApplicationProvider.getApplicationContext<Application>()
        val koin =
            startKoin {
                androidContext(application)
                modules(appModule)
            }.koin

        assertNotNull(koin.get<PreferencesRepository>())
        assertNotNull(koin.get<MediaImporter>())
        assertNotNull(koin.get<ExactScalePdfGenerator>())
        assertNotNull(koin.get<PrintJobLauncher>())
        assertNotNull(koin.get<PdfExportHelper>())
        assertNotNull(koin.get<PrintServiceStatusHelper>())
        assertNotNull(koin.get<EditorViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
        assertNotNull(koin.get<OnboardingViewModel>())
    }
}
