package com.cloudreel.mobile.ui.teleprompter

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive

// Slate-style: tight lines, plain white text over the camera with a soft shadow.
private const val LINE_HEIGHT_FACTOR = 1.25f
private const val COUNTDOWN_FROM = 3
private val PillBackground = Color.Black.copy(alpha = 0.5f)
private val TextShadow = Shadow(Color.Black.copy(alpha = 0.55f), blurRadius = 10f)
// Room under the text for the status pill ("Starts when you go live", "Waiting for your voice").
private val STATUS_ROW_HEIGHT = 30.dp
private val TEXT_SIDE_PADDING = 22.dp

/**
 * Where the script is and whether it moves. Lives as long as the camera screen, so flipping the camera,
 * rotating or opening the drawer keeps the place. The camera screen drives it from going live, pause and stop;
 * the host starts and pauses it by tapping the text.
 */
@Stable
class TeleprompterState {
    val scroll = ScrollState(0)
    var isPlaying by mutableStateOf(false)
        private set
    /** 3, 2, 1 before the scroll starts; null when no countdown is showing. */
    var countdown by mutableStateOf<Int?>(null)
        private set
    var isAtEnd by mutableStateOf(false)
        internal set
    /** The voice check is holding the scroll; the text says so. */
    var isWaitingForVoice by mutableStateOf(false)
        internal set
    internal var resetRequests by mutableIntStateOf(0)
        private set
    internal var handledResets = 0

    /** Starts scrolling, after a 3-2-1 countdown when [withCountdown]. A script read to the end starts over. */
    fun play(withCountdown: Boolean = false) {
        if (isAtEnd) reset()
        if (withCountdown) {
            isPlaying = false
            countdown = COUNTDOWN_FROM
        } else {
            countdown = null
            isPlaying = true
        }
    }

    fun pause() {
        countdown = null
        isPlaying = false
    }

    fun toggle() = if (isPlaying || countdown != null) pause() else play()

    /** Stops and goes back to the first line. */
    fun reset() {
        pause()
        isAtEnd = false
        resetRequests++
    }

    internal fun countdownTick() {
        val current = countdown ?: return
        if (current <= 1) {
            countdown = null
            isPlaying = true
        } else {
            countdown = current - 1
        }
    }
}

/** What the teleprompter drawer can change, saved with the camera settings. */
data class TeleprompterSettings(
    val wpm: Int = DEFAULT_WPM,
    val textSizeSp: Int = DEFAULT_SCRIPT_TEXT_SP,
    val isPauseWhenSilent: Boolean = true
)

/**
 * The script straight over the camera, near the lens, as in a phone teleprompter app: no card, no buttons.
 * [lines] lines show (5 upright, 3 sideways). The reading lines are bright white with small white arrows at
 * both edges; lines already read turn grey above them, the next line is grey below, and the top and bottom
 * fade out. A soft dark fade behind the text keeps it readable on a bright picture ([scrimReachUp]).
 * Tap the text to pause or go on; drag it to skip back or ahead. Speed, size and the voice check are in the
 * teleprompter drawer. Under the text a small pill says what the script is waiting for: [idleHint] before it
 * starts, "Paused" midway, "Waiting for your voice" or "End of script".
 */
@Composable
fun TeleprompterText(
    script: Script,
    state: TeleprompterState,
    settings: TeleprompterSettings,
    lines: Int,
    audioLevel: Float,
    isMicMuted: Boolean,
    idleHint: String,
    modifier: Modifier = Modifier,
    // How far the dark fade reaches above the text: up to the top of the screen on the camera; nothing in a meeting,
    // whose top bar has its own fade and would be dimmed by this one.
    scrimReachUp: Dp = 140.dp
) {
    val density = LocalDensity.current
    val fontSize = settings.textSizeSp.sp
    val lineHeightPx = with(density) { fontSize.toPx() * LINE_HEIGHT_FACTOR }
    val lineHeight = with(density) { lineHeightPx.toDp() }
    val viewportHeight = lineHeight * lines
    // The first reading line: the middle one, so a line or two already read stays in view above it.
    val readingIndex = (lines - 1) / 2
    val readingTop = lineHeight * readingIndex
    // Two bright lines when there's room for them, as in the video; one when the phone is sideways.
    val brightLines = if (lines >= 4) 2 else 1

    val text = remember(script.body) { script.body.trim() }
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val words = remember(text) { countWords(text) }
    val textHeightPx = layout?.size?.height?.toFloat() ?: 0f
    val pixelsPerSecond = scrollPixelsPerSecond(settings.wpm, words, textHeightPx)
    val paragraphTops = remember(layout) {
        val current = layout ?: return@remember emptyList<Int>()
        paragraphStarts(text).filter { it < current.layoutInput.text.length }.map { offset -> current.getLineTop(current.getLineForOffset(offset)).toInt() }
    }
    // Brightness per line, top to bottom: read lines grey and fading upward, the reading lines white, the rest grey.
    val lineAlphas = remember(lines, readingIndex, brightLines) {
        List(lines) { index ->
            when {
                index < readingIndex -> 0.55f - 0.25f * (readingIndex - 1 - index)
                index < readingIndex + brightLines -> 1f
                else -> 0.5f - 0.2f * (index - readingIndex - brightLines)
            }.coerceIn(0.15f, 1f)
        }
    }

    // Only a new reset request scrolls back: coming back from the back camera keeps the place.
    LaunchedEffect(state.resetRequests) {
        if (state.resetRequests != state.handledResets) {
            state.scroll.scrollTo(0)
            state.handledResets = state.resetRequests
        }
    }
    LaunchedEffect(state.countdown) {
        if (state.countdown != null) {
            kotlinx.coroutines.delay(1000)
            state.countdownTick()
        }
    }

    val currentLevel by rememberUpdatedState(audioLevel)
    val isVoiceCheckOn by rememberUpdatedState(settings.isPauseWhenSilent && !isMicMuted)
    val currentSpeed by rememberUpdatedState(pixelsPerSecond)
    val currentParagraphTops by rememberUpdatedState(paragraphTops)
    val currentLineHeight by rememberUpdatedState(lineHeightPx)
    val currentLinesAhead by rememberUpdatedState(lines - readingIndex - 0.5f)
    val isLaidOut by rememberUpdatedState(layout != null)
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) {
            state.isWaitingForVoice = false
            return@LaunchedEffect
        }
        val silence = SilenceDetector()
        var lastFrame = withFrameNanos { it }
        var carry = 0f
        var holdUntilNanos = 0L
        while (isActive) {
            val now = withFrameNanos { it }
            val seconds = (now - lastFrame) / 1_000_000_000f
            lastFrame = now
            // Once the last line is in view, silence means the reader has finished: the scroll goes on and the script ends.
            val isLastLineInView = state.scroll.maxValue - state.scroll.value <= currentLineHeight * currentLinesAhead
            val isSilent = isVoiceCheckOn && silence.isSilent(currentLevel, now / 1_000_000) && !isLastLineInView
            state.isWaitingForVoice = isSilent
            // A finger on the script, a breath at a paragraph, or silence: hold still.
            if (state.scroll.isScrollInProgress || now < holdUntilNanos || isSilent) {
                carry = 0f
                continue
            }
            val before = state.scroll.value
            carry += currentSpeed * seconds
            val step = carry.toInt()
            if (step > 0) {
                state.scroll.dispatchRawDelta(step.toFloat())
                carry -= step
            }
            val after = state.scroll.value
            if (currentParagraphTops.any { it in (before + 1)..after }) holdUntilNanos = now + PARAGRAPH_PAUSE_MS * 1_000_000
            if (isLaidOut && after >= state.scroll.maxValue) {
                state.isAtEnd = true
                state.pause()
            }
        }
    }

    val isRunning = state.isPlaying || state.countdown != null
    Column(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            // The soft dark fade reaches up to the top of the screen and down a little past the text.
            .drawBehind {
                val up = scrimReachUp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.7f),
                        0.75f to Color.Black.copy(alpha = 0.5f),
                        1f to Color.Transparent,
                        startY = -up,
                        endY = size.height + 24.dp.toPx()
                    ),
                    topLeft = Offset(0f, -up),
                    size = Size(size.width, size.height + up + 24.dp.toPx())
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeight)
                .pointerInput(state) { detectTapGestures(onTap = { state.toggle() }) }
                .semantics { contentDescription = if (state.isPlaying) "Script scrolling, tap to pause" else "Script paused, tap to scroll" }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        // Line by line brightness, with short blends between lines and a fade at both ends.
                        val stops = buildList {
                            add(0f to Color.Black.copy(alpha = lineAlphas.first() * 0.4f))
                            lineAlphas.forEachIndexed { index, alpha ->
                                val top = index.toFloat() / lines
                                val bottom = (index + 1).toFloat() / lines
                                val blend = 0.12f / lines
                                add((top + blend) to Color.Black.copy(alpha = alpha))
                                add((bottom - blend) to Color.Black.copy(alpha = alpha))
                            }
                            add(1f to Color.Black.copy(alpha = lineAlphas.last() * 0.4f))
                        }.toTypedArray()
                        drawRect(brush = Brush.verticalGradient(*stops), blendMode = BlendMode.DstIn)
                    }
                    .verticalScroll(state.scroll)
                    .padding(horizontal = TEXT_SIDE_PADDING)
            ) {
                Spacer(Modifier.height(readingTop))
                Text(
                    text,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = fontSize,
                        lineHeight = fontSize * LINE_HEIGHT_FACTOR,
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                        fontWeight = FontWeight.Medium,
                        shadow = TextShadow
                    ),
                    onTextLayout = { layout = it }
                )
                // Room for the last line to reach the reading line.
                Spacer(Modifier.height(viewportHeight - readingTop - lineHeight))
            }
            // Small white arrows at both edges, pointing at the first reading line.
            Canvas(Modifier.fillMaxSize()) {
                val centre = readingTop.toPx() + lineHeightPx / 2
                val arrow = 5.dp.toPx()
                val edge = 6.dp.toPx()
                drawPath(Path().apply { moveTo(edge, centre - arrow); lineTo(edge + arrow * 1.2f, centre); lineTo(edge, centre + arrow); close() }, Color.White)
                drawPath(
                    Path().apply { moveTo(size.width - edge, centre - arrow); lineTo(size.width - edge - arrow * 1.2f, centre); lineTo(size.width - edge, centre + arrow); close() },
                    Color.White
                )
            }
        }
        // What the script is waiting for, in a small pill under it; nothing while it scrolls.
        val status = when {
            state.isAtEnd -> "End of script · tap to start again"
            state.isWaitingForVoice -> "Waiting for your voice"
            isRunning -> null
            state.scroll.value > 0 -> "Paused · tap the script to go on"
            else -> idleHint
        }
        Box(Modifier.fillMaxWidth().height(STATUS_ROW_HEIGHT), contentAlignment = Alignment.Center) {
            if (status != null) {
                Text(
                    status,
                    color = Color.White,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(PillBackground)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** Shown in the script's place on the back camera: the script is for whoever faces the screen. */
@Composable
fun ScriptHiddenNote(modifier: Modifier = Modifier) {
    Text(
        "Script hidden on the back camera",
        color = Color.White,
        fontSize = 12.sp,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PillBackground)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/**
 * Which side the front lens is on in landscape: Android's 90° rotation puts the phone's top edge (and its
 * front camera) on the left, 270° on the right. Kept up to date when the phone is turned over, which doesn't
 * change the screen's configuration.
 */
@Composable
fun rememberIsLensOnLeft(): Boolean {
    val context = LocalContext.current
    var rotation by remember { mutableIntStateOf(currentRotation(context)) }
    DisposableEffect(context) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) { rotation = currentRotation(context) }
        }
        displayManager.registerDisplayListener(listener, null)
        onDispose { displayManager.unregisterDisplayListener(listener) }
    }
    return rotation == Surface.ROTATION_90
}

@Suppress("DEPRECATION") // Context.display needs Android 11; minSdk is 26.
private fun currentRotation(context: Context): Int =
    context.getSystemService(android.view.WindowManager::class.java).defaultDisplay.rotation

/**
 * The 3-2-1 before the script starts, big in the middle of the screen: each number zooms in and fades as the next one
 * comes, inside a ring that empties over its second. Nothing when [count] is null.
 */
@Composable
fun TeleprompterCountdown(count: Int?, label: String, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            (scaleIn(tween(COUNT_IN_MS, easing = FastOutSlowInEasing), initialScale = 1.8f) + fadeIn(tween(COUNT_IN_MS)))
                .togetherWith(scaleOut(tween(COUNT_OUT_MS), targetScale = 0.6f) + fadeOut(tween(COUNT_OUT_MS)))
        },
        contentAlignment = Alignment.Center,
        modifier = modifier,
        label = "countdown"
    ) { value ->
        if (value == null) return@AnimatedContent
        val ring = remember { Animatable(1f) }
        LaunchedEffect(value) {
            ring.snapTo(1f)
            ring.animateTo(0f, tween(durationMillis = 1000, easing = LinearEasing))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, shadow = TextShadow))
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .size(COUNTDOWN_SIZE)
                    .drawBehind {
                        val stroke = 6.dp.toPx()
                        drawCircle(Color.Black.copy(alpha = 0.35f))
                        drawCircle(Color.White.copy(alpha = 0.25f), radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * ring.value,
                            useCenter = false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$value",
                    style = TextStyle(color = Color.White, fontSize = 120.sp, fontWeight = FontWeight.Bold, shadow = TextShadow)
                )
            }
        }
    }
}

private val COUNTDOWN_SIZE = 200.dp
private const val COUNT_IN_MS = 350
private const val COUNT_OUT_MS = 250
