package com.cloudreel.mobile.ui.streamer

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCode2
import com.cloudreel.mobile.ui.teleprompter.TeleprompterIcon
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.InfoBlue
import com.cloudreel.mobile.theme.SuccessGreen
import com.cloudreel.mobile.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.log10
import kotlin.math.roundToInt

internal val OverlayColor = Color.Black.copy(alpha = 0.55f)
// Panels dropped over the video (stream settings, More), a touch more solid than the small buttons.
internal val PanelColor = Color(0xFF15181F).copy(alpha = 0.88f)
// The camera's "selected" colour, as in the phone's own camera app: reads clearly over any picture.
internal val CameraYellow = Color(0xFFFFC83D)
// Overlay text keeps the font's own line height; the theme's body style would give 10sp text a 24sp line.
// The soft shadow keeps white text readable over a bright picture.
internal val OverlayTextStyle = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 6f))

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
    val onToggleStreamSettings: () -> Unit,
    val onSelectFormat: (VideoFormat) -> Unit,
    val onSelectTool: (StreamerTool) -> Unit,
    val onUpdate: ((StreamerUiState) -> StreamerUiState) -> Unit,
    val onOpenRelay: () -> Unit,
    // null picks the front camera.
    val onSelectCamera: (lens: BackLens?) -> Unit,
    val onSelectMic: (deviceId: Int?) -> Unit,
    val onToggleMeetingAudio: () -> Unit,
    val onStartTour: () -> Unit,
    // The teleprompter drawer: scripts, speed and text size, over the camera.
    val onOpenScripts: () -> Unit
)

private val OVERLAY_TOUCH_SIZE = 48.dp
private val OVERLAY_CIRCLE_SIZE = 40.dp
private val SHUTTER_SIDE_SIZE = 52.dp
// Landscape: room kept on the right for the shutter column.
private val SHUTTER_COLUMN_SPACE = 100.dp
private val TOP_BAR_HEIGHT = 56.dp
// Zoom that counts as "has an ultra-wide": clearly below 1×, as the lens switch in the camera screen uses.
private const val ULTRA_WIDE_MARGIN = 0.02f
// Landscape: the zoom pill standing just left of the shutter column.
private val ZOOM_COLUMN_SPACE = 64.dp
// Landscape: the flat level meter, as tall as the network card's icon row.
private val FLAT_METER_HEIGHT = 14.dp
// 36 ticks and 35 gaps of 1.5dp each.
private val FLAT_METER_WIDTH = 106.5.dp
// Landscape: room kept at the bottom for the level and network strip.
private val LANDSCAPE_STRIP_SPACE = 48.dp

/**
 * Everything drawn over the camera preview, laid out like the phone's camera app: plain text on a soft scrim at
 * the top, and at the bottom the zoom pill between mic and More, then the shutter row. Panels open over the video.
 */
@Composable
fun StreamerControls(
    state: StreamerUiState,
    isLandscape: Boolean,
    isStreamSettingsOpen: Boolean,
    selectedTool: StreamerTool?,
    exposureRange: IntRange,
    zoomRange: ClosedFloatingPointRange<Float>,
    micInputs: List<MicInput>,
    // The phone's own auto-rotate is on: the screen already follows the phone, so the Rotate button steps aside.
    isSystemAutoRotate: Boolean,
    // Room at the top for Android's status bar, where it can come up over the controls ([rememberStatusBarRoom]).
    topRoom: Dp,
    // Black room under a tablet's picture in landscape: the level and network strip stays on the picture.
    bottomRoom: Dp,
    actions: StreamerActions
) {
    var isQualityMenuOpen by remember { mutableStateOf(false) }
    val isRulerOpen = selectedTool == StreamerTool.ZOOM
    val adjustTool = selectedTool?.takeIf { it != StreamerTool.ZOOM }
    val micButton = @Composable { buttonModifier: Modifier ->
        OverlayIconButton(
            modifier = buttonModifier.tourTarget(TourStep.MIC_MUTE),
            icon = if (state.isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
            description = if (state.isMicMuted) "Unmute microphone" else "Mute microphone",
            onClick = { actions.onUpdate { it.copy(isMicMuted = !it.isMicMuted) } },
            isActive = state.isMicMuted,
            activeColor = ErrorRed
        )
    }
    val isPanelOpen = state.isMoreOpen || adjustTool != null
    // Details, Rotate and Settings stand above the ⋮⋮ button. The stack takes only the button's own height and
    // grows upward, so the rows around it keep their place. It steps aside while a panel is open over that corner.
    val toolButtons = @Composable { buttonModifier: Modifier ->
        // The teleprompter, just above the QR code: opens the script drawer. Blue while a script is on screen, like any tool that's on.
        OverlayIconButton(
            TeleprompterIcon,
            if (state.script != null) "Teleprompter: script on" else "Teleprompter",
            actions.onOpenScripts,
            buttonModifier.tourTarget(TourStep.SCRIPT),
            isActive = state.script != null
        )
        // Other phones add their mobile data with the relay code. Always on: before going live it explains how.
        OverlayIconButton(Icons.Filled.QrCode2, "Add phones to your broadcast", actions.onOpenRelay, buttonModifier.tourTarget(TourStep.RELAY))
        // Rotating or leaving for Settings would cut a running stream or file, so both wait until idle.
        if (!isSystemAutoRotate) {
            OverlayIconButton(Icons.Filled.ScreenRotation, "Rotate screen", actions.onToggleOrientation, buttonModifier, isEnabled = !state.isSessionActive)
        }
        OverlayIconButton(Icons.Filled.Settings, "Settings", actions.onOpenSettings, buttonModifier.tourTarget(TourStep.SETTINGS), isEnabled = !state.isSessionActive)
    }
    val moreToggle = @Composable { buttonModifier: Modifier ->
        OverlayIconButton(
            Icons.Filled.GridView,
            if (state.isMoreOpen) "Close more controls" else "More controls",
            { actions.onUpdate { it.copy(isMoreOpen = !it.isMoreOpen) } },
            isActive = state.isMoreOpen,
            activeColor = CameraYellow,
            activeIconTint = Color.Black,
            modifier = buttonModifier.tourTarget(TourStep.MORE)
        )
    }
    // Portrait: the stack takes only the ⋮⋮ button's own height and grows upward, so the rows around it keep
    // their place. It steps aside while a panel is open over that corner.
    val moreButton = @Composable {
        Column(
            modifier = Modifier.height(OVERLAY_TOUCH_SIZE).wrapContentHeight(Alignment.Bottom, unbounded = true),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!isPanelOpen) toolButtons(Modifier)
            moreToggle(Modifier)
        }
    }
    val zoomControl = @Composable {
        ZoomControl(
            zoomRatio = state.zoomRatio,
            zoomRange = zoomRange,
            isRulerOpen = isRulerOpen,
            isVertical = isLandscape,
            onOpenRuler = { if (!isRulerOpen) actions.onSelectTool(StreamerTool.ZOOM) },
            onZoom = { zoom -> actions.onUpdate { it.copy(zoomRatio = zoom) } },
            modifier = Modifier.tourTarget(TourStep.ZOOM)
        )
    }
    val panels = @Composable {
        if (adjustTool != null) AdjustPanel(state, adjustTool, exposureRange, actions.onUpdate, onClose = { actions.onSelectTool(adjustTool) })
        if (state.isMoreOpen) MoreToolsPanel(state, selectedTool, columns = if (isLandscape) 5 else 4, actions = actions)
    }

    // Every overlay text (meter, network, panels too) gets the overlay style, not the theme's tall body line height.
    CompositionLocalProvider(LocalTextStyle provides OverlayTextStyle) { Box(modifier = Modifier.fillMaxSize()) {
        // Soft scrims behind the top and bottom controls, so plain white text reads over a bright picture.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent)))
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (isLandscape) 120.dp else 240.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))))
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(top = topRoom)
                .navigationBarsPadding()
                .padding(12.dp)
        ) {
            // ── Top: back and status on the left, "?" on the right ──
            // The label opens the quick quality list; its last line (or a second tap while the panel is open) is the full panel.
            val formatLabel = @Composable {
                Box(Modifier.tourTarget(TourStep.QUALITY)) {
                    FormatLabel(state.videoFormat, isStreamSettingsOpen || isQualityMenuOpen, onClick = {
                        if (isStreamSettingsOpen || state.isSessionActive) actions.onToggleStreamSettings() else isQualityMenuOpen = true
                    })
                    QualityMenu(
                        isOpen = isQualityMenuOpen,
                        selected = state.videoFormat,
                        onSelect = { format ->
                            isQualityMenuOpen = false
                            actions.onSelectFormat(format)
                        },
                        onAllSettings = {
                            isQualityMenuOpen = false
                            actions.onToggleStreamSettings()
                        },
                        onDismiss = { isQualityMenuOpen = false }
                    )
                }
            }
            // Meeting audio and the quality, camera and microphone dropdowns: under "?" in portrait. In landscape they sit
            // at the top, ending over the zoom column so the shutter column on the right edge stays clear.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (isLandscape) 0.dp else TOP_BAR_HEIGHT, end = if (isLandscape) SHUTTER_COLUMN_SPACE else 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.settings.isIfbEnabled) {
                    MeetingAudioButton(state.isMeetingAudioOn, isLive = state.phase == StreamPhase.LIVE, actions.onToggleMeetingAudio, Modifier.tourTarget(TourStep.MEETING_AUDIO))
                }
                formatLabel()
                CameraMenuButton(state, hasUltraWide = zoomRange.start < 1f - ULTRA_WIDE_MARGIN, actions.onSelectCamera, Modifier.tourTarget(TourStep.CAMERA))
                MicMenuButton(micInputs, state.micInputId, actions.onSelectMic, Modifier.tourTarget(TourStep.MICROPHONE))
            }
            Row(modifier = Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
                OverlayIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", actions.onBack, isPlain = true, iconSize = 24.dp)
                Box(Modifier.tourTarget(TourStep.STATUS)) { StatusLabel(state) }
                // Landscape keeps the right side free for the three control columns.
                if (isLandscape) HelpButton(actions.onStartTour, Modifier.padding(start = 4.dp).tourTarget(TourStep.HELP))
            }
            if (!isLandscape) HelpButton(actions.onStartTour, Modifier.align(Alignment.TopEnd).tourTarget(TourStep.HELP))

            // Portrait: the mic level stands on the left edge, where a pro camera app keeps it.
            if (!isLandscape) StereoAudioMeter(state.audioLevel, modifier = Modifier.align(Alignment.CenterStart).tourTarget(TourStep.LEVEL_METER))

            if (isLandscape) {
                // Shutter column centred at the right edge, for the thumb, with the zoom pill standing beside it.
                // The tools mirror it down the left edge; level and network lie in a strip at the bottom centre.
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { ShutterControls(state, actions) }
                Box(modifier = Modifier.align(Alignment.CenterEnd).padding(end = SHUTTER_COLUMN_SPACE)) { zoomControl() }
                // It fills the height between the top bar and the bottom, centred; where five buttons don't fit at full
                // size (a 360dp-tall phone), each gives up a little of its touch area, never its circle.
                Column(
                    modifier = Modifier.fillMaxHeight().padding(top = TOP_BAR_HEIGHT),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) {
                    val fittedButton = Modifier.weight(1f, fill = false)
                    moreToggle(fittedButton)
                    toolButtons(fittedButton)
                    micButton(fittedButton)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = OVERLAY_TOUCH_SIZE + 8.dp, end = SHUTTER_COLUMN_SPACE + ZOOM_COLUMN_SPACE + 12.dp, bottom = LANDSCAPE_STRIP_SPACE + bottomRoom),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { panels() }
            } else {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    panels()
                    LinkStatusPill(state.links, Modifier.tourTarget(TourStep.NETWORK))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        // The open ruler needs the whole width.
                        if (!isRulerOpen) Box(Modifier.align(Alignment.CenterStart)) { micButton(Modifier) }
                        zoomControl()
                        if (!isRulerOpen) Box(Modifier.align(Alignment.CenterEnd)) { moreButton() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) { ShutterControls(state, actions) }
                }
            }

            // Drawn last so the panel sits above everything; landscape keeps clear of the shutter column.
            if (isStreamSettingsOpen) {
                StreamSettingsPanel(
                    state = state,
                    onSelectFormat = actions.onSelectFormat,
                    onUpdate = actions.onUpdate,
                    onClose = actions.onToggleStreamSettings,
                    maxHeight = maxHeight - TOP_BAR_HEIGHT,
                    modifier = if (isLandscape) {
                        Modifier.align(Alignment.TopStart).padding(top = TOP_BAR_HEIGHT, start = OVERLAY_TOUCH_SIZE + 8.dp)
                    } else {
                        Modifier.align(Alignment.TopEnd).padding(top = TOP_BAR_HEIGHT)
                    }
                )
            }
        }
        // Landscape level and network strip, centred on the whole screen: the camera hole pads only one side.
        if (isLandscape) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp + bottomRoom),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StereoAudioMeter(state.audioLevel, Modifier.tourTarget(TourStep.LEVEL_METER), isHorizontal = true)
                LinkStatusPill(state.links, Modifier.tourTarget(TourStep.NETWORK))
            }
        }
    } }
}

// ── Pieces ────────────────────────────────────────────────────────────────────

/** READY in an outlined dark box. Once recording or live, the state becomes a coloured badge with the timer. */
@Composable
private fun StatusLabel(state: StreamerUiState) {
    val (label, color) = when (state.phase) {
        StreamPhase.IDLE -> "READY" to OverlayColor
        StreamPhase.CONNECTING -> "CONNECTING" to WarningAmber
        StreamPhase.LIVE -> "LIVE" to ErrorRed
        StreamPhase.RECORDING -> "REC" to ErrorRed
        StreamPhase.PAUSED -> "PAUSED" to WarningAmber
    }
    val hasTimer = state.phase != StreamPhase.IDLE && state.phase != StreamPhase.CONNECTING
    val isReady = state.phase == StreamPhase.IDLE
    Row(
        modifier = Modifier
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .semantics { contentDescription = "Status $label" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            if (hasTimer) "$label ${formatTimer(state.elapsedSeconds)}" else label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (isReady) OverlayColor else color)
                .then(if (isReady) Modifier.border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp)) else Modifier)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** The format as plain text, like the phone camera's "FHD / 30"; yellow while the stream settings are open. */
@Composable
private fun FormatLabel(format: VideoFormat, isOpen: Boolean, onClick: () -> Unit) {
    val color = if (isOpen) CameraYellow else Color.White
    // A dark pill with a caret, like the camera and mic dropdowns, so it reads over a bright picture.
    Row(
        modifier = Modifier
            .height(OVERLAY_TOUCH_SIZE)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Stream settings, video format ${format.displayName}" }
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(OverlayColor)
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(format.label.uppercase(), color = color, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
            Text(format.rateText, color = color, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
        }
        Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
    }
}

/**
 * Three fixed slots, like the system camera: last recording | record | flip while idle,
 * last recording (greyed) | stop | pause-resume while recording or live. A row in portrait, a column in landscape.
 */
@Composable
private fun ShutterControls(state: StreamerUiState, actions: StreamerActions) {
    // Opening Recordings leaves the camera and would end the session, so it waits until idle.
    Box(Modifier.tourTarget(TourStep.RECORDINGS)) {
        LastRecordingButton(state.recordings.firstOrNull(), actions.onOpenRecordings, isEnabled = !state.isSessionActive)
    }
    Box(Modifier.tourTarget(TourStep.RECORD)) { RecordButton(state, actions.onRecord) }
    if (state.isSessionActive) {
        // As in the phone's camera app, pause takes flip's place once recording starts.
        val isPaused = state.phase == StreamPhase.PAUSED
        OverlayIconButton(
            icon = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            description = if (isPaused) "Resume" else "Pause",
            onClick = actions.onPause,
            isEnabled = state.phase != StreamPhase.CONNECTING,
            circleSize = SHUTTER_SIDE_SIZE,
            iconSize = 26.dp
        )
    } else {
        // Two plain arrows, like the phone's own camera app.
        OverlayIconButton(Icons.Filled.Cached, "Switch camera", actions.onFlip, circleSize = SHUTTER_SIDE_SIZE, iconSize = 26.dp)
    }
}

/** A white shutter with a red dot, as in the phone's camera; a red square once recording or live. */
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
                .background(Color.White)
                .clickable(role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            when {
                state.phase == StreamPhase.CONNECTING ->
                    CircularProgressIndicator(Modifier.size(28.dp), color = ErrorRed, strokeWidth = 3.dp)
                state.isSessionActive ->
                    Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(ErrorRed))
                else ->
                    Box(Modifier.size(30.dp).clip(CircleShape).background(ErrorRed))
            }
        }
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, style = OverlayTextStyle, modifier = Modifier.padding(top = 4.dp))
    }
}

// 12 segments of 5 dB from -60 dBFS: green up to -20, yellow up to -10, red above.
private const val METER_SEGMENTS = 12
private const val METER_FLOOR_DB = -60f
private const val METER_YELLOW_FROM = 8
private const val METER_RED_FROM = 10
private const val METER_PEAK_HOLD_MS = 1000L
// Flat, each 5 dB block splits into 3 thin ticks (1.5dp tick, 1.5dp gap); the colour zones keep their place.
private const val FLAT_METER_TICKS_PER_SEGMENT = 3

/** Slim stereo L/R level meter with a target mark at -20 dB and a short peak hold. */
private class MeterReading(val decibels: Float, val litSegments: Int, val peakSegments: Int)

/** dBFS, lit segments and the 1 s peak hold for a level; shared by the vertical and horizontal meters. */
@Composable
private fun rememberMeterReading(level: Float, segments: Int): MeterReading {
    // shortcut: CameraX reports one combined mic level, so L and R show the same value;
    // read raw PCM per channel once the live ingest pipeline exists.
    val decibels = if (level > 0f) (20f * log10(level)).coerceIn(METER_FLOOR_DB, 0f) else METER_FLOOR_DB
    val litSegments = ((decibels - METER_FLOOR_DB) / -METER_FLOOR_DB * segments).roundToInt()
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

private fun meterZoneColor(index: Int, segments: Int) = when {
    index >= METER_RED_FROM * segments / METER_SEGMENTS -> ErrorRed
    index >= METER_YELLOW_FROM * segments / METER_SEGMENTS -> WarningAmber
    else -> SuccessGreen
}

@Composable
private fun StereoAudioMeter(level: Float, modifier: Modifier = Modifier, isHorizontal: Boolean = false) {
    val segments = if (isHorizontal) METER_SEGMENTS * FLAT_METER_TICKS_PER_SEGMENT else METER_SEGMENTS
    val reading = rememberMeterReading(level, segments)
    val decibels = reading.decibels
    val litSegments = reading.litSegments
    val peakSegments = reading.peakSegments

    // Upright on the portrait left edge, lying flat in the landscape bottom strip (L above R), as tall as the network card.
    val bars = @Composable {
        Canvas(if (isHorizontal) Modifier.width(FLAT_METER_WIDTH).height(FLAT_METER_HEIGHT) else Modifier.width(22.dp).height(64.dp)) {
            val gap = 1.5.dp.toPx()
            val barThickness = (if (isHorizontal) 5.dp else 7.dp).toPx()
            val barLength = if (isHorizontal) size.width else size.height
            val barsSpan = if (isHorizontal) size.height else size.width
            val segmentLength = (barLength - gap * (segments - 1)) / segments
            // Upright bars fill from the bottom up, flat bars from left to right.
            fun along(distance: Float, length: Float) = if (isHorizontal) distance else size.height - distance - length
            listOf(0f, barsSpan - barThickness).forEach { across ->
                for (index in 0 until segments) {
                    val zoneColor = meterZoneColor(index, segments)
                    val isLit = index < litSegments || index == peakSegments - 1
                    val position = along(index * (segmentLength + gap), segmentLength)
                    drawRect(
                        color = if (isLit) zoneColor else zoneColor.copy(alpha = 0.18f),
                        topLeft = if (isHorizontal) Offset(position, across) else Offset(across, position),
                        size = if (isHorizontal) Size(segmentLength, barThickness) else Size(barThickness, segmentLength)
                    )
                }
            }
            // Target level mark between the two bars, where yellow starts.
            val target = along(METER_YELLOW_FROM * segments / METER_SEGMENTS * (segmentLength + gap) - gap / 2, 0f)
            val markFrom = barThickness + 2.dp.toPx()
            val markTo = barsSpan - barThickness - 2.dp.toPx()
            drawLine(
                color = Color.White.copy(alpha = 0.7f),
                start = if (isHorizontal) Offset(target, markFrom) else Offset(markFrom, target),
                end = if (isHorizontal) Offset(target, markTo) else Offset(markTo, target),
                strokeWidth = 1.5.dp.toPx()
            )
        }
    }
    val label = @Composable { channel: String ->
        Text(
            channel,
            // Flat, each letter centres on its own half of the bars; the font's empty padding may spill over.
            modifier = if (isHorizontal) Modifier.height(FLAT_METER_HEIGHT / 2).wrapContentHeight(unbounded = true) else Modifier,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = if (isHorizontal) 8.sp else 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
    // Flat, it takes the network card's shape and padding so the two read as one strip.
    val meterModifier = modifier
        .clip(RoundedCornerShape(if (isHorizontal) 20.dp else 10.dp))
        .background(OverlayColor)
        .padding(horizontal = if (isHorizontal) 10.dp else 6.dp, vertical = if (isHorizontal) 5.dp else 6.dp)
        .semantics { contentDescription = "Audio level ${decibels.roundToInt()} dB" }

    if (isHorizontal) {
        Row(modifier = meterModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column { label("L"); label("R") }
            bars()
        }
    } else {
        Column(modifier = meterModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            bars()
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { label("L"); label("R") }
        }
    }
}

/** Thumbnail of the newest recording; opens the Recordings screen. */
@Composable
private fun LastRecordingButton(latest: RecordingItem?, onClick: () -> Unit, isEnabled: Boolean) {
    val thumbnail by produceState<ImageBitmap?>(null, latest?.file) {
        value = latest?.file?.let { file -> withContext(Dispatchers.IO) { loadFirstFrame(file) } }
    }
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(SHUTTER_SIDE_SIZE)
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

@Composable
private fun AdjustPanel(
    state: StreamerUiState,
    tool: StreamerTool,
    exposureRange: IntRange,
    onUpdate: ((StreamerUiState) -> StreamerUiState) -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OverlayColor)
            .horizontalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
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
                    colors = SliderDefaults.colors(thumbColor = CameraYellow, activeTrackColor = CameraYellow),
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
                        .background(if (isSelected) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
                        .clickable(role = Role.RadioButton) { onUpdate { it.copy(whiteBalance = option) } }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(option.label, color = if (isSelected) CameraYellow else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            // Zoom has its own control (ZoomControl).
            StreamerTool.ZOOM -> Unit
        }
        OverlayIconButton(Icons.Filled.Close, "Close ${if (tool == StreamerTool.EXPOSURE) "exposure" else "white balance"}", onClose, isPlain = true)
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
                Icon(icon, contentDescription = null, tint = if (link.isActive) SuccessGreen else ErrorRed, modifier = Modifier.size(14.dp))
                Text(text, color = Color.White, fontSize = 11.sp)
            }
        }
        Text("Mbps", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
    }
    val pillModifier = modifier
        .clip(RoundedCornerShape(if (isVertical) 12.dp else 20.dp))
        .background(OverlayColor)
        .padding(horizontal = 10.dp, vertical = if (isVertical) 8.dp else 5.dp)
    if (isVertical) {
        Column(modifier = pillModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) { items() }
    } else {
        Row(modifier = pillModifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { items() }
    }
}

/**
 * A round overlay button that takes taps across at least a 48dp target. [isPlain] drops the dark circle, for
 * buttons on the top scrim or inside a panel. [isActive] fills the circle with [activeColor].
 */
@Composable
internal fun OverlayIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isEnabled: Boolean = true,
    activeColor: Color = InfoBlue,
    activeIconTint: Color = Color.White,
    isPlain: Boolean = false,
    circleSize: Dp = OVERLAY_CIRCLE_SIZE,
    iconSize: Dp = 20.dp
) {
    Box(
        modifier = modifier
            .size(maxOf(OVERLAY_TOUCH_SIZE, circleSize))
            .clip(CircleShape)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(
                    when {
                        isActive -> activeColor.copy(alpha = 0.85f)
                        isPlain -> Color.Transparent
                        else -> OverlayColor
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = (if (isActive) activeIconTint else Color.White).copy(alpha = if (isEnabled) 1f else 0.4f),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
