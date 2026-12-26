package com.johnan.preprint.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

const val MM_PER_INCH = 25.4f
const val POINTS_PER_INCH = 72f
const val MILS_PER_INCH = 1000f

enum class MeasurementUnit(
    val suffix: String
) {
    MM("mm"),
    CM("cm"),
    IN("in"),
    ;

    fun toMm(value: Float): Float =
        when (this) {
            MM -> value
            CM -> value * 10f
            IN -> value * MM_PER_INCH
        }

    fun fromMm(mm: Float): Float =
        when (this) {
            MM -> mm
            CM -> mm / 10f
            IN -> mm / MM_PER_INCH
        }

    fun format(mm: Float): String {
        val raw = fromMm(mm)
        val eps = if (this == MM) 0.05f else 0.005f
        val normalized = if (abs(raw) < eps) 0f else raw
        val pattern = if (this == MM) "%.1f" else "%.2f"
        return String.format(Locale.US, pattern, normalized)
    }

    companion object {
        fun fromName(name: String?): MeasurementUnit? =
            if (name == null) null else entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

enum class PaperOrientation {
    PORTRAIT,
    LANDSCAPE,
    ;

    companion object {
        fun fromName(name: String?): PaperOrientation? =
            if (name == null) null else entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

enum class PaperSize(
    val portraitWidthMm: Float,
    val portraitHeightMm: Float,
    val displayName: String,
) {
    A4(210f, 297f, "A4"),
    A5(148f, 210f, "A5"),
    A3(297f, 420f, "A3"),
    LETTER(215.9f, 279.4f, "Letter"),
    LEGAL(215.9f, 355.6f, "Legal"),
    PHOTO_10X15(101.6f, 152.4f, "10×15 cm / 4×6 in"),
    PHOTO_13X18(127.0f, 177.8f, "13×18 cm / 5×7 in"),
    ;

    fun dimensionsMm(orientation: PaperOrientation): SizeMm =
        when (orientation) {
            PaperOrientation.PORTRAIT -> SizeMm(portraitWidthMm, portraitHeightMm)
            PaperOrientation.LANDSCAPE -> SizeMm(portraitHeightMm, portraitWidthMm)
        }

    companion object {
        private val IMPERIAL_COUNTRIES = setOf("US", "CA", "MX", "PH", "PR", "CO", "CL", "PA")

        fun fromName(name: String?): PaperSize? =
            if (name == null) null else entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

        fun defaultForCountry(countryCode: String): Pair<PaperSize, MeasurementUnit> =
            if (countryCode.trim().uppercase(Locale.US) in IMPERIAL_COUNTRIES) {
                LETTER to MeasurementUnit.IN
            } else {
                A4 to MeasurementUnit.MM
            }
    }
}

enum class OutputDpi(
    val dpi: Int
) {
    DPI_300(300),
    DPI_600(600),
    ;

    companion object {
        fun fromName(name: String?): OutputDpi? =
            if (name == null) null else entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

data class SizeMm(
    val widthMm: Float,
    val heightMm: Float,
)

data class RectMm(
    val leftMm: Float,
    val topMm: Float,
    val widthMm: Float,
    val heightMm: Float,
) {
    val rightMm: Float get() = leftMm + widthMm
    val bottomMm: Float get() = topMm + heightMm
    val centerXMm: Float get() = leftMm + widthMm / 2f
    val centerYMm: Float get() = topMm + heightMm / 2f
}

data class PdfRectPt(
    val leftPt: Float,
    val topPt: Float,
    val rightPt: Float,
    val bottomPt: Float,
)

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    val isFullImage: Boolean
        get() =
            abs(left) <= FULL_IMAGE_EPS &&
                abs(top) <= FULL_IMAGE_EPS &&
                abs(1f - right) <= FULL_IMAGE_EPS &&
                abs(1f - bottom) <= FULL_IMAGE_EPS

    fun clamped(minSpan: Float = 0.02f): NormalizedCropRect {
        val safeMinSpan = if (minSpan.isFinite()) minSpan.coerceIn(0.001f, 1f) else 0.02f
        val safeLeft = (if (left.isFinite()) left else 0f).coerceIn(0f, 1f - safeMinSpan)
        val safeTop = (if (top.isFinite()) top else 0f).coerceIn(0f, 1f - safeMinSpan)
        val safeRight = (if (right.isFinite()) right else 1f).coerceIn(safeLeft + safeMinSpan, 1f)
        val safeBottom = (if (bottom.isFinite()) bottom else 1f).coerceIn(safeTop + safeMinSpan, 1f)
        return NormalizedCropRect(
            left = safeLeft,
            top = safeTop,
            right = safeRight,
            bottom = safeBottom,
        )
    }

    private companion object {
        const val FULL_IMAGE_EPS = 1e-4f
    }
}

enum class CropAspectRatio(
    val label: String,
    val ratio: Float?,
) {
    FREE("Free", null),
    SQUARE_1_1("1:1", 1f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_3_2("3:2", 3f / 2f),
    RATIO_16_9("16:9", 16f / 9f),
    ISO_PORTRAIT("ISO 1:√2", 1f / sqrt(2f)),
    ISO_LANDSCAPE("ISO √2:1", sqrt(2f)),
}

/**
 * Image transform applied during decoding and rendering.
 *
 * [crop] is always expressed in EXIF-normalized, unrotated source image coordinates. The rendering
 * pipeline crops in unrotated source space first and then rotates the cropped bitmap clockwise by
 * [rotationDegrees], so [rotatedClockwise] preserves [crop] unchanged to rotate the cropped result
 * cleanly without scrambling the crop box.
 */
data class ImageTransform(
    val rotationDegrees: Int = 0,
    val crop: NormalizedCropRect = NormalizedCropRect(),
) {
    val normalizedRotation: Int get() = ((rotationDegrees % 360) + 360) % 360

    fun rotatedClockwise(): ImageTransform = copy(rotationDegrees = (normalizedRotation + 90) % 360)
}

data class PlacementState(
    val xMm: Float,
    val yMm: Float,
    val widthMm: Float,
    val heightMm: Float,
) {
    val rightMm: Float get() = xMm + widthMm
    val bottomMm: Float get() = yMm + heightMm
    val centerXMm: Float get() = xMm + widthMm / 2f
    val centerYMm: Float get() = yMm + heightMm / 2f
}

enum class AlignmentAnchor {
    TOP_LEFT,
    TOP_CENTER,
    TOP_RIGHT,
    CENTER_LEFT,
    CENTER,
    CENTER_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_CENTER,
    BOTTOM_RIGHT,
}

enum class SnapAxis {
    VERTICAL,
    HORIZONTAL,
}

enum class SnapTarget {
    CENTER,
    SAFE_MARGIN,
    PAPER_EDGE,
}

data class SnapGuide(
    val axis: SnapAxis,
    val positionMm: Float,
    val target: SnapTarget,
)

data class DragSnapResult(
    val placement: PlacementState,
    val guides: List<SnapGuide>,
)

data class MarginStatus(
    val isExceedingSafeMargin: Boolean,
    val isExceedingPaper: Boolean,
)
