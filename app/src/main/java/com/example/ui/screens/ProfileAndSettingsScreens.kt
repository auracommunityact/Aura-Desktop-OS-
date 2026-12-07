package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.AuthUser
import com.example.domain.model.DesktopSettings
import com.example.domain.model.KeyboardLayout
import com.example.domain.model.PlanTier
import com.example.domain.model.ResolutionPreset
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraGradientButton
import com.example.ui.components.AuraOutlinedActionButton
import com.example.ui.components.AuraStatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.formatBytes
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraThemeMode
import com.example.ui.theme.AuraViolet
import com.example.ui.viewmodel.SettingsViewModel
import java.util.Locale

@Composable
fun ProfileScreen(
    user: AuthUser,
    viewModel: SettingsViewModel,
    onOpenSettings: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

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
            item {
                Text("Operator Profile", style = MaterialTheme.typography.headlineMedium)
            }

            item {
                AuraGlassCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!user.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = user.photoUrl,
                                contentDescription = "User photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, AuraViolet, CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(AuraViolet.copy(alpha = 0.25f))
                                    .border(2.dp, AuraViolet, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = user.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = AuraViolet
                                )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = user.email ?: "Google Authenticated Account",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            val tier = PlanTier.fromRaw(profile?.planTier)
                            AuraStatusPill(tier.label, StatusTone.INFO)
                        }
                    }
                }
            }

            item {
                AuraGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = AuraCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ACCOUNT & STORAGE METADATA", style = MaterialTheme.typography.labelMedium, color = AuraCyan)
                    }
                    Spacer(Modifier.height(10.dp))
                    ProfileInfoRow("Operator UID", user.uid.take(16) + "...")
                    ProfileInfoRow(
                        "Control API",
                        settings.serverApiUrl.ifBlank { "Not configured" }
                    )
                    ProfileInfoRow(
                        "Storage Used",
                        if ((profile?.storageQuotaBytes ?: 0L) > 0L) {
                            "${formatBytes(profile?.storageUsedBytes ?: 0L)} / ${formatBytes(profile?.storageQuotaBytes ?: 0L)}"
                        } else {
                            "Synced upon server connection"
                        }
                    )
                    ProfileInfoRow("Resolution Preset", ResolutionPreset.fromRaw(settings.resolutionPreset).label)
                    ProfileInfoRow("Keyboard Layout", KeyboardLayout.fromRaw(settings.keyboardLayout).label)
                }
            }

            item {
                AuraOutlinedActionButton(
                    text = "Desktop & Connection Settings",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "profile_open_settings_button"
                )
            }

            item {
                AuraOutlinedActionButton(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Filled.Logout,
                    onClick = { viewModel.signOut() },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "profile_sign_out_button"
                )
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userId: String,
    viewModel: SettingsViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: (() -> Unit)? = null
) {
    val saved by viewModel.settings.collectAsStateWithLifecycle()
    val saveMessage by viewModel.saveMessage.collectAsStateWithLifecycle()

    var serverUrl by remember(saved.serverApiUrl) { mutableStateOf(saved.serverApiUrl) }
    var resolution by remember(saved.resolutionPreset) { mutableStateOf(ResolutionPreset.fromRaw(saved.resolutionPreset)) }
    var fullscreenPreferred by remember(saved.fullscreenPreferred) { mutableStateOf(saved.fullscreenPreferred) }
    var touchpadSensitivity by remember(saved.touchpadSensitivity) { mutableDoubleStateOf(saved.touchpadSensitivity) }
    var pointerSpeed by remember(saved.pointerSpeed) { mutableDoubleStateOf(saved.pointerSpeed) }
    var keyboardLayout by remember(saved.keyboardLayout) { mutableStateOf(KeyboardLayout.fromRaw(saved.keyboardLayout)) }
    var autoReconnect by remember(saved.autoReconnect) { mutableStateOf(saved.autoReconnect) }
    var themeMode by remember(saved.themeMode) { mutableStateOf(AuraThemeMode.fromRaw(saved.themeMode)) }

    LaunchedEffect(saveMessage) {
        val msg = saveMessage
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
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Text("Desktop & Connection Settings", style = MaterialTheme.typography.headlineMedium)
                }
            }

            item {
                AuraGlassCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Cloud, contentDescription = null, tint = AuraCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("UBUNTU CONTROL API ENDPOINT", style = MaterialTheme.typography.labelMedium, color = AuraCyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Enter the HTTPS base URL of your Aura Linux control server (hosts /api/v1/sessions, /api/v1/files, and issues short-lived WSS noVNC tickets). Leave blank if not yet deployed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Server API URL (HTTPS)") },
                        placeholder = { Text("https://ubuntu-gateway.example.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_server_url_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            item {
                AuraGlassCard {
                    Text("DISPLAY & ORIENTATION", style = MaterialTheme.typography.labelMedium, color = AuraViolet)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResolutionPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = resolution == preset,
                                onClick = { resolution = preset },
                                leadingIcon = if (resolution == preset) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                } else null,
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Full-screen Desktop Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Hide Android system bars when viewing XFCE4",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = fullscreenPreferred,
                            onCheckedChange = { fullscreenPreferred = it }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Reconnect WSS Stream", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Automatically retry WebSocket gateway on network drop",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoReconnect,
                            onCheckedChange = { autoReconnect = it }
                        )
                    }
                }
            }

            item {
                AuraGlassCard {
                    Text("TOUCHPAD, MOUSE & KEYBOARD", style = MaterialTheme.typography.labelMedium, color = AuraViolet)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = String.format(Locale.US, "Touchpad Sensitivity: %.1fx", touchpadSensitivity),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Slider(
                        value = touchpadSensitivity.toFloat(),
                        onValueChange = { touchpadSensitivity = it.toDouble() },
                        valueRange = 0.5f..3.0f
                    )
                    Text(
                        text = String.format(Locale.US, "Mouse Pointer Speed: %.1fx", pointerSpeed),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Slider(
                        value = pointerSpeed.toFloat(),
                        onValueChange = { pointerSpeed = it.toDouble() },
                        valueRange = 0.5f..3.0f
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Keyboard Layout", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KeyboardLayout.entries.forEach { layout ->
                            FilterChip(
                                selected = keyboardLayout == layout,
                                onClick = { keyboardLayout = layout },
                                label = { Text(layout.label) }
                            )
                        }
                    }
                }
            }

            item {
                AuraGlassCard {
                    Text("APPEARANCE THEME", style = MaterialTheme.typography.labelMedium, color = AuraCyan)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AuraThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { themeMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            item {
                AuraGradientButton(
                    text = "Save & Sync Preferences",
                    icon = Icons.Filled.Save,
                    testTag = "settings_save_button",
                    onClick = {
                        viewModel.saveSettings(
                            DesktopSettings(
                                id = "desktop",
                                userId = userId,
                                serverApiUrl = serverUrl.trim(),
                                resolutionPreset = resolution.name,
                                fullscreenPreferred = fullscreenPreferred,
                                touchpadSensitivity = touchpadSensitivity,
                                pointerSpeed = pointerSpeed,
                                keyboardLayout = keyboardLayout.name,
                                autoReconnect = autoReconnect,
                                themeMode = themeMode.name
                            )
                        )
                    }
                )
            }
        }
    }
}
