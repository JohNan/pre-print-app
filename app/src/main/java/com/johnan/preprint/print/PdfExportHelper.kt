package com.johnan.preprint.print

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

open class PdfExportHelper(
    private val context: Context,
    private val pdfGenerator: ExactScalePdfGenerator,
) {
    open suspend fun exportToCacheForShare(request: PrintRequest): Result<Uri> =
        withContext(Dispatchers.IO) {
            var outFile: File? = null
            try {
                val exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME).apply { mkdirs() }
                cleanExpiredExports(exportsDir)

                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val suffix = UUID.randomUUID().toString().take(8)
                val targetFile = File(exportsDir, "PrePrint_${timestamp}_$suffix.pdf")
                outFile = targetFile

                BufferedOutputStream(FileOutputStream(targetFile)).use { outputStream ->
                    pdfGenerator.generatePdf(
                        sourceFile = request.sourceFile,
                        sourceWidthPx = request.sourceWidthPx,
                        sourceHeightPx = request.sourceHeightPx,
                        transform = request.transform,
                        placement = request.placement,
                        paperMm = request.paperSize.dimensionsMm(request.paperOrientation),
                        outputDpi = request.outputDpi,
                        outputStream = outputStream,
                    )
                }

                val authority = "${context.packageName}.fileprovider"
                Result.success(FileProvider.getUriForFile(context, authority, targetFile))
            } catch (e: CancellationException) {
                outFile?.delete()
                throw e
            } catch (e: Throwable) {
                outFile?.delete()
                Result.failure(e)
            }
        }

    open suspend fun exportToUri(
        request: PrintRequest,
        destinationUri: Uri,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val outputStream =
                    context.contentResolver.openOutputStream(destinationUri)
                        ?: throw IOException("Unable to open output stream for URI: $destinationUri")
                outputStream.use { stream ->
                    BufferedOutputStream(stream).use { buffered ->
                        pdfGenerator.generatePdf(
                            sourceFile = request.sourceFile,
                            sourceWidthPx = request.sourceWidthPx,
                            sourceHeightPx = request.sourceHeightPx,
                            transform = request.transform,
                            placement = request.placement,
                            paperMm = request.paperSize.dimensionsMm(request.paperOrientation),
                            outputDpi = request.outputDpi,
                            outputStream = buffered,
                        )
                    }
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    private fun cleanExpiredExports(exportsDir: File) {
        val cutoffMillis = System.currentTimeMillis() - EXPORT_RETENTION_MILLIS
        exportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffMillis) {
                file.delete()
            }
        }
    }

    companion object {
        private const val EXPORTS_DIR_NAME = "exports"
        private const val EXPORT_RETENTION_MILLIS = 24L * 60L * 60L * 1000L
    }
}
