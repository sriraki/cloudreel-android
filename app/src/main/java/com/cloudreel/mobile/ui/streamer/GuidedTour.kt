package com.cloudreel.mobile.ui.streamer

import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.QrCode2
import com.cloudreel.mobile.ui.teleprompter.TeleprompterIcon
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicExternalOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** The tour's stops, in the order they're shown. A stop is skipped when its control isn't on screen. */
enum class TourStep(val title: String, val body: String, val icon: ImageVector) {
    STATUS("Status", "Shows READY in a box while you set up. Once you go live or record it becomes a LIVE or REC badge with a timer.", Icons.Filled.Info),
    HELP("Help", "Tap ? anytime to see this tour again.", Icons.AutoMirrored.Filled.HelpOutline),
    MEETING_AUDIO("Meeting audio", "The people icon turns green once you're live, so the host and anchors can see and hear you. Tap the headphones to turn the meeting sound off or on. Wear headphones so the meeting isn't heard on air.", Icons.Filled.Groups),
    QUALITY("Quality", "Pick the video quality: 720p or 1080p, at 30 or 60 frames a second. All stream settings has the delay, codec and more.", Icons.Filled.Hd),
    CAMERA("Camera", "Choose the lens. Auto lets zoom switch lenses, wide and ultra wide hold one lens, and Front turns the camera to you.", Icons.Filled.PhotoCamera),
    MICROPHONE("Microphone", "Choose which microphone to use, such as a wired or Bluetooth headset when one is connected.", Icons.Filled.MicExternalOn),
    LEVEL_METER("Sound level", "Your microphone level for left and right. Keep it in the green and yellow; red means it's too loud.", Icons.Filled.GraphicEq),
    SCRIPT("Teleprompter", "Read a script while you talk. It scrolls at the top, near the lens, and starts when you go live.", TeleprompterIcon),
    RELAY("Add phones", "Other phones can add their mobile data to your broadcast with your relay code. Tap it to show the QR code they scan.", Icons.Filled.QrCode2),
    SETTINGS("Settings", "Metadata, return audio, network and recording options.", Icons.Filled.Settings),
    MORE("More controls", "Flash, focus, exposure, white balance and the grid.", Icons.Filled.GridView),
    NETWORK("Connections", "Each connection and its speed in Mbps. A connection that's off shows in red.", Icons.Filled.Wifi),
    MIC_MUTE("Mute", "Mutes your microphone. The button turns red while you're muted.", Icons.Filled.Mic),
    ZOOM("Zoom", "Tap a stop to zoom, or drag along it for a finer zoom. You can also pinch the picture.", Icons.Filled.ZoomIn),
    RECORDINGS("Recordings", "Your recordings. Upload them to your media library from here.", Icons.Filled.VideoLibrary),
    RECORD("Go live", "Go live, or record in Store mode. Tap again to stop; you're asked before a live stream ends.", Icons.Filled.FiberManualRecord),

    // Meeting screen (Join meeting and Start as Host). The host's tour adds the people, waiting and sharing stops.
    MEETING_TIME("Call time", "How long you've been in the meeting.", Icons.Filled.Schedule),
    MEETING_HELP("Help", "Tap ? anytime to see this tour again.", Icons.AutoMirrored.Filled.HelpOutline),
    MEETING_SCRIPT("Teleprompter", "Read your script while you talk. It scrolls at the top, near the lens. Tap the text to start or pause it.", TeleprompterIcon),
    MEETING_FLIP("Switch camera", "Switch between your front and back camera.", Icons.Filled.Cached),
    MEETING_PEOPLE("People", "Everyone in the meeting with you.", Icons.Filled.Group),
    MEETING_PEOPLE_HOST("People", "Everyone in the meeting. Tap someone to mute them or remove them, or add more people from here.", Icons.Filled.Group),
    MEETING_WAITING("Waiting room", "People asking to join show here. Let them in or turn them away.", Icons.Filled.HourglassTop),
    MEETING_INVITE("Invite people", "Send people an invite link. They wait until you let them in.", Icons.Filled.PersonAdd),
    MEETING_CAMERA("Camera", "Turn your video off or on. While it's off, others see your initials.", Icons.Filled.Videocam),
    MEETING_MIC("Mic", "Mute or unmute your microphone.", Icons.Filled.Mic),
    MEETING_SHARE("Share screen", "Show your phone's screen to everyone in the meeting.", Icons.AutoMirrored.Filled.ScreenShare),
    MEETING_RECORD("Record", "Saves your own camera and mic on this phone, not the whole meeting.", Icons.Filled.FiberManualRecord),
    MEETING_LEAVE("Leave", "Leave the meeting. You're asked before you go.", Icons.Filled.CallEnd)
}

/** Where each tour stop's control sits on screen, and which stop is showing. */
class GuidedTourState {
    internal val targets = mutableStateMapOf<TourStep, Rect>()
    // Fixed when the tour starts, so a control that moves later doesn't renumber the steps.
    internal var steps by mutableStateOf(emptyList<TourStep>())
        private set
    internal var index by mutableIntStateOf(-1)
        private set

    val isRunning: Boolean
        get() = index in steps.indices

    fun start() {
        steps = TourStep.entries.filter { it in targets }
        index = if (steps.isEmpty()) -1 else 0
    }

    internal fun next() {
        index = if (index + 1 < steps.size) index + 1 else -1
    }

    internal fun back() {
        if (index > 0) index -= 1
    }

    internal fun stop() {
        index = -1
    }
}

val LocalGuidedTour = staticCompositionLocalOf<GuidedTourState?> { null }

/** Marks this control as the tour's [step]; it drops out of the tour while it isn't on screen. */
@Composable
fun Modifier.tourTarget(step: TourStep): Modifier {
    val tour = LocalGuidedTour.current ?: return this
    DisposableEffect(tour, step) { onDispose { tour.targets.remove(step) } }
    return onGloballyPositioned { tour.targets[step] = it.boundsInWindow() }
}

/**
 * Dims the camera screen, rings the current stop's control and explains it in a card above or below it.
 * [onFinish] runs when the tour ends, by Done or Skip.
 */
@Composable
fun GuidedTourOverlay(tour: GuidedTourState, onFinish: () -> Unit) {
    if (!tour.isRunning) return
    val step = tour.steps[tour.index]
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    var overlayHeight by remember { mutableIntStateOf(0) }
    var cardHeight by remember { mutableIntStateOf(0) }
    val hole = tour.targets[step]?.translate(-origin)?.inflate(with(density) { 6.dp.toPx() })
    val finish = {
        tour.stop()
        onFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                origin = it.positionInWindow()
                overlayHeight = it.size.height
            }
            // The tour has the screen to itself: taps outside the card do nothing.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.7f))
            if (hole != null) {
                val radius = CornerRadius(minOf(hole.width, hole.height) / 2)
                drawRoundRect(Color.Transparent, hole.topLeft, hole.size, radius, blendMode = BlendMode.Clear)
                drawRoundRect(Color.White.copy(alpha = 0.9f), hole.topLeft, hole.size, radius, style = Stroke(width = 2.dp.toPx()))
            }
        }

        // Below the control when it's in the top half of the screen, above it otherwise.
        val gap = with(density) { 16.dp.roundToPx() }
        val margin = with(density) { 12.dp.roundToPx() }
        val cardTop = when {
            hole == null -> (overlayHeight - cardHeight) / 2
            hole.center.y < overlayHeight / 2 -> hole.bottom.roundToInt() + gap
            else -> hole.top.roundToInt() - gap - cardHeight
        }.coerceIn(margin, maxOf(margin, overlayHeight - cardHeight - margin))

        TourCard(
            step = step,
            position = tour.index + 1,
            count = tour.steps.size,
            onBack = if (tour.index > 0) tour::back else null,
            onNext = { if (tour.index == tour.steps.lastIndex) finish() else tour.next() },
            onSkip = finish,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, cardTop) }
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .onSizeChanged { cardHeight = it.height }
        )
    }
}

@Composable
private fun TourCard(
    step: TourStep,
    position: Int,
    count: Int,
    onBack: (() -> Unit)?,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF15181F))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(20.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Neutral grey, so the tip stays calm and the highlighted control stands out.
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) { Icon(step.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(24.dp)) }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(step.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("$position of $count", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            // Quietest action: Next is white, Back is grey, Skip is plain muted text.
            Text(
                "Skip",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onSkip).padding(12.dp)
            )
        }
        Text(step.body, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 22.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Progress: a long bar for the current step, dots for the rest.
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(count) { index ->
                    val isCurrent = index == position - 1
                    Box(
                        Modifier
                            .height(4.dp)
                            .width(if (isCurrent) 20.dp else 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (index < position) 0.9f else 0.3f))
                    )
                }
            }
            if (onBack != null) {
                TourButton("Back", onBack, isPrimary = false)
                Box(Modifier.width(8.dp))
            }
            TourButton(if (position == count) "Done" else "Next", onNext, isPrimary = true)
        }
    }
}

@Composable
private fun TourButton(label: String, onClick: () -> Unit, isPrimary: Boolean) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(if (isPrimary) Color.White else Color.White.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (isPrimary) Color(0xFF15181F) else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}
