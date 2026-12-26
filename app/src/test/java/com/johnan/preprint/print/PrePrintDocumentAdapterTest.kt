package com.johnan.preprint.print

import android.app.Application
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.core.PlacementState
import com.johnan.preprint.core.SizeMm
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PrePrintDocumentAdapterTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `onLayout adapts to media size change and reports single page`() {
        val sourceFile = tempFolder.newFile("img.png")
        val placement = PlacementState(xMm = 55f, yMm = 98.5f, widthMm = 100f, heightMm = 100f)
        val request =
            PrintRequest(
                sourceFile = sourceFile,
                sourceWidthPx = 1000,
                sourceHeightPx = 1000,
                transform = ImageTransform(),
                placement = placement,
                paperSize = PaperSize.A4,
                paperOrientation = PaperOrientation.PORTRAIT,
                outputDpi = OutputDpi.DPI_300,
                jobName = "TestJob",
            )
        val generator = ExactScalePdfGenerator()
        val adapter = PrePrintDocumentAdapter(request = request, pdfGenerator = generator)

        val infoSlot = slot<PrintDocumentInfo>()
        val changedSlot = slot<Boolean>()
        val callback =
            mockk<PrintDocumentAdapter.LayoutResultCallback> {
                every { onLayoutFinished(capture(infoSlot), capture(changedSlot)) } returns Unit
            }

        val oldAttrs =
            PrintAttributes
                .Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asPortrait())
                .build()
        val newAttrs =
            PrintAttributes
                .Builder()
                .setMediaSize(PrintAttributes.MediaSize.NA_LETTER.asPortrait())
                .build()

        adapter.onLayout(oldAttrs, newAttrs, CancellationSignal(), callback, null)

        assertEquals(1, infoSlot.captured.pageCount)
        assertEquals("TestJob", infoSlot.captured.name)
        assertTrue(changedSlot.captured)
        verify(exactly = 1) { callback.onLayoutFinished(any(), true) }
        adapter.onFinish()
    }

    @Test
    fun `onWrite cancellation delivers onWriteCancelled exactly once`() {
        val sourceFile = tempFolder.newFile("img.png")
        val destFile = tempFolder.newFile("out.pdf")
        val request =
            PrintRequest(
                sourceFile = sourceFile,
                sourceWidthPx = 1000,
                sourceHeightPx = 1000,
                transform = ImageTransform(),
                placement = PlacementState(xMm = 10f, yMm = 10f, widthMm = 100f, heightMm = 100f),
                paperSize = PaperSize.A4,
                paperOrientation = PaperOrientation.PORTRAIT,
                outputDpi = OutputDpi.DPI_300,
                jobName = "CancelJob",
            )

        val startedLatch = CountDownLatch(1)
        val cancelledCount = AtomicInteger(0)
        val finishedCount = AtomicInteger(0)
        val failedCount = AtomicInteger(0)
        val terminalLatch = CountDownLatch(1)

        val slowGenerator =
            object : ExactScalePdfGenerator() {
                override fun generatePdf(
                    sourceFile: File,
                    sourceWidthPx: Int,
                    sourceHeightPx: Int,
                    transform: ImageTransform,
                    placement: PlacementState,
                    paperMm: SizeMm,
                    outputDpi: OutputDpi,
                    outputStream: OutputStream,
                ) {
                    startedLatch.countDown()
                    Thread.sleep(2000)
                }
            }

        val adapter = PrePrintDocumentAdapter(request = request, pdfGenerator = slowGenerator)
        val signal = CancellationSignal()
        val callback =
            mockk<PrintDocumentAdapter.WriteResultCallback> {
                every { onWriteFinished(any()) } answers {
                    finishedCount.incrementAndGet()
                    terminalLatch.countDown()
                }
                every { onWriteCancelled() } answers {
                    cancelledCount.incrementAndGet()
                    terminalLatch.countDown()
                }
                every { onWriteFailed(any()) } answers {
                    failedCount.incrementAndGet()
                    terminalLatch.countDown()
                }
            }

        val pfd = ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_WRITE_ONLY)
        try {
            adapter.onWrite(arrayOf(PageRange.ALL_PAGES), pfd, signal, callback)
            assertTrue("Expected generator to start", startedLatch.await(2, TimeUnit.SECONDS))
            signal.cancel()
            assertTrue("Expected terminal callback", terminalLatch.await(2, TimeUnit.SECONDS))
            Thread.sleep(150)

            assertEquals(1, cancelledCount.get())
            assertEquals(0, finishedCount.get())
            assertEquals(0, failedCount.get())
        } finally {
            adapter.onFinish()
            pfd.close()
        }
    }
}
