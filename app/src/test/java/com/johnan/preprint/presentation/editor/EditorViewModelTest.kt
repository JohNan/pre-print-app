package com.johnan.preprint.presentation.editor

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import com.johnan.preprint.core.AlignmentAnchor
import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.NormalizedCropRect
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.core.SnapAxis
import com.johnan.preprint.data.media.LoadedMedia
import com.johnan.preprint.data.media.MediaImporter
import com.johnan.preprint.domain.model.AppThemeMode
import com.johnan.preprint.domain.model.UserSettings
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.print.PdfExportHelper
import com.johnan.preprint.print.PrintJobLauncher
import com.johnan.preprint.service.PrintServiceState
import com.johnan.preprint.service.PrintServiceStatusHelper
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var preferencesRepository: FakePreferencesRepository
    private lateinit var mediaImporter: FakeMediaImporter
    private lateinit var viewModel: EditorViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        preferencesRepository = FakePreferencesRepository()
        mediaImporter = FakeMediaImporter()
        val printJobLauncher = mockk<PrintJobLauncher>(relaxed = true)
        val pdfExportHelper = mockk<PdfExportHelper>(relaxed = true)
        val statusHelper =
            mockk<PrintServiceStatusHelper> {
                every { getPrintServiceState() } returns PrintServiceState.ENABLED
                every { canDrawOverlays() } returns false
                every { areNotificationsEnabled() } returns true
                every { createPrintSettingsIntent() } returns Intent("android.settings.ACTION_PRINT_SETTINGS")
                every { createOverlayPermissionIntent() } returns Intent("android.settings.MANAGE_OVERLAY_PERMISSION")
            }

        viewModel =
            EditorViewModel(
                preferencesRepository = preferencesRepository,
                mediaImporter = mediaImporter,
                printJobLauncher = printJobLauncher,
                pdfExportHelper = pdfExportHelper,
                printServiceStatusHelper = statusHelper,
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loading image fits inside safe margins on A4`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.loadImageUri(mockk(relaxed = true))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            val placement = state.placement
            assertNotNull(placement)
            assertEquals(200f, placement!!.widthMm, 0.05f)
            assertEquals(100f, placement.heightMm, 0.05f)
            assertEquals(100f, state.scalePercent, 0.1f)
            assertFalse(state.marginStatus.isExceedingSafeMargin)
        }

    @Test
    fun `scaling by width preserves aspect ratio and updates margin warning`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.loadImageUri(mockk(relaxed = true))
            advanceUntilIdle()

            viewModel.setWidthInUnit(208f)
            val state = viewModel.uiState.value
            assertEquals(208f, state.placement!!.widthMm, 0.05f)
            assertEquals(104f, state.placement.heightMm, 0.05f)
            assertTrue(state.marginStatus.isExceedingSafeMargin)
            assertFalse(state.marginStatus.isExceedingPaper)
        }

    @Test
    fun `scale percent and alignment update placement accurately`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.loadImageUri(mockk(relaxed = true))
            advanceUntilIdle()

            viewModel.setScalePercent(50f)
            assertEquals(100f, viewModel.uiState.value.placement!!.widthMm, 0.1f)
            assertEquals(50f, viewModel.uiState.value.placement!!.heightMm, 0.1f)

            viewModel.alignTo(AlignmentAnchor.TOP_LEFT)
            assertEquals(5f, viewModel.uiState.value.placement!!.xMm, 0.05f)
            assertEquals(5f, viewModel.uiState.value.placement!!.yMm, 0.05f)

            viewModel.alignTo(AlignmentAnchor.BOTTOM_RIGHT)
            assertEquals(205f, viewModel.uiState.value.placement!!.rightMm, 0.05f)
            assertEquals(292f, viewModel.uiState.value.placement!!.bottomMm, 0.05f)
        }

    @Test
    fun `drag near center snaps and emits guide, drag end clears guides`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.loadImageUri(mockk(relaxed = true))
            advanceUntilIdle()

            viewModel.setScalePercent(50f)
            viewModel.onDragMm(deltaXMm = 1.0f, deltaYMm = 0f)
            val snapped = viewModel.uiState.value
            assertEquals(105f, snapped.placement!!.centerXMm, 0.05f)
            assertTrue(snapped.activeSnapGuides.any { it.axis == SnapAxis.VERTICAL })

            viewModel.onDragEnd()
            assertTrue(viewModel.uiState.value.activeSnapGuides.isEmpty())
        }

    @Test
    fun `switching paper size preserves physical dimensions`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.loadImageUri(mockk(relaxed = true))
            advanceUntilIdle()

            viewModel.setScalePercent(50f)
            val before = viewModel.uiState.value.placement!!
            viewModel.setPaperSize(PaperSize.LETTER)
            advanceUntilIdle()

            val after = viewModel.uiState.value.placement!!
            assertEquals(before.widthMm, after.widthMm, 0.01f)
            assertEquals(before.heightMm, after.heightMm, 0.01f)
            assertEquals(PaperSize.LETTER, preferencesRepository.userSettings.value.paperSize)
        }

    @Test
    fun `unit, DPI, and crop transform update state and persist preferences`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.loadImageUri(mockk(relaxed = true))
            advanceUntilIdle()

            viewModel.setMeasurementUnit(MeasurementUnit.IN)
            viewModel.setOutputDpi(OutputDpi.DPI_600)
            advanceUntilIdle()

            assertEquals(MeasurementUnit.IN, viewModel.uiState.value.unit)
            assertEquals(OutputDpi.DPI_600, viewModel.uiState.value.outputDpi)
            assertEquals(MeasurementUnit.IN, preferencesRepository.userSettings.value.measurementUnit)
            assertEquals(OutputDpi.DPI_600, preferencesRepository.userSettings.value.outputDpi)

            viewModel.applyTransform(
                ImageTransform(
                    rotationDegrees = 90,
                    crop = NormalizedCropRect(left = 0.25f, top = 0f, right = 0.75f, bottom = 1f),
                ),
            )
            assertEquals(90, viewModel.uiState.value.transform.normalizedRotation)
            assertEquals(1f, viewModel.uiState.value.effectiveAspectRatio, 0.01f)
        }

    @Test
    fun `incoming PDF applies auto-trim crop when enabled and toggles cleanly`() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            val suggested = NormalizedCropRect(left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f)
            mediaImporter.pdfSuggestedCrop = suggested
            mediaImporter.pdfPageCount = 3

            viewModel.loadIncomingPdf(File("/tmp/sample.pdf"), pageIndex = 0)
            advanceUntilIdle()
            assertEquals(suggested, viewModel.uiState.value.transform.crop)

            viewModel.toggleAutoTrim(false)
            assertTrue(viewModel.uiState.value.transform.crop.isFullImage)

            viewModel.selectPdfPage(2)
            advanceUntilIdle()
            assertEquals(2, viewModel.uiState.value.media!!.currentPdfPage)
        }

    private class FakePreferencesRepository : PreferencesRepository {
        val userSettings =
            MutableStateFlow(
                UserSettings(
                    themeMode = AppThemeMode.SYSTEM,
                    dynamicColor = true,
                    paperSize = PaperSize.A4,
                    paperOrientation = PaperOrientation.PORTRAIT,
                    measurementUnit = MeasurementUnit.MM,
                    safeMarginMm = 5f,
                    outputDpi = OutputDpi.DPI_300,
                    autoTrimIncomingPdf = true,
                ),
            )

        override val themeModeFlow: Flow<AppThemeMode> = userSettings.map { it.themeMode }
        override val userSettingsFlow: Flow<UserSettings> = userSettings

        override suspend fun setThemeMode(mode: AppThemeMode) {
            userSettings.value = userSettings.value.copy(themeMode = mode)
        }

        override suspend fun setDynamicColor(enabled: Boolean) {
            userSettings.value = userSettings.value.copy(dynamicColor = enabled)
        }

        override suspend fun setPaperSize(paperSize: PaperSize) {
            userSettings.value = userSettings.value.copy(paperSize = paperSize)
        }

        override suspend fun setPaperOrientation(orientation: PaperOrientation) {
            userSettings.value = userSettings.value.copy(paperOrientation = orientation)
        }

        override suspend fun setMeasurementUnit(unit: MeasurementUnit) {
            userSettings.value = userSettings.value.copy(measurementUnit = unit)
        }

        override suspend fun setSafeMarginMm(marginMm: Float) {
            userSettings.value = userSettings.value.copy(safeMarginMm = marginMm)
        }

        override suspend fun setOutputDpi(outputDpi: OutputDpi) {
            userSettings.value = userSettings.value.copy(outputDpi = outputDpi)
        }

        override suspend fun setAutoTrimIncomingPdf(enabled: Boolean) {
            userSettings.value = userSettings.value.copy(autoTrimIncomingPdf = enabled)
        }

        override suspend fun setOnboardingCompleted(completed: Boolean) {
            userSettings.value = userSettings.value.copy(hasCompletedOnboarding = completed)
        }
    }

    private class FakeMediaImporter : MediaImporter {
        var pdfSuggestedCrop: NormalizedCropRect? = null
        var pdfPageCount: Int = 1

        override suspend fun importImageUri(uri: Uri): Result<LoadedMedia> =
            Result.success(
                LoadedMedia(
                    sessionImageFile = File("/tmp/fake.png"),
                    sourceWidthPx = 2000,
                    sourceHeightPx = 1000,
                    displayName = "fake.png",
                ),
            )

        override suspend fun importIncomingPdf(
            pdfFile: File,
            pageIndex: Int,
        ): Result<LoadedMedia> =
            Result.success(
                LoadedMedia(
                    sessionImageFile = File("/tmp/pdf_page_$pageIndex.png"),
                    sourceWidthPx = 2000,
                    sourceHeightPx = 3000,
                    displayName = "sample",
                    sourcePdfFile = pdfFile,
                    pdfPageCount = pdfPageCount,
                    currentPdfPage = pageIndex,
                    suggestedAutoTrimCrop = pdfSuggestedCrop,
                ),
            )

        override suspend fun loadPreviewBitmap(
            file: File,
            transform: ImageTransform,
            maxEdgePx: Int,
        ): Bitmap? = null
    }
}
