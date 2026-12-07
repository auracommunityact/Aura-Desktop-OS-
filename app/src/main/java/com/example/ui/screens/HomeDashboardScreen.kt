package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.AuthUser
import com.example.domain.model.ServerHealthState
import com.example.domain.model.SessionRecord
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
import com.example.ui.theme.AuraSuccess
import com.example.ui.theme.AuraViolet
import com.example.ui.theme.AuraWarning
import com.example.ui.viewmodel.DashboardViewModel

private data class RemoteUbuntuApp(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

private val REMOTE_UBUNTU_APPS = listOf(
    RemoteUbuntuApp("xfce4-terminal", "Terminal", "Bash Shell", Icons.Filled.Terminal, Color(0xFF10B981)),
    RemoteUbuntuApp("thunar", "Thunar", "File Manager", Icons.Filled.Folder, Color(0xFF38BDF8)),
    RemoteUbuntuApp("firefox", "Firefox", "Web Browser", Icons.Filled.Public, Color(0xFFF97316)),
    RemoteUbuntuApp("chromium", "Chromium", "Web Browser", Icons.Filled.Code, Color(0xFF60A5FA)),
    RemoteUbuntuApp("libreoffice", "LibreOffice", "Office Suite", Icons.Filled.Description, Color(0xFFA78BFA)),
    RemoteUbuntuApp("gimp", "GIMP", "Image Editor", Icons.Filled.Image, Color(0xFFF472B6)),
    RemoteUbuntuApp("vlc", "VLC", "Media Player", Icons.Filled.PlayCircle, Color(0xFFFBBF24))
)

@Composable
fun HomeDashboardScreen(
    user: AuthUser,
    viewModel: DashboardViewModel,
    snackbarHostState: SnackbarHostState,
    onStartDesktop: (sessionId: String?, launchApp: String?) -> Unit,
    onOpenFiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAssistant: () -> Unit
) {
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val sessionsState by viewModel.recentSessions.collectAsStateWithLifecycle()
    val serverHealth by viewModel.serverHealth.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!user.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = user.photoUrl,
                                contentDescription = "Operator avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, AuraViolet, CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(AuraViolet.copy(alpha = 0.25f))
                                    .border(1.5.dp, AuraViolet, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = user.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AuraViolet
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Welcome, ${user.displayName.substringBefore(' ')}",
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "AURA DESKTOP OS • Ubuntu 24.04 Workspace",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = { viewModel.refreshServerStatus() },
                            modifier = Modifier.testTag("dashboard_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh server status")
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("dashboard_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Open Settings")
                        }
                    }
                }
            }

            // Server Availability & Connection Quality Card
            item {
                AuraGlassCard(highlighted = serverHealth is ServerHealthState.Online) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "UBUNTU HOST STATUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraCyan
                        )
                        when (val health = serverHealth) {
                            ServerHealthState.NotConfigured -> AuraStatusPill("NOT CONFIGURED", StatusTone.WARNING)
                            ServerHealthState.Checking -> AuraStatusPill("CHECKING", StatusTone.INFO)
                            is ServerHealthState.Online -> AuraStatusPill("ONLINE • ${health.status.latencyMs}ms", StatusTone.ONLINE)
                            is ServerHealthState.Unavailable -> AuraStatusPill("UNAVAILABLE", StatusTone.ERROR)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    when (val health = serverHealth) {
                        ServerHealthState.NotConfigured -> {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = AuraWarning,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Remote Ubuntu control API is not configured",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Configure your HTTPS control server URL in Settings to connect to a real Ubuntu 24.04 XFCE4 node via WSS noVNC.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            AuraOutlinedActionButton(
                                text = "Configure Server URL",
                                icon = Icons.Filled.Tune,
                                onClick = onOpenSettings,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "dashboard_configure_server_button"
                            )
                        }

                        ServerHealthState.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "Querying ${settings.serverApiUrl}...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is ServerHealthState.Online -> {
                            val s = health.status
                            val quality = when {
                                s.latencyMs < 60 -> "Excellent (${s.latencyMs} ms)"
                                s.latencyMs < 150 -> "Good (${s.latencyMs} ms)"
                                else -> "High Latency (${s.latencyMs} ms)"
                            }
                            Text(
                                text = "${s.nodeName} • ${s.ubuntuVersion} (${s.desktopEnvironment})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MetricChip("Region", s.region, Modifier.weight(1f))
                                MetricChip("Quality", quality, Modifier.weight(1f))
                                MetricChip("Slots", "${s.activeSessions}/${s.maxSessions}", Modifier.weight(1f))
                            }
                        }

                        is ServerHealthState.Unavailable -> {
                            Text(
                                text = "Remote server unreachable",
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraError
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = health.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AuraOutlinedActionButton(
                                    text = "Retry",
                                    icon = Icons.Filled.Refresh,
                                    onClick = { viewModel.refreshServerStatus() },
                                    modifier = Modifier.weight(1f),
                                    testTag = "dashboard_retry_status_button"
                                )
                                AuraOutlinedActionButton(
                                    text = "Server URL",
                                    icon = Icons.Filled.Settings,
                                    onClick = onOpenSettings,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Desktop Launch / Resume Control Card
            item {
                val isOnline = serverHealth is ServerHealthState.Online
                val currentActive = activeSession
                AuraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "REMOTE WORKSPACE",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraViolet
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (currentActive != null) {
                                    "Session ${currentActive.sessionId.take(12)} (${currentActive.status})"
                                } else {
                                    "Ubuntu XFCE4 Desktop Session"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = if (currentActive != null) {
                                    "${currentActive.resolution} • ${currentActive.serverNode}"
                                } else if (isOnline) {
                                    "Ready to provision secure WSS noVNC stream."
                                } else {
                                    "Connect a configured Ubuntu server to start or resume."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(AuraViolet.copy(alpha = 0.25f), AuraCyan.copy(alpha = 0.2f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Computer,
                                contentDescription = null,
                                tint = AuraCyan
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuraGradientButton(
                            text = if (currentActive != null) "Resume Desktop" else "Start Desktop",
                            icon = Icons.Filled.PlayArrow,
                            enabled = isOnline && !isBusy,
                            isLoading = isBusy,
                            onClick = { onStartDesktop(currentActive?.sessionId, null) },
                            modifier = Modifier.weight(1f),
                            testTag = "start_desktop_button"
                        )
                        if (currentActive != null) {
                            AuraOutlinedActionButton(
                                text = "Stop",
                                icon = Icons.Filled.Stop,
                                enabled = !isBusy,
                                onClick = { viewModel.stopActiveSession(currentActive.sessionId) },
                                testTag = "stop_desktop_button"
                            )
                        }
                    }
                }
            }

            // Remote Ubuntu Server Apps
            item {
                val isOnline = serverHealth is ServerHealthState.Online
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "REMOTE LINUX APPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isOnline) "Executes on Ubuntu host" else "Requires live server",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(REMOTE_UBUNTU_APPS, key = { it.id }) { app ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .width(126.dp)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        if (isOnline) {
                                            onStartDesktop(activeSession?.sessionId, app.id)
                                        } else {
                                            onOpenSettings()
                                        }
                                    }
                                    .testTag("remote_app_${app.id}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(app.accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = app.icon,
                                            contentDescription = app.title,
                                            tint = app.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = app.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Storage Quota & Quick Utilities
            item {
                val liveStatus = (serverHealth as? ServerHealthState.Online)?.status
                val profile = (profileState as? UiState.Success)?.data
                val usedBytes = liveStatus?.storageUsedBytes ?: profile?.storageUsedBytes ?: 0L
                val quotaBytes = liveStatus?.storageQuotaBytes ?: profile?.storageQuotaBytes ?: 0L

                AuraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = null,
                                tint = AuraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "REMOTE HOME STORAGE",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraCyan
                            )
                        }
                        Text(
                            text = if (quotaBytes > 0L) {
                                "${formatBytes(usedBytes)} / ${formatBytes(quotaBytes)}"
                            } else {
                                "Unavailable until connected"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val progress = if (quotaBytes > 0L) (usedBytes.toFloat() / quotaBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = AuraViolet,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AuraOutlinedActionButton(
                            text = "Remote Files",
                            icon = Icons.Filled.Folder,
                            onClick = onOpenFiles,
                            modifier = Modifier.weight(1f),
                            testTag = "dashboard_open_files_button"
                        )
                        AuraOutlinedActionButton(
                            text = "AI Linux Ops",
                            icon = Icons.Filled.Terminal,
                            onClick = onOpenAssistant,
                            modifier = Modifier.weight(1f),
                            testTag = "dashboard_open_ai_button"
                        )
                    }
                }
            }

            // Recent Sessions (from real Firestore session metadata)
            item {
                Text(
                    text = "RECENT SESSIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (val state = sessionsState) {
                UiState.Loading -> {
                    item {
                        AuraGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Loading session metadata...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        AuraGlassCard {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraError
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            AuraGlassCard {
                                Text(
                                    text = "No remote Ubuntu sessions recorded yet.",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Once your control API is configured and you launch a desktop session, real session telemetry appears here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(state.data, key = { it.id }) { session ->
                            SessionHistoryRow(
                                session = session,
                                canResume = serverHealth is ServerHealthState.Online && session.status != "STOPPED",
                                onResume = { onStartDesktop(session.remoteSessionId, null) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SessionHistoryRow(
    session: SessionRecord,
    canResume: Boolean,
    onResume: () -> Unit
) {
    AuraGlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${session.serverNode} • ${session.desktopEnv}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${session.resolution} • ${formatEpochMs(session.startedAtEpochMs)} • ${session.lastLatencyMs}ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            if (canResume) {
                AuraOutlinedActionButton(
                    text = "Resume",
                    onClick = onResume
                )
            } else {
                val tone = when (session.status) {
                    "RUNNING" -> StatusTone.ONLINE
                    "PAUSED" -> StatusTone.WARNING
                    "ERROR" -> StatusTone.ERROR
                    else -> StatusTone.INFO
                }
                AuraStatusPill(session.status, tone)
            }
        }
    }
}
