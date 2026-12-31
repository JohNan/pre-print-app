package com.johnan.toscale.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintJobId
import android.print.PrinterCapabilitiesInfo
import android.print.PrinterId
import android.print.PrinterInfo
import android.printservice.PrintJob
import android.printservice.PrintService
import android.printservice.PrinterDiscoverySession
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.johnan.toscale.R
import com.johnan.toscale.core.OutputDpi
import com.johnan.toscale.core.PaperSize
import com.johnan.toscale.data.media.copyWithLimit
import com.johnan.toscale.print.PrintJobLauncher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class ToScalePrintService : PrintService() {
    private val serviceScope = CoroutineScope(SupervisorJob())
    private val activeJobs = ConcurrentHashMap<PrintJobId, Job>()
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    internal var mainDispatcher: CoroutineDispatcher = Dispatchers.Main

    override fun onDestroy() {
        activeJobs.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onCreatePrinterDiscoverySession(): PrinterDiscoverySession =
        ToScaleDiscoverySession()

    override fun onRequestCancelPrintJob(printJob: PrintJob) {
        handleRequestCancelPrintJob(printJob)
    }

    override fun onPrintJobQueued(printJob: PrintJob) {
        handlePrintJobQueued(printJob)
    }

    internal fun handleRequestCancelPrintJob(printJob: PrintJob) {
        printJob.id?.let { activeJobs.remove(it)?.cancel() }
        if (printJob.isQueued || printJob.isStarted || printJob.isBlocked) {
            printJob.cancel()
        }
    }

    internal fun handlePrintJobQueued(printJob: PrintJob) {
        if (!printJob.isStarted && !printJob.start()) {
            return
        }

        val documentData = printJob.document.data
        if (documentData == null) {
            printJob.fail("Empty print document")
            return
        }

        val jobId = printJob.id
        val documentClosed = AtomicBoolean(false)
        val job =
            serviceScope.launch(ioDispatcher) {
                val incomingDir = File(cacheDir, INCOMING_DIR_NAME).apply { mkdirs() }
                val outFile = File(incomingDir, "job_${UUID.randomUUID()}.pdf")

                val copyError =
                    try {
                        cleanExpiredJobs(incomingDir)
                        if (!documentClosed.compareAndSet(false, true)) {
                            throw CancellationException("Document descriptor already closed")
                        }
                        ParcelFileDescriptor.AutoCloseInputStream(documentData).use { input ->
                            BufferedOutputStream(FileOutputStream(outFile)).use { output ->
                                copyWithLimit(input, output, MAX_INCOMING_PDF_BYTES)
                            }
                        }
                        null
                    } catch (e: CancellationException) {
                        outFile.delete()
                        throw e
                    } catch (e: Exception) {
                        outFile.delete()
                        e
                    }

                var delivered = false
                try {
                    withContext(mainDispatcher) {
                        if (copyError != null) {
                            if (printJob.isQueued || printJob.isStarted || printJob.isBlocked) {
                                printJob.fail("Failed to save incoming print job")
                            }
                            return@withContext
                        }
                        if (!printJob.isStarted || !printJob.complete()) {
                            outFile.delete()
                            return@withContext
                        }

                        delivered = true
                        deliverIncomingPdf(outFile)
                    }
                } catch (e: CancellationException) {
                    if (!delivered) {
                        outFile.delete()
                    }
                    throw e
                }
            }

        if (jobId != null) {
            activeJobs[jobId] = job
        }
        job.invokeOnCompletion {
            if (documentClosed.compareAndSet(false, true)) {
                runCatching { documentData.close() }
            }
            if (jobId != null) {
                activeJobs.remove(jobId, job)
            }
        }
    }

    private fun deliverIncomingPdf(outFile: File) {
        val launchIntent =
            Intent(this, IncomingPrintRouterActivity::class.java).apply {
                putExtra(EXTRA_INCOMING_PDF_PATH, outFile.absolutePath)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP,
                )
            }

        if (Settings.canDrawOverlays(this)) {
            val started =
                runCatching {
                    startActivity(launchIntent)
                }.isSuccess
            if (started) {
                NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
            } else {
                postIncomingJobNotification(launchIntent)
            }
        } else {
            postIncomingJobNotification(launchIntent)
        }
    }

    private fun postIncomingJobNotification(launchIntent: Intent) {
        ensureNotificationChannel()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val pendingIntent =
            PendingIntent.getActivity(
                this,
                NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat
                .Builder(this, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_print)
                .setContentTitle(getString(R.string.notification_incoming_job_title))
                .setContentText(getString(R.string.notification_incoming_job_text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel =
            NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_incoming_jobs),
                NotificationManager.IMPORTANCE_HIGH,
            )
        manager.createNotificationChannel(channel)
    }

    private fun buildPrinterInfo(printerId: PrinterId): PrinterInfo {
        val defaultPaper = PaperSize.defaultForCountry(Locale.getDefault().country).first
        val capabilitiesBuilder =
            PrinterCapabilitiesInfo
                .Builder(printerId)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .setColorModes(
                    PrintAttributes.COLOR_MODE_COLOR or PrintAttributes.COLOR_MODE_MONOCHROME,
                    PrintAttributes.COLOR_MODE_COLOR,
                )

        PaperSize.entries.forEach { size ->
            capabilitiesBuilder.addMediaSize(
                PrintJobLauncher.toBaseMediaSize(size),
                size == defaultPaper,
            )
        }

        OutputDpi.entries.forEach { dpi ->
            capabilitiesBuilder.addResolution(
                PrintAttributes.Resolution(
                    "toscale_${dpi.dpi}",
                    "ToScale ${dpi.dpi} DPI",
                    dpi.dpi,
                    dpi.dpi,
                ),
                dpi == OutputDpi.DPI_300,
            )
        }

        return PrinterInfo
            .Builder(
                printerId,
                getString(R.string.print_service_printer_name),
                PrinterInfo.STATUS_IDLE,
            ).setDescription(getString(R.string.print_service_printer_description))
            .setCapabilities(capabilitiesBuilder.build())
            .build()
    }

    private fun cleanExpiredJobs(incomingDir: File) {
        val cutoffMillis = System.currentTimeMillis() - JOB_RETENTION_MILLIS
        incomingDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffMillis) {
                file.delete()
            }
        }
    }

    private inner class ToScaleDiscoverySession : PrinterDiscoverySession() {
        private val printerId: PrinterId = generatePrinterId(PRINTER_LOCAL_ID)

        override fun onStartPrinterDiscovery(priorityList: MutableList<PrinterId>) {
            addPrinters(listOf(buildPrinterInfo(printerId)))
        }

        override fun onStopPrinterDiscovery() = Unit

        override fun onValidatePrinters(printerIds: MutableList<PrinterId>) {
            if (printerId in printerIds) {
                addPrinters(listOf(buildPrinterInfo(printerId)))
            }
        }

        override fun onStartPrinterStateTracking(printerId: PrinterId) {
            if (printerId == this.printerId) {
                addPrinters(listOf(buildPrinterInfo(this.printerId)))
            }
        }

        override fun onStopPrinterStateTracking(printerId: PrinterId) = Unit

        override fun onDestroy() = Unit
    }

    companion object {
        const val PRINTER_LOCAL_ID = "toscale_printer"
        const val NOTIFICATION_CHANNEL_ID = "toscale_incoming_jobs"
        const val NOTIFICATION_ID = 4101
        const val EXTRA_INCOMING_PDF_PATH = "com.johnan.toscale.EXTRA_INCOMING_PDF_PATH"
        const val EXTRA_INCOMING_JOB_TOKEN = "com.johnan.toscale.EXTRA_INCOMING_JOB_TOKEN"
        const val INCOMING_DIR_NAME = "incoming_print_jobs"
        private const val JOB_RETENTION_MILLIS = 24L * 60L * 60L * 1000L
        private const val MAX_INCOMING_PDF_BYTES = 100L * 1024L * 1024L
    }
}
