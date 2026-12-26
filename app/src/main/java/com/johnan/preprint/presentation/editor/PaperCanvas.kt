package com.johnan.preprint.presentation.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.johnan.preprint.R
import com.johnan.preprint.core.MarginStatus
import com.johnan.preprint.core.MeasurementUnit
import com.johnan.preprint.core.PlacementState
import com.johnan.preprint.core.SizeMm
import com.johnan.preprint.core.SnapAxis
import com.johnan.preprint.core.SnapGuide
import com.johnan.preprint.core.SnapTarget
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PaperCanvas(
    paperMm: SizeMm,
    safeMarginMm: Float,
    unit: MeasurementUnit,
    previewBitmap: Bitmap?,
    placement: PlacementState?,
    scalePercent: Float,
    activeSnapGuides: List<SnapGuide>,
    marginStatus: MarginStatus,
    onDragMm: (deltaXMm: Float, deltaYMm: Float) -> Unit,
    onDragEnd: () -> Unit,
    onPinchZoom: (zoomFactor: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val canvasDescription = stringResource(R.string.editor_canvas_description)
    val imageBitmap = remember(previewBitmap) { previewBitmap?.asImageBitmap() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val warningColor = Color(0xFFD97706)
    val safeMarginColor = Color(0xFF94A3B8)
    val imageBorderColor = Color(0x66475569)
    val safeMarginDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    var hadSnapGuides by remember { mutableStateOf(false) }
    LaunchedEffect(activeSnapGuides.isNotEmpty()) {
        val hasGuides = activeSnapGuides.isNotEmpty()
        if (hasGuides && !hadSnapGuides) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        hadSnapGuides = hasGuides
    }

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .semantics { contentDescription = canvasDescription },
        contentAlignment = Alignment.Center,
    ) {
        val pillReservePx = with(density) { 40.dp.toPx() }
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val maxHeightPx = (with(density) { maxHeight.toPx() } - pillReservePx).coerceAtLeast(1f)

        val safePaperW = paperMm.widthMm.coerceAtLeast(1f)
        val safePaperH = paperMm.heightMm.coerceAtLeast(1f)
        val pxPerMm = min(maxWidthPx / safePaperW, maxHeightPx / safePaperH)

        val sheetWidthDp = with(density) { (safePaperW * pxPerMm).toDp() }
        val sheetHeightDp = with(density) { (safePaperH * pxPerMm).toDp() }

        val currentPxPerMm by rememberUpdatedState(pxPerMm)
        val currentOnDragMm by rememberUpdatedState(onDragMm)
        val currentOnDragEnd by rememberUpdatedState(onDragEnd)
        val currentOnPinchZoom by rememberUpdatedState(onPinchZoom)

        Surface(
            modifier =
                Modifier
                    .padding(bottom = 32.dp)
                    .size(width = sheetWidthDp, height = sheetHeightDp)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var didGesture = false
                            do {
                                val event = awaitPointerEvent()
                                val canceled = event.changes.any { it.isConsumed }
                                if (!canceled) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val scale = currentPxPerMm.coerceAtLeast(0.001f)
                                    if (zoom != 1f && event.changes.size >= 2) {
                                        currentOnPinchZoom(zoom)
                                        didGesture = true
                                    }
                                    if (pan != Offset.Zero) {
                                        currentOnDragMm(pan.x / scale, pan.y / scale)
                                        didGesture = true
                                    }
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) {
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            if (didGesture) {
                                currentOnDragEnd()
                            }
                        }
                    },
            shape = RoundedCornerShape(2.dp),
            color = Color.White,
            shadowElevation = 6.dp,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scale = min(size.width / safePaperW, size.height / safePaperH)

                if (safeMarginMm > 0f) {
                    val marginPx = safeMarginMm * scale
                    val innerW = (size.width - marginPx * 2f).coerceAtLeast(0f)
                    val innerH = (size.height - marginPx * 2f).coerceAtLeast(0f)
                    drawRect(
                        color = safeMarginColor,
                        topLeft = Offset(marginPx, marginPx),
                        size = Size(innerW, innerH),
                        style =
                            Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = safeMarginDashEffect,
                            ),
                    )
                }

                if (placement != null) {
                    val leftPx = placement.xMm * scale
                    val topPx = placement.yMm * scale
                    val widthPx = (placement.widthMm * scale).coerceAtLeast(1f)
                    val heightPx = (placement.heightMm * scale).coerceAtLeast(1f)

                    if (imageBitmap != null) {
                        drawImage(
                            image = imageBitmap,
                            dstOffset = IntOffset(leftPx.roundToInt(), topPx.roundToInt()),
                            dstSize = IntSize(widthPx.roundToInt(), heightPx.roundToInt()),
                        )
                    } else {
                        drawRect(
                            color = Color(0xFFE2E8F0),
                            topLeft = Offset(leftPx, topPx),
                            size = Size(widthPx, heightPx),
                        )
                    }

                    val outlineColor =
                        when {
                            marginStatus.isExceedingPaper -> errorColor
                            marginStatus.isExceedingSafeMargin -> warningColor
                            else -> imageBorderColor
                        }
                    val outlineWidth =
                        if (marginStatus.isExceedingSafeMargin || marginStatus.isExceedingPaper) {
                            1.5.dp.toPx()
                        } else {
                            0.75.dp.toPx()
                        }
                    drawRect(
                        color = outlineColor,
                        topLeft = Offset(leftPx, topPx),
                        size = Size(widthPx, heightPx),
                        style = Stroke(width = outlineWidth),
                    )
                }

                activeSnapGuides.forEach { guide ->
                    val guideColor =
                        when (guide.target) {
                            SnapTarget.CENTER -> primaryColor
                            else -> secondaryColor
                        }
                    val strokeWidth = 1.25.dp.toPx()
                    when (guide.axis) {
                        SnapAxis.VERTICAL -> {
                            val x = guide.positionMm * scale
                            drawLine(
                                color = guideColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = strokeWidth,
                            )
                        }
                        SnapAxis.HORIZONTAL -> {
                            val y = guide.positionMm * scale
                            drawLine(
                                color = guideColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = strokeWidth,
                            )
                        }
                    }
                }
            }
        }

        if (placement != null) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                tonalElevation = 2.dp,
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.editor_dimension_pill_format,
                            unit.format(placement.widthMm),
                            unit.format(placement.heightMm),
                            unit.suffix,
                            scalePercent.roundToInt(),
                        ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
