package com.johnan.toscale.service

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.print.PrintJobId
import android.print.PrintJobInfo
import android.printservice.PrintDocument
import android.printservice.PrintJob
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.johnan.toscale.MainActivity
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ToScalePrintServiceTest {
    private val tempFiles = mutableListOf<File>()

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        File(context.cacheDir, ToScalePrintService.INCOMING_DIR_NAME).deleteRecursively()
        tempFiles.forEach { it.delete() }
        tempFiles.clear()
        ShadowSettings.setCanDrawOverlays(false)
    }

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

    @Test
    fun `onPrintJobQueued starts and completes print job before posting notification`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            ShadowSettings.setCanDrawOverlays(false)

            val pdfBytes = "%PDF-1.4\nhello toscale\n%%EOF".toByteArray()
            val sourcePdf = createTempPdf(pdfBytes)
            val descriptor = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val printJob = createStatefulPrintJob(descriptor)
            val dispatcher = StandardTestDispatcher(testScheduler)
            val service = createService(dispatcher)

            try {
                service.handlePrintJobQueued(printJob)
                testScheduler.advanceUntilIdle()

                verifyOrder {
                    printJob.start()
                    printJob.complete()
                }
                assertTrue(printJob.isCompleted)

                val incomingDir = File(context.cacheDir, ToScalePrintService.INCOMING_DIR_NAME)
                val copiedFiles = incomingDir.listFiles().orEmpty().filter { it.extension == "pdf" }
                assertEquals(1, copiedFiles.size)
                assertArrayEquals(pdfBytes, copiedFiles.single().readBytes())

                val notificationManager = context.getSystemService(NotificationManager::class.java)
                val notification = Shadows.shadowOf(
                    notificationManager
                ).getNotification(ToScalePrintService.NOTIFICATION_ID)
                assertNotNull(notification)
                assertNull(Shadows.shadowOf(context).nextStartedActivity)
            } finally {
                service.onDestroy()
            }
        }

    @Test
    fun `onPrintJobQueued fails print job when document data is null`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            ShadowSettings.setCanDrawOverlays(false)

            val printJob = createStatefulPrintJob(documentData = null)
            val dispatcher = StandardTestDispatcher(testScheduler)
            val service = createService(dispatcher)

            try {
                service.handlePrintJobQueued(printJob)
                testScheduler.advanceUntilIdle()

                verifyOrder {
                    printJob.start()
                    printJob.fail("Empty print document")
                }
                assertTrue(printJob.isFailed)
                verify(exactly = 0) { printJob.complete() }

                val notificationManager = context.getSystemService(NotificationManager::class.java)
                assertNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))
                assertNull(Shadows.shadowOf(context).nextStartedActivity)
            } finally {
                service.onDestroy()
            }
        }

    @Test
    fun `onPrintJobQueued fails print job and cleans file on copy error`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            ShadowSettings.setCanDrawOverlays(false)

            val sourcePdf = createTempPdf("%PDF-1.4\nerror\n%%EOF".toByteArray())
            val closedDescriptor = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
            closedDescriptor.close()
            val printJob = createStatefulPrintJob(closedDescriptor)
            val dispatcher = StandardTestDispatcher(testScheduler)
            val service = createService(dispatcher)

            try {
                service.handlePrintJobQueued(printJob)
                testScheduler.advanceUntilIdle()

                verifyOrder {
                    printJob.start()
                    printJob.fail("Failed to save incoming print job")
                }
                assertTrue(printJob.isFailed)
                verify(exactly = 0) { printJob.complete() }

                val incomingDir = File(context.cacheDir, ToScalePrintService.INCOMING_DIR_NAME)
                assertTrue(incomingDir.listFiles().orEmpty().none { it.extension == "pdf" })

                val notificationManager = context.getSystemService(NotificationManager::class.java)
                assertNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))
                assertNull(Shadows.shadowOf(context).nextStartedActivity)
            } finally {
                service.onDestroy()
            }
        }

    @Test
    fun `onRequestCancelPrintJob cancels active job and prevents completion or delivery`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            ShadowSettings.setCanDrawOverlays(false)

            val sourcePdf = createTempPdf("%PDF-1.4\ncancel\n%%EOF".toByteArray())
            val descriptor = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val printJob = createStatefulPrintJob(descriptor)
            val dispatcher = StandardTestDispatcher(testScheduler)
            val service = createService(dispatcher)

            try {
                service.handlePrintJobQueued(printJob)
                assertTrue(printJob.isStarted)

                service.handleRequestCancelPrintJob(printJob)
                testScheduler.advanceUntilIdle()

                assertTrue(printJob.isCancelled)
                verify(exactly = 0) { printJob.complete() }
                verify(exactly = 0) { printJob.fail(any()) }

                val incomingDir = File(context.cacheDir, ToScalePrintService.INCOMING_DIR_NAME)
                assertTrue(incomingDir.listFiles().orEmpty().none { it.extension == "pdf" })

                val notificationManager = context.getSystemService(NotificationManager::class.java)
                assertNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))
                assertNull(Shadows.shadowOf(context).nextStartedActivity)
            } finally {
                service.onDestroy()
            }
        }

    @Test
    fun `onPrintJobQueued cancels stale fallback notification when auto-launch starts activity`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Application>()
            Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            ShadowSettings.setCanDrawOverlays(true)

            val notificationManager = context.getSystemService(NotificationManager::class.java)
            notificationManager.notify(
                ToScalePrintService.NOTIFICATION_ID,
                Notification.Builder(context, ToScalePrintService.NOTIFICATION_CHANNEL_ID).build(),
            )
            assertNotNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))

            val pdfBytes = "%PDF-1.4\nautolaunch\n%%EOF".toByteArray()
            val sourcePdf = createTempPdf(pdfBytes)
            val descriptor = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val printJob = createStatefulPrintJob(descriptor)
            val dispatcher = StandardTestDispatcher(testScheduler)
            val service = createService(dispatcher)

            try {
                service.handlePrintJobQueued(printJob)
                testScheduler.advanceUntilIdle()

                assertTrue(printJob.isCompleted)
                val startedIntent = Shadows.shadowOf(context).nextStartedActivity
                assertNotNull(startedIntent)
                assertEquals(
                    IncomingPrintRouterActivity::class.java.name,
                    startedIntent.component?.className,
                )
                val pdfPath = startedIntent.getStringExtra(ToScalePrintService.EXTRA_INCOMING_PDF_PATH)
                assertNotNull(pdfPath)
                assertTrue(File(pdfPath!!).isFile)
                assertArrayEquals(pdfBytes, File(pdfPath).readBytes())
                assertNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))
            } finally {
                service.onDestroy()
            }
        }

    @Test
    fun `IncomingPrintRouterActivity cancels fallback notification and forwards handoff token`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.notify(
            ToScalePrintService.NOTIFICATION_ID,
            Notification.Builder(context, ToScalePrintService.NOTIFICATION_CHANNEL_ID).build(),
        )
        assertNotNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))

        val incomingDir = File(context.cacheDir, ToScalePrintService.INCOMING_DIR_NAME).apply { mkdirs() }
        val incomingPdf =
            File(incomingDir, "routed.pdf").apply {
                writeBytes("%PDF-1.4\nrouted\n%%EOF".toByteArray())
            }
        val intent =
            Intent(context, IncomingPrintRouterActivity::class.java).apply {
                putExtra(ToScalePrintService.EXTRA_INCOMING_PDF_PATH, incomingPdf.absolutePath)
            }

        Robolectric.buildActivity(IncomingPrintRouterActivity::class.java, intent).create().get()

        assertNull(Shadows.shadowOf(notificationManager).getNotification(ToScalePrintService.NOTIFICATION_ID))
        val mainIntent = Shadows.shadowOf(context).nextStartedActivity
        assertNotNull(mainIntent)
        assertEquals(MainActivity::class.java.name, mainIntent.component?.className)
        val token = mainIntent.getStringExtra(ToScalePrintService.EXTRA_INCOMING_JOB_TOKEN)
        assertNotNull(token)
        assertTrue(token!!.isNotBlank())
        assertEquals(incomingPdf.canonicalFile, IncomingPrintHandoff.consume(token))
    }

    private fun createService(dispatcher: TestDispatcher): ToScalePrintService =
        Robolectric.buildService(ToScalePrintService::class.java).create().get().apply {
            ioDispatcher = dispatcher
            mainDispatcher = dispatcher
        }

    private fun createTempPdf(bytes: ByteArray): File =
        File.createTempFile("source_", ".pdf").apply {
            writeBytes(bytes)
            tempFiles.add(this)
        }

    private fun createStatefulPrintJob(
        documentData: ParcelFileDescriptor?,
        jobId: PrintJobId = mockk(relaxed = true),
    ): PrintJob {
        var state = PrintJobInfo.STATE_QUEUED
        val document =
            mockk<PrintDocument> {
                every { data } returns documentData
            }
        return mockk(relaxed = true) {
            every { id } returns jobId
            every { getDocument() } returns document
            every { isQueued } answers { state == PrintJobInfo.STATE_QUEUED }
            every { isStarted } answers { state == PrintJobInfo.STATE_STARTED }
            every { isBlocked } answers { state == PrintJobInfo.STATE_BLOCKED }
            every { isCompleted } answers { state == PrintJobInfo.STATE_COMPLETED }
            every { isFailed } answers { state == PrintJobInfo.STATE_FAILED }
            every { isCancelled } answers { state == PrintJobInfo.STATE_CANCELED }
            every { start() } answers {
                if (state == PrintJobInfo.STATE_QUEUED || state == PrintJobInfo.STATE_BLOCKED) {
                    state = PrintJobInfo.STATE_STARTED
                    true
                } else {
                    false
                }
            }
            every { complete() } answers {
                if (state == PrintJobInfo.STATE_STARTED) {
                    state = PrintJobInfo.STATE_COMPLETED
                    true
                } else {
                    false
                }
            }
            every { fail(any()) } answers {
                if (
                    state == PrintJobInfo.STATE_QUEUED ||
                    state == PrintJobInfo.STATE_STARTED ||
                    state == PrintJobInfo.STATE_BLOCKED
                ) {
                    state = PrintJobInfo.STATE_FAILED
                    true
                } else {
                    false
                }
            }
            every { cancel() } answers {
                if (
                    state == PrintJobInfo.STATE_QUEUED ||
                    state == PrintJobInfo.STATE_STARTED ||
                    state == PrintJobInfo.STATE_BLOCKED
                ) {
                    state = PrintJobInfo.STATE_CANCELED
                    true
                } else {
                    false
                }
            }
        }
    }
}
