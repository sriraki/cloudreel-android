package com.cloudreel.mobile.ui.teleprompter

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cloudreel.mobile.ui.components.ConfirmDialog

/** A script open in the drawer's editor, and what it was when opened, to tell whether it changed. */
private data class Draft(val original: Script, val title: String, val body: String) {
    val isChanged: Boolean
        get() = title.trim() != original.title || body != original.body
    val edited: Script
        get() = original.copy(title = title.trim(), body = body)
}

/**
 * The teleprompter drawer, opened from the teleprompter icon on the Stream live camera or in a host's meeting.
 * It slides up over the camera, so the stream or meeting keeps running underneath.
 * Top: speed, text size and "pause when you stop talking". Then New, Paste and Import .txt, and the saved scripts;
 * tapping one puts it on screen ([onPick]) and closes the drawer, the pencil opens the editor in the drawer.
 * [current] is the script on screen: marked "On screen", and Remove takes it off.
 * An edit is kept when the drawer is swiped away; [onSaved] and [onDeleted] let the camera follow changes to [current].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleprompterSheet(
    current: Script?,
    settings: TeleprompterSettings,
    onSettingsChange: (TeleprompterSettings) -> Unit,
    onPick: (Script) -> Unit,
    onRemove: () -> Unit,
    onSaved: (Script) -> Unit,
    onDeleted: (String) -> Unit,
    onDismiss: () -> Unit,
    scriptsViewModel: ScriptsViewModel = viewModel()
) {
    val context = LocalContext.current
    val scripts by scriptsViewModel.scripts.collectAsState()
    var draft by remember { mutableStateOf<Draft?>(null) }
    var isDeleteConfirmOpen by remember { mutableStateOf(false) }

    fun open(script: Script) {
        draft = Draft(script, script.title, script.body)
    }
    fun save(script: Script, then: (Script) -> Unit = {}) = scriptsViewModel.save(script) { saved ->
        onSaved(saved)
        then(saved)
    }
    // Leaving the editor keeps what was typed; a new script left empty is simply dropped.
    fun closeEditor() {
        draft?.let { if (it.isChanged && it.body.isNotBlank()) save(it.edited) }
        draft = null
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val imported = readTextFile(context, uri)
            if (imported == null) Toast.makeText(context, "Couldn't read that file", Toast.LENGTH_SHORT).show() else open(imported)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            closeEditor()
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        val editing = draft
        if (editing != null) {
            ScriptEditor(
                draft = editing,
                wpm = settings.wpm,
                onChange = { draft = it },
                onBack = ::closeEditor,
                onSave = {
                    save(editing.edited) { saved -> draft = Draft(saved, saved.title, saved.body) }
                },
                onUse = {
                    save(editing.edited) { saved ->
                        draft = null
                        onPick(saved)
                    }
                },
                onDelete = { isDeleteConfirmOpen = true }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Teleprompter", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        if (current != null) TextButton(onClick = onRemove) { Text("Remove script") }
                    }
                }
                item { ReadingSettings(settings, onSettingsChange) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SourceButton("New", Icons.Filled.Add, Modifier.weight(1f)) { open(Script()) }
                        // For now Paste always fills in the demo news script, not the phone's clipboard.
                        SourceButton("Paste", Icons.Filled.ContentPaste, Modifier.weight(1f)) { open(Script(body = PASTE_DEMO_SCRIPT)) }
                        SourceButton("Import .txt", Icons.Filled.UploadFile, Modifier.weight(1f)) { importLauncher.launch(arrayOf("text/plain")) }
                    }
                }
                if (scripts.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(TeleprompterIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No scripts yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Write one, paste it from another app, or import a .txt file. Scripts stay on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                } else {
                    item { Text("Your scripts", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(scripts, key = { it.id }) { script ->
                        ScriptRow(
                            script = script,
                            wpm = settings.wpm,
                            isOnScreen = script.id == current?.id,
                            onUse = { onPick(script) },
                            onEdit = { open(script) }
                        )
                    }
                }
            }
        }
    }

    val deleting = draft
    if (isDeleteConfirmOpen && deleting != null) {
        ConfirmDialog(
            title = "Delete this script?",
            message = "\"${deleting.original.displayTitle}\" will be removed from this device.",
            confirmText = "Delete",
            onConfirm = {
                isDeleteConfirmOpen = false
                scriptsViewModel.delete(deleting.original.id)
                onDeleted(deleting.original.id)
                draft = null
            },
            onDismiss = { isDeleteConfirmOpen = false },
            isDestructive = true
        )
    }
}

/** Speed in words a minute, text size, and whether the script waits while you're quiet. Saved for next time. */
@Composable
private fun ReadingSettings(settings: TeleprompterSettings, onChange: (TeleprompterSettings) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val configuration = LocalConfiguration.current
    val isTablet = isTabletWidth(configuration.smallestScreenWidthDp)
    val isSideways = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val textSize = settings.textSp(isTablet, isSideways)
    val maxTextSize = maxScriptTextSp(configuration.smallestScreenWidthDp)
    val camera = rememberFrontCamera()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Stepper(
            label = "Speed",
            value = "${settings.wpm} words a minute",
            canDecrease = settings.wpm > MIN_WPM,
            canIncrease = settings.wpm < MAX_WPM,
            decreaseLabel = "Slower",
            increaseLabel = "Faster",
            onDecrease = { onChange(settings.copy(wpm = (settings.wpm - WPM_STEP).coerceAtLeast(MIN_WPM))) },
            onIncrease = { onChange(settings.copy(wpm = (settings.wpm + WPM_STEP).coerceAtMost(MAX_WPM))) }
        )
        Stepper(
            label = "Text size",
            value = "$textSize",
            canDecrease = textSize > MIN_SCRIPT_TEXT_SP,
            canIncrease = textSize < maxTextSize,
            decreaseLabel = "Smaller text",
            increaseLabel = "Bigger text",
            onDecrease = { onChange(settings.withTextSp((textSize - SCRIPT_TEXT_STEP_SP).coerceAtLeast(MIN_SCRIPT_TEXT_SP), isTablet, isSideways)) },
            onIncrease = { onChange(settings.withTextSp((textSize + SCRIPT_TEXT_STEP_SP).coerceAtMost(maxTextSize), isTablet, isSideways)) }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onChange(settings.copy(isPauseWhenSilent = !settings.isPauseWhenSilent)) }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Pause when you stop talking", style = MaterialTheme.typography.bodyLarge)
                Text("Works while you're live or recording", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.isPauseWhenSilent, onCheckedChange = { onChange(settings.copy(isPauseWhenSilent = it)) })
        }
        ScriptPosition(
            chosen = if (camera.cutout == null) camera.place(settings, isTablet, isSideways) else null,
            isSideways = isSideways,
            onChoose = { onChange(camera.withPlace(settings, it, isSideways)) }
        )
    }
}

/** Automatic when Android tells where the front camera is. Otherwise ([chosen] isn't null) the reader picks the place nearest to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScriptPosition(chosen: ScriptPlace?, isSideways: Boolean, onChoose: (ScriptPlace) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            when {
                chosen == null -> "Script position"
                isSideways -> "Script position, sideways"
                else -> "Script position, upright"
            },
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            if (chosen == null) "Automatic, next to the front camera" else "This device can't tell where its front camera is. Pick the place nearest to it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (chosen != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScriptPlace.entries.forEach { place ->
                    FilterChip(selected = place == chosen, onClick = { onChoose(place) }, label = { Text(place.label) })
                }
            }
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    decreaseLabel: String,
    increaseLabel: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onDecrease, enabled = canDecrease) { Icon(Icons.Filled.Remove, contentDescription = decreaseLabel) }
        Text(value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.width(132.dp))
        IconButton(onClick = onIncrease, enabled = canIncrease) { Icon(Icons.Filled.Add, contentDescription = increaseLabel) }
    }
}

@Composable
private fun SourceButton(text: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One saved script: tap to put it on screen, the pencil to edit it. The one on screen is outlined. */
@Composable
private fun ScriptRow(script: Script, wpm: Int, isOnScreen: Boolean, onUse: () -> Unit, onEdit: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(if (isOnScreen) 2.dp else 1.dp, if (isOnScreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = "Put on screen", onClick = onUse)
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(script.displayTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                script.body.trim(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                (if (isOnScreen) "On screen · " else "") + "${script.wordCount} words · ${formatReadingTime(readingSeconds(script.wordCount, wpm))}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit ${script.displayTitle}", modifier = Modifier.size(20.dp)) }
    }
}

/** Title and text, with the word count and reading time underneath; "Use script" saves it and puts it on screen. */
@Composable
private fun ScriptEditor(
    draft: Draft,
    wpm: Int,
    onChange: (Draft) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit
) {
    val isNew = draft.original.id.isBlank()
    val words = countWords(draft.body)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to scripts") }
            Text(if (isNew) "New script" else "Edit script", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (!isNew) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete script") }
        }
        Column(Modifier.weight(1f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = draft.title,
                onValueChange = { onChange(draft.copy(title = it)) },
                label = { Text("Title (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.body,
                onValueChange = { onChange(draft.copy(body = it)) },
                label = { Text("Script") },
                placeholder = { Text("Type or paste what you'll say. Leave a blank line between paragraphs: the script pauses there for a breath.") },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$words words", style = MaterialTheme.typography.labelLarge)
                Text(readingEstimate(words, wpm), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (draft.isChanged && !isNew) TextButton(onClick = onSave, enabled = draft.body.isNotBlank()) { Text("Save") }
            Button(onClick = onUse, enabled = draft.body.isNotBlank(), shape = CircleShape) { Text("Use script") }
        }
    }
}

// Plenty for a long script; a bigger file is almost certainly not a script.
private const val MAX_IMPORT_BYTES = 512 * 1024

/** A picked .txt file as a new, unsaved script titled after the file; null when it can't be read or is too big. */
private fun readTextFile(context: Context, uri: Uri): Script? = runCatching {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }.orEmpty()
    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = input.readNBytesCompat(MAX_IMPORT_BYTES + 1)
        if (buffer.size > MAX_IMPORT_BYTES) return null
        buffer
    } ?: return null
    val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").replace("\r\n", "\n")
    if (text.isBlank()) null else Script(title = name.substringBeforeLast('.'), body = text)
}.getOrNull()

// InputStream.readNBytes needs Android 13; minSdk is 26.
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(8192)
    while (out.size() < limit) {
        val read = read(chunk, 0, minOf(chunk.size, limit - out.size()))
        if (read < 0) break
        out.write(chunk, 0, read)
    }
    return out.toByteArray()
}

/**
 * What Paste fills in for now: a Telugu news script, for demos. The phone's clipboard isn't read until Paste goes back
 * to pasting what was copied.
 */
private const val PASTE_DEMO_SCRIPT =
    "విద్యతోనే జీవితం.. \nడాక్టర్ అనితా రెడ్డి\nఅనురాగ్ హెల్పింగ్ సొసైటీ చైర్మన్, కాకతీయ విశ్వవిద్యాలయం పాలకమండలి సభ్యురాలు డాక్టర్ అనితా రెడ్డి హన్మకొండ సుబేదారిలోని అశుంత నిలయం బాలికల ఆశ్రమాన్ని సందర్శించారు. పిల్లలను ఆత్మీయంగా పలకరించి, వారితో గడిపారు. వారికి పండ్లు, స్నాక్స్, స్వీట్స్ అందించారు. ఆశ్రమానికి బియ్యం అందజేసి, ప్రీ క్రిస్మస్ సందర్భంగా పిల్లలతో కేక్ కట్ చేయించారు. ఈ సందర్భంగా అనితా రెడ్డి మాట్లాడుతూ పిల్లలకు ఎప్పుడు ప్రేమ ఆప్యాయత అందించాలని, పిల్లల హక్కులను గౌరవించి వాటిని పరిరక్షించాలని అన్నారు. పిల్లలు  విద్య విలువ, జీవితం విలువ తెలుసుకుని లక్ష్యం పెట్టుకుని చదువును నిర్లక్ష్యం చేయకుండా సాగాలన్నారు. కార్యక్రమంలో సుజాత, సిస్టర్స్, పిల్లలు పాల్గొన్నారు."
