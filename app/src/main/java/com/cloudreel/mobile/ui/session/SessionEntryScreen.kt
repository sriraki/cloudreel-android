package com.cloudreel.mobile.ui.session

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import com.cloudreel.mobile.theme.CRBrandGradient
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.R
import com.cloudreel.mobile.theme.CRPurple
import com.cloudreel.mobile.theme.CRViolet
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.forTheme
import com.cloudreel.mobile.ui.components.BottomActionBar
import com.cloudreel.mobile.ui.components.contentWidth
import com.cloudreel.mobile.ui.components.CloudReelTopBar
import com.cloudreel.mobile.ui.components.GradientButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SessionEntryMode {
    HOST,
    PARTICIPANT;

    companion object {
        fun fromString(value: String?): SessionEntryMode {
            return if (value.equals("host", ignoreCase = true)) HOST else PARTICIPANT
        }
    }
}

/**
 * Shared URL and Room Code Entry Screen for Host and Participant modes.
 * Dynamically adapts titles, instructions, hints, validation, and action labels.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionEntryScreen(
    mode: String,
    recentCodes: List<String>,
    onNavigateBack: () -> Unit,
    onValidationSuccess: (String) -> Unit
) {
    val entryMode = SessionEntryMode.fromString(mode)
    val isHost = entryMode == SessionEntryMode.HOST

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val accent = CRViolet.forTheme()
    val coroutineScope = rememberCoroutineScope()

    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val inputCode = input.text
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isValidating by remember { mutableStateOf(false) }

    fun validateAndProceed() {
        val code = when (val result = MeetingCode.parse(inputCode, isHost)) {
            is MeetingCode.Result.Valid -> result.code
            MeetingCode.Result.Empty -> {
                errorMessage = "Enter a meeting code or link."
                return
            }
            MeetingCode.Result.WrongLink -> {
                errorMessage = if (isHost) "This is a join link. Use Join meeting instead." else "This is a host link. Use Start as Host instead."
                return
            }
            MeetingCode.Result.Invalid -> {
                errorMessage = "Enter a code like ${MeetingCode.EXAMPLE}, or a CloudReel meeting link."
                return
            }
        }

        errorMessage = null
        isValidating = true
        keyboardController?.hide()
        focusManager.clearFocus()

        coroutineScope.launch {
            // Simulated validation roundtrip to verify session existence/contract
            delay(650)
            isValidating = false
            onValidationSuccess(code)
        }
    }

    fun setInput(text: String) {
        input = TextFieldValue(text, TextRange(text.length))
        errorMessage = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            CloudReelTopBar(
                title = if (isHost) {
                    stringResource(R.string.host_mode_title)
                } else {
                    stringResource(R.string.participant_mode_title)
                },
                onBackClick = onNavigateBack
            )

            // Centred in the space above the button, so a short screen doesn't leave an empty bottom half;
            // it still scrolls when the keyboard or a long recent list needs the room.
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .contentWidth()
                        .heightIn(min = maxHeight)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    EntryHero(isHost = isHost, accent = accent)

                    Spacer(modifier = Modifier.height(28.dp))

                    // ── Code or link ──
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.session_code_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (errorMessage != null) ErrorRed else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        OutlinedTextField(
                            // Typing a code adds the hyphens as you go (kubjgpxttr shows as kub-jgpx-ttr); a link stays as typed.
                            value = input,
                            onValueChange = { edited ->
                                val (text, cursor) = MeetingCode.reformat(input.text, edited.text, edited.selection.end)
                                if (errorMessage != null && text != inputCode) errorMessage = null
                                // Unchanged text keeps the keyboard's composing state, so fast typing loses nothing.
                                input = if (text == edited.text && cursor == edited.selection.end) {
                                    edited
                                } else {
                                    TextFieldValue(text, TextRange(cursor.coerceIn(0, text.length)))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                // Code first, then the link it comes in, on one line that scrolls to show the rest.
                                Text(
                                    text = "${MeetingCode.EXAMPLE} or ${MeetingCode.exampleLink(isHost)}",
                                    maxLines = 1,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, repeatDelayMillis = 2000)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = if (errorMessage != null) ErrorRed else CRPurple.forTheme(),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (inputCode.isNotEmpty() && !isValidating) {
                                    IconButton(onClick = { setInput("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear input",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            enabled = !isValidating,
                            isError = errorMessage != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CRViolet.forTheme(),
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                errorBorderColor = ErrorRed,
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { validateAndProceed() }
                            )
                        )
                        Text(
                            text = errorMessage ?: "Codes look like ${MeetingCode.EXAMPLE}. Links work too.",
                            color = if (errorMessage != null) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                        )
                        // Invites usually arrive as a copied link, so Paste sits under the empty field.
                        if (inputCode.isEmpty()) {
                            TextButton(
                                onClick = {
                                    clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { pasted ->
                                        setInput(if (MeetingCode.isLink(pasted)) pasted else MeetingCode.format(pasted))
                                    }
                                },
                                enabled = !isValidating,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste link", color = accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // ── Recent: one tap rejoins ──
                    // Older entries in another format (or typos saved before codes were checked) aren't offered.
                    val validRecentCodes = recentCodes.filter(MeetingCode::isValidCode)
                    if (validRecentCodes.isNotEmpty()) {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, top = 24.dp, bottom = 10.dp)
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            validRecentCodes.forEach { code ->
                                Row(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.10f))
                                        .clickable(enabled = !isValidating, role = Role.Button) { onValidationSuccess(code) }
                                        .padding(horizontal = 14.dp)
                                        .semantics { contentDescription = "Rejoin $code" },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(code, color = accent, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "You'll check your camera and mic next.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            BottomActionBar {
                GradientButton(
                    text = if (isHost) {
                        stringResource(R.string.host_mode_button)
                    } else {
                        stringResource(R.string.participant_mode_button)
                    },
                    onClick = { validateAndProceed() },
                    isLoading = isValidating,
                    enabled = !isValidating,
                    showTrailingArrow = true
                )
            }
        }
    }
}

/** Big icon on a soft glow, the title and one line under it, all centred. */
@Composable
private fun EntryHero(isHost: Boolean, accent: Color) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent)))
        )
        Box(
            Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(if (isHost) SolidColor(CRViolet) else CRBrandGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (isHost) Icons.Default.Podcasts else Icons.Default.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        text = if (isHost) "Open your meeting" else "Join a meeting",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = if (isHost) "Paste the host link from CloudReel, or type the meeting code." else "Enter the code or link from your invite.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}
