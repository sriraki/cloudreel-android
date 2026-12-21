package com.cloudreel.mobile.ui.streamer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.SuccessGreen
import java.io.File

/** Opens Android's share sheet for a saved clip. */
fun shareClip(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share recording"))
}

/** "Not uploaded", "Uploading 40%" or "Uploaded". */
fun uploadStatusText(item: RecordingItem, progress: Float?): String = when {
    progress != null -> "Uploading ${(progress * 100).toInt()}%"
    item.isUploaded -> "Uploaded"
    else -> "Not uploaded"
}

/** The clip's first frame, cropped to fill; dark until it has loaded. */
@Composable
fun ClipThumbnail(file: File, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val bitmap by produceState<Bitmap?>(ClipThumbnails.cached(file), file.absolutePath, file.lastModified()) {
        value = ClipThumbnails.load(file)
    }
    Box(modifier.background(Color(0xFF1A1A22))) {
        bitmap?.let {
            Image(it.asImageBitmap(), contentDescription = null, contentScale = contentScale, modifier = Modifier.matchParentSize())
        }
    }
}

/** One saved clip: tick box, picture with its length, when it was recorded, and a menu. Tapping it opens the preview. */
@Composable
fun ClipRow(
    item: RecordingItem,
    details: ClipDetails?,
    progress: Float?,
    isChecked: Boolean,
    now: Long,
    onCheckedChange: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onUpload: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(start = 4.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = isChecked, onCheckedChange = onCheckedChange)
            Box(
                Modifier
                    .width(104.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                ClipThumbnail(item.file, Modifier.matchParentSize())
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp)
                        .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(2.dp)
                )
                if (details != null) {
                    Text(
                        text = formatClipLength(details.durationMs),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = formatClipDate(clipStartedAt(item, details?.durationMs), now),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = formatFileSize(item.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = uploadStatusText(item, progress),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.isUploaded) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = item.file.nameWithoutExtension,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { isMenuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More for ${item.file.nameWithoutExtension}")
                }
                DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Play") },
                        leadingIcon = { Icon(Icons.Filled.PlayArrow, null) },
                        onClick = { isMenuOpen = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (item.isUploaded) "Uploaded" else "Upload") },
                        leadingIcon = { Icon(if (item.isUploaded) Icons.Filled.Check else Icons.Filled.Upload, null) },
                        enabled = !item.isUploaded && progress == null,
                        onClick = { isMenuOpen = false; onUpload() }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                        onClick = { isMenuOpen = false; onShare() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = ErrorRed) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = ErrorRed) },
                        onClick = { isMenuOpen = false; onDelete() }
                    )
                }
            }
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
    }
}

/** A chip that opens a short menu of choices; highlighted while it isn't on its first (default) choice. */
@Composable
fun <T> ChoiceChip(
    label: String,
    choices: List<T>,
    selected: T,
    choiceLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != choices.first(),
            onClick = { isOpen = true },
            label = { Text(label, maxLines = 1) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) }
        )
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choiceLabel(choice)) },
                    trailingIcon = if (choice == selected) ({ Icon(Icons.Filled.Check, null) }) else null,
                    onClick = {
                        isOpen = false
                        onSelect(choice)
                    }
                )
            }
        }
    }
}
