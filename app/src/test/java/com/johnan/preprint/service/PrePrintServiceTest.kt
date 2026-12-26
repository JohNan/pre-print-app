package com.johnan.preprint.service

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PrePrintServiceTest {
    @Test
    fun `status helper builds print settings and overlay permission intents`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val helper = PrintServiceStatusHelper(context)

        val printIntent = helper.createPrintSettingsIntent()
        assertEquals(Settings.ACTION_PRINT_SETTINGS, printIntent.action)
        assertTrue(printIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)

        val overlayIntent = helper.createOverlayPermissionIntent()
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, overlayIntent.action)
        assertEquals("package:${context.packageName}", overlayIntent.dataString)
    }

    @Test
    fun `service constants match expected identifiers`() {
        assertEquals("preprint_scaler", PrePrintService.PRINTER_LOCAL_ID)
        assertEquals("preprint_incoming_jobs", PrePrintService.NOTIFICATION_CHANNEL_ID)
        assertEquals("com.johnan.preprint.EXTRA_INCOMING_PDF_PATH", PrePrintService.EXTRA_INCOMING_PDF_PATH)
    }
}
