package com.johnan.template.di

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.johnan.template.domain.repository.PreferencesRepository
import com.johnan.template.domain.repository.SampleRepository
import com.johnan.template.presentation.home.HomeViewModel
import com.johnan.template.presentation.settings.SettingsViewModel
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
    fun `appModule resolves repositories and viewModels`() {
        stopKoin()
        val application = ApplicationProvider.getApplicationContext<Application>()
        val koin =
            startKoin {
                androidContext(application)
                modules(appModule)
            }.koin

        assertNotNull(koin.get<PreferencesRepository>())
        assertNotNull(koin.get<SampleRepository>())
        assertNotNull(koin.get<HomeViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
    }
}
