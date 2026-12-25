package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.NotificationEntity
import com.example.domain.ArchiveManager
import com.example.ui.AppBuildViewModel
import com.example.ui.DashboardMetrics
import com.example.ui.components.AppBuildLogoMark
import com.example.ui.components.formatShortTime
import com.example.ui.theme.LocalStudioColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    vm: AppBuildViewModel,
    notifications: List<NotificationEntity>,
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit
) {
    BackHandler { onBack() }
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Notifications") },
                actions = {
                    if (notifications.isNotEmpty()) {
                        TextButton(onClick = { vm.markAllRead() }) { Text("Mark Read") }
                        IconButton(onClick = { vm.clearNotifications() }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear all")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (notifications.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).background(cs.background),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No notifications yet", style = MaterialTheme.typography.titleMedium, color = cs.onBackground)
                Text("Real events from builds, imports, and AI runs appear here.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).background(cs.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { n ->
                    val tint = when (n.type) {
                        "SUCCESS" -> extras.success
                        "ERROR" -> cs.error
                        "WARNING" -> extras.warning
                        else -> cs.primary
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (n.isRead) cs.surfaceContainerLow else cs.surfaceContainer,
                        border = BorderStroke(1.dp, if (n.isRead) cs.outlineVariant else tint.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().clickable {
                            vm.markNotificationRead(n.id)
                            n.projectId?.let(onOpenProject)
                        }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (n.type) {
                                    "SUCCESS" -> Icons.Rounded.CheckCircle
                                    "ERROR" -> Icons.Rounded.ErrorOutline
                                    else -> Icons.Rounded.Info
                                },
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                                Text(n.message, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                Text(formatShortTime(n.createdAt), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: AppBuildViewModel,
    settings: AppSettings,
    metrics: DashboardMetrics,
    onBack: () -> Unit,
    onOpenDocs: () -> Unit
) {
    BackHandler { onBack() }
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Settings") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(cs.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // AI Provider Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Engine: Firebase AI Logic (Gemini)", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    }
                    Text(
                        "Connected securely via App Check attestation. No client-side API key entry is required. Primary model: gemini-4-hydrogen with automatic failover to gemini-3.5-flash-lite.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            // Theme
            SettingsSection("Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DARK", "LIGHT", "SYSTEM").forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { scope.launch { vm.settingsRepo.setThemeMode(mode) } },
                            label = { Text(mode) }
                        )
                    }
                }
            }

            // Language
            SettingsSection("Interface & AI Language") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("EN" to "English", "HINGLISH" to "Hinglish", "HI" to "हिंदी").forEach { (code, label) ->
                        FilterChip(
                            selected = settings.language == code,
                            onClick = { scope.launch { vm.settingsRepo.setLanguage(code) } },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Editor & Build Preferences
            SettingsSection("Code Editor & Build") {
                Text("Editor Font Size: ${settings.editorFontSizeSp} sp", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                Slider(
                    value = settings.editorFontSizeSp.toFloat(),
                    onValueChange = { scope.launch { vm.settingsRepo.setEditorFontSize(it.toInt()) } },
                    valueRange = 10f..20f
                )
                SettingToggle("Word Wrap in Editor", settings.wordWrap) {
                    scope.launch { vm.settingsRepo.setWordWrap(it) }
                }
                SettingToggle("Auto-Validate Before Packaging", settings.autoValidate) {
                    scope.launch { vm.settingsRepo.setAutoValidate(it) }
                }
                SettingToggle("In-App Notifications", settings.inAppAlerts) {
                    scope.launch { vm.settingsRepo.setInAppAlerts(it) }
                }
            }

            // Storage & Maintenance
            SettingsSection("Local Guest Storage") {
                Text(
                    "Using ${ArchiveManager.formatBytes(metrics.totalStorageBytes)} across ${metrics.totalProjects} project(s). Data is stored locally in Room SQLite; clearing app data removes guest projects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.clearTempFiles() }, modifier = Modifier.weight(1f)) {
                        Text("Clear Temp")
                    }
                    OutlinedButton(onClick = { vm.clearBuildHistory() }, modifier = Modifier.weight(1f)) {
                        Text("Clear History", color = cs.error)
                    }
                }
            }

            // Docs & About
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = extras.success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Security & Documentation", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        Text("Compatibility matrix, sandbox rules, and Termux guides", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Button(onClick = onOpenDocs) { Text("Open") }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = cs.primary)
            content()
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocsScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Docs & About App Build") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(cs.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppBuildLogoMark(size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("App Build v1.0", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                        Text("Build Anything. Fix Everything. Launch Anywhere.", style = MaterialTheme.typography.bodySmall, color = cs.primary)
                    }
                }
            }

            DocCard(
                "Output Compatibility Matrix",
                "• HTML / CSS / JS / Web → Live sandboxed mobile preview + real deployable Web Build ZIP.\n" +
                    "• Android (Kotlin / Java / Gradle) → Real static checks, dependency detection, Source ZIP, and Termux/Android Studio APK build script.\n" +
                    "• Flutter (Dart) → Real pubspec/file analysis, Source ZIP, and Flutter APK build script.\n" +
                    "• Python / C / C++ / Node → Source ZIP + Termux run/compile commands.\n\n" +
                    "App Build is honest about platform limits: ordinary Android phones cannot compile signed native APKs inside an unprivileged sandbox without Gradle/Flutter/Android SDK toolchains."
            )
            DocCard(
                "Security & Sandbox Controls",
                "• Zero mandatory login — guest projects stay in local SQLite (Room).\n" +
                    "• ZIP Slip path-traversal protection rejects unsafe archive entries.\n" +
                    "• Strict GitHub HTTPS host allowlist prevents SSRF.\n" +
                    "• Sandboxed WebView preview disables file/content origin access and JavaScript bridges.\n" +
                    "• No hardcoded API keys — Gemini AI runs through Firebase AI Logic + App Check.\n" +
                    "• Automatic version backups occur before every AI modification or error fix."
            )
            DocCard(
                "Languages Supported",
                "Prompt, chat, and debug in English, Hinglish, or Hindi (Devanagari). Change your preferred interface & AI response language anytime in Settings."
            )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extras.successContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, extras.success)
            ) {
                Text(
                    "Zero-permission SAF document pickers and FileProvider sharing keep your device private.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun DocCard(title: String, body: String) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.primary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
        }
    }
}
