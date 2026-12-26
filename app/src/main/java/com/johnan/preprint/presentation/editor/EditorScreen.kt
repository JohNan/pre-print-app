package com.johnan.preprint.presentation.editor

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.East
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.NorthWest
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignCenter
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.West
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.preprint.R
import com.johnan.preprint.core.AlignmentAnchor
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.OutputDpi
import com.johnan.preprint.core.PaperOrientation
import com.johnan.preprint.core.PaperSize
import com.johnan.preprint.service.PrintServiceState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onOpenCrop: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    var showExportMenu by remember { mutableStateOf(false) }

    val shareChooserTitle = stringResource(R.string.editor_share_pdf_chooser)
    val defaultExportFilename = stringResource(R.string.editor_default_export_filename)

    val photoPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.loadImageUri(uri)
            }
        }

    val savePdfLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            if (uri != null) {
                viewModel.exportPdfToUri(uri)
            }
        }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshServiceStatus()
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearError()
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatus()
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.brand_name)) },
                actions = {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.editor_pick_image),
                        )
                    }
                    if (uiState.media != null) {
                        IconButton(onClick = onOpenCrop) {
                            Icon(
                                imageVector = Icons.Outlined.Crop,
                                contentDescription = stringResource(R.string.editor_crop),
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                enabled = !uiState.isExporting,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.editor_export_pdf),
                                )
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.editor_share_pdf)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.sharePdf { pdfUri ->
                                            val shareIntent =
                                                Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                            context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.editor_save_pdf)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Save,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showExportMenu = false
                                        savePdfLauncher.launch(defaultExportFilename)
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (uiState.media != null) {
                Surface(tonalElevation = 3.dp) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (activity != null) {
                                    viewModel.printCurrent(activity)
                                }
                            },
                            enabled = !uiState.isLoading && !uiState.isExporting && uiState.placement != null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (uiState.isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.editor_printing))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Print,
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.editor_print))
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val contentModifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)

        val currentMedia = uiState.media
        if (currentMedia == null) {
            if (uiState.isLoading) {
                Box(
                    modifier = contentModifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.editor_loading),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                EditorEmptyState(
                    printServiceState = uiState.printServiceState,
                    notificationsEnabled = uiState.areNotificationsEnabled,
                    canDrawOverlays = uiState.canDrawOverlays,
                    onPickImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onOpenPrintSettings = {
                        runCatching { context.startActivity(viewModel.printSettingsIntent()) }
                    },
                    modifier = contentModifier,
                )
            }
        } else {
            Column(modifier = contentModifier) {
                if (currentMedia.sourcePdfFile != null) {
                    IncomingPdfBar(
                        pageIndex = currentMedia.currentPdfPage,
                        pageCount = currentMedia.pdfPageCount,
                        autoTrimEnabled = uiState.autoTrimEnabled,
                        hasAutoTrimOption = currentMedia.suggestedAutoTrimCrop != null,
                        onPreviousPage = { viewModel.selectPdfPage(currentMedia.currentPdfPage - 1) },
                        onNextPage = { viewModel.selectPdfPage(currentMedia.currentPdfPage + 1) },
                        onToggleAutoTrim = viewModel::toggleAutoTrim,
                    )
                }

                if (uiState.marginStatus.isExceedingPaper || uiState.marginStatus.isExceedingSafeMargin) {
                    MarginWarningBanner(
                        isExceedingPaperEdge = uiState.marginStatus.isExceedingPaper,
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    PaperCanvas(
                        paperMm = uiState.paperMm,
                        safeMarginMm = uiState.safeMarginMm,
                        unit = uiState.unit,
                        previewBitmap = uiState.previewBitmap,
                        placement = uiState.placement,
                        scalePercent = uiState.scalePercent,
                        activeSnapGuides = uiState.activeSnapGuides,
                        marginStatus = uiState.marginStatus,
                        onDragMm = viewModel::onDragMm,
                        onDragEnd = viewModel::onDragEnd,
                        onPinchZoom = viewModel::onPinchZoom,
                    )
                    if (uiState.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                EditorControlPanel(
                    uiState = uiState,
                    onSelectTab = viewModel::selectControlTab,
                    onSetScalePercent = viewModel::setScalePercent,
                    onSetWidth = viewModel::setWidthInUnit,
                    onSetHeight = viewModel::setHeightInUnit,
                    onFitSafe = viewModel::fitToSafe,
                    onFitPage = viewModel::fitToPage,
                    onRotate = viewModel::rotateClockwise,
                    onAlign = viewModel::alignTo,
                    onSetX = viewModel::setXInUnit,
                    onSetY = viewModel::setYInUnit,
                    onSetPaperSize = viewModel::setPaperSize,
                    onSetOrientation = viewModel::setPaperOrientation,
                    onSetUnit = viewModel::setMeasurementUnit,
                    onSetSafeMargin = viewModel::setSafeMarginMm,
                    onSetDpi = viewModel::setOutputDpi,
                    modifier = Modifier.imePadding(),
                )
            }
        }
    }
}

@Composable
private fun EditorEmptyState(
    printServiceState: PrintServiceState,
    notificationsEnabled: Boolean,
    canDrawOverlays: Boolean,
    onPickImage: () -> Unit,
    onOpenPrintSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Outlined.Print,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.editor_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.editor_empty_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Button(onClick = onPickImage) {
            Icon(
                imageVector = Icons.Outlined.AddPhotoAlternate,
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.editor_pick_image))
        }

        Text(
            text = stringResource(R.string.editor_empty_share_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.editor_printer_card_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text =
                        stringResource(
                            when (printServiceState) {
                                PrintServiceState.ENABLED -> R.string.editor_printer_status_service_on
                                PrintServiceState.DISABLED -> R.string.editor_printer_status_service_off
                                PrintServiceState.UNKNOWN -> R.string.editor_printer_status_service_unknown
                            },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text =
                        stringResource(
                            if (notificationsEnabled) {
                                R.string.editor_printer_status_notifications_on
                            } else {
                                R.string.editor_printer_status_notifications_off
                            },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text =
                        stringResource(
                            if (canDrawOverlays) {
                                R.string.editor_printer_status_overlay_on
                            } else {
                                R.string.editor_printer_status_overlay_off
                            },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onOpenPrintSettings,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(text = stringResource(R.string.action_open_print_settings))
                }
            }
        }
    }
}

@Composable
private fun IncomingPdfBar(
    pageIndex: Int,
    pageCount: Int,
    autoTrimEnabled: Boolean,
    hasAutoTrimOption: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onToggleAutoTrim: (Boolean) -> Unit,
) {
    Surface(tonalElevation = 1.dp) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (pageCount > 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = pageIndex > 0,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.editor_pdf_prev_page),
                        )
                    }
                    Text(
                        text = stringResource(R.string.editor_pdf_page_format, pageIndex + 1, pageCount),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    IconButton(
                        onClick = onNextPage,
                        enabled = pageIndex < pageCount - 1,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.editor_pdf_next_page),
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(4.dp))
            }

            if (hasAutoTrimOption) {
                FilterChip(
                    selected = autoTrimEnabled,
                    onClick = { onToggleAutoTrim(!autoTrimEnabled) },
                    label = { Text(text = stringResource(R.string.editor_auto_trim_margins)) },
                )
            }
        }
    }
}

@Composable
private fun MarginWarningBanner(isExceedingPaperEdge: Boolean) {
    val containerColor =
        if (isExceedingPaperEdge) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
    val contentColor =
        if (isExceedingPaperEdge) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        }
    val textRes =
        if (isExceedingPaperEdge) {
            R.string.editor_margin_warning_edge
        } else {
            R.string.editor_margin_warning_safe
        }
    Surface(color = containerColor) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorControlPanel(
    uiState: EditorUiState,
    onSelectTab: (ControlTab) -> Unit,
    onSetScalePercent: (Float) -> Unit,
    onSetWidth: (Float) -> Unit,
    onSetHeight: (Float) -> Unit,
    onFitSafe: () -> Unit,
    onFitPage: () -> Unit,
    onRotate: () -> Unit,
    onAlign: (AlignmentAnchor) -> Unit,
    onSetX: (Float) -> Unit,
    onSetY: (Float) -> Unit,
    onSetPaperSize: (PaperSize) -> Unit,
    onSetOrientation: (PaperOrientation) -> Unit,
    onSetUnit: (MeasurementUnit) -> Unit,
    onSetSafeMargin: (Float) -> Unit,
    onSetDpi: (OutputDpi) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val tabs = ControlTab.entries
            PrimaryTabRow(selectedTabIndex = uiState.selectedControlTab.ordinal) {
                tabs.forEach { tab ->
                    val titleRes =
                        when (tab) {
                            ControlTab.SIZE -> R.string.editor_tab_size
                            ControlTab.POSITION -> R.string.editor_tab_position
                            ControlTab.PAPER -> R.string.editor_tab_paper
                        }
                    Tab(
                        selected = uiState.selectedControlTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(text = stringResource(titleRes)) },
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (uiState.selectedControlTab) {
                    ControlTab.SIZE ->
                        SizeControlTab(
                            uiState = uiState,
                            onSetScalePercent = onSetScalePercent,
                            onSetWidth = onSetWidth,
                            onSetHeight = onSetHeight,
                            onFitSafe = onFitSafe,
                            onFitPage = onFitPage,
                            onRotate = onRotate,
                        )
                    ControlTab.POSITION ->
                        PositionControlTab(
                            uiState = uiState,
                            onAlign = onAlign,
                            onSetX = onSetX,
                            onSetY = onSetY,
                        )
                    ControlTab.PAPER ->
                        PaperControlTab(
                            uiState = uiState,
                            onSetPaperSize = onSetPaperSize,
                            onSetOrientation = onSetOrientation,
                            onSetUnit = onSetUnit,
                            onSetSafeMargin = onSetSafeMargin,
                            onSetDpi = onSetDpi,
                        )
                }
            }
        }
    }
}

@Composable
private fun SizeControlTab(
    uiState: EditorUiState,
    onSetScalePercent: (Float) -> Unit,
    onSetWidth: (Float) -> Unit,
    onSetHeight: (Float) -> Unit,
    onFitSafe: () -> Unit,
    onFitPage: () -> Unit,
    onRotate: () -> Unit,
) {
    val placement = uiState.placement ?: return
    val unit = uiState.unit

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.editor_scale_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = uiState.scalePercent.coerceIn(EditorViewModel.MIN_SCALE_PERCENT, EditorViewModel.MAX_SCALE_PERCENT),
            onValueChange = onSetScalePercent,
            valueRange = EditorViewModel.MIN_SCALE_PERCENT..EditorViewModel.MAX_SCALE_PERCENT,
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NumericInputField(
            label = stringResource(R.string.editor_width_label, unit.suffix),
            value = unit.format(placement.widthMm),
            onCommit = onSetWidth,
            modifier = Modifier.weight(1f),
        )
        NumericInputField(
            label = stringResource(R.string.editor_height_label, unit.suffix),
            value = unit.format(placement.heightMm),
            onCommit = onSetHeight,
            modifier = Modifier.weight(1f),
        )
        NumericInputField(
            label = stringResource(R.string.editor_percent_label),
            value = uiState.scalePercent.roundToInt().toString(),
            onCommit = onSetScalePercent,
            modifier = Modifier.weight(0.9f),
        )
    }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = onFitSafe) {
            Icon(
                imageVector = Icons.Outlined.FitScreen,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.editor_fit_safe))
        }
        OutlinedButton(onClick = onFitPage) {
            Text(text = stringResource(R.string.editor_fit_page))
        }
        OutlinedButton(onClick = onRotate) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.RotateRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.editor_rotate_90))
        }
    }
}

@Composable
private fun PositionControlTab(
    uiState: EditorUiState,
    onAlign: (AlignmentAnchor) -> Unit,
    onSetX: (Float) -> Unit,
    onSetY: (Float) -> Unit,
) {
    val placement = uiState.placement ?: return
    val unit = uiState.unit

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.editor_align_label),
                style = MaterialTheme.typography.labelLarge,
            )
            AlignmentGridRow(
                items =
                    listOf(
                        Triple(AlignmentAnchor.TOP_LEFT, Icons.Outlined.NorthWest, R.string.editor_align_top_left),
                        Triple(
                            AlignmentAnchor.TOP_CENTER,
                            Icons.Outlined.VerticalAlignTop,
                            R.string.editor_align_top_center
                        ),
                        Triple(AlignmentAnchor.TOP_RIGHT, Icons.Outlined.NorthEast, R.string.editor_align_top_right),
                    ),
                onAlign = onAlign,
            )
            AlignmentGridRow(
                items =
                    listOf(
                        Triple(AlignmentAnchor.CENTER_LEFT, Icons.Outlined.West, R.string.editor_align_center_left),
                        Triple(
                            AlignmentAnchor.CENTER,
                            Icons.Outlined.VerticalAlignCenter,
                            R.string.editor_align_center
                        ),
                        Triple(AlignmentAnchor.CENTER_RIGHT, Icons.Outlined.East, R.string.editor_align_center_right),
                    ),
                onAlign = onAlign,
            )
            AlignmentGridRow(
                items =
                    listOf(
                        Triple(
                            AlignmentAnchor.BOTTOM_LEFT,
                            Icons.Outlined.SouthWest,
                            R.string.editor_align_bottom_left
                        ),
                        Triple(
                            AlignmentAnchor.BOTTOM_CENTER,
                            Icons.Outlined.VerticalAlignBottom,
                            R.string.editor_align_bottom_center
                        ),
                        Triple(
                            AlignmentAnchor.BOTTOM_RIGHT,
                            Icons.Outlined.SouthEast,
                            R.string.editor_align_bottom_right
                        ),
                    ),
                onAlign = onAlign,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NumericInputField(
                label = stringResource(R.string.editor_x_label, unit.suffix),
                value = unit.format(placement.xMm),
                onCommit = onSetX,
                modifier = Modifier.fillMaxWidth(),
            )
            NumericInputField(
                label = stringResource(R.string.editor_y_label, unit.suffix),
                value = unit.format(placement.yMm),
                onCommit = onSetY,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AlignmentGridRow(
    items: List<Triple<AlignmentAnchor, ImageVector, Int>>,
    onAlign: (AlignmentAnchor) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (anchor, icon, descRes) ->
            FilledTonalIconButton(
                onClick = { onAlign(anchor) },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(descRes),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaperControlTab(
    uiState: EditorUiState,
    onSetPaperSize: (PaperSize) -> Unit,
    onSetOrientation: (PaperOrientation) -> Unit,
    onSetUnit: (MeasurementUnit) -> Unit,
    onSetSafeMargin: (Float) -> Unit,
    onSetDpi: (OutputDpi) -> Unit,
) {
    Text(
        text = stringResource(R.string.editor_paper_size_label),
        style = MaterialTheme.typography.labelLarge,
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PaperSize.entries.forEach { size ->
            FilterChip(
                selected = uiState.paperSize == size,
                onClick = { onSetPaperSize(size) },
                label = { Text(text = size.displayName) },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.editor_orientation_label),
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.height(4.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val orientations = PaperOrientation.entries
                orientations.forEachIndexed { index, orientation ->
                    val labelRes =
                        when (orientation) {
                            PaperOrientation.PORTRAIT -> R.string.editor_orientation_portrait
                            PaperOrientation.LANDSCAPE -> R.string.editor_orientation_landscape
                        }
                    SegmentedButton(
                        selected = uiState.paperOrientation == orientation,
                        onClick = { onSetOrientation(orientation) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = orientations.size),
                    ) {
                        Text(text = stringResource(labelRes), maxLines = 1)
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.editor_unit_label),
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.height(4.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val units = MeasurementUnit.entries
                units.forEachIndexed { index, unit ->
                    SegmentedButton(
                        selected = uiState.unit == unit,
                        onClick = { onSetUnit(unit) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = units.size),
                    ) {
                        Text(text = unit.suffix, maxLines = 1)
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.editor_dpi_label),
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.height(4.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val dpis = OutputDpi.entries
                dpis.forEachIndexed { index, dpi ->
                    SegmentedButton(
                        selected = uiState.outputDpi == dpi,
                        onClick = { onSetDpi(dpi) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = dpis.size),
                    ) {
                        Text(text = stringResource(R.string.editor_dpi_format, dpi.dpi), maxLines = 1)
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text =
                stringResource(
                    R.string.editor_safe_margin_label,
                    String.format(Locale.US, "%.1f", uiState.safeMarginMm),
                ),
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = uiState.safeMarginMm,
            onValueChange = onSetSafeMargin,
            valueRange = 0f..EditorViewModel.MAX_SAFE_MARGIN_MM,
        )
    }
}

@Composable
private fun NumericInputField(
    label: String,
    value: String,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var text by remember { mutableStateOf(value) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            text = value
        }
    }

    fun commitText() {
        val parsed = text.replace(',', '.').toFloatOrNull()
        if (parsed != null) {
            onCommit(parsed)
        } else {
            text = value
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(text = label, maxLines = 1) },
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
        keyboardActions =
            KeyboardActions(
                onDone = {
                    commitText()
                    focusManager.clearFocus()
                },
            ),
        trailingIcon =
            if (isFocused) {
                {
                    TextButton(
                        onClick = {
                            commitText()
                            focusManager.clearFocus()
                        },
                    ) {
                        Text(text = stringResource(R.string.action_apply))
                    }
                }
            } else {
                null
            },
        modifier =
            modifier.onFocusChanged { focusState ->
                if (isFocused && !focusState.isFocused) {
                    commitText()
                }
                isFocused = focusState.isFocused
            },
    )
}
