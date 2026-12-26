package com.johnan.preprint.print

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.LayoutEngine
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PdfRectPt
import com.johnan.preprint.core.PlacementState
import com.johnan.preprint.core.SizeMm
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

fun interface PdfPageWriter {
    fun writeSinglePage(
        pageWidthPt: Int,
        pageHeightPt: Int,
        bitmap: Bitmap,
        destRectPt: PdfRectPt,
        outputStream: OutputStream,
    )
}

object AndroidPdfPageWriter : PdfPageWriter {
    override fun writeSinglePage(
        pageWidthPt: Int,
        pageHeightPt: Int,
        bitmap: Bitmap,
        destRectPt: PdfRectPt,
        outputStream: OutputStream,
    ) {
        val pdfDocument = PdfDocument()
        try {
            val destRect = RectF(destRectPt.leftPt, destRectPt.topPt, destRectPt.rightPt, destRectPt.bottomPt)
            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawBitmap(bitmap, null, destRect, drawPaint)
            pdfDocument.finishPage(page)

            pdfDocument.writeTo(outputStream)
            outputStream.flush()
        } finally {
            pdfDocument.close()
        }
    }
}

open class ExactScalePdfGenerator(
    private val pdfPageWriter: PdfPageWriter = AndroidPdfPageWriter,
) {
    open fun generatePdf(
        sourceFile: File,
        sourceWidthPx: Int,
        sourceHeightPx: Int,
        transform: ImageTransform,
        placement: PlacementState,
        paperMm: SizeMm,
        outputDpi: OutputDpi,
        outputStream: OutputStream,
    ) {
        require(sourceWidthPx > 0 && sourceHeightPx > 0) {
            "Source dimensions must be positive: ${sourceWidthPx}x$sourceHeightPx"
        }
        require(sourceFile.exists()) {
            "Source image file does not exist: ${sourceFile.absolutePath}"
        }

        val crop = transform.crop.clamped()
        val cropWidthFraction = (crop.right - crop.left).coerceIn(MIN_CROP_FRACTION, 1f)
        val cropHeightFraction = (crop.bottom - crop.top).coerceIn(MIN_CROP_FRACTION, 1f)
        val unrotatedCropW = (sourceWidthPx * cropWidthFraction).coerceAtLeast(1f)
        val unrotatedCropH = (sourceHeightPx * cropHeightFraction).coerceAtLeast(1f)

        val normalizedRotation = ((transform.normalizedRotation % 360) + 360) % 360
        val isQuarterTurn = normalizedRotation == 90 || normalizedRotation == 270
        val rotatedCropW = (if (isQuarterTurn) unrotatedCropH else unrotatedCropW).roundToInt().coerceAtLeast(1)
        val rotatedCropH = (if (isQuarterTurn) unrotatedCropW else unrotatedCropH).roundToInt().coerceAtLeast(1)
        val (targetRotatedW, targetRotatedH) =
            LayoutEngine.computeRenderPixelDimensions(
                placement = placement,
                dpi = outputDpi,
                croppedSourceWidthPx = rotatedCropW,
                croppedSourceHeightPx = rotatedCropH,
            )
        val targetUnrotatedW = if (isQuarterTurn) targetRotatedH else targetRotatedW
        val targetUnrotatedH = if (isQuarterTurn) targetRotatedW else targetRotatedH

        val scaleX = targetUnrotatedW.toFloat() / unrotatedCropW
        val scaleY = targetUnrotatedH.toFloat() / unrotatedCropH
        val decodeScale = min(1f, max(scaleX, scaleY)).coerceIn(MIN_DECODE_SCALE, 1f)
        val scaledW = (sourceWidthPx * decodeScale).roundToInt().coerceAtLeast(1)
        val scaledH = (sourceHeightPx * decodeScale).roundToInt().coerceAtLeast(1)

        val source = ImageDecoder.createSource(sourceFile)
        val decodedBitmap =
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                decoder.setTargetSize(scaledW, scaledH)

                val cropLeft = (crop.left * scaledW).roundToInt().coerceIn(0, scaledW - 1)
                val cropTop = (crop.top * scaledH).roundToInt().coerceIn(0, scaledH - 1)
                val cropRight = (crop.right * scaledW).roundToInt().coerceIn(cropLeft + 1, scaledW)
                val cropBottom = (crop.bottom * scaledH).roundToInt().coerceIn(cropTop + 1, scaledH)
                decoder.crop = Rect(cropLeft, cropTop, cropRight, cropBottom)
            }

        var finalBitmap: Bitmap = decodedBitmap
        try {
            if (normalizedRotation != 0) {
                val matrix = Matrix().apply { postRotate(normalizedRotation.toFloat()) }
                val rotated =
                    Bitmap.createBitmap(
                        decodedBitmap,
                        0,
                        0,
                        decodedBitmap.width,
                        decodedBitmap.height,
                        matrix,
                        true,
                    )
                if (rotated !== decodedBitmap) {
                    decodedBitmap.recycle()
                }
                finalBitmap = rotated
            }

            val (rawPageWidthPt, rawPageHeightPt) = LayoutEngine.paperSizePoints(paperMm)
            val pageWidthPt = rawPageWidthPt.coerceAtLeast(1)
            val pageHeightPt = rawPageHeightPt.coerceAtLeast(1)
            val destRectPt = LayoutEngine.toPdfRectPoints(placement)

            pdfPageWriter.writeSinglePage(
                pageWidthPt = pageWidthPt,
                pageHeightPt = pageHeightPt,
                bitmap = finalBitmap,
                destRectPt = destRectPt,
                outputStream = outputStream,
            )
        } finally {
            if (!finalBitmap.isRecycled) {
                finalBitmap.recycle()
            }
        }
    }

    companion object {
        private const val MIN_CROP_FRACTION = 0.001f
        private const val MIN_DECODE_SCALE = 0.01f
    }
}
