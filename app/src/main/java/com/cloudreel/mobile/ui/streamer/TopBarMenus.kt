package com.cloudreel.mobile.ui.streamer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.MicExternalOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cloudreel.mobile.theme.SuccessGreen

/** A dropdown in the camera's dark panel style: a grey title, then choices with a yellow tick on the current one. */
@Composable
private fun OverlayMenu(isOpen: Boolean, onDismiss: () -> Unit, title: String, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = isOpen,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = PanelColor.copy(alpha = 1f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.widthIn(min = 220.dp)
    ) {
        Text(title, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        content()
    }
}

@Composable
private fun OverlayMenuItem(label: String, isSelected: Boolean, onClick: () -> Unit, isEnabled: Boolean = true) {
    DropdownMenuItem(
        text = { Text(label, fontSize = 16.sp) },
        onClick = onClick,
        enabled = isEnabled,
        leadingIcon = {
            if (isSelected) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = CameraYellow) else Spacer(Modifier.size(24.dp))
        },
        colors = MenuDefaults.itemColors(textColor = Color.White, disabledTextColor = Color.White.copy(alpha = 0.35f))
    )
}

/** Icon with a small caret on a dark pill, like the round buttons, so it reads over a bright picture. */
@Composable
private fun MenuChip(icon: ImageVector, description: String, isOpen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (isOpen) CameraYellow else Color.White
    Row(
        modifier = modifier
            .size(width = 60.dp, height = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(OverlayColor),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
    }
}

/** The quality dropdown under the format label; the full Stream settings panel is its last line. */
@Composable
internal fun QualityMenu(
    isOpen: Boolean,
    selected: VideoFormat,
    onSelect: (VideoFormat) -> Unit,
    onAllSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    OverlayMenu(isOpen, onDismiss, "Quality") {
        QUALITY_PRESETS.forEach { (format, label) -> OverlayMenuItem(label, format == selected, { onSelect(format) }) }
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
            text = { Text("All stream settings…", fontSize = 15.sp) },
            onClick = onAllSettings,
            leadingIcon = { Spacer(Modifier.size(24.dp)) },
            colors = MenuDefaults.itemColors(textColor = Color.White.copy(alpha = 0.8f))
        )
    }
}

/**
 * Lens picker. [lens] null means the front camera. Changing side waits until idle, as the flip button does;
 * the ultra wide shows only on phones that have one.
 */
@Composable
internal fun CameraMenuButton(state: StreamerUiState, hasUltraWide: Boolean, onSelect: (lens: BackLens?) -> Unit, modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    val select = { lens: BackLens? ->
        isOpen = false
        onSelect(lens)
    }
    Box(modifier) {
        MenuChip(Icons.Filled.PhotoCamera, "Camera", isOpen, onClick = { isOpen = true })
        OverlayMenu(isOpen, { isOpen = false }, "Camera") {
            BackLens.entries.filter { it != BackLens.ULTRA_WIDE || hasUltraWide }.forEach { lens ->
                OverlayMenuItem(
                    lens.label,
                    isSelected = !state.isFrontCamera && state.backLens == lens,
                    onClick = { select(lens) },
                    isEnabled = !state.isSessionActive || !state.isFrontCamera
                )
            }
            OverlayMenuItem("Front", state.isFrontCamera, { select(null) }, isEnabled = !state.isSessionActive || state.isFrontCamera)
        }
    }
}

/** Microphone picker: Default follows Android, then each input connected right now. */
@Composable
internal fun MicMenuButton(inputs: List<MicInput>, selectedId: Int?, onSelect: (Int?) -> Unit, modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    val select = { deviceId: Int? ->
        isOpen = false
        onSelect(deviceId)
    }
    Box(modifier) {
        MenuChip(Icons.Filled.MicExternalOn, "Microphone", isOpen, onClick = { isOpen = true })
        OverlayMenu(isOpen, { isOpen = false }, "Microphone") {
            OverlayMenuItem("Default", selectedId == null, { select(null) })
            inputs.forEach { input -> OverlayMenuItem(input.label, input.deviceId == selectedId, { select(input.deviceId) }) }
        }
    }
}

/**
 * Meeting audio: a plain people icon that turns green once you're live (the meeting can hear you), then a headset
 * in a circle that turns the meeting sound on or off.
 */
@Composable
internal fun MeetingAudioButton(isOn: Boolean, isLive: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // No circle, so a soft dark copy underneath keeps the icon readable over a bright picture.
        Box(
            Modifier.padding(horizontal = 6.dp).semantics { contentDescription = if (isLive) "Meeting: you're live" else "Meeting: not live yet" }
        ) {
            Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.Black.copy(alpha = 0.45f), modifier = Modifier.offset(1.dp, 1.dp).size(22.dp))
            Icon(Icons.Filled.Groups, contentDescription = null, tint = if (isLive) SuccessGreen else Color.White, modifier = Modifier.size(22.dp))
        }
        OverlayIconButton(
            icon = if (isOn) Icons.Filled.Headset else Icons.Filled.HeadsetOff,
            description = if (isOn) "Meeting audio on, tap to turn it off" else "Meeting audio off, tap to turn it on",
            onClick = onToggle
        )
    }
}

@Composable
internal fun HelpButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OverlayIconButton(Icons.AutoMirrored.Filled.HelpOutline, "Help: show the camera tour", onClick, modifier)
}

