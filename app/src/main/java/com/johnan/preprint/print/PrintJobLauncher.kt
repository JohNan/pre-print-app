package com.johnan.preprint.print

import android.app.Activity
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintJob
import android.print.PrintManager
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize

open class PrintJobLauncher(
    private val context: Context,
    private val pdfGenerator: ExactScalePdfGenerator,
) {
    open fun launchPrintJob(
        activity: Activity,
        request: PrintRequest,
    ): PrintJob? {
        val printManager =
            activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return null
        val adapter = PrePrintDocumentAdapter(request = request, pdfGenerator = pdfGenerator)
        val attributes = buildPrintAttributes(request)
        return printManager.print(request.jobName, adapter, attributes)
    }

    fun buildPrintAttributes(request: PrintRequest): PrintAttributes {
        val dpi = request.outputDpi.dpi
        return PrintAttributes
            .Builder()
            .setMediaSize(toMediaSize(request.paperSize, request.paperOrientation))
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setResolution(
                PrintAttributes.Resolution(
                    "preprint_$dpi",
                    "PrePrint $dpi DPI",
                    dpi,
                    dpi,
                ),
            ).build()
    }

    companion object {
        fun toMediaSize(
            paperSize: PaperSize,
            orientation: PaperOrientation,
        ): PrintAttributes.MediaSize {
            val base = toBaseMediaSize(paperSize)
            return when (orientation) {
                PaperOrientation.PORTRAIT -> base.asPortrait()
                PaperOrientation.LANDSCAPE -> base.asLandscape()
            }
        }

        fun toBaseMediaSize(paperSize: PaperSize): PrintAttributes.MediaSize =
            when (paperSize) {
                PaperSize.A4 -> PrintAttributes.MediaSize.ISO_A4
                PaperSize.A5 -> PrintAttributes.MediaSize.ISO_A5
                PaperSize.A3 -> PrintAttributes.MediaSize.ISO_A3
                PaperSize.LETTER -> PrintAttributes.MediaSize.NA_LETTER
                PaperSize.LEGAL -> PrintAttributes.MediaSize.NA_LEGAL
                PaperSize.PHOTO_10X15 -> PrintAttributes.MediaSize.NA_INDEX_4X6
                PaperSize.PHOTO_13X18 ->
                    PrintAttributes.MediaSize(
                        "PHOTO_13X18",
                        PaperSize.PHOTO_13X18.displayName,
                        5000,
                        7000,
                    )
            }
    }
}
