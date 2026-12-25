package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppSettings
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectVersionEntity
import com.example.domain.ArchiveManager
import com.example.domain.ProjectAnalysis
import com.example.ui.AppBuildViewModel
import com.example.ui.components.StatusPill
import com.example.ui.components.buildHighlightedCode
import com.example.ui.components.formatShortTime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    vm: AppBuildViewModel,
    projectId: Long,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenBuilds: () -> Unit,
    onOpenTermux: (Long) -> Unit
) {
    BackHandler { onBack() }
    val cs = MaterialTheme.colorScheme
    val project by vm.observeProject(projectId).collectAsStateWithLifecycle(initialValue = null)
    val files by vm.observeFiles(projectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val versions by vm.observeVersions(projectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val analysis = remember(files) { vm.analyzeFiles(files) }

    var activeTab by remember { mutableIntStateOf(0) }
    var selectedFileId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(files) {
        if (selectedFileId == null || files.none { it.id == selectedFileId }) {
            selectedFileId = files.firstOrNull { it.path.equals("index.html", true) }?.id
                ?: files.firstOrNull()?.id
        }
    }

    val currentFile = files.firstOrNull { it.id == selectedFileId }
    val tabs = listOf("Files", "Editor", "Preview", "Analysis", "AI Chat")

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            project?.name ?: "Workspace",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${files.size} files • ${project?.primaryLanguage ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenTermux(projectId) },
                        modifier = Modifier.testTag("workspace_termux")
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Termux guide")
                    }
                    IconButton(
                        onClick = {
                            vm.runBuild(projectId)
                            onOpenBuilds()
                        },
                        modifier = Modifier.testTag("workspace_build")
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = "Build project", tint = cs.primary)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).background(cs.background)) {
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                edgePadding = 12.dp,
                containerColor = cs.surface
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        modifier = Modifier.testTag("workspace_tab_$idx"),
                        text = { Text(label, maxLines = 1) }
                    )
                }
            }

            when (activeTab) {
                0 -> FileExplorerPane(
                    files = files,
                    selectedFileId = selectedFileId,
                    onSelectFile = {
                        selectedFileId = it
                        activeTab = 1
                    },
                    onCreateFile = { path, content -> vm.createFile(projectId, path, content) },
                    onRenameFile = { id, newPath -> vm.renameFile(projectId, id, newPath) },
                    onDeleteFile = { id -> vm.deleteFile(projectId, id) }
                )
                1 -> CodeEditorPane(
                    vm = vm,
                    projectId = projectId,
                    files = files,
                    activeFile = currentFile,
                    settings = settings,
                    onSelectFile = { selectedFileId = it }
                )
                2 -> PreviewPane(
                    project = project,
                    files = files,
                    analysis = analysis,
                    onOpenTermux = { onOpenTermux(projectId) }
                )
                3 -> AnalysisAndVersionsPane(
                    vm = vm,
                    projectId = projectId,
                    analysis = analysis,
                    versions = versions,
                    onJumpToFile = { path ->
                        files.firstOrNull { it.path == path }?.let {
                            selectedFileId = it.id
                            activeTab = 1
                        }
                    },
                    onOpenBuilds = {
                        vm.runBuild(projectId)
                        onOpenBuilds()
                    }
                )
                4 -> AiAssistantChatPane(
                    vm = vm,
                    projectId = projectId,
                    onApplyCodeBlock = currentFile?.let { file ->
                        { code ->
                            vm.saveFile(projectId, file.id, code, snapshot = true)
                            vm.notifyToast("Applied code to ${file.path}")
                            activeTab = 1
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FileExplorerPane(
    files: List<ProjectFileEntity>,
    selectedFileId: Long?,
    onSelectFile: (Long) -> Unit,
    onCreateFile: (String, String) -> Unit,
    onRenameFile: (Long, String) -> Unit,
    onDeleteFile: (Long) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var showNewFile by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectFileEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Project Explorer (${files.size})", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
            OutlinedButton(
                onClick = { showNewFile = true },
                modifier = Modifier.testTag("add_file_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New File")
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(files, key = { it.id }) { file ->
                val isSelected = file.id == selectedFileId
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) cs.primaryContainer.copy(alpha = 0.4f) else cs.surfaceContainer,
                    border = BorderStroke(1.dp, if (isSelected) cs.primary else cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectFile(file.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.path, style = MaterialTheme.typography.labelMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${file.language} • ${ArchiveManager.formatBytes(file.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        IconButton(onClick = { renameTarget = file }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteFile(file.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = cs.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNewFile) {
        var path by remember { mutableStateOf("new_file.js") }
        AlertDialog(
            onDismissRequest = { showNewFile = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("Relative path") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    onCreateFile(path, "")
                    showNewFile = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFile = false }) { Text("Cancel") } }
        )
    }

    if (renameTarget != null) {
        var newPath by remember(renameTarget) { mutableStateOf(renameTarget!!.path) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(value = newPath, onValueChange = { newPath = it }, label = { Text("New path") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    onRenameFile(renameTarget!!.id, newPath)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CodeEditorPane(
    vm: AppBuildViewModel,
    projectId: Long,
    files: List<ProjectFileEntity>,
    activeFile: ProjectFileEntity?,
    settings: AppSettings,
    onSelectFile: (Long) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val aiResult by vm.editorAiResult.collectAsStateWithLifecycle()
    val aiLoading by vm.editorAiLoading.collectAsStateWithLifecycle()

    if (activeFile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No file selected. Add a file from the Files tab.", color = cs.onSurfaceVariant)
        }
        return
    }

    var text by remember(activeFile.id, activeFile.updatedAt) { mutableStateOf(activeFile.content) }
    val undoStack = remember(activeFile.id) { mutableStateListOf<String>() }
    val redoStack = remember(activeFile.id) { mutableStateListOf<String>() }
    var showSearch by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showSyntaxView by remember { mutableStateOf(false) }
    val isDirty = text != activeFile.content

    Column(modifier = Modifier.fillMaxSize()) {
        // File tabs strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            files.forEach { file ->
                val selected = file.id == activeFile.id
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) cs.primaryContainer else cs.surfaceContainer,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSelectFile(file.id) }
                ) {
                    Text(
                        text = file.path.substringAfterLast('/'),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Toolbar: Undo, Redo, Search, Syntax/Edit toggle, Save
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surface)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(text)
                        text = undoStack.removeAt(undoStack.lastIndex)
                    }
                },
                enabled = undoStack.isNotEmpty()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(text)
                        text = redoStack.removeAt(redoStack.lastIndex)
                    }
                },
                enabled = redoStack.isNotEmpty()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { showSearch = !showSearch }) {
                Icon(Icons.Rounded.Search, contentDescription = "Find & replace", modifier = Modifier.size(20.dp))
            }
            FilterChip(
                selected = showSyntaxView,
                onClick = { showSyntaxView = !showSyntaxView },
                label = { Text(if (showSyntaxView) "Highlight" else "Edit", style = MaterialTheme.typography.labelSmall) }
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { vm.saveFile(projectId, activeFile.id, text, snapshot = true) },
                enabled = isDirty,
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Icon(
                    Icons.Rounded.Save,
                    contentDescription = "Save file",
                    tint = if (isDirty) extras.success else cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Find / Replace bar
        if (showSearch) {
            Row(
                modifier = Modifier.fillMaxWidth().background(cs.surfaceContainerHigh).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    placeholder = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = { replaceQuery = it },
                    placeholder = { Text("Replace") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        if (findQuery.isNotEmpty()) {
                            undoStack.add(text)
                            text = text.replace(findQuery, replaceQuery)
                        }
                    }
                ) { Text("All") }
            }
        }

        // AI Editor Actions strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val actions = listOf(
                "Explain" to "Explain what this code does concisely.",
                "Fix Bugs" to "Find and fix any syntax, logic, or runtime bugs in this file.",
                "Optimize" to "Refactor and optimize this file while keeping behavior intact.",
                "Add Comments" to "Add clean helpful comments explaining key logic."
            )
            actions.forEach { (label, prompt) ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cs.tertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { vm.runEditorAiAction(prompt, activeFile.path, text) }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.tertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onTertiaryContainer)
                    }
                }
            }
        }

        // Editor Canvas with line-number gutter
        val lines = remember(text) { text.lines() }
        val codeFontSize = settings.editorFontSizeSp.sp
        val lineHeight = (settings.editorFontSizeSp * 1.48f).sp
        val vScroll = rememberScrollState()
        val hScroll = rememberScrollState()

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(extras.codeBg)
                .verticalScroll(vScroll)
        ) {
            // Gutter
            Column(
                modifier = Modifier
                    .background(extras.gutterBg)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.End
            ) {
                lines.indices.forEach { idx ->
                    Text(
                        text = "${idx + 1}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = codeFontSize,
                        lineHeight = lineHeight,
                        color = cs.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (!settings.wordWrap) Modifier.horizontalScroll(hScroll) else Modifier)
                    .padding(12.dp)
            ) {
                if (showSyntaxView) {
                    Text(
                        text = remember(text, activeFile.language) { buildHighlightedCode(text, activeFile.language) },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = codeFontSize,
                        lineHeight = lineHeight,
                        color = cs.onSurface
                    )
                } else {
                    BasicTextField(
                        value = text,
                        onValueChange = { updated ->
                            if (undoStack.size > 40) undoStack.removeAt(0)
                            undoStack.add(text)
                            redoStack.clear()
                            text = updated
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = codeFontSize,
                            lineHeight = lineHeight,
                            color = cs.onSurface
                        ),
                        cursorBrush = SolidColor(cs.primary),
                        modifier = Modifier.fillMaxWidth().testTag("code_editor_field")
                    )
                }
            }
        }
    }

    if (aiResult != null) {
        AlertDialog(
            onDismissRequest = { vm.clearEditorAiResult() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AI Assistant", modifier = Modifier.weight(1f))
                    if (aiLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(aiResult.orEmpty(), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                val snippet = vm.extractCodeBlock(aiResult.orEmpty())
                if (snippet != null && !aiLoading) {
                    Button(onClick = {
                        undoStack.add(text)
                        text = snippet
                        vm.clearEditorAiResult()
                        vm.notifyToast("Applied AI changes — tap Save to commit.")
                    }) { Text("Apply Code") }
                } else {
                    TextButton(onClick = { vm.clearEditorAiResult() }) { Text("Close") }
                }
            },
            dismissButton = {
                if (!aiLoading) {
                    TextButton(onClick = { vm.clearEditorAiResult() }) { Text("Dismiss") }
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PreviewPane(
    project: ProjectEntity?,
    files: List<ProjectFileEntity>,
    analysis: ProjectAnalysis,
    onOpenTermux: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var mobileFrame by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var consoleErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    if (!analysis.canBuildWebZip) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Native Preview Unavailable On Device", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    Text(
                        "An ordinary Android app cannot embed a full Android emulator for ${project?.projectType ?: "native"} projects. Use the Build Center for static checks, Source ZIP export, and Termux / Android Studio APK instructions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    if (!project?.packageName.isNullOrBlank()) {
                        Text("Package: ${project?.packageName}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    }
                    Text("Detected Type: ${analysis.projectType}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Text("Primary Language: ${analysis.primaryLanguage}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Button(onClick = onOpenTermux) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Termux APK Guide")
                    }
                }
            }
        }
        return
    }

    val html = remember(files, refreshKey) { ArchiveManager.buildInlineWebPreviewHtml(files) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(cs.surface).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mobileFrame,
                    onClick = { mobileFrame = true },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Mobile") }
                )
                FilterChip(
                    selected = !mobileFrame,
                    onClick = { mobileFrame = false },
                    leadingIcon = { Icon(Icons.Rounded.DesktopWindows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Full") }
                )
            }
            IconButton(onClick = {
                consoleErrors = emptyList()
                refreshKey++
            }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh preview")
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(cs.surfaceContainerLowest).padding(if (mobileFrame) 12.dp else 0.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                modifier = if (mobileFrame) Modifier.width(360.dp).fillMaxHeight() else Modifier.fillMaxSize(),
                shape = if (mobileFrame) RoundedCornerShape(18.dp) else RoundedCornerShape(0.dp),
                border = if (mobileFrame) BorderStroke(1.dp, cs.outline) else null
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = WebViewClient()
                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                    if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        consoleErrors = (consoleErrors + "L${msg.lineNumber()}: ${msg.message()}").takeLast(5)
                                    }
                                    return true
                                }
                            }
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                cacheMode = WebSettings.LOAD_NO_CACHE
                                // Strict sandbox: no JavascriptInterface, no file origin access
                            }
                            loadDataWithBaseURL("https://preview.local/", html, "text/html", "UTF-8", null)
                        }
                    },
                    update = { webView ->
                        webView.loadDataWithBaseURL("https://preview.local/", html, "text/html", "UTF-8", null)
                    }
                )
            }
        }

        if (consoleErrors.isNotEmpty()) {
            Surface(color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Preview Console Errors", style = MaterialTheme.typography.labelSmall, color = cs.error, fontWeight = FontWeight.Bold)
                    consoleErrors.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = cs.onErrorContainer) }
                }
            }
        }
    }
}

@Composable
private fun AnalysisAndVersionsPane(
    vm: AppBuildViewModel,
    projectId: Long,
    analysis: ProjectAnalysis,
    versions: List<ProjectVersionEntity>,
    onJumpToFile: (String) -> Unit,
    onOpenBuilds: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Compatibility & Output Matrix", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    Text("Type: ${analysis.projectType}  •  Language: ${analysis.primaryLanguage}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    Text("Supported Output: ${analysis.outputSupport}", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    Text(analysis.apkGuidance, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text("Lines: ${analysis.totalLines}  •  Size: ${ArchiveManager.formatBytes(analysis.totalBytes)}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Button(onClick = onOpenBuilds, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Build & Static Check")
                    }
                }
            }
        }

        if (analysis.dependencies.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Detected Dependencies (${analysis.dependencies.size})", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        analysis.dependencies.take(15).forEach { dep ->
                            Text("• $dep", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (analysis.issues.isNotEmpty()) {
            item {
                Text("Static Validation (${analysis.issues.size})", style = MaterialTheme.typography.titleSmall, color = cs.onBackground)
            }
            items(analysis.issues) { issue ->
                val isErr = issue.severity == "ERROR"
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isErr) cs.errorContainer.copy(alpha = 0.5f) else extras.warningContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, if (isErr) cs.error else extras.warning),
                    modifier = Modifier.fillMaxWidth().clickable { onJumpToFile(issue.filePath) }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                label = issue.severity,
                                color = if (isErr) cs.error else extras.warning,
                                containerColor = cs.background.copy(alpha = 0.45f)
                            )
                            Text("${issue.filePath}:${issue.line}", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        }
                        Text(issue.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Version History (${versions.size})", style = MaterialTheme.typography.titleSmall, color = cs.onBackground)
            }
        }
        items(versions, key = { it.id }) { ver ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ver.versionLabel, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        Text(ver.summary, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text(formatShortTime(ver.createdAt), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.restoreVersion(projectId, ver) }) {
                        Text("Restore")
                    }
                }
            }
        }
    }
}
