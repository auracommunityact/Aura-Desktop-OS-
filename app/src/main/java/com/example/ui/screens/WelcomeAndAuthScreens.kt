package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.repository.CredentialManagerAuthHelper
import com.example.domain.repository.AuthRepository
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraGradientButton
import com.example.ui.components.AuraOutlinedActionButton
import com.example.ui.components.AuraStatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraObsidian
import com.example.ui.theme.AuraViolet
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onSignIn: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_aura_hero_banner_1796628915814),
            contentDescription = "Aura Desktop OS cloud workstation artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AuraObsidian.copy(alpha = 0.25f),
                            AuraObsidian.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0B0F1A),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(88.dp)
                        .border(1.5.dp, AuraViolet.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art_1796628915294),
                        contentDescription = "Aura Desktop OS Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(16.dp))

                AuraStatusPill(
                    label = "AURA COMMUNITY ACT • v1.0",
                    tone = StatusTone.INFO
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "AURA DESKTOP OS",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Stream your real remote Ubuntu 24.04 LTS XFCE4 desktop over encrypted WSS noVNC with authenticated session tickets and Android SAF file transfer.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                AuraGlassCard {
                    Text(
                        text = "CORE ARCHITECTURE",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraCyan
                    )
                    Spacer(Modifier.height(12.dp))
                    FeatureHighlightRow(
                        icon = Icons.Filled.DesktopWindows,
                        title = "Real Remote XFCE4 Desktop",
                        subtitle = "Connects via TigerVNC + noVNC WebSocket gateway — never simulated."
                    )
                    Spacer(Modifier.height(12.dp))
                    FeatureHighlightRow(
                        icon = Icons.Filled.Lock,
                        title = "Zero-Trust Ticket Transport",
                        subtitle = "HTTPS API + WSS transport with short-lived single-use session tickets."
                    )
                    Spacer(Modifier.height(12.dp))
                    FeatureHighlightRow(
                        icon = Icons.Filled.FolderShared,
                        title = "Native SAF File Transfer",
                        subtitle = "Upload & download remote Linux files with progress & cancellation."
                    )
                    Spacer(Modifier.height(12.dp))
                    FeatureHighlightRow(
                        icon = Icons.Filled.Psychology,
                        title = "Aura AI Linux Ops",
                        subtitle = "Web-grounded commands & deep reasoning Linux diagnostics."
                    )
                }

                Spacer(Modifier.height(24.dp))

                AuraGradientButton(
                    text = "Get Started",
                    icon = Icons.Filled.RocketLaunch,
                    onClick = onGetStarted,
                    testTag = "welcome_get_started_button"
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AuraOutlinedActionButton(
                        text = "Sign In",
                        onClick = onSignIn,
                        modifier = Modifier.weight(1f),
                        testTag = "welcome_sign_in_button"
                    )
                    AuraOutlinedActionButton(
                        text = "Create Account",
                        onClick = onGetStarted,
                        modifier = Modifier.weight(1f),
                        testTag = "welcome_create_account_button"
                    )
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AuraViolet.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AuraViolet,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AuthScreen(
    authRepository: AuthRepository,
    credentialManager: CredentialManager,
    firebaseAuth: FirebaseAuth,
    onBack: (() -> Unit)? = null,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showBackendAuthInfo by remember { mutableStateOf(false) }

    // Attempt silent authorized Google sign-in once on launch
    LaunchedEffect(Unit) {
        CredentialManagerAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            auth = firebaseAuth,
            onTokenAcquired = { idToken ->
                scope.launch {
                    isLoading = true
                    authRepository.signInWithGoogleIdToken(idToken).fold(
                        onSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onFailure = {
                            isLoading = false
                        }
                    )
                }
            },
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF10152B),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 520.dp)) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Welcome"
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0B0F1A),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_art_1796628915294),
                            contentDescription = "Aura Desktop OS Emblem",
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Operator Sign-In",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Aura Desktop OS • Secure Identity Gate",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                AuraGlassCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = AuraCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AUTHENTICATED SESSION ACCESS",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraCyan
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Sign in or create your operator account with Google to synchronize your Ubuntu control server configuration, session history, and file transfer audit logs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(20.dp))

                    AuraGradientButton(
                        text = "Sign in with Google",
                        icon = Icons.Filled.CloudQueue,
                        isLoading = isLoading,
                        enabled = !isLoading,
                        testTag = "google_sign_in_button",
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            CredentialManagerAuthHelper.launchInteractiveGoogleSignIn(
                                context = context,
                                credentialManager = credentialManager,
                                onTokenAcquired = { idToken ->
                                    scope.launch {
                                        authRepository.signInWithGoogleIdToken(idToken).fold(
                                            onSuccess = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onFailure = { err ->
                                                isLoading = false
                                                errorMessage = err.localizedMessage
                                                    ?: "Firebase authentication failed."
                                            }
                                        )
                                    }
                                },
                                onError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onCancelled = {
                                    isLoading = false
                                    errorMessage = "Sign-in was cancelled. Select a Google account to continue."
                                },
                                scope = scope
                            )
                        }
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                AuraGlassCard(
                    modifier = Modifier.clickable { showBackendAuthInfo = !showBackendAuthInfo }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = AuraViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Email / Password & Supabase Auth Guide",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Icon(
                            imageVector = if (showBackendAuthInfo) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle auth details"
                        )
                    }

                    AnimatedVisibility(visible = showBackendAuthInfo) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                text = "Google Sign-In via Jetpack Credential Manager is active and provisions your Firebase Auth + Firestore workspace automatically. " +
                                    "To additionally enable Email/Password, password recovery, or Supabase JWT verification on your remote Ubuntu control API, configure your identity provider in the Firebase/Supabase console as documented in BACKEND_SETUP.md.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
