package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.RemoteFileItemDto
import com.example.domain.model.TransferDirection
import com.example.domain.model.UiState
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraGradientButton
import com.example.ui.components.AuraOutlinedActionButton
import com.example.ui.components.AuraStatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.formatBytes
import com.example.ui.components.formatEpochMs
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraError
import com.example.ui.theme.AuraViolet
import com.example.ui.viewmodel.FilesViewModel

@Composable
fun FilesScreen(
    viewModel: FilesViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit
) {
    val currentPath by viewModel.currentPath.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val activeTransfer by viewModel.activeTransfer.collectAsStateWithLifecycle()
    val transferHistory by viewModel.transferHistory.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var pendingDownloadTarget by remember { mutableStateOf<RemoteFileItemDto?>(null) }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadFromUri(uri)
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val target = pendingDownloadTarget
        if (uri != null && target != null) {
            viewModel.downloadToUri(target.path, target.name, uri)
        }
        pendingDownloadTarget = null
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Remote Home Files", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Path: $currentPath",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row {
                        if (currentPath != "~" && currentPath.contains('/')) {
                            IconButton(onClick = { viewModel.navigateUp() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Parent folder")
                            }
                        }
                        IconButton(
                            onClick = { viewModel.loadDirectory(currentPath) },
                            modifier = Modifier.testTag("files_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh files")
                        }
                    }
                }
            }

            item {
                AuraGradientButton(
                    text = "Upload File from Android",
                    icon = Icons.Filled.CloudUpload,
                    onClick = { uploadLauncher.launch(arrayOf("*/*")) },
                    testTag = "files_upload_button"
                )
            }

            activeTransfer?.let { transfer ->
                item {
                    AuraGlassCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (transfer.direction == TransferDirection.UPLOAD) "Uploading" else "Downloading"}: ${transfer.fileName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (transfer.errorMessage != null) {
                                    Text(
                                        text = transfer.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AuraError
                                    )
                                } else {
                                    Text(
                                        text = "${transfer.progressPercent}% (${formatBytes(transfer.bytesTransferred)} / ${formatBytes(transfer.totalBytes)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (transfer.isInProgress) viewModel.cancelActiveTransfer()
                                    else viewModel.dismissTransferError()
                                },
                                modifier = Modifier.testTag("files_cancel_transfer")
                            ) {
                                Icon(Icons.Filled.Cancel, contentDescription = "Cancel transfer")
                            }
                        }
                        if (transfer.isInProgress) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { transfer.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            when (val state = filesState) {
                UiState.Loading -> {
                    item {
                        AuraGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Fetching remote directory listing...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        AuraGlassCard {
                            Text(
                                text = "Remote File Access Unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraError
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AuraOutlinedActionButton(
                                    text = "Retry",
                                    icon = Icons.Filled.Refresh,
                                    onClick = { viewModel.loadDirectory(currentPath) },
                                    modifier = Modifier.weight(1f)
                                )
                                AuraOutlinedActionButton(
                                    text = "Settings",
                                    icon = Icons.Filled.Settings,
                                    onClick = onOpenSettings,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val itemsList = state.data.items
                    if (itemsList.isEmpty()) {
                        item {
                            AuraGlassCard {
                                Text("Directory is empty", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Tap Upload File from Android to send files into your Ubuntu home folder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(itemsList, key = { it.path }) { item ->
                            AuraGlassCard(
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.clickable(enabled = item.directory) {
                                    if (item.directory) {
                                        viewModel.loadDirectory(item.path)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (item.directory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                            contentDescription = if (item.directory) "Folder" else "File",
                                            tint = if (item.directory) AuraCyan else AuraViolet,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (item.directory) {
                                                    "Directory • ${formatEpochMs(item.modifiedAtEpochMs)}"
                                                } else {
                                                    "${formatBytes(item.sizeBytes)} • ${item.mimeType}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (!item.directory) {
                                        IconButton(
                                            onClick = {
                                                pendingDownloadTarget = item
                                                downloadLauncher.launch(item.name)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CloudDownload,
                                                contentDescription = "Download ${item.name}",
                                                tint = AuraCyan
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "RECENT FILE TRANSFERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (val history = transferHistory) {
                is UiState.Success -> {
                    if (history.data.isEmpty()) {
                        item {
                            AuraGlassCard {
                                Text(
                                    text = "No file transfers recorded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(history.data, key = { it.id }) { record ->
                            AuraGlassCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(record.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${record.direction} • ${formatBytes(record.sizeBytes)} • ${record.mimeType}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    AuraStatusPill(
                                        label = record.status,
                                        tone = when (record.status) {
                                            "COMPLETED" -> StatusTone.ONLINE
                                            "CANCELLED" -> StatusTone.WARNING
                                            else -> StatusTone.ERROR
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
