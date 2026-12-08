package com.example.win10.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.win10.manager.AccountUiState
import com.example.win10.model.PersonalizationState
import com.example.win10.model.SystemTelemetry
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.theme.LocalWin10Colors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Win10OobeWelcomeScreen(
    onGetStarted: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF005A9E))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Win10StartLogoIcon(tint = Color.White, size = 56.dp)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Welcome to Aura Desktop OS",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.Light
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Windows 10 PC Simulator for Android • Developed by Aura Community ACT",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Let's set up your local PC account. Your password and optional PIN are securely hashed on this device — no internet connection required.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = onGetStarted,
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 200.dp)
                    .testTag("oobe_get_started_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF005A9E)
                ),
                shape = MaterialTheme.shapes.small
            ) {
                Text("Next — Create Local Account", fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next")
            }
        }
    }
}

@Composable
fun Win10OobeAccountSetupScreen(
    authError: String?,
    onCreateAccount: (displayName: String, password: String, confirm: String, pin: String?, avatarIndex: Int) -> Unit,
    onToggleKeyboard: () -> Unit,
    keyEvents: SharedFlow<VirtualKeyEvent>
) {
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var avatarIndex by remember { mutableIntStateOf(0) }
    var activeField by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        keyEvents.collect { event ->
            when (event) {
                is VirtualKeyEvent.Text -> when (activeField) {
                    0 -> displayName += event.value
                    1 -> password += event.value
                    2 -> confirmPassword += event.value
                    3 -> if (event.value.all { it.isDigit() }) pin += event.value
                }
                VirtualKeyEvent.Backspace -> when (activeField) {
                    0 -> displayName = displayName.dropLast(1)
                    1 -> password = password.dropLast(1)
                    2 -> confirmPassword = confirmPassword.dropLast(1)
                    3 -> pin = pin.dropLast(1)
                }
                VirtualKeyEvent.Enter -> {
                    if (activeField < 3) activeField++ else onCreateAccount(displayName, password, confirmPassword, pin, avatarIndex)
                }
                else -> Unit
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF004E8C))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .background(Color(0xFF1A1A1A).copy(alpha = 0.94f))
                .border(1.dp, Color.White.copy(alpha = 0.2f))
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Who's going to use this PC?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Create a local administrator account (offline & salted PBKDF2-SHA256)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
                IconButton(
                    onClick = onToggleKeyboard,
                    modifier = Modifier.testTag("oobe_keyboard_toggle")
                ) {
                    Icon(Icons.Filled.Keyboard, contentDescription = "Toggle on-screen keyboard", tint = Color.White)
                }
            }

            Text("Choose profile picture", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0..5) {
                    Box(
                        modifier = Modifier
                            .clickable { avatarIndex = i }
                            .border(
                                width = if (avatarIndex == i) 2.5.dp else 0.dp,
                                color = if (avatarIndex == i) Color(0xFF4CC2FF) else Color.Transparent
                            )
                            .padding(2.dp)
                            .testTag("oobe_avatar_$i")
                    ) {
                        UserAccountAvatar(avatarIndex = i, size = 44.dp)
                    }
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF4CC2FF),
                unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                focusedLabelColor = Color(0xFF4CC2FF),
                unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it; activeField = 0 },
                label = { Text("User Name (e.g. Alex)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("oobe_username_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; activeField = 1 },
                    label = { Text("Password (min 4 chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("oobe_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; activeField = 2 },
                    label = { Text("Confirm Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("oobe_confirm_password_input")
                )
            }

            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.all { ch -> ch.isDigit() } && it.length <= 8) { pin = it; activeField = 3 } },
                label = { Text("Optional Quick PIN (4+ digits)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    onCreateAccount(displayName, password, confirmPassword, pin, avatarIndex)
                }),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("oobe_pin_input")
            )

            if (!authError.isNullOrBlank()) {
                Text(
                    text = authError,
                    color = Color(0xFFFF6B6B),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = { onCreateAccount(displayName, password, confirmPassword, pin, avatarIndex) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("oobe_create_account_submit"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0078D7)),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Create Account & Enter Desktop", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun Win10LockScreen(
    personalization: PersonalizationState,
    telemetry: SystemTelemetry,
    onUnlock: () -> Unit
) {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val timeText = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val dateText = remember(nowMs) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(nowMs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onUnlock)
            .testTag("lock_screen_surface")
    ) {
        Win10WallpaperBackground(personalization = personalization)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.22f))
                .safeDrawingPadding()
                .padding(32.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Text(
                    text = timeText,
                    fontSize = 68.sp,
                    fontWeight = FontWeight.Light,
                    color = Color.White
                )
                Text(
                    text = dateText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color.White.copy(alpha = 0.92f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    Text(
                        text = "Tap or click anywhere to sign in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (telemetry.wifiConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                    contentDescription = telemetry.networkLabel,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = "Battery ${telemetry.batteryPercent}%",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("${telemetry.batteryPercent}%", color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun Win10LoginScreen(
    accountState: AccountUiState,
    personalization: PersonalizationState,
    onSelectAccount: (String) -> Unit,
    onSignIn: (accountId: String, secret: String, usePin: Boolean) -> Unit,
    onToggleKeyboard: () -> Unit,
    onBackToLock: () -> Unit,
    keyEvents: SharedFlow<VirtualKeyEvent>
) {
    val selected = accountState.selectedLoginAccount
    val hasPin = selected?.pinHash != null
    var usePin by remember(selected?.id, hasPin) { mutableStateOf(hasPin) }
    var secretInput by remember(selected?.id, usePin) { mutableStateOf("") }

    LaunchedEffect(selected?.id, usePin) {
        keyEvents.collect { event ->
            when (event) {
                is VirtualKeyEvent.Text -> {
                    if (!usePin || event.value.all { it.isDigit() }) {
                        secretInput += event.value
                    }
                }
                VirtualKeyEvent.Backspace -> secretInput = secretInput.dropLast(1)
                VirtualKeyEvent.Enter -> {
                    if (selected != null) onSignIn(selected.id, secretInput, usePin)
                }
                else -> Unit
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Win10WallpaperBackground(personalization = personalization)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .safeDrawingPadding()
                .padding(24.dp)
        ) {
            if (selected != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 340.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UserAccountAvatar(avatarIndex = selected.avatarIndex, size = 104.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = selected.displayName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = secretInput,
                            onValueChange = { secretInput = it },
                            placeholder = { Text(if (usePin) "PIN" else "Password", color = Color.White.copy(alpha = 0.65f)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (usePin) KeyboardType.NumberPassword else KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                onSignIn(selected.id, secretInput, usePin)
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Color(0xCC1E1E1E),
                                unfocusedContainerColor = Color(0xB31E1E1E),
                                focusedBorderColor = Color(0xFF4CC2FF),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("login_secret_input")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { onSignIn(selected.id, secretInput, usePin) },
                            modifier = Modifier
                                .size(54.dp)
                                .background(Color(0xFF0078D7))
                                .testTag("login_submit_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Sign in",
                                tint = Color.White
                            )
                        }
                    }

                    if (!accountState.authError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = accountState.authError,
                            color = Color(0xFFFF8A8A),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (hasPin) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { usePin = !usePin }) {
                            Text(
                                text = if (usePin) "Sign-in options: Use Password instead" else "Sign-in options: Use PIN instead",
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // Switch User list (bottom-left, classic Windows 10 position)
            if (accountState.accounts.size > 1) {
                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accountState.accounts.forEach { acc ->
                        val isSelected = acc.id == selected?.id
                        Row(
                            modifier = Modifier
                                .background(if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { onSelectAccount(acc.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAccountAvatar(avatarIndex = acc.avatarIndex, size = 32.dp)
                            Text(acc.displayName, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Bottom-right accessibility keyboard & lock/power buttons
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onToggleKeyboard,
                    modifier = Modifier.testTag("login_keyboard_button")
                ) {
                    Icon(Icons.Filled.Keyboard, contentDescription = "On-screen keyboard", tint = Color.White)
                }
                IconButton(
                    onClick = onBackToLock,
                    modifier = Modifier.testTag("login_power_button")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Return to lock screen", tint = Color.White)
                }
            }
        }
    }
}
