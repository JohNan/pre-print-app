package com.johnan.preprint.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class PaperModelsTest {
    @Test
    fun unitConversions_roundTripAccurately() {
        assertEquals(25.4f, MeasurementUnit.IN.toMm(1f), 1e-4f)
        assertEquals(1f, MeasurementUnit.IN.fromMm(25.4f), 1e-4f)
        assertEquals(100f, MeasurementUnit.CM.toMm(10f), 1e-4f)
        assertEquals(10f, MeasurementUnit.CM.fromMm(100f), 1e-4f)
        assertEquals(42.5f, MeasurementUnit.MM.toMm(42.5f), 1e-4f)
        assertEquals(42.5f, MeasurementUnit.MM.fromMm(42.5f), 1e-4f)
    }

    @Test
    fun unitFormat_usesDeterministicDecimalsAndNoNegativeZero() {
        assertEquals("210.0", MeasurementUnit.MM.format(210f))
        assertEquals("0.0", MeasurementUnit.MM.format(-0.0f))
        assertEquals("0.0", MeasurementUnit.MM.format(-0.04f))
        assertEquals("21.00", MeasurementUnit.CM.format(210f))
        assertEquals("0.00", MeasurementUnit.CM.format(-0.03f))
        assertEquals("8.50", MeasurementUnit.IN.format(215.9f))
        assertEquals("0.00", MeasurementUnit.IN.format(-0.01f))
        assertEquals("mm", MeasurementUnit.MM.suffix)
        assertEquals("cm", MeasurementUnit.CM.suffix)
        assertEquals("in", MeasurementUnit.IN.suffix)
    }

    @Test
    fun enumFromName_resolvesCaseInsensitivelyAndRejectsInvalid() {
        assertEquals(MeasurementUnit.IN, MeasurementUnit.fromName("IN"))
        assertEquals(MeasurementUnit.CM, MeasurementUnit.fromName("cm"))
        assertNull(MeasurementUnit.fromName(null))
        assertNull(MeasurementUnit.fromName("pt"))

        assertEquals(PaperOrientation.LANDSCAPE, PaperOrientation.fromName("landscape"))
        assertNull(PaperOrientation.fromName(null))
        assertNull(PaperOrientation.fromName("square"))

        assertEquals(PaperSize.PHOTO_10X15, PaperSize.fromName("PHOTO_10X15"))
        assertEquals(PaperSize.LETTER, PaperSize.fromName("letter"))
        assertNull(PaperSize.fromName(null))
        assertNull(PaperSize.fromName("B5"))

        assertEquals(OutputDpi.DPI_300, OutputDpi.fromName("DPI_300"))
        assertEquals(OutputDpi.DPI_600, OutputDpi.fromName("dpi_600"))
        assertNull(OutputDpi.fromName(null))
        assertNull(OutputDpi.fromName("DPI_150"))
    }

    @Test
    fun paperSizeDimensionsAndCountryDefaults() {
        val portraitA4 = PaperSize.A4.dimensionsMm(PaperOrientation.PORTRAIT)
        assertEquals(SizeMm(210f, 297f), portraitA4)
        val landscapeA4 = PaperSize.A4.dimensionsMm(PaperOrientation.LANDSCAPE)
        assertEquals(SizeMm(297f, 210f), landscapeA4)

        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("US"))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("ca"))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry(" mx "))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("PH"))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("PR"))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("CO"))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("CL"))
        assertEquals(PaperSize.LETTER to MeasurementUnit.IN, PaperSize.defaultForCountry("PA"))
        assertEquals(PaperSize.A4 to MeasurementUnit.MM, PaperSize.defaultForCountry("SE"))
        assertEquals(PaperSize.A4 to MeasurementUnit.MM, PaperSize.defaultForCountry("GB"))
        assertEquals(PaperSize.A4 to MeasurementUnit.MM, PaperSize.defaultForCountry(""))
    }

    @Test
    fun constants_matchStandardDefinitions() {
        assertEquals(25.4f, MM_PER_INCH, 1e-6f)
        assertEquals(72f, POINTS_PER_INCH, 1e-6f)
        assertEquals(1000f, MILS_PER_INCH, 1e-6f)
        assertEquals(300, OutputDpi.DPI_300.dpi)
        assertEquals(600, OutputDpi.DPI_600.dpi)
    }

    @Test
    fun rectAndPlacement_computedPropertiesAreCorrect() {
        val rect = RectMm(10f, 20f, 100f, 50f)
        assertEquals(110f, rect.rightMm, 1e-4f)
        assertEquals(70f, rect.bottomMm, 1e-4f)
        assertEquals(60f, rect.centerXMm, 1e-4f)
        assertEquals(45f, rect.centerYMm, 1e-4f)

        val placement = PlacementState(15f, 25f, 80f, 40f)
        assertEquals(95f, placement.rightMm, 1e-4f)
        assertEquals(65f, placement.bottomMm, 1e-4f)
        assertEquals(55f, placement.centerXMm, 1e-4f)
        assertEquals(45f, placement.centerYMm, 1e-4f)
    }

    @Test
    fun normalizedCropRect_isFullImageAndClampedHandleEdgeCases() {
        assertTrue(NormalizedCropRect().isFullImage)
        assertTrue(NormalizedCropRect(0.00005f, 0f, 0.99995f, 1f).isFullImage)
        assertFalse(NormalizedCropRect(0.01f, 0f, 1f, 1f).isFullImage)

        val nanClamped = NormalizedCropRect(Float.NaN, Float.NaN, Float.NaN, Float.NaN).clamped()
        assertEquals(NormalizedCropRect(0f, 0f, 1f, 1f), nanClamped)

        val outOfBounds = NormalizedCropRect(-0.5f, -0.2f, 1.5f, 2f).clamped()
        assertEquals(NormalizedCropRect(0f, 0f, 1f, 1f), outOfBounds)

        val tooSmallRight = NormalizedCropRect(0.99f, 0.99f, 1f, 1f).clamped(minSpan = 0.02f)
        assertEquals(0.98f, tooSmallRight.left, 1e-5f)
        assertEquals(0.98f, tooSmallRight.top, 1e-5f)
        assertEquals(1f, tooSmallRight.right, 1e-5f)
        assertEquals(1f, tooSmallRight.bottom, 1e-5f)
        assertEquals(0.02f, tooSmallRight.width, 1e-5f)
        assertEquals(0.02f, tooSmallRight.height, 1e-5f)

        val inverted = NormalizedCropRect(0.7f, 0.8f, 0.2f, 0.3f).clamped(minSpan = 0.05f)
        assertTrue(inverted.width >= 0.05f - 1e-5f)
        assertTrue(inverted.height >= 0.05f - 1e-5f)
        assertTrue(inverted.left >= 0f && inverted.right <= 1f)
        assertTrue(inverted.top >= 0f && inverted.bottom <= 1f)
    }

    @Test
    fun cropAspectRatioValues_areAccurate() {
        assertNull(CropAspectRatio.FREE.ratio)
        assertEquals(1f, CropAspectRatio.SQUARE_1_1.ratio!!, 1e-5f)
        assertEquals(4f / 3f, CropAspectRatio.RATIO_4_3.ratio!!, 1e-5f)
        assertEquals(1.5f, CropAspectRatio.RATIO_3_2.ratio!!, 1e-5f)
        assertEquals(16f / 9f, CropAspectRatio.RATIO_16_9.ratio!!, 1e-5f)
        assertEquals(1f / sqrt(2f), CropAspectRatio.ISO_PORTRAIT.ratio!!, 1e-5f)
        assertEquals(sqrt(2f), CropAspectRatio.ISO_LANDSCAPE.ratio!!, 1e-5f)
    }

    @Test
    fun imageTransform_normalizesRotationAndPreservesSourceCropOnRotate() {
        assertEquals(270, ImageTransform(rotationDegrees = -90).normalizedRotation)
        assertEquals(90, ImageTransform(rotationDegrees = 450).normalizedRotation)

        val crop = NormalizedCropRect(0.1f, 0.2f, 0.8f, 0.9f)
        val initial = ImageTransform(rotationDegrees = 0, crop = crop)
        val step1 = initial.rotatedClockwise()
        val step2 = step1.rotatedClockwise()
        val step3 = step2.rotatedClockwise()
        val step4 = step3.rotatedClockwise()

        assertEquals(90, step1.normalizedRotation)
        assertEquals(180, step2.normalizedRotation)
        assertEquals(270, step3.normalizedRotation)
        assertEquals(0, step4.normalizedRotation)
        assertEquals(crop, step1.crop)
        assertEquals(crop, step4.crop)
    }
}
