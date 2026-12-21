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
 * How fast the script moves so [words] laid out over [textHeightPx] pass the reading line at [wpm].
 * Words are spread evenly over the text's height, which holds well for prose.
 */
fun scrollPixelsPerSecond(wpm: Int, words: Int, textHeightPx: Float): Float =
    if (words <= 0 || textHeightPx <= 0f) 0f else wpm / 60f * (textHeightPx / words)

/** Where each paragraph after the first starts, as character offsets: the scroll holds briefly at each one. */
fun paragraphStarts(text: String): List<Int> {
    val starts = mutableListOf<Int>()
    var index = text.indexOf('\n')
    while (index >= 0) {
        // The paragraph starts at the first non-blank character after one or more line breaks.
        var start = index
        while (start < text.length && text[start].isWhitespace()) start++
        if (start < text.length && starts.lastOrNull() != start) starts += start
        index = text.indexOf('\n', start)
    }
    return starts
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
