package com.cloudreel.mobile.ui.session

/**
 * Meeting codes are three groups of lowercase letters, 3-4-3 (kub-jgpx-ttr). A meeting link carries the code after
 * id=: meeting.cloudreel.com/host?id=kub-jgpx-ttr for the host, /participant?id=… for everyone else.
 */
object MeetingCode {
    const val EXAMPLE = "abc-defg-hij"
    private const val LETTERS = 10
    private val CODE = Regex("^[a-z]{3}-[a-z]{4}-[a-z]{3}$")
    private val LINK = Regex(
        "^(?:https?://)?meeting\\.cloudreel\\.com/(host|participant)/?\\?(?:[^#]*&)?id=([a-z-]+)(?:[&#].*)?$",
        RegexOption.IGNORE_CASE
    )
    // Any of these means a link is being typed or pasted, so the text is left as it is.
    private val LINK_CHARS = charArrayOf(':', '/', '.', '?', '=', '&')

    fun exampleLink(isHost: Boolean) = "https://meeting.cloudreel.com/${if (isHost) "host" else "participant"}?id=$EXAMPLE"

    fun isLink(text: String) = text.any { it in LINK_CHARS }

    /** Letters only, lowercase, at most ten, with a hyphen after the 3rd and the 7th. */
    fun format(letters: String): String {
        val clean = letters.filter { it in 'a'..'z' || it in 'A'..'Z' }.lowercase().take(LETTERS)
        return buildString {
            clean.forEachIndexed { index, letter ->
                if (index == 3 || index == 7) append('-')
                append(letter)
            }
        }
    }

    /**
     * What the field shows after an edit, and where the cursor goes. [previous] is the text before the edit: when a
     * code turns into a link (a ':' after "https"), the hyphens added while it looked like a code are taken out again.
     */
    fun reformat(previous: String, raw: String, cursor: Int): Pair<String, Int> {
        if (isLink(raw)) {
            // Only a single typed character turns a code into a link; a pasted link keeps its own hyphens.
            val isTypedIntoCode = previous.isNotEmpty() && !isLink(previous) && raw.length == previous.length + 1
            if (!isTypedIntoCode) return raw to cursor
            return raw.replace("-", "") to cursor - raw.take(cursor).count { it == '-' }
        }
        // Backspace on a hyphen would only remove the hyphen, which comes straight back, so it removes the letter before.
        val isHyphenDeleted = raw.length == previous.length - 1 && raw.filter(Char::isLetter) == previous.filter(Char::isLetter)
        val edited = if (isHyphenDeleted && cursor > 0) raw.removeRange(cursor - 1, cursor) else raw
        val editedCursor = if (isHyphenDeleted && cursor > 0) cursor - 1 else cursor
        val formatted = format(edited)
        // Keep the cursor after the same number of letters it followed in what was typed.
        val lettersBefore = edited.take(editedCursor).count { it.isLetter() }.coerceAtMost(LETTERS)
        var seen = 0
        var position = 0
        while (position < formatted.length && seen < lettersBefore) {
            if (formatted[position] != '-') seen++
            position++
        }
        return formatted to position
    }

    sealed interface Result {
        data class Valid(val code: String) : Result
        data object Empty : Result
        /** A real link, but for the other screen: a join link on Start as Host, or a host link on Join meeting. */
        data object WrongLink : Result
        data object Invalid : Result
    }

    fun parse(input: String, isHost: Boolean): Result {
        val text = input.trim()
        if (text.isEmpty()) return Result.Empty
        if (CODE.matches(text)) return Result.Valid(text)
        val link = LINK.matchEntire(text) ?: return Result.Invalid
        val isHostLink = link.groupValues[1].equals("host", ignoreCase = true)
        // The id may come without its hyphens (id=kubjgpxttr); ten letters is enough.
        val id = link.groupValues[2]
        val code = format(id).takeIf { id.count(Char::isLetter) == LETTERS && isValidCode(it) } ?: return Result.Invalid
        if (isHostLink != isHost) return Result.WrongLink
        return Result.Valid(code)
    }

    fun isValidCode(code: String) = CODE.matches(code)
}
