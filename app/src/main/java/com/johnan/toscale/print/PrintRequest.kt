package com.johnan.toscale.print

import com.johnan.toscale.core.ImageTransform
import com.johnan.toscale.core.OutputDpi
import com.johnan.toscale.core.PaperOrientation
import com.johnan.toscale.core.PaperSize
import com.johnan.toscale.core.PlacementState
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
