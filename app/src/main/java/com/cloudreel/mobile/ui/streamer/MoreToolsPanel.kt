package com.cloudreel.mobile.ui.streamer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.WbAuto
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class ToolTile(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val isActive: Boolean = false,
    val isEnabled: Boolean = true
)

/**
 * The camera tools behind the ⋮⋮ button, as a grid of icon tiles like the phone camera's More page.
 * Switches (flash, focus, grid, exposure lock) flip in place and the grid stays open; tools that open
 * something else (exposure, metadata) close it first. Details, Rotate and Settings stand on the screen.
 */
@Composable
internal fun MoreToolsPanel(state: StreamerUiState, selectedTool: StreamerTool?, columns: Int, actions: StreamerActions) {
    val closeThen = { action: () -> Unit ->
        {
            actions.onUpdate { it.copy(isMoreOpen = false) }
            action()
        }
    }
    val tiles = listOf(
        ToolTile(Icons.Filled.Sell, "Metadata", closeThen(actions.onOpenMetadata), isActive = state.metadata.isEnabled && state.metadata.hasContent()),
        ToolTile(if (state.isFlashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff, "Flash", actions.onToggleFlash, isActive = state.isFlashOn),
        ToolTile(
            if (state.isAutoFocus) Icons.Filled.CenterFocusStrong else Icons.Filled.CenterFocusWeak,
            if (state.isAutoFocus) "Autofocus" else "Focus lock",
            { actions.onUpdate { it.copy(isAutoFocus = !it.isAutoFocus) } },
            isActive = !state.isAutoFocus
        ),
        ToolTile(
            Icons.Filled.Exposure, "Exposure", closeThen { actions.onSelectTool(StreamerTool.EXPOSURE) },
            isActive = selectedTool == StreamerTool.EXPOSURE || state.exposureIndex != 0
        ),
        ToolTile(
            Icons.Filled.WbAuto, "White balance", closeThen { actions.onSelectTool(StreamerTool.WHITE_BALANCE) },
            isActive = selectedTool == StreamerTool.WHITE_BALANCE || state.whiteBalance != WhiteBalance.AUTO
        ),
        ToolTile(
            if (state.isGridOn) Icons.Filled.GridOn else Icons.Filled.GridOff, "Grid",
            { actions.onUpdate { it.copy(isGridOn = !it.isGridOn) } }, isActive = state.isGridOn
        ),
        ToolTile(
            if (state.isExposureLocked) Icons.Filled.Lock else Icons.Filled.LockOpen, "AE lock",
            { actions.onUpdate { it.copy(isExposureLocked = !it.isExposureLocked) } }, isActive = state.isExposureLocked
        )
    )

    Column(
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(PanelColor)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tiles.chunked(columns).forEach { row ->
            Row {
                row.forEach { tile -> ToolTileButton(tile, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ToolTileButton(tile: ToolTile, modifier: Modifier) {
    val tint = if (tile.isActive) CameraYellow else Color.White
    Column(
        modifier = modifier
            .alpha(if (tile.isEnabled) 1f else 0.4f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = tile.isEnabled, role = Role.Button, onClick = tile.onClick)
            .padding(vertical = 8.dp)
            .semantics {
                contentDescription = tile.label
                if (tile.isActive) stateDescription = "On"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp).border(1.5.dp, tint, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(tile.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(
            tile.label.uppercase(),
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            style = OverlayTextStyle
        )
    }
}
