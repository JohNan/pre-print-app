package com.johnan.preprint.print

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.LayoutEngine
import com.johnan.preprint.core.NormalizedCropRect
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.core.PdfRectPt
import com.johnan.preprint.core.PlacementState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExactScalePdfGeneratorTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `generatePdf crops, rotates, maps exact A4 points, and recycles bitmap`() {
        val imageFile = tempFolder.newFile("sample.png")
        val bitmap = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        FileOutputStream(imageFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        var capturedWidthPt = 0
        var capturedHeightPt = 0
        var capturedRectPt: PdfRectPt? = null
        var capturedBitmapW = 0
        var capturedBitmapH = 0
        var capturedBitmap: Bitmap? = null

        val fakeWriter =
            PdfPageWriter { pageWidthPt, pageHeightPt, renderedBitmap, destRectPt, outputStream ->
                capturedWidthPt = pageWidthPt
                capturedHeightPt = pageHeightPt
                capturedRectPt = destRectPt
                capturedBitmapW = renderedBitmap.width
                capturedBitmapH = renderedBitmap.height
                capturedBitmap = renderedBitmap
                outputStream.write(byteArrayOf(0x25, 0x50, 0x44, 0x46))
            }

        val placement = PlacementState(xMm = 20f, yMm = 30f, widthMm = 80f, heightMm = 160f)
        val output = ByteArrayOutputStream()
        val generator = ExactScalePdfGenerator(pdfPageWriter = fakeWriter)
        generator.generatePdf(
            sourceFile = imageFile,
            sourceWidthPx = 200,
            sourceHeightPx = 100,
            transform =
                ImageTransform(
                    rotationDegrees = 90,
                    crop = NormalizedCropRect(left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f),
                ),
            placement = placement,
            paperMm = PaperSize.A4.dimensionsMm(PaperOrientation.PORTRAIT),
            outputDpi = OutputDpi.DPI_300,
            outputStream = output,
        )

        assertEquals(595, capturedWidthPt)
        assertEquals(842, capturedHeightPt)

        val expectedRect = LayoutEngine.toPdfRectPoints(placement)
        val rect = requireNotNull(capturedRectPt)
        assertEquals(expectedRect.leftPt, rect.leftPt, 0.01f)
        assertEquals(expectedRect.topPt, rect.topPt, 0.01f)
        assertEquals(expectedRect.rightPt, rect.rightPt, 0.01f)
        assertEquals(expectedRect.bottomPt, rect.bottomPt, 0.01f)

        assertEquals(80, capturedBitmapW)
        assertEquals(160, capturedBitmapH)
        assertTrue("Expected rotated bitmap height > width", capturedBitmapH > capturedBitmapW)
        val rendered = requireNotNull(capturedBitmap)
        assertTrue("Expected final bitmap to be recycled", rendered.isRecycled)
        assertTrue("Expected output stream bytes written", output.toByteArray().isNotEmpty())
    }
}
