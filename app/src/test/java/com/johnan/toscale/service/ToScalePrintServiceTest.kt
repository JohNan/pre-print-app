package com.johnan.toscale.service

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
class ToScalePrintServiceTest {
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

        val notificationIntent = helper.createNotificationSettingsIntent()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, notificationIntent.action)
        assertEquals(context.packageName, notificationIntent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertTrue(notificationIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun `getPrintServiceState returns valid state on API 35`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val helper = PrintServiceStatusHelper(context)

        val state = helper.getPrintServiceState()
        assertTrue(state in PrintServiceState.entries)
    }

    @Test
    @Config(application = Application::class, sdk = [29])
    fun `getPrintServiceState returns UNKNOWN on API 29`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val helper = PrintServiceStatusHelper(context)

        assertEquals(PrintServiceState.UNKNOWN, helper.getPrintServiceState())
    }

    @Test
    fun `service constants match expected identifiers`() {
        assertEquals("toscale_printer", ToScalePrintService.PRINTER_LOCAL_ID)
        assertEquals("toscale_incoming_jobs", ToScalePrintService.NOTIFICATION_CHANNEL_ID)
        assertEquals("com.johnan.toscale.EXTRA_INCOMING_PDF_PATH", ToScalePrintService.EXTRA_INCOMING_PDF_PATH)
        assertEquals("com.johnan.toscale.EXTRA_INCOMING_JOB_TOKEN", ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN)
    }
}
