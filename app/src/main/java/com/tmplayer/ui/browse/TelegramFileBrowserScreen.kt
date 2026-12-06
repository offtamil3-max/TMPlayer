package com.tmplayer.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tmplayer.data.TelegramFile
import com.tmplayer.data.TelegramFileKind
import com.tmplayer.data.TelegramFileSort
import java.text.DateFormat
import java.util.Date

/**
 * First file-manager presentation for a single Telegram chat.
 *
 * This is deliberately a separate destination from the existing video grid: it consumes the
 * paged attachment model and leaves playback to the caller, so the established player path stays
 * untouched. The caller decides how each TelegramFile is opened (video player, photo viewer,
 * document handler, or a permission-aware save action).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TelegramFileBrowserScreen(
    chatId: Long,
    chatTitle: String,
    onBack: () -> Unit,
    onOpenFile: (TelegramFile) -> Unit,
    modifier: Modifier = Modifier,
    fileViewModel: TelegramFileListViewModel = viewModel(key = "telegram-files-$chatId"),
) {
    val state by fileViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(chatId) {
        fileViewModel.openChat(chatId)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(chatTitle, maxLines = 1) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
                actions = {
                    TextButton(onClick = fileViewModel::refresh, enabled = !state.loading) {
                        Text("Refresh")
                    }
                },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = fileViewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search files") },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.kind == null,
                    onClick = { fileViewModel.setKind(null) },
                    label = { Text("All") },
                )
                FilterChip(
                    selected = state.kind == TelegramFileKind.Photo,
                    onClick = { fileViewModel.setKind(TelegramFileKind.Photo) },
                    label = { Text("Photos") },
                )
                FilterChip(
                    selected = state.kind == TelegramFileKind.Video,
                    onClick = { fileViewModel.setKind(TelegramFileKind.Video) },
                    label = { Text("Videos") },
                )
                FilterChip(
                    selected = state.kind == TelegramFileKind.Audio,
                    onClick = { fileViewModel.setKind(TelegramFileKind.Audio) },
                    label = { Text("Audio") },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.kind == TelegramFileKind.Document,
                    onClick = { fileViewModel.setKind(TelegramFileKind.Document) },
                    label = { Text("Documents") },
                )
                FilterChip(
                    selected = state.kind == TelegramFileKind.Archive,
                    onClick = { fileViewModel.setKind(TelegramFileKind.Archive) },
                    label = { Text("Archives") },
                )
                FilterChip(
                    selected = state.downloadedOnly,
                    onClick = { fileViewModel.setDownloadedOnly(!state.downloadedOnly) },
                    label = { Text("Downloaded") },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${state.visibleFiles.size} files",
                    style = MaterialTheme.typography.labelLarge,
                )
                TextButton(
                    onClick = {
                        val next = when (state.sort) {
                            TelegramFileSort.Newest -> TelegramFileSort.Name
                            TelegramFileSort.Name -> TelegramFileSort.Largest
                            TelegramFileSort.Largest -> TelegramFileSort.Oldest
                            TelegramFileSort.Oldest -> TelegramFileSort.Smallest
                            TelegramFileSort.Smallest -> TelegramFileSort.Newest
                        }
                        fileViewModel.setSort(next)
                    },
                ) {
                    Text("Sort: ${state.sort.name}")
                }
            }

            when {
                state.loading && state.files.isEmpty() -> {
                    CircularProgressIndicator()
                }
                state.error != null && state.files.isEmpty() -> {
                    Text(state.error ?: "Could not load files")
                    TextButton(onClick = fileViewModel::refresh) { Text("Try again") }
                }
                state.visibleFiles.isEmpty() -> {
                    Text(
                        if (state.files.isEmpty()) "No attachments in this chat yet"
                        else "No files match this filter",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(state.visibleFiles, key = { it.id }) { file ->
                            TelegramFileRow(file = file, onClick = { onOpenFile(file) })
                        }
                        if (!state.done) {
                            item(key = "load-more") {
                                TextButton(
                                    onClick = fileViewModel::loadMore,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !state.loadingMore,
                                ) {
                                    if (state.loadingMore) CircularProgressIndicator()
                                    else Text("Load more")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramFileRow(
    file: TelegramFile,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(file.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 2)
        Text(
            text = "${file.kind.name}  •  ${formatTelegramFileSize(file.sizeBytes)}  •  ${formatTelegramFileDate(file.date)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (file.caption.isNotBlank()) {
            Text(
                file.caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        if (!file.canBeSaved) {
            Text(
                "Saving is restricted by this Telegram chat or message",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun formatTelegramFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Size unknown"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (unit == 0) "${value.toLong()} ${units[unit]}"
    else String.format(java.util.Locale.ROOT, "%.1f %s", value, units[unit])
}

private fun formatTelegramFileDate(seconds: Int): String =
    if (seconds <= 0) "Date unknown"
    else DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(seconds.toLong() * 1000L))
