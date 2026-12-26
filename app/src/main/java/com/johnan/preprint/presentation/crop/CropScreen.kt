package com.johnan.preprint.presentation.crop

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.preprint.R
import com.johnan.preprint.core.CropAspectRatio
import com.johnan.preprint.core.ImageTransform
import com.johnan.preprint.core.NormalizedCropRect
import com.johnan.preprint.presentation.editor.EditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropDragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    INTERIOR,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val cropCanvasDesc = stringResource(R.string.crop_canvas_description)

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    var draftRotation by remember { mutableIntStateOf(uiState.transform.normalizedRotation) }
    var displayCrop by remember {
        mutableStateOf(
            sourceToDisplayCrop(uiState.transform.crop, uiState.transform.normalizedRotation),
        )
    }
    var selectedRatio by remember { mutableStateOf(CropAspectRatio.FREE) }

    LaunchedEffect(uiState.media?.sessionImageFile) {
        isLoading = true
        loadFailed = false
        val loaded = viewModel.loadCropSourceBitmap(maxEdgePx = 1600)
        sourceBitmap = loaded
        loadFailed = loaded == null
        isLoading = false
    }

    val rotatedBitmap by
        produceState<Bitmap?>(
            initialValue = sourceBitmap,
            key1 = sourceBitmap,
            key2 = draftRotation,
        ) {
            val base = sourceBitmap
            val normalized = ((draftRotation % 360) + 360) % 360
            value =
                if (base == null || normalized == 0) {
                    base
                } else {
                    withContext(Dispatchers.Default) {
                        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
                        Bitmap.createBitmap(base, 0, 0, base.width, base.height, matrix, true)
                    }
                }
        }
    val imageBitmap = remember(rotatedBitmap) { rotatedBitmap?.asImageBitmap() }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.crop_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            val sourceCrop = displayToSourceCrop(displayCrop, draftRotation)
                            viewModel.applyTransform(
                                ImageTransform(
                                    rotationDegrees = draftRotation,
                                    crop = sourceCrop,
                                ),
                            )
                            onBack()
                        },
                        enabled = !isLoading && !loadFailed,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.action_apply))
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CropAspectRatio.entries.forEach { ratio ->
                            FilterChip(
                                selected = selectedRatio == ratio,
                                onClick = {
                                    selectedRatio = ratio
                                    val targetRatio = ratio.ratio
                                    val bmp = rotatedBitmap
                                    if (targetRatio != null && bmp != null) {
                                        val imageAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                                        displayCrop = fitAspectCrop(displayCrop, targetRatio / imageAspect)
                                    }
                                },
                                label = { Text(text = stringResource(ratioLabelRes(ratio))) },
                            )
                        }
                    }

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftRotation = (draftRotation + 90) % 360
                                displayCrop = rotateCropClockwise(displayCrop)
                                selectedRatio = CropAspectRatio.FREE
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.editor_rotate_90))
                        }
                        OutlinedButton(
                            onClick = {
                                draftRotation = 0
                                displayCrop = NormalizedCropRect()
                                selectedRatio = CropAspectRatio.FREE
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_reset))
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .background(Color(0xFF0B0E14))
                    .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val stableRotatedBitmap = rotatedBitmap
            when {
                isLoading -> CircularProgressIndicator(color = Color.White)
                loadFailed || imageBitmap == null || stableRotatedBitmap == null -> {
                    Text(
                        text = stringResource(R.string.crop_load_failed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                }
                else -> {
                    val currentCrop by rememberUpdatedState(displayCrop)
                    val currentSelectedRatio by rememberUpdatedState(selectedRatio)
                    val currentBmpAspect by rememberUpdatedState(
                        stableRotatedBitmap.width.toFloat() / stableRotatedBitmap.height.coerceAtLeast(1).toFloat(),
                    )
                    val handleHitRadiusPx = with(density) { 28.dp.toPx() }
                    val scrimColor = Color.Black.copy(alpha = 0.58f)
                    val accentColor = MaterialTheme.colorScheme.primary

                    Canvas(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .semantics { contentDescription = cropCanvasDesc }
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown()
                                        val imageRect =
                                            computeFittedRect(
                                                size.width.toFloat(),
                                                size.height.toFloat(),
                                                currentBmpAspect
                                            )
                                        val cropPx = cropToRect(currentCrop, imageRect)
                                        val activeHandle = detectHandle(down.position, cropPx, handleHitRadiusPx)
                                        if (activeHandle == CropDragHandle.NONE) return@awaitEachGesture

                                        down.consume()
                                        do {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            val delta = change.positionChange()
                                            if (delta != Offset.Zero && imageRect.width > 0f && imageRect.height > 0f) {
                                                val normDx = delta.x / imageRect.width
                                                val normDy = delta.y / imageRect.height
                                                val lockedNormRatio = currentSelectedRatio.ratio?.div(currentBmpAspect)
                                                displayCrop =
                                                    updateCrop(
                                                        crop = currentCrop,
                                                        handle = activeHandle,
                                                        dx = normDx,
                                                        dy = normDy,
                                                        lockedNormRatio = lockedNormRatio,
                                                    )
                                                change.consume()
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                },
                    ) {
                        val imageRect = computeFittedRect(size.width, size.height, currentBmpAspect)
                        drawImage(
                            image = imageBitmap,
                            dstOffset = IntOffset(imageRect.left.roundToInt(), imageRect.top.roundToInt()),
                            dstSize = IntSize(imageRect.width.roundToInt(), imageRect.height.roundToInt()),
                        )

                        val cropRect = cropToRect(displayCrop, imageRect)

                        // Dimmed scrim outside the active crop rectangle.
                        drawRect(
                            color = scrimColor,
                            topLeft = imageRect.topLeft,
                            size = Size(imageRect.width, (cropRect.top - imageRect.top).coerceAtLeast(0f)),
                        )
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(imageRect.left, cropRect.bottom),
                            size = Size(imageRect.width, (imageRect.bottom - cropRect.bottom).coerceAtLeast(0f)),
                        )
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(imageRect.left, cropRect.top),
                            size = Size((cropRect.left - imageRect.left).coerceAtLeast(0f), cropRect.height),
                        )
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(cropRect.right, cropRect.top),
                            size = Size((imageRect.right - cropRect.right).coerceAtLeast(0f), cropRect.height),
                        )

                        // Crop border.
                        drawRect(
                            color = Color.White,
                            topLeft = cropRect.topLeft,
                            size = cropRect.size,
                            style = Stroke(width = 2.dp.toPx()),
                        )

                        // Rule-of-thirds grid lines.
                        val gridStroke = 1.dp.toPx()
                        val gridColor = Color.White.copy(alpha = 0.55f)
                        for (i in 1..2) {
                            val gx = cropRect.left + cropRect.width * (i / 3f)
                            val gy = cropRect.top + cropRect.height * (i / 3f)
                            drawLine(gridColor, Offset(gx, cropRect.top), Offset(gx, cropRect.bottom), gridStroke)
                            drawLine(gridColor, Offset(cropRect.left, gy), Offset(cropRect.right, gy), gridStroke)
                        }

                        // Corner handles.
                        val handleLen = 20.dp.toPx()
                        val handleStroke = 4.dp.toPx()
                        val corners =
                            listOf(
                                Triple(cropRect.topLeft, 1f, 1f),
                                Triple(Offset(cropRect.right, cropRect.top), -1f, 1f),
                                Triple(Offset(cropRect.left, cropRect.bottom), 1f, -1f),
                                Triple(cropRect.bottomRight, -1f, -1f),
                            )
                        corners.forEach { (pt, dirX, dirY) ->
                            drawLine(accentColor, pt, Offset(pt.x + dirX * handleLen, pt.y), handleStroke)
                            drawLine(accentColor, pt, Offset(pt.x, pt.y + dirY * handleLen), handleStroke)
                            drawCircle(Color.White, radius = 5.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        }
    }
}

private fun ratioLabelRes(ratio: CropAspectRatio): Int =
    when (ratio) {
        CropAspectRatio.FREE -> R.string.crop_ratio_free
        CropAspectRatio.SQUARE_1_1 -> R.string.crop_ratio_1_1
        CropAspectRatio.RATIO_4_3 -> R.string.crop_ratio_4_3
        CropAspectRatio.RATIO_3_2 -> R.string.crop_ratio_3_2
        CropAspectRatio.RATIO_16_9 -> R.string.crop_ratio_16_9
        CropAspectRatio.ISO_PORTRAIT -> R.string.crop_ratio_iso_portrait
        CropAspectRatio.ISO_LANDSCAPE -> R.string.crop_ratio_iso_landscape
    }

private fun computeFittedRect(
    canvasWidth: Float,
    canvasHeight: Float,
    aspectRatio: Float,
): Rect {
    val safeAspect = aspectRatio.coerceAtLeast(0.01f)
    val scale = min(canvasWidth / safeAspect, canvasHeight)
    val w = scale * safeAspect
    val h = scale
    val left = (canvasWidth - w) / 2f
    val top = (canvasHeight - h) / 2f
    return Rect(left, top, left + w, top + h)
}

private fun cropToRect(
    crop: NormalizedCropRect,
    imageRect: Rect,
): Rect =
    Rect(
        left = imageRect.left + crop.left * imageRect.width,
        top = imageRect.top + crop.top * imageRect.height,
        right = imageRect.left + crop.right * imageRect.width,
        bottom = imageRect.top + crop.bottom * imageRect.height,
    )

private fun detectHandle(
    pos: Offset,
    cropRect: Rect,
    hitRadius: Float,
): CropDragHandle {
    val corners =
        listOf(
            CropDragHandle.TOP_LEFT to cropRect.topLeft,
            CropDragHandle.TOP_RIGHT to Offset(cropRect.right, cropRect.top),
            CropDragHandle.BOTTOM_LEFT to Offset(cropRect.left, cropRect.bottom),
            CropDragHandle.BOTTOM_RIGHT to cropRect.bottomRight,
        )
    val nearest = corners.minByOrNull { hypot(pos.x - it.second.x, pos.y - it.second.y) }
    if (nearest != null && hypot(pos.x - nearest.second.x, pos.y - nearest.second.y) <= hitRadius) {
        return nearest.first
    }
    return if (cropRect.contains(pos)) CropDragHandle.INTERIOR else CropDragHandle.NONE
}

private fun updateCrop(
    crop: NormalizedCropRect,
    handle: CropDragHandle,
    dx: Float,
    dy: Float,
    lockedNormRatio: Float?,
): NormalizedCropRect {
    val minSpan = 0.05f
    if (handle == CropDragHandle.INTERIOR) {
        val w = crop.right - crop.left
        val h = crop.bottom - crop.top
        val newLeft = (crop.left + dx).coerceIn(0f, 1f - w)
        val newTop = (crop.top + dy).coerceIn(0f, 1f - h)
        return NormalizedCropRect(
            left = newLeft,
            top = newTop,
            right = newLeft + w,
            bottom = newTop + h,
        )
    }

    var left = crop.left
    var top = crop.top
    var right = crop.right
    var bottom = crop.bottom

    when (handle) {
        CropDragHandle.TOP_LEFT -> {
            left = (left + dx).coerceIn(0f, right - minSpan)
            top = (top + dy).coerceIn(0f, bottom - minSpan)
        }
        CropDragHandle.TOP_RIGHT -> {
            right = (right + dx).coerceIn(left + minSpan, 1f)
            top = (top + dy).coerceIn(0f, bottom - minSpan)
        }
        CropDragHandle.BOTTOM_LEFT -> {
            left = (left + dx).coerceIn(0f, right - minSpan)
            bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
        }
        CropDragHandle.BOTTOM_RIGHT -> {
            right = (right + dx).coerceIn(left + minSpan, 1f)
            bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
        }
        else -> return crop
    }

    if (lockedNormRatio != null && lockedNormRatio > 0f) {
        val desiredHeight = (right - left) / lockedNormRatio
        val maxHeight = if (handle == CropDragHandle.TOP_LEFT ||
            handle == CropDragHandle.TOP_RIGHT
        ) {
            bottom
        } else {
            1f - top
        }
        val clampedH = desiredHeight.coerceIn(minSpan, maxHeight.coerceAtLeast(minSpan))
        val clampedW = (clampedH * lockedNormRatio).coerceAtLeast(minSpan)
        when (handle) {
            CropDragHandle.TOP_LEFT -> {
                top = (bottom - clampedH).coerceIn(0f, bottom - minSpan)
                left = (right - clampedW).coerceIn(0f, right - minSpan)
            }
            CropDragHandle.TOP_RIGHT -> {
                top = (bottom - clampedH).coerceIn(0f, bottom - minSpan)
                right = (left + clampedW).coerceIn(left + minSpan, 1f)
            }
            CropDragHandle.BOTTOM_LEFT -> {
                bottom = (top + clampedH).coerceIn(top + minSpan, 1f)
                left = (right - clampedW).coerceIn(0f, right - minSpan)
            }
            CropDragHandle.BOTTOM_RIGHT -> {
                bottom = (top + clampedH).coerceIn(top + minSpan, 1f)
                right = (left + clampedW).coerceIn(left + minSpan, 1f)
            }
        }
    }

    return NormalizedCropRect(
        left = left.coerceIn(0f, 1f - minSpan),
        top = top.coerceIn(0f, 1f - minSpan),
        right = right.coerceIn(left + minSpan, 1f),
        bottom = bottom.coerceIn(top + minSpan, 1f),
    )
}

private fun fitAspectCrop(
    current: NormalizedCropRect,
    normRatio: Float,
): NormalizedCropRect {
    val safeRatio = normRatio.coerceAtLeast(0.05f)
    val centerX = (current.left + current.right) / 2f
    val centerY = (current.top + current.bottom) / 2f
    var w = current.right - current.left
    var h = w / safeRatio
    if (h > 1f) {
        h = 1f
        w = h * safeRatio
    }
    if (w > 1f) {
        w = 1f
        h = w / safeRatio
    }
    val left = (centerX - w / 2f).coerceIn(0f, 1f - w)
    val top = (centerY - h / 2f).coerceIn(0f, 1f - h)
    return NormalizedCropRect(left = left, top = top, right = left + w, bottom = top + h)
}

private fun rotateCropClockwise(crop: NormalizedCropRect): NormalizedCropRect =
    NormalizedCropRect(
        left = 1f - crop.bottom,
        top = crop.left,
        right = 1f - crop.top,
        bottom = crop.right,
    )

private fun sourceToDisplayCrop(
    crop: NormalizedCropRect,
    rotationDegrees: Int,
): NormalizedCropRect {
    val steps = (((rotationDegrees % 360) + 360) % 360) / 90
    var result = crop
    repeat(steps) {
        result = rotateCropClockwise(result)
    }
    return result
}

private fun displayToSourceCrop(
    crop: NormalizedCropRect,
    rotationDegrees: Int,
): NormalizedCropRect {
    val steps = (4 - ((((rotationDegrees % 360) + 360) % 360) / 90)) % 4
    var result = crop
    repeat(steps) {
        result = rotateCropClockwise(result)
    }
    return result
}
