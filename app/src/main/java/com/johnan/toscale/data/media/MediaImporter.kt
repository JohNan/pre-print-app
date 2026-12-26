package com.johnan.toscale.data.media

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.graphics.createBitmap
import com.johnan.toscale.core.ImageTransform
import com.johnan.toscale.core.LayoutEngine
import com.johnan.toscale.core.NormalizedCropRect
import com.johnan.toscale.core.POINTS_PER_INCH
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

interface MediaImporter {
    suspend fun importImageUri(uri: Uri): Result<LoadedMedia>

    suspend fun importIncomingPdf(
        pdfFile: File,
        pageIndex: Int = 0,
    ): Result<LoadedMedia>

    suspend fun loadPreviewBitmap(
        file: File,
        transform: ImageTransform,
        maxEdgePx: Int = DEFAULT_PREVIEW_MAX_EDGE_PX,
    ): Bitmap?

    companion object {
        const val DEFAULT_PREVIEW_MAX_EDGE_PX = 1600
    }
}

class AndroidMediaImporter(
    private val context: Context,
) : MediaImporter {
    private val sessionsDir: File
        get() = File(context.cacheDir, SESSIONS_DIR_NAME).apply { mkdirs() }

    override suspend fun importImageUri(uri: Uri): Result<LoadedMedia> =
        withContext(Dispatchers.IO) {
            var copiedFile: File? = null
            try {
                require(uri.scheme == ContentResolver.SCHEME_CONTENT) {
                    "Only content:// URIs are supported"
                }
                val authority = uri.authority
                require(
                    !authority.isNullOrBlank() &&
                        authority != context.packageName &&
                        !authority.startsWith("${context.packageName}."),
                ) {
                    "Unsupported URI authority"
                }

                cleanOldSessionFiles()
                val outFile = File(sessionsDir, "$IMAGE_FILE_PREFIX${UUID.randomUUID()}")
                copiedFile = outFile

                val inputStream =
                    context.contentResolver.openInputStream(uri)
                        ?: throw IOException("Unable to open input stream for URI")
                inputStream.use { input ->
                    BufferedOutputStream(FileOutputStream(outFile)).use { output ->
                        copyWithLimit(input, output, MAX_IMPORT_IMAGE_BYTES)
                    }
                }

                val (width, height) = readExifCorrectedDimensions(outFile)
                check(
                    width in 1..MAX_IMAGE_DIMENSION_PX &&
                        height in 1..MAX_IMAGE_DIMENSION_PX &&
                        width.toLong() * height.toLong() <= MAX_IMAGE_PIXELS,
                ) {
                    "Decoded image has invalid or excessive dimensions: ${width}x$height"
                }

                val displayName = resolveDisplayName(uri)
                Result.success(
                    LoadedMedia(
                        sessionImageFile = outFile,
                        sourceWidthPx = width,
                        sourceHeightPx = height,
                        displayName = displayName,
                    ),
                )
            } catch (e: CancellationException) {
                copiedFile?.delete()
                throw e
            } catch (e: Throwable) {
                copiedFile?.delete()
                Result.failure(e)
            }
        }

    override suspend fun importIncomingPdf(
        pdfFile: File,
        pageIndex: Int,
    ): Result<LoadedMedia> =
        withContext(Dispatchers.IO) {
            var renderedBitmap: Bitmap? = null
            try {
                if (!pdfFile.exists()) {
                    throw IOException("Incoming PDF file not found: ${pdfFile.absolutePath}")
                }

                val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val pageCount = renderer.pageCount
                        check(pageCount > 0) { "PDF has no pages" }

                        val safePageIndex = pageIndex.coerceIn(0, pageCount - 1)
                        renderer.openPage(safePageIndex).use { page ->
                            val rawW =
                                (page.width.toFloat() / POINTS_PER_INCH * PDF_IMPORT_DPI)
                                    .roundToInt()
                                    .coerceAtLeast(1)
                            val rawH =
                                (page.height.toFloat() / POINTS_PER_INCH * PDF_IMPORT_DPI)
                                    .roundToInt()
                                    .coerceAtLeast(1)
                            val longest = max(rawW, rawH)
                            val scale =
                                if (longest > MAX_PDF_EDGE_PX) {
                                    MAX_PDF_EDGE_PX.toFloat() / longest
                                } else {
                                    1f
                                }
                            val renderW = (rawW * scale).roundToInt().coerceAtLeast(1)
                            val renderH = (rawH * scale).roundToInt().coerceAtLeast(1)

                            val bitmap = createBitmap(renderW, renderH)
                            renderedBitmap = bitmap
                            bitmap.eraseColor(Color.WHITE)
                            page.render(
                                bitmap,
                                null,
                                null,
                                PdfRenderer.Page.RENDER_MODE_FOR_PRINT,
                            )

                            val suggestedCrop = computeAutoTrimCrop(bitmap)
                            val outFile = File(sessionsDir, "pdf_page_$safePageIndex.png")
                            BufferedOutputStream(FileOutputStream(outFile)).use { output ->
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                            }

                            Result.success(
                                LoadedMedia(
                                    sessionImageFile = outFile,
                                    sourceWidthPx = renderW,
                                    sourceHeightPx = renderH,
                                    displayName = pdfFile.nameWithoutExtension.ifBlank { "PDF" },
                                    sourcePdfFile = pdfFile,
                                    pdfPageCount = pageCount,
                                    currentPdfPage = safePageIndex,
                                    suggestedAutoTrimCrop = suggestedCrop,
                                ),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            } finally {
                renderedBitmap?.recycle()
            }
        }

    override suspend fun loadPreviewBitmap(
        file: File,
        transform: ImageTransform,
        maxEdgePx: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!file.exists() || maxEdgePx <= 0) {
                return@withContext null
            }

            var decoded: Bitmap? = null
            try {
                val crop = transform.crop.clamped()
                val source = ImageDecoder.createSource(file)
                decoded =
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = false

                        val srcW = info.size.width.coerceAtLeast(1)
                        val srcH = info.size.height.coerceAtLeast(1)
                        val longest = max(srcW, srcH)
                        val scale =
                            if (longest > maxEdgePx) {
                                maxEdgePx.toFloat() / longest
                            } else {
                                1f
                            }
                        val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
                        val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)

                        val left = (crop.left * targetW).roundToInt().coerceIn(0, targetW - 1)
                        val top = (crop.top * targetH).roundToInt().coerceIn(0, targetH - 1)
                        val right =
                            (crop.right * targetW).roundToInt().coerceIn(left + 1, targetW)
                        val bottom =
                            (crop.bottom * targetH).roundToInt().coerceIn(top + 1, targetH)
                        decoder.crop = Rect(left, top, right, bottom)
                    }

                val rotation = ((transform.normalizedRotation % 360) + 360) % 360
                if (rotation == 0) {
                    decoded
                } else {
                    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                    val rotated =
                        Bitmap.createBitmap(
                            decoded,
                            0,
                            0,
                            decoded.width,
                            decoded.height,
                            matrix,
                            true,
                        )
                    if (rotated !== decoded) {
                        decoded.recycle()
                    }
                    rotated
                }
            } catch (e: CancellationException) {
                decoded?.recycle()
                throw e
            } catch (_: Throwable) {
                decoded?.recycle()
                null
            }
        }

    private fun cleanOldSessionFiles() {
        val cutoffMillis = System.currentTimeMillis() - SESSION_RETENTION_MILLIS
        sessionsDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (file.name.startsWith(IMAGE_FILE_PREFIX) || file.lastModified() < cutoffMillis) {
                file.delete()
            }
        }
    }

    private fun readExifCorrectedDimensions(file: File): Pair<Int, Int> {
        var width = 0
        var height = 0
        val source = ImageDecoder.createSource(file)
        val tinyBitmap =
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                width = info.size.width
                height = info.size.height
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(1, 1)
            }
        tinyBitmap.recycle()
        return width to height
    }

    private fun resolveDisplayName(uri: Uri): String {
        val queried =
            runCatching {
                context.contentResolver
                    .query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (columnIndex >= 0 && cursor.moveToFirst()) {
                            cursor.getString(columnIndex)
                        } else {
                            null
                        }
                    }
            }.getOrNull()

        return queried
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
            ?: "Image"
    }

    private fun computeAutoTrimCrop(bitmap: Bitmap): NormalizedCropRect? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return null
        }

        val stride = max(1, max(width, height) / AUTO_TRIM_SAMPLE_MAX_EDGE)
        val sampleW = (width + stride - 1) / stride
        val sampleH = (height + stride - 1) / stride
        val rowHasContent = BooleanArray(sampleH)
        val colHasContent = BooleanArray(sampleW)
        val rowBuffer = IntArray(width)

        var y = 0
        var sy = 0
        while (y < height && sy < sampleH) {
            bitmap.getPixels(rowBuffer, 0, width, 0, y, width, 1)
            var x = 0
            var sx = 0
            while (x < width && sx < sampleW) {
                val pixel = rowBuffer[x]
                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                if (r < WHITE_THRESHOLD || g < WHITE_THRESHOLD || b < WHITE_THRESHOLD) {
                    rowHasContent[sy] = true
                    colHasContent[sx] = true
                }
                x += stride
                sx++
            }
            y += stride
            sy++
        }

        return LayoutEngine.computeAutoTrimCrop(rowHasContent, colHasContent)
    }

    companion object {
        private const val SESSIONS_DIR_NAME = "sessions"
        private const val IMAGE_FILE_PREFIX = "img_"
        private const val PDF_IMPORT_DPI = 300f
        private const val MAX_PDF_EDGE_PX = 4096
        private const val MAX_IMPORT_IMAGE_BYTES = 50L * 1024L * 1024L
        private const val MAX_IMAGE_DIMENSION_PX = 20_000
        private const val MAX_IMAGE_PIXELS = 200_000_000L
        private const val SESSION_RETENTION_MILLIS = 24L * 60L * 60L * 1000L
        private const val AUTO_TRIM_SAMPLE_MAX_EDGE = 512
        private const val WHITE_THRESHOLD = 248
    }
}
