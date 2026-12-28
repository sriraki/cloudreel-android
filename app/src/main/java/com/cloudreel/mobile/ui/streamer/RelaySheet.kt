package com.cloudreel.mobile.ui.streamer

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.theme.InfoBlue
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Other phones can add their mobile data to this broadcast, so it keeps going smoothly when one connection is weak.
 * They join with the relay code: on their phone, Share mobile data, then type the code or scan its QR code.
 * A new code is made each time the broadcast starts (StreamerViewModel.startLive), so before that there is none.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelaySheet(state: StreamerUiState, viewModel: StreamerViewModel, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val qr = remember(state.relayCode) { qrBitmap(state.relayCode) }
    var isNewCodeConfirmOpen by remember { mutableStateOf(false) }

    // Open fully: in landscape a half-open sheet showed only the title.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Use other phones' internet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Other phones can share their mobile data with this broadcast. More connections keep your video smooth when one is weak.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // The code is ready from the moment the camera opens, so phones can join before going live.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(qr, contentDescription = "QR code for ${state.relayCode}", modifier = Modifier.size(200.dp).clip(RoundedCornerShape(8.dp)))
                // The code has a line of its own, so large text never cuts it off.
                Text(state.relayCode, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(state.relayCode)) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    Button(onClick = { shareRelayCode(context, state.relayCode) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
                // A new code stops anyone who has the old one from joining; while live it also drops phones already helping.
                TextButton(onClick = { if (state.isSessionActive) isNewCodeConfirmOpen = true else viewModel.newRelayCode() }) {
                    Text("New code")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("On the other phone", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                NumberedStep(1, "Open CloudReel and tap Share mobile data.")
                NumberedStep(2, "Type your code, or tap Scan QR code and point it at this screen.")
                NumberedStep(3, "Tap Connect. Its mobile data now helps send your video.")
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Phones helping now", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "None yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (isNewCodeConfirmOpen) {
        AlertDialog(
            onDismissRequest = { isNewCodeConfirmOpen = false },
            title = { Text("Make a new code?") },
            text = { Text("Phones helping with the old code disconnect, and need the new code to join again.") },
            confirmButton = {
                TextButton(onClick = { viewModel.newRelayCode(); isNewCodeConfirmOpen = false }) { Text("New code") }
            },
            dismissButton = { TextButton(onClick = { isNewCodeConfirmOpen = false }) { Text("Cancel") } }
        )
    }
}

private fun shareRelayCode(context: Context, code: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "Help my CloudReel broadcast with your mobile data: open CloudReel, tap Share mobile data, and enter code $code")
    context.startActivity(Intent.createChooser(send, "Share code"))
}

/** A numbered circle followed by one step of instructions. */
@Composable
internal fun NumberedStep(number: Int, text: String, color: Color = InfoBlue) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Text("$number", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The relay code as a QR code, for the other phone's Scan QR code button. */
private fun qrBitmap(text: String, size: Int = 480): ImageBitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { index -> if (matrix[index % size, index / size]) AndroidColor.BLACK else AndroidColor.WHITE }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}
