package com.cloudreel.mobile.ui.streamer

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.runtime.produceState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WbAuto
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.InfoBlue
import com.cloudreel.mobile.theme.SuccessGreen
import com.cloudreel.mobile.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

internal val OverlayColor = Color.Black.copy(alpha = 0.55f)

enum class StreamerTool { EXPOSURE, WHITE_BALANCE, ZOOM }

class StreamerActions(
    val onBack: () -> Unit,
    val onFlip: () -> Unit,
    val onToggleOrientation: () -> Unit,
    val onRecord: () -> Unit,
    val onPause: () -> Unit,
    val onToggleFlash: () -> Unit,
    val onOpenRecordings: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenMetadata: () -> Unit,
    val onToggleFormats: () -> Unit,
    val onSelectFormat: (VideoFormat) -> Unit,
    val onSelectTool: (StreamerTool) -> Unit,
    val onUpdate: ((StreamerUiState) -> StreamerUiState) -> Unit,
    val onOpenDetails: () -> Unit
)

private val OVERLAY_TOUCH_SIZE = 48.dp
private val OVERLAY_CIRCLE_SIZE = 40.dp
private val RAIL_GAP = 4.dp
// Portrait right rail: rotate, tools, zoom.
private const val RIGHT_RAIL_ICON_COUNT = 3
// Landscape: room kept on the right for the shutter column.
private val SHUTTER_COLUMN_SPACE = 100.dp

/** All on-screen controls drawn above the camera preview, for portrait and landscape. */
@Composable
fun StreamerControls(
    state: StreamerUiState,
    isLandscape: Boolean,
    isFormatPickerOpen: Boolean,
    selectedTool: StreamerTool?,
    exposureRange: IntRange,
    zoomRange: ClosedFloatingPointRange<Float>,
    actions: StreamerActions
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(12.dp)
    ) {
        val isZoomOpen = selectedTool == StreamerTool.ZOOM
        // Zoom ends the right-hand group in both orientations, nearest a right-handed thumb.
        val zoomButton = @Composable {
            ZoomButton(state.zoomRatio, isOpen = isZoomOpen, onClick = { actions.onSelectTool(StreamerTool.ZOOM) })
        }

        // ── Top: back + status on the left, format chip on the right ──────────
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OverlayIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", actions.onBack)
            StatusPill(state)
        }
        // Landscape keeps the chip clear of the shutter column on the right edge.
        Box(modifier = Modifier.align(Alignment.TopEnd).padding(end = if (isLandscape) SHUTTER_COLUMN_SPACE else 0.dp)) {
            FormatChip(state.videoFormat, isFormatPickerOpen, onClick = actions.onToggleFormats)
        }

        if (isLandscape) {
            // The shutter column stands on the right edge; every other control sits along the bottom.
            Column(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { ShutterControls(state, actions) }
        } else {
            // Both rails sit in the middle of the screen: stream info on the left, camera on the right.
            Column(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalArrangement = Arrangement.spacedBy(RAIL_GAP)
            ) {
                MetadataAndMicButtons(state, actions)
                SettingsAndDetailsButtons(state, actions)
            }
            Column(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalArrangement = Arrangement.spacedBy(RAIL_GAP)
            ) {
                RotateAndToolsButtons(state, actions)
                zoomButton()
            }
        }

        // ── Bottom stack: exposure / white balance, tools, then meter + network and the shutter row ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(end = if (isLandscape) SHUTTER_COLUMN_SPACE else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val adjustTool = selectedTool?.takeIf { it != StreamerTool.ZOOM && state.isToolsOpen }
            if (adjustTool != null) AdjustPanel(state, adjustTool, exposureRange, actions.onUpdate)
            if (state.isToolsOpen) ToolsStrip(state, selectedTool, actions)
            if (isLandscape) {
                // Meter and network card on the left, every camera icon on the right next to the shutter column.
                // The card lists its links in a column here, so all the icons fit on narrow phones too.
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    StereoAudioMeter(state.audioLevel)
                    LinkStatusPill(state.links, isVertical = true, modifier = Modifier.padding(start = 8.dp))
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MetadataAndMicButtons(state, actions)
                        RotateAndToolsButtons(state, actions)
                        SettingsAndDetailsButtons(state, actions)
                        zoomButton()
                    }
                }
            } else {
                // Meter in the bottom-left corner, network centred in the space beside it, so the two never touch.
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    StereoAudioMeter(state.audioLevel)
                    Box(modifier = Modifier.weight(1f).padding(start = 8.dp), contentAlignment = Alignment.BottomCenter) {
                        LinkStatusPill(state.links)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) { ShutterControls(state, actions) }
            }
        }

        // The zoom bar opens from the zoom icon: straight above it in landscape, to its left in portrait.
        if (isZoomOpen) {
            val onZoom = { zoom: Float -> actions.onUpdate { it.copy(zoomRatio = zoom) } }
            if (isLandscape) {
                ZoomBar(
                    zoomRatio = state.zoomRatio,
                    zoomRange = zoomRange,
                    isVertical = true,
                    onZoom = onZoom,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = SHUTTER_COLUMN_SPACE - (ZOOM_BAR_THICKNESS - OVERLAY_TOUCH_SIZE) / 2,
                            bottom = OVERLAY_TOUCH_SIZE + 8.dp
                        )
                )
            } else {
                // Zoom is the last icon of the centred right rail.
                val railHeight = OVERLAY_TOUCH_SIZE * RIGHT_RAIL_ICON_COUNT + RAIL_GAP * (RIGHT_RAIL_ICON_COUNT - 1)
                val zoomTop = (maxHeight - railHeight) / 2 + (OVERLAY_TOUCH_SIZE + RAIL_GAP) * (RIGHT_RAIL_ICON_COUNT - 1)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth()
                        .padding(
                            top = zoomTop - (ZOOM_BAR_THICKNESS - OVERLAY_TOUCH_SIZE) / 2,
                            start = OVERLAY_TOUCH_SIZE + 8.dp,
                            end = OVERLAY_TOUCH_SIZE + 8.dp
                        ),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    ZoomBar(
                        zoomRatio = state.zoomRatio,
                        zoomRange = zoomRange,
                        isVertical = false,
                        onZoom = onZoom,
                        modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth()
                    )
                }
            }
        }

        // Drawn last so the list sits above the right rail; landscape keeps clear of the shutter column.
        if (isFormatPickerOpen) {
            FormatPicker(
                selected = state.videoFormat,
                onSelect = actions.onSelectFormat,
                maxHeight = if (isLandscape) 260.dp else 380.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 60.dp, end = if (isLandscape) SHUTTER_COLUMN_SPACE else 0.dp)
            )
        }
    }
}

// ── Pieces ────────────────────────────────────────────────────────────────────

/** Status and timer on top, latency and time left below. The format chip shows the quality. */
@Composable
private fun StatusPill(state: StreamerUiState, modifier: Modifier = Modifier) {
    val (label, color) = when (state.phase) {
        StreamPhase.IDLE -> "READY" to Color.Gray
        StreamPhase.CONNECTING -> "CONNECTING" to WarningAmber
        StreamPhase.LIVE -> "LIVE" to ErrorRed
        StreamPhase.RECORDING -> "REC" to ErrorRed
        StreamPhase.PAUSED -> "PAUSED" to WarningAmber
    }
    val details = "${state.latencySeconds.toString().removeSuffix(".0")}s delay · ${formatTimeLeft(state.timeLeftSeconds)}"
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OverlayColor)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics { contentDescription = "Status $label, $details" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (state.phase != StreamPhase.IDLE && state.phase != StreamPhase.CONNECTING) {
                    Text(formatTimer(state.elapsedSeconds), color = Color.White, fontSize = 13.sp)
                }
            }
            Text(details, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}

/** Opens the zoom bar. Shows the zoom icon at 1×, otherwise the current value. */
@Composable
private fun ZoomButton(zoomRatio: Float, isOpen: Boolean, onClick: () -> Unit) {
    val valueText = formatZoom(zoomRatio)
    OverlayCircle(description = if (isOpen) "Close zoom, $valueText" else "Zoom, $valueText", onClick = onClick, isActive = isOpen) {
        if (abs(zoomRatio - 1f) < 0.05f) {
            Icon(Icons.Filled.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        } else {
            Text(valueText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private val ZOOM_BAR_LENGTH = 180.dp
private val ZOOM_BAR_THICKNESS = 64.dp
private val ZOOM_TRACK_INSET = 22.dp
// Horizontal: track near the top, labels under it. Vertical: track on the right, labels to its left.
private val ZOOM_TRACK_CROSS_OFFSET = 22.dp
private val ZOOM_LABEL_WIDTH = 30.dp
private val ZOOM_THUMB_SIZE = 32.dp

/**
 * Zoom scale with its stops marked (widest, 1×, 2×, 3×). Drag or tap along it; the thumb shows the
 * current zoom and snaps to a stop when close. Vertical in landscape, widest zoom at the bottom.
 */
@Composable
private fun ZoomBar(
    zoomRatio: Float,
    zoomRange: ClosedFloatingPointRange<Float>,
    isVertical: Boolean,
    onZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val minZoom = zoomRange.start
    val maxZoom = zoomRange.endInclusive
    val currentOnZoom by rememberUpdatedState(onZoom)
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .then(if (isVertical) Modifier.width(ZOOM_BAR_THICKNESS).height(ZOOM_BAR_LENGTH) else Modifier.height(ZOOM_BAR_THICKNESS))
            .clip(RoundedCornerShape(ZOOM_BAR_THICKNESS / 2))
            .background(OverlayColor)
            .semantics {
                contentDescription = "Zoom"
                stateDescription = formatZoom(zoomRatio)
                progressBarRangeInfo = ProgressBarRangeInfo(zoomRatio, minZoom..maxOf(maxZoom, minZoom))
                setProgress { target ->
                    currentOnZoom(target.coerceIn(minZoom, maxZoom))
                    true
                }
            }
    ) {
        val barLength = if (isVertical) maxHeight else maxWidth
        val trackLength = barLength - ZOOM_TRACK_INSET * 2
        // Position of a zoom along the bar, measured from the widest end (left, or bottom when vertical).
        val alongOf = { zoom: Float -> ZOOM_TRACK_INSET + trackLength * zoomFraction(zoom, minZoom, maxZoom) }
        // Offset of something of the given size centred on a point of the track.
        val centredOn = { along: Dp, itemSize: Dp ->
            if (isVertical) {
                Modifier.offset(x = ZOOM_BAR_THICKNESS - ZOOM_TRACK_CROSS_OFFSET - itemSize / 2, y = barLength - along - itemSize / 2)
            } else {
                Modifier.offset(x = along - itemSize / 2, y = ZOOM_TRACK_CROSS_OFFSET - itemSize / 2)
            }
        }
        val zoomAt = { position: Offset ->
            val along = with(density) { if (isVertical) barLength.toPx() - position.y else position.x }
            val fraction = with(density) { (along - ZOOM_TRACK_INSET.toPx()) / trackLength.toPx() }
            zoomAtFraction(fraction, minZoom, maxZoom)
        }

        Box(
            modifier = Modifier
                .then(
                    if (isVertical) {
                        Modifier.offset(x = ZOOM_BAR_THICKNESS - ZOOM_TRACK_CROSS_OFFSET - 1.dp, y = ZOOM_TRACK_INSET).size(2.dp, trackLength)
                    } else {
                        Modifier.offset(x = ZOOM_TRACK_INSET, y = ZOOM_TRACK_CROSS_OFFSET - 1.dp).size(trackLength, 2.dp)
                    }
                )
                .background(Color.White.copy(alpha = 0.4f))
        )
        zoomStops(minZoom, maxZoom).forEach { stop ->
            val along = alongOf(stop)
            val isCurrent = abs(stop - zoomRatio) < 0.05f
            Box(centredOn(along, 6.dp).size(6.dp).clip(CircleShape).background(Color.White))
            Text(
                formatZoom(stop),
                color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = if (isVertical) {
                    Modifier.offset(x = 2.dp, y = barLength - along - 8.dp).width(ZOOM_LABEL_WIDTH)
                } else {
                    Modifier.offset(x = along - ZOOM_LABEL_WIDTH / 2, y = ZOOM_TRACK_CROSS_OFFSET + 18.dp).width(ZOOM_LABEL_WIDTH)
                }
            )
        }
        Box(
            modifier = centredOn(alongOf(zoomRatio.coerceIn(minZoom, maxOf(maxZoom, minZoom))), ZOOM_THUMB_SIZE)
                .size(ZOOM_THUMB_SIZE)
                .clip(CircleShape)
                .background(InfoBlue),
            contentAlignment = Alignment.Center
        ) {
            Text(formatZoom(zoomRatio), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isVertical, minZoom, maxZoom, barLength) {
                    detectTapGestures { position -> currentOnZoom(zoomAt(position)) }
                }
                .pointerInput(isVertical, minZoom, maxZoom, barLength) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        currentOnZoom(zoomAt(change.position))
                    }
                }
        )
    }
}

// 12 segments of 5 dB from -60 dBFS: green up to -20, yellow up to -10, red above.
private const val METER_SEGMENTS = 12
private const val METER_FLOOR_DB = -60f
private const val METER_YELLOW_FROM = 8
private const val METER_RED_FROM = 10
private const val METER_PEAK_HOLD_MS = 1000L

/** Slim stereo L/R level meter with a target mark at -20 dB and a short peak hold. */
private class MeterReading(val decibels: Float, val litSegments: Int, val peakSegments: Int)

/** dBFS, lit segments and the 1 s peak hold for a level; shared by the vertical and horizontal meters. */
@Composable
private fun rememberMeterReading(level: Float): MeterReading {
    // shortcut: CameraX reports one combined mic level, so L and R show the same value;
    // read raw PCM per channel once the live ingest pipeline exists.
    val decibels = if (level > 0f) (20f * log10(level)).coerceIn(METER_FLOOR_DB, 0f) else METER_FLOOR_DB
    val litSegments = ((decibels - METER_FLOOR_DB) / -METER_FLOOR_DB * METER_SEGMENTS).roundToInt()
    val currentLitSegments by rememberUpdatedState(litSegments)
    var peakSegments by remember { mutableIntStateOf(0) }
    LaunchedEffect(litSegments) {
        if (litSegments > peakSegments) peakSegments = litSegments
    }
    LaunchedEffect(peakSegments) {
        delay(METER_PEAK_HOLD_MS)
        peakSegments = currentLitSegments
    }
    return MeterReading(decibels, litSegments, peakSegments)
}

private fun meterZoneColor(index: Int) = when {
    index >= METER_RED_FROM -> ErrorRed
    index >= METER_YELLOW_FROM -> WarningAmber
    else -> SuccessGreen
}

@Composable
private fun StereoAudioMeter(level: Float, modifier: Modifier = Modifier) {
    val reading = rememberMeterReading(level)
    val decibels = reading.decibels
    val litSegments = reading.litSegments
    val peakSegments = reading.peakSegments

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(OverlayColor)
            .padding(6.dp)
            .semantics { contentDescription = "Audio level ${decibels.roundToInt()} dB" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(Modifier.width(22.dp).height(64.dp)) {
            val gap = 1.5.dp.toPx()
            val barWidth = 7.dp.toPx()
            val segmentHeight = (size.height - gap * (METER_SEGMENTS - 1)) / METER_SEGMENTS
            listOf(0f, size.width - barWidth).forEach { barX ->
                for (index in 0 until METER_SEGMENTS) {
                    val zoneColor = meterZoneColor(index)
                    val isLit = index < litSegments || index == peakSegments - 1
                    drawRect(
                        color = if (isLit) zoneColor else zoneColor.copy(alpha = 0.18f),
                        topLeft = Offset(barX, size.height - (index + 1) * segmentHeight - index * gap),
                        size = Size(barWidth, segmentHeight)
                    )
                }
            }
            // Target level mark between the two bars, where yellow starts.
            val targetY = size.height - METER_YELLOW_FROM * (segmentHeight + gap) + gap / 2
            drawLine(
                color = Color.White.copy(alpha = 0.7f),
                start = Offset(barWidth + 2.dp.toPx(), targetY),
                end = Offset(size.width - barWidth - 2.dp.toPx(), targetY),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("L", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text("R", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Three fixed slots, like the system camera: last recording | record | flip while idle,
 * last recording (greyed) | stop | pause-resume while recording or live. A row in portrait, a column in landscape.
 */
@Composable
private fun ShutterControls(state: StreamerUiState, actions: StreamerActions) {
    // Opening Recordings leaves the camera and would end the session, so it waits until idle.
    LastRecordingButton(state.recordings.firstOrNull(), actions.onOpenRecordings, isEnabled = !state.isSessionActive)
    RecordButton(state, actions.onRecord)
    if (state.isSessionActive) {
        // As in the phone's camera app, pause takes flip's place once recording starts.
        val isPaused = state.phase == StreamPhase.PAUSED
        OverlayIconButton(
            icon = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            description = if (isPaused) "Resume" else "Pause",
            onClick = actions.onPause,
            isEnabled = state.phase != StreamPhase.CONNECTING
        )
    } else {
        // Two plain arrows, like the phone's own camera app.
        OverlayIconButton(Icons.Filled.Cached, "Switch camera", actions.onFlip)
    }
}

/** Metadata tag and mic mute. */
@Composable
private fun MetadataAndMicButtons(state: StreamerUiState, actions: StreamerActions) {
    OverlayIconButton(Icons.Filled.Sell, "Metadata", actions.onOpenMetadata, isActive = state.metadata.isEnabled && state.metadata.hasContent())
    OverlayIconButton(
        icon = if (state.isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
        description = if (state.isMicMuted) "Unmute microphone" else "Mute microphone",
        onClick = { actions.onUpdate { it.copy(isMicMuted = !it.isMicMuted) } },
        isActive = state.isMicMuted,
        activeColor = ErrorRed
    )
}

/** Thumbnail of the newest recording; opens the Recordings screen. */
@Composable
private fun LastRecordingButton(latest: RecordingItem?, onClick: () -> Unit, isEnabled: Boolean) {
    val thumbnail by produceState<ImageBitmap?>(null, latest?.file) {
        value = latest?.file?.let { file -> withContext(Dispatchers.IO) { loadFirstFrame(file) } }
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(OVERLAY_TOUCH_SIZE)
            .alpha(if (isEnabled) 1f else 0.4f)
            .clip(shape)
            .background(OverlayColor)
            .border(2.dp, Color.White, shape)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Recordings" },
        contentAlignment = Alignment.Center
    ) {
        val image = thumbnail
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

private fun loadFirstFrame(file: File): ImageBitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        retriever.getFrameAtTime(0)?.asImageBitmap()
    } catch (error: RuntimeException) {
        null // a clip still being written or a damaged file just shows the placeholder
    } finally {
        retriever.release()
    }
}

/** Current format, like the system camera's "1080P / 30" chip. Tap to open the format list. */
@Composable
private fun FormatChip(format: VideoFormat, isOpen: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isOpen) InfoBlue.copy(alpha = 0.85f) else OverlayColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .semantics { contentDescription = "Video format ${format.displayName}" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(format.label.uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            format.rateText,
            color = Color.Black,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White)
                .padding(horizontal = 4.dp)
        )
    }
}

/** Every format as a camera icon with the rate inside (blank = 25/30, A = auto) and the name below. */
@Composable
private fun FormatPicker(
    selected: VideoFormat,
    onSelect: (VideoFormat) -> Unit,
    maxHeight: Dp,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(max = maxHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(OverlayColor)
            .verticalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VideoFormat.entries.forEach { format ->
            val isSelected = format == selected
            val tint = if (isSelected) InfoBlue else Color.White
            Column(
                modifier = Modifier
                    .width(76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(format) }
                    .padding(vertical = 6.dp)
                    .semantics {
                        contentDescription = format.displayName + if (format.isNative) "" else ", $NOT_ACTIVE_NOTE"
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.CenterStart) {
                    Icon(Icons.Outlined.Videocam, contentDescription = null, tint = tint, modifier = Modifier.size(36.dp))
                    // Centered on the body of the camera icon, left of the lens.
                    Text(
                        format.badge,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 3.dp).width(22.dp)
                    )
                }
                Text(format.label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (!format.isNative) {
                    Text("not active", color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
                }
            }
        }
    }
}

/** Rotate screen and the camera tools toggle. */
@Composable
private fun RotateAndToolsButtons(state: StreamerUiState, actions: StreamerActions) {
    OverlayIconButton(
        Icons.Filled.ScreenRotation, "Rotate screen", actions.onToggleOrientation,
        isEnabled = !state.isSessionActive
    )
    OverlayIconButton(
        icon = Icons.Filled.Tune,
        description = if (state.isToolsOpen) "Hide camera tools" else "Show camera tools",
        onClick = { actions.onUpdate { it.copy(isToolsOpen = !it.isToolsOpen) } },
        isActive = state.isToolsOpen
    )
}

/** Settings, and the broadcast details while live. */
@Composable
private fun SettingsAndDetailsButtons(state: StreamerUiState, actions: StreamerActions) {
    // Settings is a separate screen; leaving the camera ends the session, so it waits until idle.
    OverlayIconButton(Icons.Filled.Settings, "Settings", actions.onOpenSettings, isEnabled = !state.isSessionActive)
    // The relay code, watch link and Stop live in the Details sheet, as in StreamLink.
    if (state.mode == StreamMode.LIVE && state.isSessionActive) {
        OverlayIconButton(Icons.Outlined.Info, "Broadcast details", actions.onOpenDetails)
    }
}

@Composable
private fun ToolsStrip(state: StreamerUiState, selectedTool: StreamerTool?, actions: StreamerActions) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OverlayColor)
            .horizontalScroll(rememberScrollState())
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { ToolButtons(state, selectedTool, actions) }
}

@Composable
private fun RecordButton(state: StreamerUiState, onClick: () -> Unit) {
    val label = when {
        state.phase == StreamPhase.CONNECTING -> "Connecting"
        state.isSessionActive -> "Stop"
        state.mode == StreamMode.LIVE -> "Go live"
        else -> "Record"
    }
    val haptics = LocalHapticFeedback.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(4.dp, Color.White, CircleShape)
                .clickable(role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            when {
                state.phase == StreamPhase.CONNECTING ->
                    CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 3.dp)
                state.isSessionActive ->
                    Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(ErrorRed))
                else ->
                    Box(Modifier.size(54.dp).clip(CircleShape).background(ErrorRed))
            }
        }
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ToolButtons(state: StreamerUiState, selectedTool: StreamerTool?, actions: StreamerActions) {
    OverlayIconButton(
        icon = if (state.isAutoFocus) Icons.Filled.CenterFocusStrong else Icons.Filled.CenterFocusWeak,
        description = if (state.isAutoFocus) "Autofocus on, tap to lock focus" else "Focus locked, tap for autofocus",
        onClick = { actions.onUpdate { it.copy(isAutoFocus = !it.isAutoFocus) } },
        isActive = state.isAutoFocus
    )
    OverlayIconButton(
        icon = if (state.isFlashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
        description = if (state.isFlashOn) "Turn flash off" else "Turn flash on",
        onClick = actions.onToggleFlash,
        isActive = state.isFlashOn
    )
    OverlayIconButton(
        Icons.Filled.Exposure, "Exposure", { actions.onSelectTool(StreamerTool.EXPOSURE) },
        isActive = selectedTool == StreamerTool.EXPOSURE || state.exposureIndex != 0
    )
    OverlayIconButton(
        Icons.Filled.WbAuto, "White balance", { actions.onSelectTool(StreamerTool.WHITE_BALANCE) },
        isActive = selectedTool == StreamerTool.WHITE_BALANCE || state.whiteBalance != WhiteBalance.AUTO
    )
    OverlayIconButton(
        icon = if (state.isGridOn) Icons.Filled.GridOn else Icons.Filled.GridOff,
        description = if (state.isGridOn) "Hide grid" else "Show grid",
        onClick = { actions.onUpdate { it.copy(isGridOn = !it.isGridOn) } },
        isActive = state.isGridOn
    )
    OverlayIconButton(
        icon = if (state.isExposureLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
        description = if (state.isExposureLocked) "Unlock exposure" else "Lock exposure",
        onClick = { actions.onUpdate { it.copy(isExposureLocked = !it.isExposureLocked) } },
        isActive = state.isExposureLocked
    )
}

@Composable
private fun AdjustPanel(
    state: StreamerUiState,
    tool: StreamerTool,
    exposureRange: IntRange,
    onUpdate: ((StreamerUiState) -> StreamerUiState) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OverlayColor)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (tool) {
            StreamerTool.EXPOSURE -> {
                val canAdjust = exposureRange.first < exposureRange.last
                OverlayIconButton(Icons.Filled.Remove, "Decrease exposure", {
                    onUpdate { it.copy(exposureIndex = (it.exposureIndex - 1).coerceIn(exposureRange.first, exposureRange.last)) }
                }, isEnabled = canAdjust)
                Slider(
                    value = state.exposureIndex.toFloat(),
                    onValueChange = { value -> onUpdate { it.copy(exposureIndex = value.toInt()) } },
                    valueRange = exposureRange.first.toFloat()..maxOf(exposureRange.last, exposureRange.first + 1).toFloat(),
                    enabled = canAdjust,
                    colors = SliderDefaults.colors(thumbColor = InfoBlue, activeTrackColor = InfoBlue),
                    modifier = Modifier.width(160.dp)
                )
                OverlayIconButton(Icons.Filled.Add, "Increase exposure", {
                    onUpdate { it.copy(exposureIndex = (it.exposureIndex + 1).coerceIn(exposureRange.first, exposureRange.last)) }
                }, isEnabled = canAdjust)
                Text(
                    text = if (canAdjust) "EV ${state.exposureIndex}" else "Not supported",
                    color = Color.White, fontSize = 12.sp
                )
            }
            StreamerTool.WHITE_BALANCE -> WhiteBalance.entries.forEach { option ->
                val isSelected = state.whiteBalance == option
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) InfoBlue else Color.Transparent)
                        .clickable(role = Role.RadioButton) { onUpdate { it.copy(whiteBalance = option) } }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(option.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            // The zoom bar is its own control (ZoomBar).
            StreamerTool.ZOOM -> Unit
        }
    }
}

@Composable
private fun LinkStatusPill(links: List<LinkStatus>, modifier: Modifier = Modifier, isVertical: Boolean = false) {
    val items = @Composable {
        links.forEach { link ->
            val icon = when (link.kind) {
                LinkKind.WIFI -> Icons.Filled.Wifi
                LinkKind.CELLULAR -> Icons.Filled.CellTower
                LinkKind.INTERNET -> Icons.Filled.Public
                LinkKind.WIRED -> Icons.Filled.Cable
            }
            // Colour is never the only signal: inactive links also read "off".
            val text = when {
                !link.isActive -> "off"
                link.kind == LinkKind.INTERNET -> "ok"
                else -> String.format(java.util.Locale.US, "%.1f", link.megabitsPerSecond)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.semantics { contentDescription = "${link.kind.label} $text" }
            ) {
                Icon(icon, contentDescription = null, tint = if (link.isActive) SuccessGreen else ErrorRed, modifier = Modifier.size(16.dp))
                Text(text, color = Color.White, fontSize = 12.sp)
            }
        }
        Text("Mbps", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
    }
    val pillModifier = modifier
        .clip(RoundedCornerShape(if (isVertical) 12.dp else 20.dp))
        .background(OverlayColor)
        .padding(horizontal = if (isVertical) 10.dp else 12.dp, vertical = 8.dp)
    if (isVertical) {
        Column(modifier = pillModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) { items() }
    } else {
        Row(modifier = pillModifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { items() }
    }
}

@Composable
internal fun OverlayIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isEnabled: Boolean = true,
    activeColor: Color = InfoBlue
) {
    OverlayCircle(description, onClick, modifier, isActive, isEnabled, activeColor) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (isEnabled) 1f else 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/** A compact 40dp circle that still takes taps across the full 48dp touch target. */
@Composable
private fun OverlayCircle(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isEnabled: Boolean = true,
    activeColor: Color = InfoBlue,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(OVERLAY_TOUCH_SIZE)
            .clip(CircleShape)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(OVERLAY_CIRCLE_SIZE)
                .clip(CircleShape)
                .background(if (isActive) activeColor.copy(alpha = 0.85f) else OverlayColor),
            contentAlignment = Alignment.Center
        ) { content() }
    }
}
