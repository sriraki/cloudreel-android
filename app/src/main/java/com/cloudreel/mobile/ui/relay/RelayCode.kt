package com.cloudreel.mobile.ui.relay

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import kotlin.random.Random

// No 0/O or 1/I, so a code read aloud or off a screen can't be mistyped.
private const val RELAY_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private const val RELAY_CODE_LENGTH = 8

/** A new relay code in the XXXX-XXXX form both phones show. */
// shortcut: made on the phone; the bonding server should issue it once it exists.
fun generateRelayCode(random: Random = Random.Default): String =
    formatRelayCode(String(CharArray(RELAY_CODE_LENGTH) { RELAY_CODE_ALPHABET[random.nextInt(RELAY_CODE_ALPHABET.length)] }))

/** Whatever was typed or scanned, as XXXX-XXXX: letters and digits only, upper case, at most 8. */
fun formatRelayCode(input: String): String {
    val characters = input.uppercase().filter { it.isLetterOrDigit() }.take(RELAY_CODE_LENGTH)
    return if (characters.length > 4) characters.take(4) + "-" + characters.drop(4) else characters
}

fun isCompleteRelayCode(code: String) = formatRelayCode(code).length == RELAY_CODE_LENGTH + 1

/** The code's letters and digits only, as the relay field stores them while the user types. */
fun relayCodeCharacters(input: String) = formatRelayCode(input).replace("-", "")

/**
 * Shows the stored characters with the dash after the fourth. The field keeps only the characters,
 * so the cursor never lands behind a dash the app inserted.
 */
object RelayCodeTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        return TransformedText(
            AnnotatedString(formatRelayCode(raw)),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = if (offset <= 4 || raw.length <= 4) offset else offset + 1
                override fun transformedToOriginal(offset: Int) = if (offset <= 4 || raw.length <= 4) offset else (offset - 1).coerceAtMost(raw.length)
            }
        )
    }
}
