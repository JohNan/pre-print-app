package com.johnan.preprint.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

object LayoutEngine {
    private const val MIN_SHORT_SIDE_MM = 5f
    private const val MAX_DIAGONAL_FACTOR = 2f
    private const val CENTER_TOLERANCE_MM = 1f
    private const val MIN_TRIM_FRACTION = 0.01f

    fun effectiveAspectRatio(
        sourceWidthPx: Int,
        sourceHeightPx: Int,
        transform: ImageTransform,
    ): Float {
        if (sourceWidthPx <= 0 || sourceHeightPx <= 0) return 1f
        val crop = transform.crop.clamped()
        val croppedWidth = sourceWidthPx * crop.width
        val croppedHeight = sourceHeightPx * crop.height
        if (croppedWidth <= 0f || croppedHeight <= 0f) return 1f
        val isQuarterTurn = transform.normalizedRotation % 180 != 0
        return if (isQuarterTurn) croppedHeight / croppedWidth else croppedWidth / croppedHeight
    }

    fun safeAreaMm(
        paperMm: SizeMm,
        marginMm: Float,
    ): RectMm {
        val safePaperW = paperMm.widthMm.coerceAtLeast(0f)
        val safePaperH = paperMm.heightMm.coerceAtLeast(0f)
        val maxMargin = (minOf(safePaperW, safePaperH) / 2f - 0.5f).coerceAtLeast(0f)
        val rawMargin = if (marginMm.isFinite()) marginMm else 0f
        val clampedMargin = rawMargin.coerceIn(0f, maxMargin)
        return RectMm(
            leftMm = clampedMargin,
            topMm = clampedMargin,
            widthMm = (safePaperW - 2f * clampedMargin).coerceAtLeast(0f),
            heightMm = (safePaperH - 2f * clampedMargin).coerceAtLeast(0f),
        )
    }

    fun fitCentered(
        aspectRatio: Float,
        bounds: RectMm,
    ): PlacementState {
        val safeRatio = sanitizeAspectRatio(aspectRatio)
        val boundsW = bounds.widthMm.coerceAtLeast(0f)
        val boundsH = bounds.heightMm.coerceAtLeast(0f)
        if (boundsW == 0f || boundsH == 0f) {
            return PlacementState(bounds.centerXMm, bounds.centerYMm, 0f, 0f)
        }
        val boundsRatio = boundsW / boundsH
        val width: Float
        val height: Float
        if (safeRatio >= boundsRatio) {
            width = boundsW
            height = boundsW / safeRatio
        } else {
            height = boundsH
            width = boundsH * safeRatio
        }
        return PlacementState(
            xMm = bounds.leftMm + (boundsW - width) / 2f,
            yMm = bounds.topMm + (boundsH - height) / 2f,
            widthMm = width,
            heightMm = height,
        )
    }

    fun fitToSafe(
        aspectRatio: Float,
        paperMm: SizeMm,
        marginMm: Float,
    ): PlacementState = fitCentered(aspectRatio, safeAreaMm(paperMm, marginMm))

    fun fitToPage(
        aspectRatio: Float,
        paperMm: SizeMm,
    ): PlacementState = fitCentered(aspectRatio, RectMm(0f, 0f, paperMm.widthMm, paperMm.heightMm))

    fun scalePercent(
        placement: PlacementState,
        aspectRatio: Float,
        paperMm: SizeMm,
        marginMm: Float,
    ): Float {
        val baseWidth = fitToSafe(aspectRatio, paperMm, marginMm).widthMm
        if (baseWidth <= 0f || !placement.widthMm.isFinite()) return 0f
        return (placement.widthMm / baseWidth) * 100f
    }

    fun applyScalePercent(
        current: PlacementState,
        percent: Float,
        aspectRatio: Float,
        paperMm: SizeMm,
        marginMm: Float,
    ): PlacementState {
        val baseWidth = fitToSafe(aspectRatio, paperMm, marginMm).widthMm
        val safePercent = if (percent.isFinite()) percent.coerceAtLeast(0f) else 100f
        return resizeAroundCenter(current, baseWidth * (safePercent / 100f), aspectRatio, paperMm)
    }

    fun applyWidthMm(
        current: PlacementState,
        newWidthMm: Float,
        aspectRatio: Float,
        paperMm: SizeMm,
    ): PlacementState = resizeAroundCenter(current, newWidthMm, aspectRatio, paperMm)

    fun applyHeightMm(
        current: PlacementState,
        newHeightMm: Float,
        aspectRatio: Float,
        paperMm: SizeMm,
    ): PlacementState {
        val safeRatio = sanitizeAspectRatio(aspectRatio)
        val safeHeight = if (newHeightMm.isFinite()) newHeightMm else current.heightMm
        return resizeAroundCenter(current, safeHeight * safeRatio, safeRatio, paperMm)
    }

    fun applyPositionMm(
        current: PlacementState,
        xMm: Float,
        yMm: Float,
    ): PlacementState =
        current.copy(
            xMm = if (xMm.isFinite()) xMm else current.xMm,
            yMm = if (yMm.isFinite()) yMm else current.yMm,
        )

    fun applyPinchZoom(
        current: PlacementState,
        zoomFactor: Float,
        aspectRatio: Float,
        paperMm: SizeMm,
    ): PlacementState {
        val safeFactor = if (zoomFactor.isFinite() && zoomFactor > 0f) zoomFactor else 1f
        return resizeAroundCenter(current, current.widthMm * safeFactor, aspectRatio, paperMm)
    }

    fun applyAlignment(
        current: PlacementState,
        anchor: AlignmentAnchor,
        paperMm: SizeMm,
        marginMm: Float,
    ): PlacementState {
        val safe = safeAreaMm(paperMm, marginMm)
        val xMin = if (current.widthMm <= safe.widthMm) safe.leftMm else 0f
        val xMax = if (current.widthMm <= safe.widthMm) safe.rightMm else paperMm.widthMm
        val yMin = if (current.heightMm <= safe.heightMm) safe.topMm else 0f
        val yMax = if (current.heightMm <= safe.heightMm) safe.bottomMm else paperMm.heightMm

        val newX =
            when (anchor) {
                AlignmentAnchor.TOP_LEFT,
                AlignmentAnchor.CENTER_LEFT,
                AlignmentAnchor.BOTTOM_LEFT,
                -> xMin

                AlignmentAnchor.TOP_CENTER,
                AlignmentAnchor.CENTER,
                AlignmentAnchor.BOTTOM_CENTER,
                -> (xMin + xMax - current.widthMm) / 2f

                AlignmentAnchor.TOP_RIGHT,
                AlignmentAnchor.CENTER_RIGHT,
                AlignmentAnchor.BOTTOM_RIGHT,
                -> xMax - current.widthMm
            }
        val newY =
            when (anchor) {
                AlignmentAnchor.TOP_LEFT,
                AlignmentAnchor.TOP_CENTER,
                AlignmentAnchor.TOP_RIGHT,
                -> yMin

                AlignmentAnchor.CENTER_LEFT,
                AlignmentAnchor.CENTER,
                AlignmentAnchor.CENTER_RIGHT,
                -> (yMin + yMax - current.heightMm) / 2f

                AlignmentAnchor.BOTTOM_LEFT,
                AlignmentAnchor.BOTTOM_CENTER,
                AlignmentAnchor.BOTTOM_RIGHT,
                -> yMax - current.heightMm
            }
        return current.copy(xMm = newX, yMm = newY)
    }

    fun applyDragWithSnap(
        current: PlacementState,
        deltaXMm: Float,
        deltaYMm: Float,
        paperMm: SizeMm,
        marginMm: Float,
        snapThresholdMm: Float = 2.5f,
    ): DragSnapResult {
        val safe = safeAreaMm(paperMm, marginMm)
        val threshold = if (snapThresholdMm.isFinite()) snapThresholdMm.coerceAtLeast(0f) else 0f
        val safeDeltaX = if (deltaXMm.isFinite()) deltaXMm else 0f
        val safeDeltaY = if (deltaYMm.isFinite()) deltaYMm else 0f

        val xTargets = buildAxisTargets(paperMm.widthMm, safe.leftMm, safe.rightMm)
        val yTargets = buildAxisTargets(paperMm.heightMm, safe.topMm, safe.bottomMm)

        val xSnap = snapAxis(current.xMm + safeDeltaX, current.widthMm, xTargets, threshold, SnapAxis.VERTICAL)
        val ySnap = snapAxis(current.yMm + safeDeltaY, current.heightMm, yTargets, threshold, SnapAxis.HORIZONTAL)

        val guides = buildList {
            xSnap.guide?.let(::add)
            ySnap.guide?.let(::add)
        }
        return DragSnapResult(
            placement = current.copy(xMm = xSnap.originMm, yMm = ySnap.originMm),
            guides = guides,
        )
    }

    fun adaptForPrintMediaChange(
        current: PlacementState,
        oldPaperMm: SizeMm,
        newPaperMm: SizeMm,
    ): PlacementState {
        val newX =
            adaptAxisOrigin(
                currentOrigin = current.xMm,
                span = current.widthMm,
                oldPaperSpan = oldPaperMm.widthMm,
                newPaperSpan = newPaperMm.widthMm,
            )
        val newY =
            adaptAxisOrigin(
                currentOrigin = current.yMm,
                span = current.heightMm,
                oldPaperSpan = oldPaperMm.heightMm,
                newPaperSpan = newPaperMm.heightMm,
            )
        return PlacementState(
            xMm = newX,
            yMm = newY,
            widthMm = current.widthMm,
            heightMm = current.heightMm,
        )
    }

    fun evaluateMarginStatus(
        placement: PlacementState,
        paperMm: SizeMm,
        marginMm: Float,
        toleranceMm: Float = 0.05f,
    ): MarginStatus {
        val tol = if (toleranceMm.isFinite()) toleranceMm.coerceAtLeast(0f) else 0.05f
        val safe = safeAreaMm(paperMm, marginMm)
        val exceedingPaper =
            placement.xMm < -tol ||
                placement.yMm < -tol ||
                placement.rightMm > paperMm.widthMm + tol ||
                placement.bottomMm > paperMm.heightMm + tol
        val exceedingSafe =
            placement.xMm < safe.leftMm - tol ||
                placement.yMm < safe.topMm - tol ||
                placement.rightMm > safe.rightMm + tol ||
                placement.bottomMm > safe.bottomMm + tol
        return MarginStatus(
            isExceedingSafeMargin = exceedingSafe,
            isExceedingPaper = exceedingPaper,
        )
    }

    fun toPdfRectPoints(placement: PlacementState): PdfRectPt {
        val scale = POINTS_PER_INCH / MM_PER_INCH
        return PdfRectPt(
            leftPt = placement.xMm * scale,
            topPt = placement.yMm * scale,
            rightPt = placement.rightMm * scale,
            bottomPt = placement.bottomMm * scale,
        )
    }

    fun paperSizePoints(paperMm: SizeMm): Pair<Int, Int> {
        val wPt = mmToRoundedPoints(paperMm.widthMm)
        val hPt = mmToRoundedPoints(paperMm.heightMm)
        return wPt to hPt
    }

    fun computeRenderPixelDimensions(
        placement: PlacementState,
        dpi: OutputDpi,
        croppedSourceWidthPx: Int,
        croppedSourceHeightPx: Int,
        maxTotalPixels: Int = 24_000_000,
    ): Pair<Int, Int> {
        val srcW = croppedSourceWidthPx.coerceAtLeast(1)
        val srcH = croppedSourceHeightPx.coerceAtLeast(1)
        val maxPixels = maxTotalPixels.coerceAtLeast(1).toLong()

        val rawW = (placement.widthMm.coerceAtLeast(0f).toDouble() / MM_PER_INCH.toDouble()) * dpi.dpi
        val rawH = (placement.heightMm.coerceAtLeast(0f).toDouble() / MM_PER_INCH.toDouble()) * dpi.dpi
        if (!rawW.isFinite() || !rawH.isFinite() || rawW <= 0.0 || rawH <= 0.0) {
            return 1 to 1
        }

        val noUpscaleScale = minOf(1.0, srcW.toDouble() / rawW, srcH.toDouble() / rawH)
        var w = rawW * noUpscaleScale
        var h = rawH * noUpscaleScale

        val total = w * h
        if (total > maxPixels.toDouble()) {
            val capScale = sqrt(maxPixels.toDouble() / total)
            w *= capScale
            h *= capScale
        }

        var outW = w.roundToInt().coerceIn(1, srcW)
        var outH = h.roundToInt().coerceIn(1, srcH)
        if (outW.toLong() * outH.toLong() > maxPixels) {
            outW = floor(w).toInt().coerceIn(1, srcW)
            outH = floor(h).toInt().coerceIn(1, srcH)
        }
        if (outW.toLong() * outH.toLong() > maxPixels) {
            if (outW >= outH) {
                outW = (maxPixels / outH.toLong()).toInt().coerceAtLeast(1)
            } else {
                outH = (maxPixels / outW.toLong()).toInt().coerceAtLeast(1)
            }
        }
        return outW to outH
    }

    fun computeAspectCrop(
        current: NormalizedCropRect,
        targetRatio: CropAspectRatio,
        sourceAspectRatio: Float,
    ): NormalizedCropRect {
        val base = current.clamped()
        val desiredRatio = targetRatio.ratio ?: return base
        val safeSourceRatio = sanitizeAspectRatio(sourceAspectRatio)
        val currentRenderedRatio = (base.width * safeSourceRatio) / base.height
        val targetNormRatio = desiredRatio / safeSourceRatio

        val newW: Float
        val newH: Float
        if (currentRenderedRatio > desiredRatio) {
            newH = base.height
            newW = newH * targetNormRatio
        } else {
            newW = base.width
            newH = newW / targetNormRatio
        }

        val centerX = (base.left + base.right) / 2f
        val centerY = (base.top + base.bottom) / 2f
        return NormalizedCropRect(
            left = centerX - newW / 2f,
            top = centerY - newH / 2f,
            right = centerX + newW / 2f,
            bottom = centerY + newH / 2f,
        ).clamped()
    }

    fun computeAutoTrimCrop(
        rowHasContent: BooleanArray,
        colHasContent: BooleanArray,
        paddingPx: Int = 2,
    ): NormalizedCropRect? {
        if (rowHasContent.isEmpty() || colHasContent.isEmpty()) return null
        val firstRow = rowHasContent.indexOfFirst { it }
        val lastRow = rowHasContent.indexOfLast { it }
        val firstCol = colHasContent.indexOfFirst { it }
        val lastCol = colHasContent.indexOfLast { it }
        if (firstRow == -1 || lastRow == -1 || firstCol == -1 || lastCol == -1) return null

        val pad = paddingPx.coerceAtLeast(0)
        val height = rowHasContent.size
        val width = colHasContent.size

        val trimTop = (firstRow - pad).coerceAtLeast(0)
        val trimBottom = (lastRow + 1 + pad).coerceAtMost(height)
        val trimLeft = (firstCol - pad).coerceAtLeast(0)
        val trimRight = (lastCol + 1 + pad).coerceAtMost(width)

        val left = trimLeft.toFloat() / width.toFloat()
        val top = trimTop.toFloat() / height.toFloat()
        val right = trimRight.toFloat() / width.toFloat()
        val bottom = trimBottom.toFloat() / height.toFloat()

        val nothingMeaningfulRemoved =
            left < MIN_TRIM_FRACTION &&
                top < MIN_TRIM_FRACTION &&
                (1f - right) < MIN_TRIM_FRACTION &&
                (1f - bottom) < MIN_TRIM_FRACTION
        if (nothingMeaningfulRemoved) return null

        return NormalizedCropRect(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
        ).clamped()
    }

    private fun sanitizeAspectRatio(aspectRatio: Float): Float =
        if (aspectRatio.isFinite() && aspectRatio > 0f) aspectRatio else 1f

    private fun mmToRoundedPoints(mm: Float): Int {
        if (!mm.isFinite() || mm <= 0f) return 1
        return (mm / MM_PER_INCH * POINTS_PER_INCH).roundToInt().coerceAtLeast(1)
    }

    private fun resizeAroundCenter(
        current: PlacementState,
        requestedWidthMm: Float,
        aspectRatio: Float,
        paperMm: SizeMm,
    ): PlacementState {
        val safeRatio = sanitizeAspectRatio(aspectRatio)
        val paperDiagonal =
            hypot(
                paperMm.widthMm.coerceAtLeast(0f),
                paperMm.heightMm.coerceAtLeast(0f),
            )
        val maxLongSide = (paperDiagonal * MAX_DIAGONAL_FACTOR).coerceAtLeast(MIN_SHORT_SIDE_MM)
        val minWidth = if (safeRatio >= 1f) MIN_SHORT_SIDE_MM * safeRatio else MIN_SHORT_SIDE_MM
        val rawMaxWidth = if (safeRatio >= 1f) maxLongSide else maxLongSide * safeRatio
        val maxWidth = max(minWidth, rawMaxWidth)

        val safeRequested = if (requestedWidthMm.isFinite()) requestedWidthMm else current.widthMm
        val newWidth = safeRequested.coerceIn(minWidth, maxWidth)
        val newHeight = newWidth / safeRatio
        return PlacementState(
            xMm = current.centerXMm - newWidth / 2f,
            yMm = current.centerYMm - newHeight / 2f,
            widthMm = newWidth,
            heightMm = newHeight,
        )
    }

    private fun adaptAxisOrigin(
        currentOrigin: Float,
        span: Float,
        oldPaperSpan: Float,
        newPaperSpan: Float,
    ): Float {
        val currentCenter = currentOrigin + span / 2f
        val oldCenter = oldPaperSpan / 2f
        val newCenter = newPaperSpan / 2f

        val targetCenter =
            when {
                abs(currentCenter - oldCenter) <= CENTER_TOLERANCE_MM -> newCenter
                oldPaperSpan > 0f -> (currentCenter / oldPaperSpan) * newPaperSpan
                else -> currentCenter
            }

        val rawOrigin = targetCenter - span / 2f
        return if (span <= newPaperSpan) {
            rawOrigin.coerceIn(0f, newPaperSpan - span)
        } else {
            rawOrigin.coerceIn(-span * 0.5f, newPaperSpan - span * 0.5f)
        }
    }

    private data class AxisTarget(
        val positionMm: Float,
        val target: SnapTarget,
    )

    private data class AxisSnapResult(
        val originMm: Float,
        val guide: SnapGuide?,
    )

    private fun buildAxisTargets(
        paperSpanMm: Float,
        safeStartMm: Float,
        safeEndMm: Float,
    ): List<AxisTarget> =
        buildList {
            add(AxisTarget(paperSpanMm / 2f, SnapTarget.CENTER))
            if (safeStartMm > 0f) {
                add(AxisTarget(safeStartMm, SnapTarget.SAFE_MARGIN))
            }
            if (safeEndMm < paperSpanMm) {
                add(AxisTarget(safeEndMm, SnapTarget.SAFE_MARGIN))
            }
            add(AxisTarget(0f, SnapTarget.PAPER_EDGE))
            add(AxisTarget(paperSpanMm, SnapTarget.PAPER_EDGE))
        }

    private fun snapAxis(
        rawOriginMm: Float,
        spanMm: Float,
        targets: List<AxisTarget>,
        thresholdMm: Float,
        axis: SnapAxis,
    ): AxisSnapResult {
        val refPoints = floatArrayOf(rawOriginMm, rawOriginMm + spanMm / 2f, rawOriginMm + spanMm)
        var bestDistance = Float.POSITIVE_INFINITY
        var bestPriority = Int.MAX_VALUE
        var bestOrigin = rawOriginMm
        var bestGuide: SnapGuide? = null

        for (target in targets) {
            val priority = targetPriority(target.target)
            for (ref in refPoints) {
                val delta = target.positionMm - ref
                val distance = abs(delta)
                if (distance <= thresholdMm) {
                    val isBetterDistance = distance < bestDistance - 1e-4f
                    val isTieWithHigherPriority = abs(distance - bestDistance) <= 1e-4f && priority < bestPriority
                    if (isBetterDistance || isTieWithHigherPriority) {
                        bestDistance = distance
                        bestPriority = priority
                        bestOrigin = rawOriginMm + delta
                        bestGuide = SnapGuide(axis = axis, positionMm = target.positionMm, target = target.target)
                    }
                }
            }
        }
        return AxisSnapResult(originMm = bestOrigin, guide = bestGuide)
    }

    private fun targetPriority(target: SnapTarget): Int =
        when (target) {
            SnapTarget.CENTER -> 0
            SnapTarget.SAFE_MARGIN -> 1
            SnapTarget.PAPER_EDGE -> 2
        }
}
