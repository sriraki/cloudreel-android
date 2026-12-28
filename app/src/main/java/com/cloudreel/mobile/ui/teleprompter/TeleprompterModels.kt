package com.cloudreel.mobile.ui.teleprompter

import java.util.Locale

/** A script the teleprompter scrolls. [id] is also its file name in the app's private scripts folder. */
data class Script(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val updatedAtMillis: Long = 0L
) {
    val wordCount: Int
        get() = countWords(body)

    /** The title, or the first words of the script when it has none. */
    val displayTitle: String
        get() = title.ifBlank { body.trim().lineSequence().firstOrNull().orEmpty().take(40).ifBlank { "Untitled script" } }
}

// Reading speeds the teleprompter offers, in words per minute. Newsreaders speak at about 150.
const val MIN_WPM = 60
const val MAX_WPM = 220
const val DEFAULT_WPM = 130
const val WPM_STEP = 10

// Script text sizes, in sp.
const val MIN_SCRIPT_TEXT_SP = 18
const val MAX_SCRIPT_TEXT_SP = 36
const val DEFAULT_SCRIPT_TEXT_SP = 26
const val SCRIPT_TEXT_STEP_SP = 2

// A tablet stands further from the reader and has the room, so its script can go bigger.
const val MAX_SCRIPT_TEXT_TABLET_SP = 72
const val DEFAULT_SCRIPT_TEXT_TABLET_SP = 48
// Sideways a tablet has less height for six lines.
const val DEFAULT_SCRIPT_TEXT_TABLET_SIDEWAYS_SP = 40
private const val TABLET_WIDTH_DP = 600

/** Whether a screen whose shorter side is [smallestWidthDp] counts as a tablet. */
fun isTabletWidth(smallestWidthDp: Int): Boolean = smallestWidthDp >= TABLET_WIDTH_DP

/** The biggest script text for a screen whose shorter side is [smallestWidthDp]. */
fun maxScriptTextSp(smallestWidthDp: Int): Int =
    if (isTabletWidth(smallestWidthDp)) MAX_SCRIPT_TEXT_TABLET_SP else MAX_SCRIPT_TEXT_SP

/** Words as a reader counts them: runs of characters between spaces or line breaks. Works for Hindi, Telugu and other spaced scripts. */
fun countWords(text: String): Int = text.split(WHITESPACE).count { it.isNotEmpty() }

private val WHITESPACE = Regex("\\s+")

/** How long reading [words] takes at [wpm], in whole seconds (rounded up, so a short script never reads "0:00"). */
fun readingSeconds(words: Int, wpm: Int): Int =
    if (words <= 0 || wpm <= 0) 0 else ((words * 60L + wpm - 1) / wpm).toInt()

/** 2:10, or 1:02:10 past an hour. */
fun formatReadingTime(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, rest) else String.format(Locale.US, "%d:%02d", minutes, rest)
}

/** "about 2:10 at 130 wpm", for the editor and the scripts list. */
fun readingEstimate(words: Int, wpm: Int): String = "about ${formatReadingTime(readingSeconds(words, wpm))} at $wpm wpm"

/**
 * When each word of [text] is read. Progress counts in words, from 0 to [wordCount], so it moves at the reading speed in
 * words per minute; a long word takes a bigger share of it than a short one.
 */
class ScriptPace(text: String) {
    /** Where each word is in the text. */
    val words: List<IntRange> = Regex("\\S+").findAll(text).map { it.range }.toList()
    val wordCount: Int get() = words.size
    private val readAt: FloatArray
    /** Progress at the first word of each paragraph but the first: the script takes a short breath there. */
    val paragraphs: List<Float>

    init {
        val weights = words.map { (it.last - it.first + 1).coerceIn(2, 14).toFloat() }
        val average = if (weights.isEmpty()) 1f else weights.sum() / weights.size
        var sum = 0f
        readAt = FloatArray(words.size) { index -> sum += weights[index] / average; sum }
        // Rounding must not leave the last word unread.
        if (readAt.isNotEmpty()) readAt[readAt.lastIndex] = words.size.toFloat()
        paragraphs = (1 until words.size)
            .filter { text.substring(words[it - 1].last + 1, words[it].first).contains('\n') }
            .map { startOf(it) }
    }

    /** Progress when word [index] starts. */
    fun startOf(index: Int): Float = if (index == 0) 0f else readAt[index - 1]

    /** How many words have been read to their end. */
    fun wordsRead(progress: Float): Int {
        val found = readAt.binarySearch(progress)
        return if (found >= 0) found + 1 else -(found + 1)
    }
}

/**
 * How far down the text the reader is at any progress, and back. Moves evenly through the words of a line, from half a
 * line above it to half a line below, so the line being read stays around the reading line.
 * [lineStarts] is the progress at each line's first word and [lineTops] where that line is.
 */
class ScriptPath(private val lineStarts: List<Float>, private val lineTops: List<Float>, wordCount: Int) {
    private val progress = lineStarts + wordCount.toFloat()
    private val depth = lineTops.indices.map { if (it == 0) 0f else (lineTops[it - 1] + lineTops[it]) / 2 } + (lineTops.lastOrNull() ?: 0f)

    val lastLineTop: Float get() = depth.last()
    fun isOnLastLine(at: Float): Boolean = lineStarts.isEmpty() || at >= lineStarts.last()
    fun depthAt(at: Float): Float = interpolate(progress, depth, at)
    fun progressAt(depthPx: Float): Float = interpolate(depth, progress, depthPx)

    private fun interpolate(from: List<Float>, to: List<Float>, value: Float): Float {
        if (value <= from.first()) return to.first()
        val next = from.indexOfFirst { it >= value }
        if (next < 0) return to.last()
        val span = from[next] - from[next - 1]
        return if (span <= 0f) to[next] else to[next - 1] + (to[next] - to[next - 1]) * ((value - from[next - 1]) / span)
    }
}

/**
 * Pause-when-silent: the scroll holds once the mic has stayed under [threshold] for [holdAfterMillis],
 * and moves again as soon as the speaker's voice is back. Uses the level the camera screen already reads,
 * so no second microphone reader and no speech recognition.
 */
class SilenceDetector(
    private val threshold: Float = SILENCE_LEVEL,
    private val holdAfterMillis: Long = SILENCE_HOLD_MS
) {
    private var lastVoiceAtMillis: Long? = null

    /** True while the speaker has been quiet long enough to hold the scroll. */
    fun isSilent(level: Float, nowMillis: Long): Boolean {
        val lastVoice = lastVoiceAtMillis
        if (level >= threshold || lastVoice == null) {
            lastVoiceAtMillis = nowMillis
            return false
        }
        return nowMillis - lastVoice >= holdAfterMillis
    }

    /** Start counting again, as if the speaker had just spoken (on play or resume). */
    fun reset() {
        lastVoiceAtMillis = null
    }
}

// About -30 dBFS: quieter than normal speech at arm's length, louder than a quiet room.
const val SILENCE_LEVEL = 0.03f
const val SILENCE_HOLD_MS = 1200L
// The short breath the scroll takes at each new paragraph.
const val PARAGRAPH_PAUSE_MS = 700L

/** An edge of the screen as it's held now. */
enum class ScreenEdge { TOP, LEFT, RIGHT }

/** A place at the screen's edge: [along] runs from 0 to 1, left to right on the top edge and down the sides. */
data class LensSpot(val edge: ScreenEdge, val along: Float) {
    val isAtSide: Boolean get() = edge != ScreenEdge.TOP
    val isAtCorner: Boolean get() = edge == ScreenEdge.TOP && along !in 0.35f..0.65f
}

/**
 * The spot of a camera hole or notch centred at [x], [y] on a screen of [width] by [height]. A camera at the bottom edge
 * (the device upside down) counts as the top: the shutter is at the bottom.
 */
fun lensSpot(x: Float, y: Float, width: Float, height: Float): LensSpot {
    val toLeft = x
    val toRight = width - x
    val toTop = minOf(y, height - y)
    return when {
        toTop <= toLeft && toTop <= toRight -> LensSpot(ScreenEdge.TOP, (x / width).coerceIn(0f, 1f))
        toLeft <= toRight -> LensSpot(ScreenEdge.LEFT, (y / height).coerceIn(0f, 1f))
        else -> LensSpot(ScreenEdge.RIGHT, (y / height).coerceIn(0f, 1f))
    }
}

/** Where the reader puts the script when the device can't tell where its front camera is. */
enum class ScriptPlace(val label: String, val spot: LensSpot) {
    TOP_LEFT("Top left", LensSpot(ScreenEdge.TOP, 0f)),
    TOP("Top centre", LensSpot(ScreenEdge.TOP, 0.5f)),
    TOP_RIGHT("Top right", LensSpot(ScreenEdge.TOP, 1f)),
    LEFT("Left side", LensSpot(ScreenEdge.LEFT, 0.5f)),
    RIGHT("Right side", LensSpot(ScreenEdge.RIGHT, 0.5f));

    /** The same place once a device held sideways is turned over: its camera is on the other side then. */
    fun turnedOver(): ScriptPlace = when (this) {
        TOP_LEFT -> TOP_RIGHT
        TOP -> TOP
        TOP_RIGHT -> TOP_LEFT
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}
