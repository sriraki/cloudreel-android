package com.cloudreel.mobile.ui.teleprompter

import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive

// Slate-style: tight lines, plain white text over the camera with a soft shadow.
private const val LINE_HEIGHT_FACTOR = 1.25f
// Telugu, Hindi and other scripts hang marks far below the line: room for them under the last line, as a part of a line.
private const val HANGING_MARKS_FACTOR = 0.3f
private const val COUNTDOWN_FROM = 3
// Words already read: light enough for a dark picture, and clearly not white.
private val ReadWord = Color(0xFF7CC4FF)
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
    /** How far the script is read, in words ([ScriptPace]). The scroll follows it, also when the text is laid out anew. */
    var progress by mutableFloatStateOf(0f)
        internal set
    var isPlaying by mutableStateOf(false)
        private set
    /** 3, 2, 1 before the scroll starts; null when no countdown is showing. */
    var countdown by mutableStateOf<Int?>(null)
        private set
    var isAtEnd by mutableStateOf(false)
        internal set
    /** Read to the end, then dragged back: a tap goes on from there instead of starting over. */
    var isMovedBack by mutableStateOf(false)
        internal set
    /** The voice check is holding the scroll; the text says so. */
    var isWaitingForVoice by mutableStateOf(false)
        internal set
    internal var resetRequests by mutableIntStateOf(0)
        private set

    /** Starts scrolling, after a 3-2-1 countdown when [withCountdown]. A script read to the end starts over. */
    fun play(withCountdown: Boolean = false) {
        if (isAtEnd && !isMovedBack) reset()
        isAtEnd = false
        isMovedBack = false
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
        isMovedBack = false
        progress = 0f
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
    val isPauseWhenSilent: Boolean = true,
    // A tablet's own text sizes, upright and sideways.
    val tabletTextSp: Int = DEFAULT_SCRIPT_TEXT_TABLET_SP,
    val tabletSidewaysTextSp: Int = DEFAULT_SCRIPT_TEXT_TABLET_SIDEWAYS_SP,
    // Where the script goes when the device can't tell where its front camera is; null until chosen. The sideways one is
    // for a device turned to the left (ROTATION_90).
    val uprightPlace: ScriptPlace? = null,
    val sidewaysPlace: ScriptPlace? = null
) {
    fun textSp(isTablet: Boolean, isSideways: Boolean): Int = when {
        !isTablet -> textSizeSp
        isSideways -> tabletSidewaysTextSp
        else -> tabletTextSp
    }

    fun withTextSp(size: Int, isTablet: Boolean, isSideways: Boolean): TeleprompterSettings = when {
        !isTablet -> copy(textSizeSp = size)
        isSideways -> copy(tabletSidewaysTextSp = size)
        else -> copy(tabletTextSp = size)
    }
}

/**
 * The script straight over the camera, near the lens, as in a phone teleprompter app: no card, no buttons.
 * [lines] centred lines show. Words turn light blue as they're read, at the reading speed; the rest stay white. The first
 * lines are read from the top down, then the text scrolls and the line being read stays at the same height, between small
 * white arrows. A soft dark fade behind the text keeps it readable on a bright picture ([scrimReachUp]).
 * Tap the text to pause or go on; drag it to skip back or ahead. Speed, size and the voice check are in the
 * teleprompter drawer. Under the text a small pill says what the script is waiting for: [idleHint] before it
 * starts, "Paused" midway, "Waiting for your voice" or "End of script".
 */
@Composable
fun TeleprompterText(
    script: Script,
    state: TeleprompterState,
    settings: TeleprompterSettings,
    textSizeSp: Int,
    lines: Int,
    audioLevel: Float,
    isMicMuted: Boolean,
    idleHint: String,
    modifier: Modifier = Modifier,
    // How far the dark fade reaches above the text: up to the top of the screen on the camera; nothing in a meeting,
    // whose top bar has its own fade and would be dimmed by this one.
    scrimReachUp: Dp = 140.dp,
    // The edge of the screen the lens is on. Beside a lens at the left or right, the fade starts at that edge and softens
    // out on the other three sides, to keep off the person. Under a lens at the top it runs the whole width of the screen.
    lensEdge: ScreenEdge = ScreenEdge.TOP
) {
    val density = LocalDensity.current
    val fontSize = textSizeSp.sp
    val lineHeightPx = with(density) { fontSize.toPx() * LINE_HEIGHT_FACTOR }
    val lineHeight = with(density) { lineHeightPx.toDp() }
    val viewportHeight = lineHeight * (lines + HANGING_MARKS_FACTOR)
    val readingIndex = readingIndex(lines)
    // How far down the reader gets before the text starts to scroll.
    val readingTopPx = lineHeightPx * readingIndex
    val isBesideLens = lensEdge != ScreenEdge.TOP

    val text = remember(script.body) { script.body.trim() }
    val pace = remember(text) { ScriptPace(text) }
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val path = remember(layout, pace) {
        val current = layout ?: return@remember null
        val starts = mutableListOf<Float>()
        val tops = mutableListOf<Float>()
        var lastLine = -1
        pace.words.forEachIndexed { index, word ->
            val line = current.getLineForOffset(word.first)
            if (line != lastLine) {
                starts += pace.startOf(index)
                tops += current.getLineTop(line)
                lastLine = line
            }
        }
        ScriptPath(starts, tops, pace.wordCount)
    }
    // Lines clear once they're read and on their way out at the top, and the last ones on their way in.
    val lineAlphas = remember(lines, readingIndex) {
        List(lines) { index ->
            when {
                index < readingIndex -> 0.85f - 0.35f * (readingIndex - 1 - index)
                index <= readingIndex + 1 -> 1f
                else -> 1f - 0.45f * (index - readingIndex - 1) / (lines - readingIndex - 2).coerceAtLeast(1)
            }.coerceIn(0.4f, 1f)
        }
    }

    fun scrollToProgress(to: ScriptPath) {
        val target = (to.depthAt(state.progress) - readingTopPx).coerceAtLeast(0f).toInt()
        state.scroll.dispatchRawDelta((target - state.scroll.value).toFloat())
    }
    // Back to the top on reset, and to the same word when the text is laid out anew: another size, or the device turned.
    LaunchedEffect(path, state.resetRequests) { path?.let { scrollToProgress(it) } }
    // Dragging the text moves the place in it.
    LaunchedEffect(path) {
        val current = path ?: return@LaunchedEffect
        snapshotFlow { if (state.scroll.isScrollInProgress) state.scroll.value else null }.collect { scrolled ->
            if (scrolled != null) {
                state.progress = if (scrolled == 0) 0f else current.progressAt(scrolled + readingTopPx)
                state.isMovedBack = state.isAtEnd && state.progress < pace.wordCount
            }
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
    val currentWpm by rememberUpdatedState(settings.wpm)
    LaunchedEffect(state.isPlaying, path) {
        if (!state.isPlaying || path == null) {
            state.isWaitingForVoice = false
            return@LaunchedEffect
        }
        val silence = SilenceDetector()
        var lastFrame = withFrameNanos { it }
        var holdUntilNanos = 0L
        while (isActive) {
            val now = withFrameNanos { it }
            val seconds = (now - lastFrame) / 1_000_000_000f
            lastFrame = now
            val before = state.progress
            // Once the last line is in view, silence doesn't hold the script: the reader may be ahead of it. On the last
            // line it means the reader has finished.
            val isLastLineInView = path.lastLineTop - path.depthAt(before) <= lineHeightPx * (lines - readingIndex - 1)
            val isQuiet = isVoiceCheckOn && silence.isSilent(currentLevel, now / 1_000_000)
            state.isWaitingForVoice = isQuiet && !isLastLineInView
            // A finger on the script, a breath at a paragraph, or silence: hold still.
            if (state.scroll.isScrollInProgress || now < holdUntilNanos || state.isWaitingForVoice) continue
            val isDone = isQuiet && path.isOnLastLine(before)
            val after = if (isDone) pace.wordCount.toFloat() else (before + currentWpm / 60f * seconds).coerceAtMost(pace.wordCount.toFloat())
            state.progress = after
            scrollToProgress(path)
            if (pace.paragraphs.any { it > before && it <= after }) holdUntilNanos = now + PARAGRAPH_PAUSE_MS * 1_000_000
            if (after >= pace.wordCount) {
                state.isAtEnd = true
                state.pause()
            }
        }
    }

    val isRunning = state.isPlaying || state.countdown != null
    // Where the text sits in the space it's placed in, so the fade can reach past it to both edges.
    var leftInParent by remember { mutableFloatStateOf(0f) }
    var parentWidth by remember { mutableFloatStateOf(0f) }
    // Under the lens, lines stay short enough to read without moving the eyes much, and grow with the text on a tablet.
    val maxTextWidth = if (isBesideLens) Dp.Unspecified else with(density) { maxOf(480.dp, fontSize.toDp() * 14) }
    Column(
        modifier = modifier
            .widthIn(max = maxTextWidth)
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                val parent = coordinates.parentLayoutCoordinates ?: return@onGloballyPositioned
                leftInParent = parent.localPositionOf(coordinates, Offset.Zero).x
                parentWidth = parent.size.width.toFloat()
            }
            // Under the lens, the soft dark fade reaches up to the top of the screen and down a little past the text.
            .drawBehind {
                if (isBesideLens) {
                    // One soft oval spreading from the lens, so it has no corners or edges on a bright wall.
                    val isLeft = lensEdge == ScreenEdge.LEFT
                    val lens = Offset(if (isLeft) -leftInParent else maxOf(size.width, parentWidth - leftInParent), size.height / 2)
                    val reach = (if (isLeft) size.width - lens.x else lens.x) + 180.dp.toPx()
                    val halfHeight = size.height / 2 + 150.dp.toPx()
                    val fade = Brush.radialGradient(
                        0f to Color.Black.copy(alpha = 0.62f),
                        0.4f to Color.Black.copy(alpha = 0.56f),
                        0.65f to Color.Black.copy(alpha = 0.38f),
                        0.85f to Color.Black.copy(alpha = 0.12f),
                        1f to Color.Transparent,
                        center = lens,
                        radius = reach
                    )
                    scale(scaleX = 1f, scaleY = halfHeight / reach, pivot = lens) { drawCircle(fade, reach, lens) }
                } else {
                    val left = -leftInParent
                    val right = maxOf(size.width, parentWidth - leftInParent)
                    val area = Rect(left, -scrimReachUp.toPx(), right, size.height + 24.dp.toPx())
                    val fade = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.7f),
                        0.75f to Color.Black.copy(alpha = 0.5f),
                        1f to Color.Transparent,
                        startY = area.top,
                        endY = area.bottom
                    )
                    drawRect(fade, area.topLeft, area.size)
                }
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
                        // Line by line brightness, with short blends between lines. The top fades only once lines leave there.
                        val leaving = (state.scroll.value / lineHeightPx).coerceIn(0f, 1f)
                        fun shown(index: Int) = lineAlphas[index].let { if (index < readingIndex) 1f - (1f - it) * leaving else it }
                        val shownLines = lines + HANGING_MARKS_FACTOR
                        val stops = buildList {
                            add(0f to Color.Black.copy(alpha = shown(0) * (1f - 0.7f * leaving)))
                            lineAlphas.indices.forEach { index ->
                                val alpha = shown(index)
                                val top = index / shownLines
                                val bottom = (index + 1) / shownLines
                                val blend = 0.12f / shownLines
                                add((top + blend) to Color.Black.copy(alpha = alpha))
                                add((bottom - blend) to Color.Black.copy(alpha = alpha))
                            }
                            // The marks under the last line stay as clear as the line; the tops of the next one fade away.
                            add((lines + HANGING_MARKS_FACTOR * 0.4f) / shownLines to Color.Black.copy(alpha = lineAlphas.last()))
                            add(1f to Color.Transparent)
                        }.toTypedArray()
                        drawRect(brush = Brush.verticalGradient(*stops), blendMode = BlendMode.DstIn)
                    }
                    .verticalScroll(state.scroll)
                    .padding(horizontal = TEXT_SIDE_PADDING)
            ) {
                Text(
                    text,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = fontSize,
                        lineHeight = fontSize * LINE_HEIGHT_FACTOR,
                        textAlign = TextAlign.Center,
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                        fontWeight = FontWeight.Medium,
                        shadow = TextShadow
                    ),
                    onTextLayout = { layout = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            drawContent()
                            val current = layout ?: return@drawWithContent
                            val last = pace.words.getOrNull(pace.wordsRead(state.progress) - 1) ?: return@drawWithContent
                            // Colours white text already drawn and leaves its shadow dark.
                            val line = current.getLineForOffset(last.first)
                            val top = current.getLineTop(line)
                            // A word broken over two lines, or marks without a width of their own: the furthest point counts.
                            val right = last.filter { current.getLineForOffset(it) == line }.maxOf { current.getBoundingBox(it).right }
                            drawRect(ReadWord, Offset.Zero, Size(size.width, top), blendMode = BlendMode.Modulate)
                            drawRect(ReadWord, Offset(0f, top), Size(right, current.getLineBottom(line) - top), blendMode = BlendMode.Modulate)
                        }
                )
                // Room for the last line to reach the reading line.
                Spacer(Modifier.height((viewportHeight - lineHeight * (readingIndex + 1)).coerceAtLeast(0.dp)))
            }
            // Small white arrows at both edges, pointing at the line being read.
            Canvas(Modifier.fillMaxSize()) {
                val centre = minOf(path?.depthAt(state.progress) ?: 0f, readingTopPx) + lineHeightPx / 2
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
            state.isAtEnd && !state.isMovedBack -> "End of script · tap to start again"
            state.isWaitingForVoice -> "Waiting for your voice"
            isRunning -> null
            state.progress > 0f -> "Paused · tap the script to go on"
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

/** The line that stays in place while the text scrolls: two read lines above it of six, one of four. */
private fun readingIndex(lines: Int): Int = (lines - 1) / 2

/** How far under the top of a script of [lines] lines the line being read is. */
@Composable
fun readingLineCentre(textSizeSp: Int, lines: Int): Dp =
    with(LocalDensity.current) { (textSizeSp.sp * LINE_HEIGHT_FACTOR).toDp() } * (readingIndex(lines) + 0.5f)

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

/** The front camera as the device is held now: [cutout] is its spot when Android tells, and [isTurnedOver] sideways to the right. */
data class FrontCamera(val cutout: LensSpot?, val isTurnedOver: Boolean) {
    /** Where the script goes: next to the camera when that's known, else the reader's own choice. */
    fun scriptSpot(settings: TeleprompterSettings, isTablet: Boolean, isSideways: Boolean): LensSpot =
        cutout ?: place(settings, isTablet, isSideways).spot

    /** The chosen place. Until then the top centre; beside a phone's camera when it is sideways. */
    fun place(settings: TeleprompterSettings, isTablet: Boolean, isSideways: Boolean): ScriptPlace {
        if (!isSideways) return settings.uprightPlace ?: ScriptPlace.TOP
        val place = settings.sidewaysPlace ?: if (isTablet) ScriptPlace.TOP else ScriptPlace.LEFT
        return if (isTurnedOver) place.turnedOver() else place
    }

    fun withPlace(settings: TeleprompterSettings, place: ScriptPlace, isSideways: Boolean): TeleprompterSettings = when {
        !isSideways -> settings.copy(uprightPlace = place)
        isTurnedOver -> settings.copy(sidewaysPlace = place.turnedOver())
        else -> settings.copy(sidewaysPlace = place)
    }
}

/**
 * Finds the front camera. Android only tells where it is when it is a hole or notch in the screen; for a camera in the
 * border there is nothing to ask. Kept up to date when the device is turned over, which doesn't change its configuration.
 */
@Composable
fun rememberFrontCamera(): FrontCamera {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    var changes by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) { changes++ }
        }
        displayManager.registerDisplayListener(listener, null)
        onDispose { displayManager.unregisterDisplayListener(listener) }
    }
    return remember(changes, configuration, view) { findFrontCamera(context, view) }
}

@Suppress("DEPRECATION") // Context.display and window metrics need Android 11; minSdk is 26.
private fun findFrontCamera(context: Context, view: View): FrontCamera {
    val display = context.getSystemService(WindowManager::class.java).defaultDisplay
    val screen = Point().also { display.getRealSize(it) }
    val cutout = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> display.cutout
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> view.rootWindowInsets?.displayCutout
        else -> null
    }
    val hole = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) cutout?.boundingRects?.firstOrNull { !it.isEmpty } else null
    return FrontCamera(
        cutout = hole?.let { lensSpot(it.exactCenterX(), it.exactCenterY(), screen.x.toFloat(), screen.y.toFloat()) },
        isTurnedOver = display.rotation == Surface.ROTATION_270
    )
}

/**
 * Puts the script next to the front camera at [spot], inside the free room given by the other parameters: under a camera
 * at the top and centred on it as far as the screen allows, or beside one at a side with the line being read
 * ([readingCentre] under the script's top) level with it.
 */
fun Modifier.placeAtLens(spot: LensSpot, readingCentre: Dp, left: () -> Dp, right: () -> Dp, top: () -> Dp, bottom: Dp): Modifier =
    layout { measurable, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val from = left().roundToPx()
        val to = width - right().roundToPx()
        val share = when {
            // Upright there's less width beside the camera to keep lines readable.
            spot.isAtSide -> if (width > height) 0.4f else 0.55f
            // Narrower, so there is room to move towards the corner.
            spot.isAtCorner -> 0.75f
            else -> 1f
        }
        val script = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = minOf((width * share).toInt(), to - from).coerceAtLeast(0)))
        val x = when (spot.edge) {
            ScreenEdge.LEFT -> from
            ScreenEdge.RIGHT -> to - script.width
            ScreenEdge.TOP -> ((width * spot.along).toInt() - script.width / 2).coerceIn(from, maxOf(from, to - script.width))
        }
        val highest = top().roundToPx()
        val y = if (spot.isAtSide) {
            ((height * spot.along).toInt() - readingCentre.roundToPx())
                .coerceIn(highest, maxOf(highest, height - bottom.roundToPx() - script.height))
        } else {
            highest
        }
        layout(width, height) { script.place(x, y) }
    }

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
                // Each number starts bigger than its place, so it must be free to draw outside it.
                .using(SizeTransform(clip = false))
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
