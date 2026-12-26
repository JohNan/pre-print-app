package com.johnan.preprint.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.roundToInt

class LayoutEngineTest {
    private val a4 = PaperSize.A4.dimensionsMm(PaperOrientation.PORTRAIT)
    private val letter = PaperSize.LETTER.dimensionsMm(PaperOrientation.PORTRAIT)

    @Test
    fun effectiveAspectRatio_accountsForCropRotationAndInvalidInputs() {
        assertEquals(1f, LayoutEngine.effectiveAspectRatio(0, 1000, ImageTransform()), 1e-5f)
        assertEquals(1f, LayoutEngine.effectiveAspectRatio(1000, -5, ImageTransform()), 1e-5f)

        val landscape = ImageTransform()
        assertEquals(2f, LayoutEngine.effectiveAspectRatio(2000, 1000, landscape), 1e-5f)
        assertEquals(0.5f, LayoutEngine.effectiveAspectRatio(2000, 1000, landscape.rotatedClockwise()), 1e-5f)

        val cropped = ImageTransform(crop = NormalizedCropRect(0.25f, 0f, 0.75f, 1f))
        assertEquals(1f, LayoutEngine.effectiveAspectRatio(2000, 1000, cropped), 1e-5f)
        assertEquals(1f, LayoutEngine.effectiveAspectRatio(2000, 1000, cropped.rotatedClockwise()), 1e-5f)
    }

    @Test
    fun safeAreaMm_clampsNegativeAndExcessiveMargins() {
        assertEquals(RectMm(10f, 10f, 190f, 277f), LayoutEngine.safeAreaMm(a4, 10f))
        assertEquals(RectMm(0f, 0f, 210f, 297f), LayoutEngine.safeAreaMm(a4, -5f))
        assertEquals(RectMm(0f, 0f, 210f, 297f), LayoutEngine.safeAreaMm(a4, Float.NaN))

        val hugeMargin = LayoutEngine.safeAreaMm(a4, 500f)
        assertEquals(104.5f, hugeMargin.leftMm, 1e-4f)
        assertEquals(104.5f, hugeMargin.topMm, 1e-4f)
        assertEquals(1f, hugeMargin.widthMm, 1e-4f)
        assertEquals(88f, hugeMargin.heightMm, 1e-4f)
    }

    @Test
    fun fitToSafeAndFitToPage_centerAndPreserveAspectRatio() {
        val wide = LayoutEngine.fitToSafe(2f, a4, 10f)
        assertEquals(190f, wide.widthMm, 1e-4f)
        assertEquals(95f, wide.heightMm, 1e-4f)
        assertEquals(105f, wide.centerXMm, 1e-4f)
        assertEquals(148.5f, wide.centerYMm, 1e-4f)

        val tall = LayoutEngine.fitToPage(0.5f, a4)
        assertEquals(148.5f, tall.widthMm, 1e-4f)
        assertEquals(297f, tall.heightMm, 1e-4f)
        assertEquals(105f, tall.centerXMm, 1e-4f)
        assertEquals(148.5f, tall.centerYMm, 1e-4f)
    }

    @Test
    fun scaleAndDimensionEdits_preserveCenterAspectAndClampBounds() {
        val aspect = 1.5f
        val initial = LayoutEngine.fitToSafe(aspect, a4, 10f)
        assertEquals(100f, LayoutEngine.scalePercent(initial, aspect, a4, 10f), 1e-3f)

        val half = LayoutEngine.applyScalePercent(initial, 50f, aspect, a4, 10f)
        assertEquals(initial.widthMm / 2f, half.widthMm, 1e-3f)
        assertEquals(initial.heightMm / 2f, half.heightMm, 1e-3f)
        assertEquals(initial.centerXMm, half.centerXMm, 1e-3f)
        assertEquals(initial.centerYMm, half.centerYMm, 1e-3f)

        val tiny = LayoutEngine.applyWidthMm(initial, 1f, aspect, a4)
        assertEquals(5f, tiny.heightMm, 1e-3f)
        assertEquals(7.5f, tiny.widthMm, 1e-3f)

        val maxDiag = hypot(a4.widthMm, a4.heightMm) * 2f
        val huge = LayoutEngine.applyHeightMm(initial, 10_000f, aspect, a4)
        assertEquals(maxDiag, huge.widthMm, 1e-2f)
        assertEquals(aspect, huge.widthMm / huge.heightMm, 1e-3f)

        val zoomed = LayoutEngine.applyPinchZoom(half, 1.5f, aspect, a4)
        assertEquals(half.widthMm * 1.5f, zoomed.widthMm, 1e-3f)
        assertEquals(half.centerXMm, zoomed.centerXMm, 1e-3f)
        assertEquals(half.centerYMm, zoomed.centerYMm, 1e-3f)

        val invalidZoom = LayoutEngine.applyPinchZoom(half, 0f, aspect, a4)
        assertEquals(half.widthMm, invalidZoom.widthMm, 1e-3f)

        val moved = LayoutEngine.applyPositionMm(initial, 20f, 30f)
        assertEquals(20f, moved.xMm, 1e-4f)
        assertEquals(30f, moved.yMm, 1e-4f)
        assertEquals(initial.widthMm, moved.widthMm, 1e-4f)
    }

    @Test
    fun applyAlignment_usesSafeBoundsWhenFittingAndPaperBoundsWhenExceeding() {
        val small = PlacementState(50f, 50f, 60f, 40f)
        val topLeft = LayoutEngine.applyAlignment(small, AlignmentAnchor.TOP_LEFT, a4, 10f)
        assertEquals(10f, topLeft.xMm, 1e-4f)
        assertEquals(10f, topLeft.yMm, 1e-4f)

        val bottomRight = LayoutEngine.applyAlignment(small, AlignmentAnchor.BOTTOM_RIGHT, a4, 10f)
        assertEquals(140f, bottomRight.xMm, 1e-4f)
        assertEquals(247f, bottomRight.yMm, 1e-4f)

        val center = LayoutEngine.applyAlignment(small, AlignmentAnchor.CENTER, a4, 10f)
        assertEquals(105f, center.centerXMm, 1e-4f)
        assertEquals(148.5f, center.centerYMm, 1e-4f)

        val widerThanSafe = PlacementState(0f, 0f, 200f, 100f)
        val alignedLeft = LayoutEngine.applyAlignment(widerThanSafe, AlignmentAnchor.CENTER_LEFT, a4, 10f)
        assertEquals(0f, alignedLeft.xMm, 1e-4f)
        assertEquals(148.5f, alignedLeft.centerYMm, 1e-4f)

        val alignedRight = LayoutEngine.applyAlignment(widerThanSafe, AlignmentAnchor.TOP_RIGHT, a4, 10f)
        assertEquals(10f, alignedRight.xMm, 1e-4f)
        assertEquals(10f, alignedRight.yMm, 1e-4f)
    }

    @Test
    fun applyDragWithSnap_snapsToCenterMarginAndPaperEdge() {
        val placement = PlacementState(50f, 50f, 60f, 40f)

        val nearCenter = LayoutEngine.applyDragWithSnap(placement, 23.5f, 77f, a4, 10f)
        assertEquals(105f, nearCenter.placement.centerXMm, 1e-3f)
        assertEquals(148.5f, nearCenter.placement.centerYMm, 1e-3f)
        assertTrue(nearCenter.guides.contains(SnapGuide(SnapAxis.VERTICAL, 105f, SnapTarget.CENTER)))
        assertTrue(nearCenter.guides.contains(SnapGuide(SnapAxis.HORIZONTAL, 148.5f, SnapTarget.CENTER)))

        val nearMargin = LayoutEngine.applyDragWithSnap(placement, -38.5f, -39f, a4, 10f)
        assertEquals(10f, nearMargin.placement.xMm, 1e-3f)
        assertEquals(10f, nearMargin.placement.yMm, 1e-3f)
        assertTrue(nearMargin.guides.contains(SnapGuide(SnapAxis.VERTICAL, 10f, SnapTarget.SAFE_MARGIN)))
        assertTrue(nearMargin.guides.contains(SnapGuide(SnapAxis.HORIZONTAL, 10f, SnapTarget.SAFE_MARGIN)))

        val nearPaperEdge = LayoutEngine.applyDragWithSnap(placement, 99f, 206f, a4, 10f)
        assertEquals(210f, nearPaperEdge.placement.rightMm, 1e-3f)
        assertEquals(297f, nearPaperEdge.placement.bottomMm, 1e-3f)
        assertTrue(nearPaperEdge.guides.contains(SnapGuide(SnapAxis.VERTICAL, 210f, SnapTarget.PAPER_EDGE)))
        assertTrue(nearPaperEdge.guides.contains(SnapGuide(SnapAxis.HORIZONTAL, 297f, SnapTarget.PAPER_EDGE)))

        val noSnap = LayoutEngine.applyDragWithSnap(placement, 15f, 20f, a4, 10f)
        assertEquals(65f, noSnap.placement.xMm, 1e-3f)
        assertEquals(70f, noSnap.placement.yMm, 1e-3f)
        assertTrue(noSnap.guides.isEmpty())
    }

    @Test
    fun adaptForPrintMediaChange_preservesExactDimensionsAndTranslatesCenter() {
        val centered = PlacementState(55f, 98.5f, 100f, 100f)
        val adaptedCentered = LayoutEngine.adaptForPrintMediaChange(centered, a4, letter)
        assertEquals(100f, adaptedCentered.widthMm, 1e-5f)
        assertEquals(100f, adaptedCentered.heightMm, 1e-5f)
        assertEquals(letter.widthMm / 2f, adaptedCentered.centerXMm, 1e-3f)
        assertEquals(letter.heightMm / 2f, adaptedCentered.centerYMm, 1e-3f)

        val corner = PlacementState(150f, 220f, 50f, 60f)
        val photo = PaperSize.PHOTO_10X15.dimensionsMm(PaperOrientation.PORTRAIT)
        val adaptedCorner = LayoutEngine.adaptForPrintMediaChange(corner, a4, photo)
        assertEquals(50f, adaptedCorner.widthMm, 1e-5f)
        assertEquals(60f, adaptedCorner.heightMm, 1e-5f)
        assertTrue(adaptedCorner.xMm >= 0f && adaptedCorner.rightMm <= photo.widthMm + 1e-4f)
        assertTrue(adaptedCorner.yMm >= 0f && adaptedCorner.bottomMm <= photo.heightMm + 1e-4f)

        val oversized = PlacementState(10f, 10f, 180f, 250f)
        val adaptedOversized = LayoutEngine.adaptForPrintMediaChange(oversized, a4, photo)
        assertEquals(180f, adaptedOversized.widthMm, 1e-5f)
        assertEquals(250f, adaptedOversized.heightMm, 1e-5f)
        assertTrue(adaptedOversized.centerXMm in 0f..photo.widthMm)
        assertTrue(adaptedOversized.centerYMm in 0f..photo.heightMm)
    }

    @Test
    fun evaluateMarginStatus_respectsTolerance() {
        val insideSafe = PlacementState(10f, 10f, 190f, 277f)
        assertEquals(MarginStatus(false, false), LayoutEngine.evaluateMarginStatus(insideSafe, a4, 10f))

        val barelyInsideTolerance = PlacementState(9.97f, 10f, 190f, 277f)
        assertEquals(MarginStatus(false, false), LayoutEngine.evaluateMarginStatus(barelyInsideTolerance, a4, 10f))

        val pastSafe = PlacementState(5f, 10f, 190f, 277f)
        assertEquals(MarginStatus(true, false), LayoutEngine.evaluateMarginStatus(pastSafe, a4, 10f))

        val pastPaper = PlacementState(-1f, 10f, 190f, 277f)
        assertEquals(MarginStatus(true, true), LayoutEngine.evaluateMarginStatus(pastPaper, a4, 10f))
    }

    @Test
    fun pdfConversions_matchStandardPointSizes() {
        val (a4W, a4H) = LayoutEngine.paperSizePoints(a4)
        assertEquals(595, a4W)
        assertEquals(842, a4H)

        val (letterW, letterH) = LayoutEngine.paperSizePoints(letter)
        assertEquals(612, letterW)
        assertEquals(792, letterH)

        val rect = LayoutEngine.toPdfRectPoints(PlacementState(25.4f, 50.8f, 25.4f, 25.4f))
        assertEquals(72f, rect.leftPt, 1e-3f)
        assertEquals(144f, rect.topPt, 1e-3f)
        assertEquals(144f, rect.rightPt, 1e-3f)
        assertEquals(216f, rect.bottomPt, 1e-3f)
    }

    @Test
    fun computeRenderPixelDimensions_neverUpscalesAndCapsMaxPixels() {
        val placement = PlacementState(0f, 0f, 210f, 297f)
        val (w300, h300) = LayoutEngine.computeRenderPixelDimensions(placement, OutputDpi.DPI_300, 5000, 7000)
        assertEquals((210f / 25.4f * 300f).roundToInt(), w300)
        assertEquals((297f / 25.4f * 300f).roundToInt(), h300)

        val (wNoUp, hNoUp) = LayoutEngine.computeRenderPixelDimensions(placement, OutputDpi.DPI_300, 1000, 2000)
        assertEquals(1000, wNoUp)
        assertTrue(hNoUp <= 2000)
        assertEquals(210f / 297f, wNoUp.toFloat() / hNoUp.toFloat(), 0.01f)

        val (wCap, hCap) = LayoutEngine.computeRenderPixelDimensions(placement, OutputDpi.DPI_600, 10000, 12000)
        assertTrue(wCap.toLong() * hCap.toLong() <= 24_000_000L)
        assertEquals(210f / 297f, wCap.toFloat() / hCap.toFloat(), 0.01f)

        val (wZero, hZero) = LayoutEngine.computeRenderPixelDimensions(
            PlacementState(0f, 0f, 0f, 0f),
            OutputDpi.DPI_300,
            100,
            100,
        )
        assertEquals(1, wZero)
        assertEquals(1, hZero)
    }

    @Test
    fun computeAspectCrop_matchesTargetRenderedRatioInsideCurrentBounds() {
        val current = NormalizedCropRect(0.1f, 0.1f, 0.9f, 0.9f)
        val free = LayoutEngine.computeAspectCrop(current, CropAspectRatio.FREE, 4f / 3f)
        assertEquals(current, free)

        val squareFrom43 = LayoutEngine.computeAspectCrop(
            NormalizedCropRect(),
            CropAspectRatio.SQUARE_1_1,
            4f / 3f,
        )
        assertEquals(0.125f, squareFrom43.left, 1e-4f)
        assertEquals(0.875f, squareFrom43.right, 1e-4f)
        assertEquals(0f, squareFrom43.top, 1e-4f)
        assertEquals(1f, squareFrom43.bottom, 1e-4f)

        val wideFromSquare = LayoutEngine.computeAspectCrop(
            NormalizedCropRect(),
            CropAspectRatio.RATIO_16_9,
            1f,
        )
        assertEquals(0f, wideFromSquare.left, 1e-4f)
        assertEquals(1f, wideFromSquare.right, 1e-4f)
        assertEquals(16f / 9f, wideFromSquare.width / wideFromSquare.height, 1e-4f)
    }

    @Test
    fun computeAutoTrimCrop_handlesBlankTinyBorderAndValidTrim() {
        assertNull(LayoutEngine.computeAutoTrimCrop(BooleanArray(0), BooleanArray(10)))
        assertNull(LayoutEngine.computeAutoTrimCrop(BooleanArray(10), BooleanArray(10)))

        val almostFullRows = BooleanArray(100) { it in 1..98 }
        val almostFullCols = BooleanArray(100) { it in 1..98 }
        assertNull(LayoutEngine.computeAutoTrimCrop(almostFullRows, almostFullCols, paddingPx = 2))

        val rows = BooleanArray(100) { it in 20..79 }
        val cols = BooleanArray(100) { it in 10..89 }
        val trimmed = LayoutEngine.computeAutoTrimCrop(rows, cols, paddingPx = 2)
        assertNotNull(trimmed)
        assertEquals(0.08f, trimmed!!.left, 1e-4f)
        assertEquals(0.18f, trimmed.top, 1e-4f)
        assertEquals(0.92f, trimmed.right, 1e-4f)
        assertEquals(0.82f, trimmed.bottom, 1e-4f)
        assertFalse(trimmed.isFullImage)
    }
}
