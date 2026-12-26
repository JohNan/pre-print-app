package com.johnan.preprint.presentation.editor

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.johnan.preprint.core.AlignmentAnchor
import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.LayoutEngine
import com.johnan.preprint.core.MarginStatus
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.NormalizedCropRect
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.core.PlacementState
import com.johnan.preprint.core.SizeMm
import com.johnan.preprint.core.SnapGuide
import com.johnan.preprint.data.media.LoadedMedia
import com.johnan.preprint.data.media.MediaImporter
import com.johnan.preprint.domain.model.UserSettings
import com.johnan.preprint.domain.repository.PreferencesRepository
import com.johnan.preprint.print.PdfExportHelper
import com.johnan.preprint.print.PrintJobLauncher
import com.johnan.preprint.print.PrintRequest
import com.johnan.preprint.service.PrintServiceState
import com.johnan.preprint.service.PrintServiceStatusHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class ControlTab {
    SIZE,
    POSITION,
    PAPER,
}

data class EditorUiState(
    val media: LoadedMedia? = null,
    val previewBitmap: Bitmap? = null,
    val isLoading: Boolean = false,
    val isExporting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val paperSize: PaperSize = PaperSize.A4,
    val paperOrientation: PaperOrientation = PaperOrientation.PORTRAIT,
    val unit: MeasurementUnit = MeasurementUnit.MM,
    val safeMarginMm: Float = UserSettings.DEFAULT_SAFE_MARGIN_MM,
    val outputDpi: OutputDpi = OutputDpi.DPI_300,
    val transform: ImageTransform = ImageTransform(),
    val placement: PlacementState? = null,
    val activeSnapGuides: List<SnapGuide> = emptyList(),
    val marginStatus: MarginStatus =
        MarginStatus(
            isExceedingSafeMargin = false,
            isExceedingPaper = false,
        ),
    val autoTrimEnabled: Boolean = true,
    val selectedControlTab: ControlTab = ControlTab.SIZE,
    val printServiceState: PrintServiceState = PrintServiceState.UNKNOWN,
    val canDrawOverlays: Boolean = false,
    val areNotificationsEnabled: Boolean = true,
) {
    val paperMm: SizeMm
        get() = paperSize.dimensionsMm(paperOrientation)

    val effectiveAspectRatio: Float
        get() {
            val loaded = media ?: return 1f
            return LayoutEngine.effectiveAspectRatio(
                sourceWidthPx = loaded.sourceWidthPx,
                sourceHeightPx = loaded.sourceHeightPx,
                transform = transform,
            )
        }

    val scalePercent: Float
        get() {
            val currentPlacement = placement ?: return 100f
            return LayoutEngine.scalePercent(
                placement = currentPlacement,
                aspectRatio = effectiveAspectRatio,
                paperMm = paperMm,
                marginMm = safeMarginMm,
            )
        }
}

class EditorViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val mediaImporter: MediaImporter,
    private val printJobLauncher: PrintJobLauncher,
    private val pdfExportHelper: PdfExportHelper,
    private val printServiceStatusHelper: PrintServiceStatusHelper,
) : ViewModel() {
    private val _uiState =
        MutableStateFlow(
            EditorUiState(
                printServiceState = printServiceStatusHelper.getPrintServiceState(),
                canDrawOverlays = printServiceStatusHelper.canDrawOverlays(),
                areNotificationsEnabled = printServiceStatusHelper.areNotificationsEnabled(),
            ),
        )
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var hasInitializedDefaults = false
    private var previewJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.userSettingsFlow.collect { settings ->
                _uiState.update { current ->
                    if (!hasInitializedDefaults) {
                        hasInitializedDefaults = true
                        current.copy(
                            paperSize = settings.paperSize,
                            paperOrientation = settings.paperOrientation,
                            unit = settings.measurementUnit,
                            safeMarginMm = settings.safeMarginMm,
                            outputDpi = settings.outputDpi,
                            autoTrimEnabled = settings.autoTrimIncomingPdf,
                        )
                    } else {
                        val nextPaperSize = if (current.media == null) settings.paperSize else current.paperSize
                        val nextOrientation =
                            if (current.media == null) settings.paperOrientation else current.paperOrientation
                        val nextAutoTrim = if (current.media ==
                            null
                        ) {
                            settings.autoTrimIncomingPdf
                        } else {
                            current.autoTrimEnabled
                        }
                        val nextPaperMm = nextPaperSize.dimensionsMm(nextOrientation)
                        val nextMargins =
                            current.placement?.let {
                                LayoutEngine.evaluateMarginStatus(
                                    placement = it,
                                    paperMm = nextPaperMm,
                                    marginMm = settings.safeMarginMm,
                                )
                            } ?: MarginStatus(isExceedingSafeMargin = false, isExceedingPaper = false)
                        current.copy(
                            paperSize = nextPaperSize,
                            paperOrientation = nextOrientation,
                            unit = settings.measurementUnit,
                            safeMarginMm = settings.safeMarginMm,
                            outputDpi = settings.outputDpi,
                            autoTrimEnabled = nextAutoTrim,
                            marginStatus = nextMargins,
                        )
                    }
                }
            }
        }
    }

    fun loadImageUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, activeSnapGuides = emptyList()) }
            val result = mediaImporter.importImageUri(uri)
            result.fold(
                onSuccess = { loaded ->
                    val transform = ImageTransform()
                    val state = _uiState.value
                    val aspect = LayoutEngine.effectiveAspectRatio(
                        loaded.sourceWidthPx,
                        loaded.sourceHeightPx,
                        transform
                    )
                    val placement = LayoutEngine.fitToSafe(aspect, state.paperMm, state.safeMarginMm)
                    val margins = LayoutEngine.evaluateMarginStatus(placement, state.paperMm, state.safeMarginMm)
                    _uiState.update {
                        it.copy(
                            media = loaded,
                            previewBitmap = null,
                            isLoading = false,
                            transform = transform,
                            placement = placement,
                            activeSnapGuides = emptyList(),
                            marginStatus = margins,
                        )
                    }
                    refreshPreviewBitmap(loaded, transform)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Could not load image",
                        )
                    }
                },
            )
        }
    }

    fun loadIncomingPdf(
        file: File,
        pageIndex: Int = 0,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, activeSnapGuides = emptyList()) }
            val result = mediaImporter.importIncomingPdf(file, pageIndex)
            result.fold(
                onSuccess = { loaded ->
                    val state = _uiState.value
                    val initialCrop =
                        if (state.autoTrimEnabled && loaded.suggestedAutoTrimCrop != null) {
                            loaded.suggestedAutoTrimCrop
                        } else {
                            NormalizedCropRect()
                        }
                    val transform = ImageTransform(crop = initialCrop)
                    val aspect = LayoutEngine.effectiveAspectRatio(
                        loaded.sourceWidthPx,
                        loaded.sourceHeightPx,
                        transform
                    )
                    val placement = LayoutEngine.fitToSafe(aspect, state.paperMm, state.safeMarginMm)
                    val margins = LayoutEngine.evaluateMarginStatus(placement, state.paperMm, state.safeMarginMm)
                    _uiState.update {
                        it.copy(
                            media = loaded,
                            previewBitmap = null,
                            isLoading = false,
                            transform = transform,
                            placement = placement,
                            activeSnapGuides = emptyList(),
                            marginStatus = margins,
                        )
                    }
                    refreshPreviewBitmap(loaded, transform)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Could not load PDF document",
                        )
                    }
                },
            )
        }
    }

    fun selectPdfPage(pageIndex: Int) {
        val currentMedia = _uiState.value.media ?: return
        val pdfFile = currentMedia.sourcePdfFile ?: return
        if (pageIndex !in 0 until currentMedia.pdfPageCount || pageIndex == currentMedia.currentPdfPage) return
        loadIncomingPdf(pdfFile, pageIndex)
    }

    fun toggleAutoTrim(enabled: Boolean) {
        val current = _uiState.value
        val loaded = current.media
        val suggested = loaded?.suggestedAutoTrimCrop
        if (loaded == null || suggested == null) {
            _uiState.update { it.copy(autoTrimEnabled = enabled) }
            return
        }
        val nextCrop = if (enabled) suggested else NormalizedCropRect()
        val nextTransform = current.transform.copy(crop = nextCrop)
        val aspect = LayoutEngine.effectiveAspectRatio(loaded.sourceWidthPx, loaded.sourceHeightPx, nextTransform)
        val placement = LayoutEngine.fitToSafe(aspect, current.paperMm, current.safeMarginMm)
        val margins = LayoutEngine.evaluateMarginStatus(placement, current.paperMm, current.safeMarginMm)
        _uiState.update {
            it.copy(
                autoTrimEnabled = enabled,
                transform = nextTransform,
                placement = placement,
                activeSnapGuides = emptyList(),
                marginStatus = margins,
            )
        }
        refreshPreviewBitmap(loaded, nextTransform)
    }

    fun applyTransform(transform: ImageTransform) {
        val current = _uiState.value
        val loaded = current.media ?: return
        val cleanTransform =
            ImageTransform(
                rotationDegrees = transform.normalizedRotation,
                crop = transform.crop.clamped(),
            )
        val aspect = LayoutEngine.effectiveAspectRatio(loaded.sourceWidthPx, loaded.sourceHeightPx, cleanTransform)
        val placement = LayoutEngine.fitToSafe(aspect, current.paperMm, current.safeMarginMm)
        val margins = LayoutEngine.evaluateMarginStatus(placement, current.paperMm, current.safeMarginMm)
        _uiState.update {
            it.copy(
                transform = cleanTransform,
                placement = placement,
                activeSnapGuides = emptyList(),
                marginStatus = margins,
            )
        }
        refreshPreviewBitmap(loaded, cleanTransform)
    }

    fun rotateClockwise() {
        applyTransform(_uiState.value.transform.rotatedClockwise())
    }

    fun fitToSafe() {
        _uiState.update { current ->
            if (current.media == null) return@update current
            val placement = LayoutEngine.fitToSafe(current.effectiveAspectRatio, current.paperMm, current.safeMarginMm)
            current.copy(
                placement = placement,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(placement, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun fitToPage() {
        _uiState.update { current ->
            if (current.media == null) return@update current
            val placement = LayoutEngine.fitToPage(current.effectiveAspectRatio, current.paperMm)
            current.copy(
                placement = placement,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(placement, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun setScalePercent(percent: Float) {
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            if (current.media == null) return@update current
            val clampedPercent = percent.coerceIn(MIN_SCALE_PERCENT, MAX_SCALE_PERCENT)
            val resized =
                LayoutEngine.applyScalePercent(
                    current = placement,
                    percent = clampedPercent,
                    aspectRatio = current.effectiveAspectRatio,
                    paperMm = current.paperMm,
                    marginMm = current.safeMarginMm,
                )
            current.copy(
                placement = resized,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(resized, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun setWidthInUnit(value: Float) {
        if (!value.isFinite() || value <= 0f) return
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val resized =
                LayoutEngine.applyWidthMm(
                    current = placement,
                    newWidthMm = current.unit.toMm(value),
                    aspectRatio = current.effectiveAspectRatio,
                    paperMm = current.paperMm,
                )
            current.copy(
                placement = resized,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(resized, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun setHeightInUnit(value: Float) {
        if (!value.isFinite() || value <= 0f) return
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val resized =
                LayoutEngine.applyHeightMm(
                    current = placement,
                    newHeightMm = current.unit.toMm(value),
                    aspectRatio = current.effectiveAspectRatio,
                    paperMm = current.paperMm,
                )
            current.copy(
                placement = resized,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(resized, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun setXInUnit(value: Float) {
        if (!value.isFinite()) return
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val updated = LayoutEngine.applyPositionMm(placement, current.unit.toMm(value), placement.yMm)
            current.copy(
                placement = updated,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(updated, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun setYInUnit(value: Float) {
        if (!value.isFinite()) return
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val updated = LayoutEngine.applyPositionMm(placement, placement.xMm, current.unit.toMm(value))
            current.copy(
                placement = updated,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(updated, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun alignTo(anchor: AlignmentAnchor) {
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val aligned = LayoutEngine.applyAlignment(placement, anchor, current.paperMm, current.safeMarginMm)
            current.copy(
                placement = aligned,
                activeSnapGuides = emptyList(),
                marginStatus = LayoutEngine.evaluateMarginStatus(aligned, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun onDragMm(
        deltaXMm: Float,
        deltaYMm: Float,
    ) {
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val snapResult =
                LayoutEngine.applyDragWithSnap(
                    current = placement,
                    deltaXMm = deltaXMm,
                    deltaYMm = deltaYMm,
                    paperMm = current.paperMm,
                    marginMm = current.safeMarginMm,
                    snapThresholdMm = SNAP_THRESHOLD_MM,
                )
            current.copy(
                placement = snapResult.placement,
                activeSnapGuides = snapResult.guides,
                marginStatus = LayoutEngine.evaluateMarginStatus(
                    snapResult.placement,
                    current.paperMm,
                    current.safeMarginMm
                ),
            )
        }
    }

    fun onDragEnd() {
        _uiState.update { it.copy(activeSnapGuides = emptyList()) }
    }

    fun onPinchZoom(zoomFactor: Float) {
        if (!zoomFactor.isFinite() || zoomFactor <= 0f || zoomFactor == 1f) return
        _uiState.update { current ->
            val placement = current.placement ?: return@update current
            val resized =
                LayoutEngine.applyPinchZoom(
                    current = placement,
                    zoomFactor = zoomFactor,
                    aspectRatio = current.effectiveAspectRatio,
                    paperMm = current.paperMm,
                )
            current.copy(
                placement = resized,
                marginStatus = LayoutEngine.evaluateMarginStatus(resized, current.paperMm, current.safeMarginMm),
            )
        }
    }

    fun setPaperSize(size: PaperSize) {
        _uiState.update { current ->
            if (current.paperSize == size) return@update current
            val oldPaper = current.paperMm
            val newPaper = size.dimensionsMm(current.paperOrientation)
            val adapted =
                current.placement?.let {
                    LayoutEngine.adaptForPrintMediaChange(it, oldPaper, newPaper)
                }
            val margins =
                adapted?.let {
                    LayoutEngine.evaluateMarginStatus(it, newPaper, current.safeMarginMm)
                } ?: MarginStatus(isExceedingSafeMargin = false, isExceedingPaper = false)
            current.copy(
                paperSize = size,
                placement = adapted,
                activeSnapGuides = emptyList(),
                marginStatus = margins,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setPaperSize(size)
        }
    }

    fun setPaperOrientation(orientation: PaperOrientation) {
        _uiState.update { current ->
            if (current.paperOrientation == orientation) return@update current
            val oldPaper = current.paperMm
            val newPaper = current.paperSize.dimensionsMm(orientation)
            val adapted =
                current.placement?.let {
                    LayoutEngine.adaptForPrintMediaChange(it, oldPaper, newPaper)
                }
            val margins =
                adapted?.let {
                    LayoutEngine.evaluateMarginStatus(it, newPaper, current.safeMarginMm)
                } ?: MarginStatus(isExceedingSafeMargin = false, isExceedingPaper = false)
            current.copy(
                paperOrientation = orientation,
                placement = adapted,
                activeSnapGuides = emptyList(),
                marginStatus = margins,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setPaperOrientation(orientation)
        }
    }

    fun setMeasurementUnit(unit: MeasurementUnit) {
        _uiState.update { it.copy(unit = unit) }
        viewModelScope.launch {
            preferencesRepository.setMeasurementUnit(unit)
        }
    }

    fun setSafeMarginMm(marginMm: Float) {
        val clamped = marginMm.coerceIn(0f, MAX_SAFE_MARGIN_MM)
        _uiState.update { current ->
            val margins =
                current.placement?.let {
                    LayoutEngine.evaluateMarginStatus(it, current.paperMm, clamped)
                } ?: MarginStatus(isExceedingSafeMargin = false, isExceedingPaper = false)
            current.copy(
                safeMarginMm = clamped,
                marginStatus = margins,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setSafeMarginMm(clamped)
        }
    }

    fun setOutputDpi(dpi: OutputDpi) {
        _uiState.update { it.copy(outputDpi = dpi) }
        viewModelScope.launch {
            preferencesRepository.setOutputDpi(dpi)
        }
    }

    fun selectControlTab(tab: ControlTab) {
        _uiState.update { it.copy(selectedControlTab = tab) }
    }

    suspend fun loadCropSourceBitmap(maxEdgePx: Int = MediaImporter.DEFAULT_PREVIEW_MAX_EDGE_PX): Bitmap? {
        val loaded = _uiState.value.media ?: return null
        return mediaImporter.loadPreviewBitmap(loaded.sessionImageFile, ImageTransform(), maxEdgePx)
    }

    fun printCurrent(activity: Activity) {
        val request = buildPrintRequest() ?: return
        _uiState.update { it.copy(isExporting = true, errorMessage = null) }
        val printJob =
            runCatching {
                printJobLauncher.launchPrintJob(activity, request)
            }.getOrElse { error ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        errorMessage = error.message ?: "Could not launch print dialog",
                    )
                }
                return
            }
        _uiState.update {
            it.copy(
                isExporting = false,
                errorMessage = if (printJob == null) "Could not launch print dialog" else null,
            )
        }
    }

    fun sharePdf(onReady: (Uri) -> Unit) {
        val request = buildPrintRequest() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val result = pdfExportHelper.exportToCacheForShare(request)
            result.fold(
                onSuccess = { uri ->
                    _uiState.update { it.copy(isExporting = false) }
                    onReady(uri)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            errorMessage = error.message ?: "Could not export PDF",
                        )
                    }
                },
            )
        }
    }

    fun exportPdfToUri(uri: Uri) {
        val request = buildPrintRequest() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null, statusMessage = null) }
            val result = pdfExportHelper.exportToUri(request, uri)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage = "PDF saved successfully",
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            errorMessage = error.message ?: "Could not export PDF",
                        )
                    }
                },
            )
        }
    }

    fun refreshServiceStatus() {
        _uiState.update {
            it.copy(
                printServiceState = printServiceStatusHelper.getPrintServiceState(),
                canDrawOverlays = printServiceStatusHelper.canDrawOverlays(),
                areNotificationsEnabled = printServiceStatusHelper.areNotificationsEnabled(),
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun printSettingsIntent(): Intent = printServiceStatusHelper.createPrintSettingsIntent()

    fun overlayPermissionIntent(): Intent = printServiceStatusHelper.createOverlayPermissionIntent()

    private fun refreshPreviewBitmap(
        media: LoadedMedia,
        transform: ImageTransform,
    ) {
        previewJob?.cancel()
        previewJob =
            viewModelScope.launch {
                val bitmap =
                    mediaImporter.loadPreviewBitmap(
                        file = media.sessionImageFile,
                        transform = transform,
                        maxEdgePx = MediaImporter.DEFAULT_PREVIEW_MAX_EDGE_PX,
                    )
                _uiState.update { current ->
                    if (current.media?.sessionImageFile == media.sessionImageFile && current.transform == transform) {
                        current.copy(previewBitmap = bitmap)
                    } else {
                        current
                    }
                }
            }
    }

    private fun buildPrintRequest(): PrintRequest? {
        val state = _uiState.value
        val media = state.media ?: return null
        val placement = state.placement ?: return null
        return PrintRequest(
            sourceFile = media.sessionImageFile,
            sourceWidthPx = media.sourceWidthPx,
            sourceHeightPx = media.sourceHeightPx,
            transform = state.transform,
            placement = placement,
            paperSize = state.paperSize,
            paperOrientation = state.paperOrientation,
            outputDpi = state.outputDpi,
            jobName = media.displayName,
        )
    }

    companion object {
        const val MIN_SCALE_PERCENT = 10f
        const val MAX_SCALE_PERCENT = 150f
        const val MAX_SAFE_MARGIN_MM = 20f
        private const val SNAP_THRESHOLD_MM = 2.5f
    }
}
