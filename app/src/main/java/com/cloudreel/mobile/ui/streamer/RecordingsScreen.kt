package com.cloudreel.mobile.ui.streamer

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import com.cloudreel.mobile.ui.components.sideInsets
import com.cloudreel.mobile.ui.components.isPhoneSideways
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.ui.components.ConfirmDialog
import java.io.File

/**
 * Recordings saved on the phone, one tab per folder, with filters for when they were recorded and whether they're
 * uploaded. Tapping a clip opens the preview; the tick boxes select clips to upload or delete together. Upload sends a
 * file to the MAM only when the user taps it.
 */
@Composable
fun RecordingsScreen(
    viewModel: StreamerViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var selectedFiles by remember { mutableStateOf(setOf<File>()) }
    var filesPendingDelete by remember { mutableStateOf<Set<File>?>(null) }

    var selectedFolder by rememberSaveable { mutableStateOf(RecordingFolder.STREAM_LIVE) }
    var dateFilter by rememberSaveable { mutableStateOf(DateFilter.ALL) }
    var uploadFilter by rememberSaveable { mutableStateOf(UploadFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(ClipSort.NEWEST) }
    val filters = ClipFilters(dateFilter, uploadFilter, sort)
    // The clip open in the preview, as its place in the filtered list; null while the list shows.
    var previewIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshRecordings() }

    val now = remember { System.currentTimeMillis() }
    val folderClips = state.recordings.filter { it.folder == selectedFolder }
    val durations = state.clipDetails.mapValues { it.value.durationMs }
    val clips = filterClips(folderClips, durations, filters, now)
    val usedBytes = folderClips.sumOf { it.sizeBytes }
    val freeBytes = folderClips.firstOrNull()?.file?.parentFile?.usableSpace

    fun clearFilters() {
        dateFilter = DateFilter.ALL
        uploadFilter = UploadFilter.ALL
        sort = ClipSort.NEWEST
    }

    val folderTabs: @Composable (Modifier) -> Unit = { modifier ->
        // The tab row's own line ends with its last tab, so on a wide screen the line is drawn here, edge to edge.
        Box(modifier.background(TabRowDefaults.primaryContainerColor)) {
            HorizontalDivider(Modifier.align(Alignment.BottomCenter))
            ScrollableTabRow(selectedTabIndex = selectedFolder.ordinal, containerColor = Color.Transparent, edgePadding = 8.dp, divider = {}) {
                RecordingFolder.entries.forEach { folder ->
                    Tab(
                        selected = folder == selectedFolder,
                        onClick = {
                            selectedFolder = folder
                            selectedFiles = emptySet()
                        },
                        text = { Text(folder.label) }
                    )
                }
            }
        }
    }
    val filterChips: @Composable (Modifier) -> Unit = { modifier ->
        // Filters: when it was recorded, whether it's uploaded, and the order.
        Row(
            modifier = modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChoiceChip(
                label = if (dateFilter == DateFilter.ALL) "Date" else dateFilter.label,
                choices = DateFilter.entries,
                selected = dateFilter,
                choiceLabel = { it.label },
                onSelect = { dateFilter = it; selectedFiles = emptySet() }
            )
            ChoiceChip(
                label = if (uploadFilter == UploadFilter.ALL) "Upload" else uploadFilter.label,
                choices = UploadFilter.entries,
                selected = uploadFilter,
                choiceLabel = { it.label },
                onSelect = { uploadFilter = it; selectedFiles = emptySet() }
            )
            ChoiceChip(
                label = sort.label,
                choices = ClipSort.entries,
                selected = sort,
                choiceLabel = { it.label },
                onSelect = { sort = it }
            )
            if (filters != ClipFilters()) {
                TextButton(onClick = { clearFilters(); selectedFiles = emptySet() }) { Text("Clear") }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .sideInsets()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("Recordings", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = buildString {
                        append("${formatFileSize(usedBytes)} used")
                        if (freeBytes != null) append(" · ${formatFileSize(freeBytes)} free")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isPhoneSideways()) {
            // One row for both on a short screen, so more clips fit under it.
            Row(verticalAlignment = Alignment.CenterVertically) {
                folderTabs(Modifier.weight(1f))
                filterChips(Modifier.widthIn(max = (LocalConfiguration.current.screenWidthDp / 2).dp))
            }
        } else {
            folderTabs(Modifier.fillMaxWidth())
            filterChips(Modifier.fillMaxWidth())
        }

        if (folderClips.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "No recordings yet. They're saved in Download/CloudReel/${selectedFolder.label}.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }

        // Bulk bar: select all, upload, delete
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = clips.isNotEmpty() && selectedFiles.size == clips.size,
                enabled = clips.isNotEmpty(),
                onCheckedChange = { isChecked ->
                    selectedFiles = if (isChecked) clips.map { it.file }.toSet() else emptySet()
                }
            )
            Text(
                text = when {
                    selectedFiles.isNotEmpty() -> "${selectedFiles.size} selected"
                    filters.isNarrowing -> "${clips.size} of ${fileCount(folderClips.size)}"
                    else -> fileCount(clips.size)
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            IconButton(
                enabled = selectedFiles.isNotEmpty(),
                onClick = {
                    viewModel.uploadRecordings(selectedFiles)
                    selectedFiles = emptySet()
                }
            ) { Icon(Icons.Filled.Upload, contentDescription = "Upload selected") }
            IconButton(
                enabled = selectedFiles.isNotEmpty(),
                onClick = { filesPendingDelete = selectedFiles }
            ) { Icon(Icons.Filled.Delete, contentDescription = "Delete selected") }
        }

        if (clips.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "No recordings match these filters.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = ::clearFilters) { Text("Clear filters") }
            }
            return@Column
        }

        // Two clips side by side once each gets about a phone's width.
        val columns = if (LocalConfiguration.current.screenWidthDp >= TWO_CLIP_COLUMNS_DP) 2 else 1
        LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxSize()) {
            items(clips, key = { it.file.absolutePath }) { item ->
                Column {
                    ClipRow(
                        item = item,
                        details = state.clipDetails[item.file.absolutePath],
                        progress = state.uploadProgress[item.file.name],
                        isChecked = item.file in selectedFiles,
                        now = now,
                        onCheckedChange = { isChecked ->
                            selectedFiles = if (isChecked) selectedFiles + item.file else selectedFiles - item.file
                        },
                        onOpen = { previewIndex = clips.indexOf(item) },
                        onUpload = { viewModel.uploadRecordings(listOf(item.file)) },
                        onShare = { shareClip(context, item.file) },
                        onDelete = { filesPendingDelete = setOf(item.file) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    // The last clip in the list was deleted from the preview: back to the list.
    LaunchedEffect(clips.isEmpty()) { if (clips.isEmpty()) previewIndex = null }
    previewIndex?.takeIf { clips.isNotEmpty() }?.let { index ->
        ClipPreview(
            clips = clips,
            startIndex = index.coerceIn(0, clips.lastIndex),
            clipDetails = state.clipDetails,
            uploadProgress = state.uploadProgress,
            now = now,
            onPageChange = { previewIndex = it },
            onClose = { previewIndex = null },
            onUpload = { viewModel.uploadRecordings(listOf(it.file)) },
            onShare = { shareClip(context, it.file) },
            onDelete = { filesPendingDelete = setOf(it.file) }
        )
    }

    filesPendingDelete?.let { files ->
        ConfirmDialog(
            title = if (files.size == 1) "Delete recording?" else "Delete ${files.size} recordings?",
            message = "You can't get it back after this.",
            confirmText = "Delete",
            onConfirm = {
                viewModel.deleteRecordings(files)
                selectedFiles = selectedFiles - files
                filesPendingDelete = null
            },
            onDismiss = { filesPendingDelete = null },
            isDestructive = true
        )
    }
}

private const val TWO_CLIP_COLUMNS_DP = 780
