package com.johnan.preprint.print

import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.core.PlacementState
import java.io.File

data class PrintRequest(
    val sourceFile: File,
    val sourceWidthPx: Int,
    val sourceHeightPx: Int,
    val transform: ImageTransform,
    val placement: PlacementState,
    val paperSize: PaperSize,
    val paperOrientation: PaperOrientation,
    val outputDpi: OutputDpi,
    val jobName: String,
)
