package com.cloudreel.mobile.ui.streamer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.theme.ErrorRed
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/**
 * The live broadcast's details, as in the production StreamLink app: the relay code other phones join with,
 * more time, the watch link, camera, connection figures and the relay phones. Stop ends the broadcast.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDetailsSheet(
    state: StreamerUiState,
    workspaceName: String?,
    viewModel: StreamerViewModel,
    onStop: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var isQrOpen by remember { mutableStateOf(false) }

    // Open fully: in landscape a half-open sheet showed only the title and the relay code.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(state.metadata.slugline.ifBlank { "Live broadcast" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    listOfNotNull(
                        if (state.phase == StreamPhase.LIVE) "Live · ${formatTimer(state.elapsedSeconds)}" else "Getting ready…",
                        workspaceName?.let { "in $it" }
                    ).joinToString(" "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // The code a relay phone types or scans to add its mobile data to this broadcast.
            // The code has a line of its own, so large text never cuts it off.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)
            ) {
                Text("Relay code", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.relayCode, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { clipboard.setText(AnnotatedString(state.relayCode)) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy relay code")
                    }
                    IconButton(onClick = { isQrOpen = true }) { Icon(Icons.Filled.QrCode2, contentDescription = "Show QR code") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = viewModel::newRelayCode) { Text("New code") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = viewModel::addOneHour, modifier = Modifier.weight(1f)) { Text("Add 1 hour") }
                OutlinedButton(onClick = { shareWatchLink(context, state) }, modifier = Modifier.weight(1f)) { Text("Share link") }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Camera", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                FilterChip(selected = !state.isFrontCamera, onClick = { viewModel.update { it.copy(isFrontCamera = false) } }, label = { Text("Back") })
                FilterChip(selected = state.isFrontCamera, onClick = { viewModel.update { it.copy(isFrontCamera = true) } }, label = { Text("Front") })
            }
            // shortcut: fixed ingest region; the bonding server picks the nearest one once it exists.
            DetailLine("Relay server", "in-mum")
            DetailLine("Max bitrate", "${state.settings.totalBandwidthKbps} kbps")
            DetailLine("Latency", "${(state.latencySeconds * 1000).toInt()} ms")
            DetailLine("Codec", state.settings.codec.label)

            Text("Relay phones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "None yet. On the other phone, tap Share mobile data and enter this code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStop,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Stop broadcast", fontWeight = FontWeight.Bold) }
        }
    }

    if (isQrOpen) RelayQrSheet(state.relayCode, onDismiss = { isQrOpen = false })
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** The relay code as a QR code, for the other phone's Scan QR code button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelayQrSheet(code: String, onDismiss: () -> Unit) {
    val qr = remember(code) { qrBitmap(code) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Scan on the relay phone", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Image(qr, contentDescription = "QR code for $code", modifier = Modifier.size(240.dp))
            Text(code, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Text(
                "On the other phone, tap Share mobile data, then Scan QR code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun qrBitmap(text: String, size: Int = 480): ImageBitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { index -> if (matrix[index % size, index / size]) AndroidColor.BLACK else AndroidColor.WHITE }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

// shortcut: the watch link is made up from the relay code; the streaming server should return the real one.
private fun shareWatchLink(context: Context, state: StreamerUiState) {
    val title = state.metadata.slugline.ifBlank { "my live broadcast" }
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "Watch $title\nhttps://hub.cloudreel.com/watch/${state.relayCode.lowercase().replace("-", "")}")
    context.startActivity(Intent.createChooser(send, "Share watch link"))
}
