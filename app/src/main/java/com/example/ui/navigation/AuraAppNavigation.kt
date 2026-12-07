package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.di.AppContainer
import com.example.domain.model.AuthUser
import com.example.domain.model.DesktopSettings
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DesktopScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.AuraDesktopTheme
import com.example.ui.theme.AuraThemeMode
import com.example.ui.viewmodel.AssistantViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.DesktopViewModel
import com.example.ui.viewmodel.FilesViewModel
import com.example.ui.viewmodel.SettingsViewModel

object AuraRoutes {
    const val DASHBOARD = "dashboard"
    const val DESKTOP = "desktop"
    const val DESKTOP_PATTERN = "desktop?sessionId={sessionId}&launchApp={launchApp}"
    const val FILES = "files"
    const val ASSISTANT = "assistant"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"

    fun desktopRoute(sessionId: String? = null, launchApp: String? = null): String {
        val params = buildList {
            if (!sessionId.isNullOrBlank()) add("sessionId=$sessionId")
            if (!launchApp.isNullOrBlank()) add("launchApp=$launchApp")
        }
        return if (params.isEmpty()) DESKTOP else "$DESKTOP?${params.joinToString("&")}"
    }
}

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_DESTINATIONS = listOf(
    TopDestination(
        route = AuraRoutes.DASHBOARD,
        label = "Home",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    TopDestination(
        route = AuraRoutes.DESKTOP,
        label = "Desktop",
        selectedIcon = Icons.Filled.DesktopWindows,
        unselectedIcon = Icons.Outlined.DesktopWindows
    ),
    TopDestination(
        route = AuraRoutes.FILES,
        label = "Files",
        selectedIcon = Icons.Filled.Folder,
        unselectedIcon = Icons.Outlined.Folder
    ),
    TopDestination(
        route = AuraRoutes.ASSISTANT,
        label = "AI Ops",
        selectedIcon = Icons.Filled.Psychology,
        unselectedIcon = Icons.Outlined.Psychology
    ),
    TopDestination(
        route = AuraRoutes.PROFILE,
        label = "Profile",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person
    )
)

@Composable
fun AuraAppRoot(container: AppContainer) {
    val authUser by container.authRepository.observeAuthUser()
        .collectAsStateWithLifecycle(initialValue = container.firebaseAuth.currentUser?.let {
            AuthUser(
                uid = it.uid,
                displayName = it.displayName?.takeIf { n -> n.isNotBlank() } ?: "Aura Operator",
                email = it.email,
                photoUrl = it.photoUrl?.toString()
            )
        })

    val localSettings by container.settingsRepository.observeLocalSettings()
        .collectAsStateWithLifecycle(initialValue = DesktopSettings())

    AuraDesktopTheme(themeMode = AuraThemeMode.fromRaw(localSettings.themeMode)) {
        val user = authUser
        if (user == null) {
            UnauthenticatedFlow(container = container)
        } else {
            key(user.uid) {
                AuthenticatedWorkspace(user = user, container = container)
            }
        }
    }
}

@Composable
private fun UnauthenticatedFlow(container: AppContainer) {
    var showAuthScreen by rememberSaveable { mutableStateOf(false) }

    if (!showAuthScreen) {
        WelcomeScreen(
            onGetStarted = { showAuthScreen = true },
            onSignIn = { showAuthScreen = true }
        )
    } else {
        BackHandler { showAuthScreen = false }
        AuthScreen(
            authRepository = container.authRepository,
            credentialManager = container.credentialManager,
            firebaseAuth = container.firebaseAuth,
            onBack = { showAuthScreen = false },
            onAuthSuccess = { }
        )
    }
}

@Composable
private fun AuthenticatedWorkspace(
    user: AuthUser,
    container: AppContainer
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()
    val isDesktopView = currentRoute.startsWith(AuraRoutes.DESKTOP)

    val dashboardVm: DashboardViewModel = viewModel(
        key = "dash_${user.uid}",
        factory = viewModelFactory {
            initializer {
                DashboardViewModel(
                    currentUserId = user.uid,
                    authRepository = container.authRepository,
                    settingsRepository = container.settingsRepository,
                    sessionRepository = container.sessionRepository
                )
            }
        }
    )

    val desktopVm: DesktopViewModel = viewModel(
        key = "desk_${user.uid}",
        factory = viewModelFactory {
            initializer {
                DesktopViewModel(
                    currentUserId = user.uid,
                    desktopRepository = container.desktopRepository,
                    sessionRepository = container.sessionRepository,
                    settingsRepository = container.settingsRepository
                )
            }
        }
    )

    val filesVm: FilesViewModel = viewModel(
        key = "files_${user.uid}",
        factory = viewModelFactory {
            initializer {
                FilesViewModel(
                    currentUserId = user.uid,
                    fileRepository = container.remoteFileRepository,
                    settingsRepository = container.settingsRepository
                )
            }
        }
    )

    val assistantVm: AssistantViewModel = viewModel(
        key = "ai_${user.uid}",
        factory = viewModelFactory {
            initializer {
                AssistantViewModel(aiRepository = container.aiAssistantRepository)
            }
        }
    )

    val settingsVm: SettingsViewModel = viewModel(
        key = "settings_${user.uid}",
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    currentUserId = user.uid,
                    settingsRepository = container.settingsRepository,
                    authRepository = container.authRepository
                )
            }
        }
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (isDesktopView) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isDesktopView) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute.startsWith(dest.route)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isDesktopView) {
                    NavigationRail {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute.startsWith(dest.route)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AuraRoutes.DASHBOARD
                    ) {
                        composable(AuraRoutes.DASHBOARD) {
                            HomeDashboardScreen(
                                user = user,
                                viewModel = dashboardVm,
                                snackbarHostState = snackbarHostState,
                                onStartDesktop = { sessionId, app ->
                                    navController.navigate(AuraRoutes.desktopRoute(sessionId, app)) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenFiles = { navigateTopLevel(AuraRoutes.FILES) },
                                onOpenSettings = { navController.navigate(AuraRoutes.SETTINGS) },
                                onOpenAssistant = { navigateTopLevel(AuraRoutes.ASSISTANT) }
                            )
                        }

                        composable(
                            route = AuraRoutes.DESKTOP_PATTERN,
                            arguments = listOf(
                                navArgument("sessionId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                                navArgument("launchApp") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val sessionId = entry.arguments?.getString("sessionId")
                            val launchApp = entry.arguments?.getString("launchApp")
                            DesktopScreen(
                                viewModel = desktopVm,
                                preferredSessionId = sessionId,
                                launchApp = launchApp,
                                onNavigateBack = {
                                    if (!navController.popBackStack()) {
                                        navigateTopLevel(AuraRoutes.DASHBOARD)
                                    }
                                },
                                onOpenSettings = { navController.navigate(AuraRoutes.SETTINGS) },
                                onOpenAssistant = { navigateTopLevel(AuraRoutes.ASSISTANT) }
                            )
                        }

                        composable(AuraRoutes.FILES) {
                            FilesScreen(
                                viewModel = filesVm,
                                snackbarHostState = snackbarHostState,
                                onOpenSettings = { navController.navigate(AuraRoutes.SETTINGS) }
                            )
                        }

                        composable(AuraRoutes.ASSISTANT) {
                            AssistantScreen(viewModel = assistantVm)
                        }

                        composable(AuraRoutes.PROFILE) {
                            ProfileScreen(
                                user = user,
                                viewModel = settingsVm,
                                onOpenSettings = { navController.navigate(AuraRoutes.SETTINGS) }
                            )
                        }

                        composable(AuraRoutes.SETTINGS) {
                            SettingsScreen(
                                userId = user.uid,
                                viewModel = settingsVm,
                                snackbarHostState = snackbarHostState,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
