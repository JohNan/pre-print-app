package com.johnan.preprint.data.media

import com.johnan.preprint.core.NormalizedCropRect
import java.io.File

data class LoadedMedia(
    val sessionImageFile: File,
    val sourceWidthPx: Int,
    val sourceHeightPx: Int,
    val displayName: String,
    val sourcePdfFile: File? = null,
    val pdfPageCount: Int = 1,
    val currentPdfPage: Int = 0,
    val suggestedAutoTrimCrop: NormalizedCropRect? = null,
)
