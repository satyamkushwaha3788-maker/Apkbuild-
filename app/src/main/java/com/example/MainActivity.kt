package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppBuildViewModel
import com.example.ui.components.AppBuildLogoMark
import com.example.ui.localizedStrings
import com.example.ui.screens.AiBuilderScreen
import com.example.ui.screens.BuildsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TermuxScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.AppBuildTheme

private sealed interface OverlayRoute {
    data class Workspace(val projectId: Long) : OverlayRoute
    data class Termux(val projectId: Long? = null) : OverlayRoute
    data object Notifications : OverlayRoute
    data object Settings : OverlayRoute
    data object Docs : OverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val vm: AppBuildViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                "LIGHT" -> false
                "SYSTEM" -> isSystemInDarkTheme()
                else -> true
            }
            AppBuildTheme(darkTheme = darkTheme) {
                AppBuildShell(vm = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBuildShell(vm: AppBuildViewModel) {
    val cs = MaterialTheme.colorScheme
    val settings by vm.settings.collectAsStateWithLifecycle()
    val strings = remember(settings.language) { localizedStrings(settings.language) }
    val metrics by vm.dashboardMetrics.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val builds by vm.buildJobs.collectAsStateWithLifecycle()
    val artifacts by vm.artifacts.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val unreadCount by vm.unreadCount.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var builderSubTab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<OverlayRoute?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.toastMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(Unit) {
        vm.openProjectEvent.collect { id -> overlay = OverlayRoute.Workspace(id) }
    }

    // Secondary full-screen routes (each handles hardware Back with BackHandler)
    when (val currentOverlay = overlay) {
        is OverlayRoute.Workspace -> {
            WorkspaceScreen(
                vm = vm,
                projectId = currentOverlay.projectId,
                settings = settings,
                onBack = { overlay = null },
                onOpenBuilds = {
                    overlay = null
                    selectedTab = 3
                },
                onOpenTermux = { pid -> overlay = OverlayRoute.Termux(pid) }
            )
            return
        }
        is OverlayRoute.Termux -> {
            TermuxScreen(
                vm = vm,
                projects = projects,
                initialProjectId = currentOverlay.projectId,
                onBack = { overlay = null }
            )
            return
        }
        OverlayRoute.Notifications -> {
            NotificationsScreen(
                vm = vm,
                notifications = notifications,
                onBack = { overlay = null },
                onOpenProject = { pid -> overlay = OverlayRoute.Workspace(pid) }
            )
            return
        }
        OverlayRoute.Settings -> {
            SettingsScreen(
                vm = vm,
                settings = settings,
                metrics = metrics,
                onBack = { overlay = null },
                onOpenDocs = { overlay = OverlayRoute.Docs }
            )
            return
        }
        OverlayRoute.Docs -> {
            DocsScreen(onBack = { overlay = null })
            return
        }
        null -> Unit
    }

    val navItems = listOf(
        Triple(strings.home, Icons.Rounded.Home, Icons.Outlined.Home),
        Triple(strings.builder, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
        Triple(strings.projects, Icons.Rounded.Folder, Icons.Outlined.Folder),
        Triple(strings.builds, Icons.Rounded.Build, Icons.Outlined.Build)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppBuildLogoMark(size = 28.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = when (selectedTab) {
                                    0 -> "App Build"
                                    1 -> strings.builder
                                    2 -> strings.projects
                                    else -> strings.builds
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { overlay = OverlayRoute.Termux(null) },
                            modifier = Modifier.testTag("top_termux_button")
                        ) {
                            Icon(Icons.Rounded.Terminal, contentDescription = "Termux Mode", modifier = Modifier.size(22.dp))
                        }
                        IconButton(
                            onClick = { overlay = OverlayRoute.Notifications },
                            modifier = Modifier.testTag("top_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", modifier = Modifier.size(22.dp))
                            }
                        }
                        IconButton(
                            onClick = { overlay = OverlayRoute.Settings },
                            modifier = Modifier.testTag("top_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", modifier = Modifier.size(22.dp))
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = cs.surface) {
                        navItems.forEachIndexed { idx, (label, selectedIcon, unselectedIcon) ->
                            val isSelected = selectedTab == idx
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { selectedTab = idx },
                                modifier = Modifier.testTag("nav_tab_$idx"),
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) selectedIcon else unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(containerColor = cs.surface) {
                        navItems.forEachIndexed { idx, (label, selectedIcon, unselectedIcon) ->
                            val isSelected = selectedTab == idx
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) selectedIcon else unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> DashboardScreen(
                            strings = strings,
                            metrics = metrics,
                            recentProjects = projects,
                            recentBuilds = builds,
                            recentArtifacts = artifacts,
                            onOpenBuilderTab = { sub ->
                                builderSubTab = sub
                                selectedTab = 1
                            },
                            onOpenProject = { id -> overlay = OverlayRoute.Workspace(id) },
                            onOpenProjectsTab = { selectedTab = 2 },
                            onOpenBuildsTab = { selectedTab = 3 },
                            onOpenTermux = { overlay = OverlayRoute.Termux(null) },
                            onOpenDocs = { overlay = OverlayRoute.Docs },
                            onCreateStarter = { name, tpl -> vm.createStarterProject(name, tpl) }
                        )
                        1 -> AiBuilderScreen(
                            vm = vm,
                            strings = strings,
                            projects = projects,
                            initialSubTab = builderSubTab,
                            onSubTabChange = { builderSubTab = it },
                            onOpenProject = { id -> overlay = OverlayRoute.Workspace(id) }
                        )
                        2 -> ProjectsScreen(
                            vm = vm,
                            projects = projects,
                            onOpenProject = { id -> overlay = OverlayRoute.Workspace(id) },
                            onGoToBuilder = {
                                builderSubTab = 0
                                selectedTab = 1
                            }
                        )
                        3 -> BuildsScreen(
                            vm = vm,
                            projects = projects,
                            jobs = builds,
                            artifacts = artifacts
                        )
                    }
                }
            }
        }
    }
}
