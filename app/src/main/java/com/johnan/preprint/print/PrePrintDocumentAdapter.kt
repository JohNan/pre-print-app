package com.johnan.preprint.print

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import com.johnan.preprint.core.LayoutEngine
import com.johnan.preprint.core.MILS_PER_INCH
import com.johnan.preprint.core.MM_PER_INCH
import com.johnan.preprint.core.PlacementState
import com.johnan.preprint.core.SizeMm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class PrePrintDocumentAdapter(
    private val request: PrintRequest,
    private val pdfGenerator: ExactScalePdfGenerator,
) : PrintDocumentAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var writeJob: Job? = null

    private val requestedPaperMm: SizeMm = request.paperSize.dimensionsMm(request.paperOrientation)
    private var effectivePaperMm: SizeMm = requestedPaperMm
    private var effectivePlacement: PlacementState = request.placement

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            return
        }

        val mediaSize = newAttributes?.mediaSize
        val newPaperMm =
            if (mediaSize != null) {
                SizeMm(
                    widthMm = mediaSize.widthMils.toFloat() * MM_PER_INCH / MILS_PER_INCH,
                    heightMm = mediaSize.heightMils.toFloat() * MM_PER_INCH / MILS_PER_INCH,
                )
            } else {
                requestedPaperMm
            }

        val newPlacement =
            LayoutEngine.adaptForPrintMediaChange(
                request.placement,
                requestedPaperMm,
                newPaperMm,
            )

        val changed =
            oldAttributes == null ||
                newPaperMm != effectivePaperMm ||
                newPlacement != effectivePlacement ||
                oldAttributes.mediaSize != newAttributes?.mediaSize

        effectivePaperMm = newPaperMm
        effectivePlacement = newPlacement

        val info =
            PrintDocumentInfo
                .Builder(request.jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()

        callback?.onLayoutFinished(info, changed)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?,
    ) {
        writeJob?.cancel()

        if (destination == null) {
            callback?.onWriteFailed("Missing print destination descriptor")
            return
        }
        if (cancellationSignal?.isCanceled == true) {
            callback?.onWriteCancelled()
            return
        }

        val paperMmSnapshot = effectivePaperMm
        val placementSnapshot = effectivePlacement
        val callbackDelivered = AtomicBoolean(false)

        fun deliverOnce(block: () -> Unit) {
            if (callbackDelivered.compareAndSet(false, true)) {
                block()
            }
        }

        val job =
            scope.launch {
                try {
                    FileOutputStream(destination.fileDescriptor).use { outputStream ->
                        pdfGenerator.generatePdf(
                            sourceFile = request.sourceFile,
                            sourceWidthPx = request.sourceWidthPx,
                            sourceHeightPx = request.sourceHeightPx,
                            transform = request.transform,
                            placement = placementSnapshot,
                            paperMm = paperMmSnapshot,
                            outputDpi = request.outputDpi,
                            outputStream = outputStream,
                        )
                    }
                    if (cancellationSignal?.isCanceled == true) {
                        deliverOnce { callback?.onWriteCancelled() }
                    } else {
                        deliverOnce { callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) }
                    }
                } catch (_: CancellationException) {
                    deliverOnce { callback?.onWriteCancelled() }
                } catch (error: Throwable) {
                    if (cancellationSignal?.isCanceled == true) {
                        deliverOnce { callback?.onWriteCancelled() }
                    } else {
                        deliverOnce { callback?.onWriteFailed(error.message ?: "Failed to generate PDF") }
                    }
                }
            }
        writeJob = job

        cancellationSignal?.setOnCancelListener {
            job.cancel()
            deliverOnce { callback?.onWriteCancelled() }
        }
    }

    override fun onFinish() {
        writeJob?.cancel()
        writeJob = null
        scope.cancel()
        super.onFinish()
    }
}
