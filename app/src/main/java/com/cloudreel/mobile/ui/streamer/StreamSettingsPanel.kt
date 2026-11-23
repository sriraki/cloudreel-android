package com.cloudreel.mobile.ui.streamer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ASPECT_OPTIONS = listOf(PreviewOrientation.AUTO to "Auto", PreviewOrientation.LANDSCAPE to "16:9", PreviewOrientation.PORTRAIT to "9:16")
// Every row splits into as many columns as the widest one (Size), so the choices line up like a table.
private val SETTING_COLUMNS = VIDEO_SIZES.size
private val ROW_LABEL_WIDTH = 60.dp

/**
 * Size, frame rate, delay, codec and aspect ratio, dropped down from the format label as in the phone's
 * camera: one row each, the choice in yellow, and a line describing the format underneath.
 */
@Composable
internal fun StreamSettingsPanel(
    state: StreamerUiState,
    onSelectFormat: (VideoFormat) -> Unit,
    onUpdate: ((StreamerUiState) -> StreamerUiState) -> Unit,
    onClose: () -> Unit,
    maxHeight: Dp,
    modifier: Modifier = Modifier
) {
    val format = state.videoFormat
    Column(
        modifier = modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .clip(RoundedCornerShape(28.dp))
            .background(PanelColor)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stream settings", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            OverlayIconButton(Icons.Filled.Close, "Close stream settings", onClose, isPlain = true)
        }
        Column(modifier = Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingRow("Size", VIDEO_SIZES, format.label, { size -> onSelectFormat(format.withSize(size)) }) { it }
            SettingRow("FPS", formatsOfSize(format.label), format, onSelectFormat) { it.rateText }
            SettingRow("Delay", LATENCY_OPTIONS_SECONDS, state.latencySeconds, { seconds -> onUpdate { it.copy(latencySeconds = seconds) } }) {
                "${it.toInt()}s"
            }
            SettingRow("Codec", VideoCodec.entries, state.settings.codec, { codec ->
                onUpdate { it.copy(settings = it.settings.copy(codec = codec)) }
            }) { it.label }
            SettingRow("Aspect", ASPECT_OPTIONS.map { it.first }, state.settings.previewOrientation, { orientation ->
                onUpdate { it.copy(settings = it.settings.copy(previewOrientation = orientation)) }
            }) { orientation -> ASPECT_OPTIONS.first { it.first == orientation }.second }
            HorizontalDivider(color = Color.White.copy(alpha = 0.15f), modifier = Modifier.padding(top = 4.dp))
            Text(format.description(), color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun <T> SettingRow(title: String, options: List<T>, selected: T, onSelect: (T) -> Unit, labelOf: (T) -> String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(ROW_LABEL_WIDTH))
        options.forEach { option ->
            val isSelected = option == selected
            val label = labelOf(option)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                    .semantics { contentDescription = "$title $label" },
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (isSelected) CameraYellow else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        // Empty cells keep shorter rows in the same columns.
        repeat(SETTING_COLUMNS - options.size) { Spacer(Modifier.weight(1f)) }
    }
}
