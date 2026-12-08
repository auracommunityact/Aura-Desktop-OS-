package com.example.win10.ui.shell

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.win10.manager.AccountUiState
import com.example.win10.model.PersonalizationState
import com.example.win10.model.SystemTelemetry
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.theme.CorexPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CorexBrandMark(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.08f
        val gap = w * 0.09f
        val cellW = (w - pad * 2f - gap) / 2f
        val cellH = (h - pad * 2f - gap) / 2f

        // Subtle ambient core glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    CorexPalette.ElectricCyan.copy(alpha = 0.28f),
                    CorexPalette.CoreBlue.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(w / 2f, h / 2f),
                radius = w * 0.62f
            )
        )

        // Four precision COREX desktop quadrants
        drawRect(
            color = CorexPalette.CoreBlue,
            topLeft = Offset(pad, pad),
            size = Size(cellW, cellH)
        )
        drawRect(
            color = CorexPalette.ElectricCyan,
            topLeft = Offset(pad + cellW + gap, pad),
            size = Size(cellW, cellH)
        )
        drawRect(
            color = CorexPalette.CoreBlue.copy(alpha = 0.85f),
            topLeft = Offset(pad, pad + cellH + gap),
            size = Size(cellW, cellH)
        )
        drawRect(
            color = CorexPalette.PureWhite,
            topLeft = Offset(pad + cellW + gap, pad + cellH + gap),
            size = Size(cellW, cellH)
        )
    }
}

@Composable
fun CorexBootSplashScreen(
    isDataReady: Boolean,
    onBootComplete: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }
    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "corex_boot_alpha"
    )
    val spinTransition = rememberInfiniteTransition(label = "corex_boot_spinner")
    val ringAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "corex_boot_ring"
    )

    LaunchedEffect(Unit) {
        revealed = true
    }

    LaunchedEffect(isDataReady) {
        if (isDataReady) {
            delay(1350L)
            onBootComplete()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF182238),
                        CorexPalette.MidnightBlack,
                        Color(0xFF090B12)
                    )
                )
            )
            .safeDrawingPadding()
            .testTag("corex_boot_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .alpha(contentAlpha)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CorexBrandMark(size = 76.dp)
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "COREX",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp,
                color = CorexPalette.PureWhite
            )
            Text(
                text = "DESKTOP",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 8.sp,
                color = CorexPalette.ElectricCyan
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "The Core of Computing.",
                style = MaterialTheme.typography.bodyLarge,
                color = CorexPalette.Silver
            )
            Spacer(modifier = Modifier.height(28.dp))

            // Smooth Windows/COREX circular boot indicator
            Canvas(modifier = Modifier.size(34.dp)) {
                drawArc(
                    color = CorexPalette.MidnightBorder,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            CorexPalette.CoreBlue,
                            CorexPalette.ElectricCyan,
                            CorexPalette.PureWhite
                        )
                    ),
                    startAngle = ringAngle,
                    sweepAngle = 120f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .alpha(contentAlpha)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "A PRODUCT BY AURA COMMUNITY ACT",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.8.sp,
                color = CorexPalette.Silver
            )
            Text(
                text = "Version 1.0 | Desktop Environment",
                style = MaterialTheme.typography.labelSmall,
                color = CorexPalette.Silver.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
fun Win10OobeWelcomeScreen(
    onGetStarted: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        CorexPalette.MidnightBlack,
                        Color(0xFF152544),
                        CorexPalette.MidnightBlack
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CorexBrandMark(size = 64.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "COREX",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 5.sp,
                color = CorexPalette.PureWhite
            )
            Text(
                text = "DESKTOP",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 6.sp,
                color = CorexPalette.ElectricCyan
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "The Core of Computing.",
                style = MaterialTheme.typography.titleMedium,
                color = CorexPalette.PureWhite
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "A PRODUCT BY AURA COMMUNITY ACT",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.5.sp,
                color = CorexPalette.Silver
            )
            Text(
                text = "Version 1.0 | Desktop Environment",
                style = MaterialTheme.typography.labelSmall,
                color = CorexPalette.Silver.copy(alpha = 0.75f)
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Set up your local desktop account to enter COREX Desktop. Your password and optional PIN stay securely hashed offline on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = CorexPalette.Silver,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(30.dp))
            Button(
                onClick = onGetStarted,
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 220.dp)
                    .testTag("oobe_get_started_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CorexPalette.CoreBlue,
                    contentColor = CorexPalette.PureWhite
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
            .background(
                Brush.linearGradient(
                    colors = listOf(CorexPalette.MidnightBlack, Color(0xFF142442))
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .background(CorexPalette.MidnightSurface.copy(alpha = 0.96f))
                .border(1.dp, CorexPalette.MidnightBorder)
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
                        text = "Who's going to use COREX Desktop?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CorexPalette.PureWhite
                    )
                    Text(
                        text = "Create a local administrator account (offline PBKDF2-SHA256)",
                        style = MaterialTheme.typography.bodySmall,
                        color = CorexPalette.Silver
                    )
                }
                IconButton(
                    onClick = onToggleKeyboard,
                    modifier = Modifier.testTag("oobe_keyboard_toggle")
                ) {
                    Icon(Icons.Filled.Keyboard, contentDescription = "Toggle on-screen keyboard", tint = CorexPalette.PureWhite)
                }
            }

            Text("Choose profile picture", style = MaterialTheme.typography.labelLarge, color = CorexPalette.PureWhite)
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
                                color = if (avatarIndex == i) CorexPalette.ElectricCyan else Color.Transparent
                            )
                            .padding(2.dp)
                            .testTag("oobe_avatar_$i")
                    ) {
                        UserAccountAvatar(avatarIndex = i, size = 44.dp)
                    }
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = CorexPalette.PureWhite,
                unfocusedTextColor = CorexPalette.PureWhite,
                focusedBorderColor = CorexPalette.ElectricCyan,
                unfocusedBorderColor = CorexPalette.Silver.copy(alpha = 0.45f),
                focusedLabelColor = CorexPalette.ElectricCyan,
                unfocusedLabelColor = CorexPalette.Silver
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
                    colors = ButtonDefaults.buttonColors(containerColor = CorexPalette.CoreBlue),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Create Account & Enter COREX Desktop", color = CorexPalette.PureWhite, fontWeight = FontWeight.SemiBold)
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
                .background(CorexPalette.MidnightBlack.copy(alpha = 0.28f))
                .safeDrawingPadding()
                .padding(32.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CorexBrandMark(size = 20.dp)
                Text(
                    text = "COREX DESKTOP",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 2.sp,
                    color = CorexPalette.PureWhite.copy(alpha = 0.9f)
                )
            }

            Column(
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Text(
                    text = timeText,
                    fontSize = 68.sp,
                    fontWeight = FontWeight.Light,
                    color = CorexPalette.PureWhite
                )
                Text(
                    text = dateText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal,
                    color = CorexPalette.PureWhite.copy(alpha = 0.92f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null, tint = CorexPalette.ElectricCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Tap or click anywhere to sign in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CorexPalette.PureWhite.copy(alpha = 0.88f)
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
                    tint = CorexPalette.PureWhite,
                    modifier = Modifier.size(22.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = "Battery ${telemetry.batteryPercent}%",
                        tint = CorexPalette.PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("${telemetry.batteryPercent}%", color = CorexPalette.PureWhite, style = MaterialTheme.typography.bodySmall)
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
                .background(CorexPalette.MidnightBlack.copy(alpha = 0.56f))
                .safeDrawingPadding()
                .padding(24.dp)
        ) {
            if (selected != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 350.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UserAccountAvatar(avatarIndex = selected.avatarIndex, size = 104.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = selected.displayName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = CorexPalette.PureWhite,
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
                            placeholder = { Text(if (usePin) "PIN" else "Password", color = CorexPalette.Silver) },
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
                                focusedTextColor = CorexPalette.PureWhite,
                                unfocusedTextColor = CorexPalette.PureWhite,
                                focusedContainerColor = CorexPalette.MidnightSurface.copy(alpha = 0.88f),
                                unfocusedContainerColor = CorexPalette.MidnightBlack.copy(alpha = 0.78f),
                                focusedBorderColor = CorexPalette.ElectricCyan,
                                unfocusedBorderColor = CorexPalette.Silver.copy(alpha = 0.5f)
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
                                .background(CorexPalette.CoreBlue)
                                .testTag("login_submit_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Sign in",
                                tint = CorexPalette.PureWhite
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
                                color = CorexPalette.PureWhite.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            if (accountState.accounts.size > 1) {
                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accountState.accounts.forEach { acc ->
                        val isSelected = acc.id == selected?.id
                        Row(
                            modifier = Modifier
                                .background(if (isSelected) CorexPalette.CoreBlue.copy(alpha = 0.35f) else Color.Transparent)
                                .clickable { onSelectAccount(acc.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAccountAvatar(avatarIndex = acc.avatarIndex, size = 32.dp)
                            Text(acc.displayName, color = CorexPalette.PureWhite, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onToggleKeyboard,
                    modifier = Modifier.testTag("login_keyboard_button")
                ) {
                    Icon(Icons.Filled.Keyboard, contentDescription = "On-screen keyboard", tint = CorexPalette.PureWhite)
                }
                IconButton(
                    onClick = onBackToLock,
                    modifier = Modifier.testTag("login_power_button")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Return to lock screen", tint = CorexPalette.PureWhite)
                }
            }
        }
    }
}
