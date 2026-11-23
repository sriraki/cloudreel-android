package com.cloudreel.mobile.ui.streamer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val STOP_SIZE = 40.dp
private val RULER_THICKNESS = 52.dp
private val RULER_INSET = 20.dp
private const val RULER_TICKS = 40

/**
 * Zoom as in the phone's camera: a small pill of stops (.5  1×  2  3), tap one to jump there. Dragging along
 * the pill opens a ruler with ticks and the value in yellow; the screen folds it back a moment after the last
 * change. Vertical in landscape, widest zoom at the bottom.
 */
@Composable
internal fun ZoomControl(
    zoomRatio: Float,
    zoomRange: ClosedFloatingPointRange<Float>,
    isRulerOpen: Boolean,
    isVertical: Boolean,
    onOpenRuler: () -> Unit,
    onZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val minZoom = zoomRange.start
    val maxZoom = zoomRange.endInclusive
    val stops = zoomStops(minZoom, maxZoom)
    val rulerLength = if (isVertical) 220.dp else 300.dp
    val currentZoom by rememberUpdatedState(zoomRatio)
    val currentOnZoom by rememberUpdatedState(onZoom)
    val currentOnOpenRuler by rememberUpdatedState(onOpenRuler)

    // A drag moves the zoom by how far the finger travels along the ruler, wherever it started, so the picture never jumps.
    val dragModifier = Modifier.pointerInput(isVertical, minZoom, maxZoom) {
        val trackPixels = (rulerLength - RULER_INSET * 2).toPx()
        var fraction = 0f
        detectDragGestures(
            onDragStart = {
                currentOnOpenRuler()
                fraction = zoomFraction(currentZoom, minZoom, maxZoom)
            }
        ) { change, dragAmount ->
            change.consume()
            fraction = (fraction + (if (isVertical) -dragAmount.y else dragAmount.x) / trackPixels).coerceIn(0f, 1f)
            currentOnZoom(zoomAtFraction(fraction, minZoom, maxZoom))
        }
    }
    val semanticsModifier = Modifier.semantics {
        contentDescription = "Zoom"
        stateDescription = formatZoom(zoomRatio)
        progressBarRangeInfo = ProgressBarRangeInfo(zoomRatio, minZoom..maxOf(maxZoom, minZoom))
        setProgress { target ->
            currentOnZoom(target.coerceIn(minZoom, maxZoom))
            true
        }
    }

    val value = @Composable {
        Text(
            formatZoom(zoomRatio).replace("×", " x"),
            color = CameraYellow,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            style = OverlayTextStyle
        )
    }
    val content = @Composable {
        if (isRulerOpen) {
            ZoomRuler(zoomRatio, minZoom, maxZoom, stops, isVertical, rulerLength, onZoom)
        } else {
            ZoomPill(zoomRatio, stops, isVertical, onZoom)
        }
    }
    if (isVertical) {
        Row(
            modifier = modifier.then(semanticsModifier).then(dragModifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isRulerOpen) value()
            content()
        }
    } else {
        Column(
            modifier = modifier.then(semanticsModifier).then(dragModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isRulerOpen) value()
            content()
        }
    }
}

@Composable
private fun ZoomPill(zoomRatio: Float, stops: List<Float>, isVertical: Boolean, onZoom: (Float) -> Unit) {
    val pillModifier = Modifier.clip(RoundedCornerShape(STOP_SIZE / 2 + 4.dp)).background(OverlayColor)
    if (isVertical) {
        // Widest zoom at the bottom, nearest the thumb.
        Column(modifier = pillModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            stops.reversed().forEach { stop -> ZoomPillStop(stop, zoomRatio, stops, onZoom) }
        }
    } else {
        Row(modifier = pillModifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            stops.forEach { stop -> ZoomPillStop(stop, zoomRatio, stops, onZoom) }
        }
    }
}

/** The lit stop shows the exact zoom (1.6×); the others only their number. */
@Composable
private fun ZoomPillStop(stop: Float, zoomRatio: Float, stops: List<Float>, onZoom: (Float) -> Unit) {
    val isActive = stop == activeZoomStop(stops, zoomRatio)
    Box(
        modifier = Modifier
            .size(STOP_SIZE)
            .clip(CircleShape)
            .background(if (isActive) Color.Black.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(role = Role.Button) { onZoom(stop) }
            .semantics { contentDescription = "Zoom ${formatZoom(stop)}" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (isActive) formatZoom(zoomRatio) else formatZoomStop(stop),
            color = Color.White,
            fontSize = if (isActive) 13.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            style = OverlayTextStyle
        )
    }
}

/** Ticks on a log scale with longer ones at the stops, and a yellow needle at the current zoom. Tap to jump. */
@Composable
private fun ZoomRuler(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    stops: List<Float>,
    isVertical: Boolean,
    rulerLength: Dp,
    onZoom: (Float) -> Unit
) {
    val currentOnZoom by rememberUpdatedState(onZoom)
    Canvas(
        modifier = Modifier
            .size(if (isVertical) RULER_THICKNESS else rulerLength, if (isVertical) rulerLength else RULER_THICKNESS)
            .clip(RoundedCornerShape(RULER_THICKNESS / 2))
            .background(OverlayColor)
            .pointerInput(isVertical, minZoom, maxZoom) {
                detectTapGestures { position ->
                    val inset = RULER_INSET.toPx()
                    val along = if (isVertical) size.height - position.y else position.x
                    val length = (if (isVertical) size.height else size.width) - inset * 2
                    currentOnZoom(zoomAtFraction((along - inset) / length, minZoom, maxZoom))
                }
            }
    ) {
        val inset = RULER_INSET.toPx()
        val length = (if (isVertical) size.height else size.width) - inset * 2
        val cross = if (isVertical) size.width else size.height
        // A point along the ruler, from the widest end (left, or bottom when vertical), and across it.
        val pointAt = { fraction: Float, across: Float ->
            val along = inset + length * fraction
            if (isVertical) Offset(across, size.height - along) else Offset(along, across)
        }
        val minorTick = 8.dp.toPx()
        val majorTick = 18.dp.toPx()
        for (index in 0..RULER_TICKS) {
            val fraction = index / RULER_TICKS.toFloat()
            drawLine(Color.White.copy(alpha = 0.55f), pointAt(fraction, (cross - minorTick) / 2), pointAt(fraction, (cross + minorTick) / 2), 1.5.dp.toPx())
        }
        stops.forEach { stop ->
            val fraction = zoomFraction(stop, minZoom, maxZoom)
            drawLine(Color.White, pointAt(fraction, (cross - majorTick) / 2), pointAt(fraction, (cross + majorTick) / 2), 2.dp.toPx())
        }
        val needle = zoomFraction(zoomRatio.coerceIn(minZoom, maxOf(maxZoom, minZoom)), minZoom, maxZoom)
        val needleLength = 30.dp.toPx()
        drawLine(CameraYellow, pointAt(needle, (cross - needleLength) / 2), pointAt(needle, (cross + needleLength) / 2), 3.dp.toPx())
    }
}
