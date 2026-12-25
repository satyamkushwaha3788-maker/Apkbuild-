package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProjectEntity
import com.example.ui.AiTaskState
import com.example.ui.AppBuildViewModel
import com.example.ui.GitHubState
import com.example.ui.UiStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun AiBuilderScreen(
    vm: AppBuildViewModel,
    strings: UiStrings,
    projects: List<ProjectEntity>,
    initialSubTab: Int,
    onSubTabChange: (Int) -> Unit,
    onOpenProject: (Long) -> Unit
) {
    val tabs = listOf("AI Builder", "GitHub", "Upload", "Paste Code", "AI Chat")
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScrollableTabRow(
            selectedTabIndex = initialSubTab.coerceIn(0, tabs.lastIndex),
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = initialSubTab == idx,
                    onClick = { onSubTabChange(idx) },
                    modifier = Modifier.testTag("builder_tab_$idx"),
                    text = {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        when (initialSubTab) {
            0 -> AiPromptBuilderPane(vm, strings, projects, onOpenProject)
            1 -> GitHubImportPane(vm, onOpenProject)
            2 -> UploadFilesPane(vm)
            3 -> PasteCodePane(vm)
            4 -> AiAssistantChatPane(vm, projectId = null)
        }
    }
}

@Composable
private fun AiPromptBuilderPane(
    vm: AppBuildViewModel,
    strings: UiStrings,
    projects: List<ProjectEntity>,
    onOpenProject: (Long) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val state by vm.aiBuilderState.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var targetType by remember { mutableStateOf("AUTO") }
    var modifyTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val targets = listOf("AUTO", "WEB", "ANDROID_KOTLIN", "FLUTTER", "PYTHON", "CPP")
    val quickPrompts = listOf(
        "Create a modern dark music player web app with playlists, search, and audio controls",
        "Ek Hinglish expense tracker web app banao with monthly chart and category filter",
        "एक सुंदर कैलकुलेटर और यूनिट कन्वर्टर वेबसाइट बनाएं",
        "Create a Kotlin Android starter app for a simple Pomodoro timer"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = cs.surfaceContainer,
            border = BorderStroke(1.dp, cs.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gemini AI App Builder", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                }
                Text(
                    "Describe your app, website, or modification in English, Hindi, or Hinglish. Powered by Firebase AI Logic (no API key needed).",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )

                // Mode selector: New vs Modify Existing
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modifyTarget == null,
                        onClick = { modifyTarget = null },
                        label = { Text("New Project") },
                        modifier = Modifier.testTag("mode_new_project")
                    )
                    if (projects.isNotEmpty()) {
                        FilterChip(
                            selected = modifyTarget != null,
                            onClick = { modifyTarget = modifyTarget ?: projects.first() },
                            label = { Text("Modify Existing") },
                            modifier = Modifier.testTag("mode_modify_project")
                        )
                    }
                }

                AnimatedVisibility(visible = modifyTarget != null && projects.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        projects.take(8).forEach { proj ->
                            FilterChip(
                                selected = modifyTarget?.id == proj.id,
                                onClick = { modifyTarget = proj },
                                label = { Text(proj.name, maxLines = 1) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = { Text(strings.promptHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .testTag("ai_prompt_input"),
                    shape = MaterialTheme.shapes.medium
                )

                if (modifyTarget == null) {
                    Text("Target Stack", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        targets.forEach { t ->
                            FilterChip(
                                selected = targetType == t,
                                onClick = { targetType = t },
                                label = { Text(t.replace("_", " ")) }
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        vm.buildProjectWithAi(prompt, targetType, modifyTarget?.id)
                    },
                    enabled = state !is AiTaskState.Working && prompt.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_generate_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (state is AiTaskState.Working) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = cs.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text((state as AiTaskState.Working).status)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (modifyTarget == null) strings.generateBtn else strings.modifyBtn)
                    }
                }
            }
        }

        // Real AI status / error card
        when (val s = state) {
            is AiTaskState.Working -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = cs.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.status, style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            is AiTaskState.Success -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extras.successContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, extras.success),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Generation Complete", style = MaterialTheme.typography.titleSmall, color = extras.success)
                        Text(s.message, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        if (s.projectId != null) {
                            OutlinedButton(onClick = { onOpenProject(s.projectId) }) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Workspace")
                            }
                        }
                    }
                }
            }
            is AiTaskState.Error -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = cs.errorContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, cs.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Generation Failed", style = MaterialTheme.typography.titleSmall, color = cs.error)
                        Text(s.message, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer)
                        OutlinedButton(onClick = { vm.resetAiBuilderState() }) { Text("Dismiss") }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }

        Text("Starter Prompts (EN / Hinglish / हिंदी)", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
        quickPrompts.forEach { sample ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { prompt = sample },
                shape = MaterialTheme.shapes.medium,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Text(
                    text = sample,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun GitHubImportPane(
    vm: AppBuildViewModel,
    onOpenProject: (Long) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val ghState by vm.githubState.collectAsStateWithLifecycle()

    var url by remember { mutableStateOf("") }
    var selectedBranch by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = cs.surfaceContainer,
            border = BorderStroke(1.dp, cs.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Source, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("GitHub Repository Import", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                }
                Text(
                    "Import any public GitHub repository safely via HTTPS ZIP download. Path-traversal protection skips unsafe entries and ignores node_modules/.git.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Repository URL or owner/repo") },
                    placeholder = { Text("https://github.com/owner/repo") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_url_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { vm.inspectGitHubRepo(url) },
                        enabled = url.isNotBlank() && ghState !is GitHubState.Loading,
                        modifier = Modifier.weight(1f).testTag("github_inspect_button")
                    ) { Text("Inspect Repo") }
                    Button(
                        onClick = { vm.importGitHubRepo(url, selectedBranch.ifBlank { null }) },
                        enabled = url.isNotBlank() && ghState !is GitHubState.Loading,
                        modifier = Modifier.weight(1f).testTag("github_import_button")
                    ) { Text("Import ZIP") }
                }
            }
        }

        when (val s = ghState) {
            is GitHubState.Loading -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Fetching repository securely from GitHub...", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            is GitHubState.MetaLoaded -> {
                val m = s.meta
                if (selectedBranch.isBlank()) selectedBranch = m.defaultBranch
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${m.owner}/${m.repo}", style = MaterialTheme.typography.titleMedium, color = cs.primary)
                        if (m.description.isNotBlank()) Text(m.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text("Language: ${m.language}  •  Stars: ${m.stars}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        Text("Select Branch:", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            m.branches.forEach { br ->
                                FilterChip(
                                    selected = selectedBranch == br,
                                    onClick = { selectedBranch = br },
                                    label = { Text(br) }
                                )
                            }
                        }
                        Button(
                            onClick = { vm.importGitHubRepo(url, selectedBranch) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Download & Analyze '$selectedBranch'") }
                    }
                }
            }
            is GitHubState.Imported -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extras.successContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, extras.success)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Import Complete", style = MaterialTheme.typography.titleSmall, color = extras.success)
                        Text(s.summary, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        OutlinedButton(onClick = { onOpenProject(s.projectId) }) { Text("Open Project") }
                    }
                }
            }
            is GitHubState.Error -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = cs.errorContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, cs.error)
                ) {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer, modifier = Modifier.padding(14.dp))
                }
            }
            GitHubState.Idle -> Unit
        }
    }
}

@Composable
private fun UploadFilesPane(vm: AppBuildViewModel) {
    val cs = MaterialTheme.colorScheme
    var projectName by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) selectedUris = uris
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = cs.surfaceContainer,
            border = BorderStroke(1.dp, cs.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload ZIP or Source Files", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                }
                Text(
                    "Uses Android's zero-permission document picker. Supports ZIP archives, HTML, CSS, JS/TS, Kotlin, Java, Dart, Python, C/C++, Go, Rust, JSON, XML, Gradle, YAML, SQL, and Markdown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upload_project_name")
                )
                OutlinedButton(
                    onClick = { multiPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pick_files_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedUris.isEmpty()) "Choose Files or ZIP Archive" else "${selectedUris.size} file(s) selected")
                }
                Button(
                    onClick = {
                        vm.importUrisAsProject(projectName, selectedUris)
                        selectedUris = emptyList()
                        projectName = ""
                    },
                    enabled = selectedUris.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("import_selected_button")
                ) {
                    Text("Extract & Create Project")
                }
            }
        }
    }
}

@Composable
private fun PasteCodePane(vm: AppBuildViewModel) {
    val cs = MaterialTheme.colorScheme
    var projectName by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("index.html") }
    var code by remember { mutableStateOf("") }

    val quickNames = listOf("index.html", "app.js", "styles.css", "MainActivity.kt", "main.dart", "main.py", "main.cpp")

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
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Paste Code to Project", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                }
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("paste_project_name")
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File Path / Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("paste_file_name")
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickNames.forEach { n ->
                        FilterChip(selected = fileName == n, onClick = { fileName = n }, label = { Text(n) })
                    }
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    placeholder = { Text("Paste HTML, JS, Kotlin, Dart, Python, C++ code here...") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .testTag("paste_code_input")
                )
                Button(
                    onClick = { vm.createProjectFromPastedCode(projectName, fileName, code) },
                    enabled = code.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("paste_create_button")
                ) {
                    Text("Create Project & Open Editor")
                }
            }
        }
    }
}

@Composable
fun AiAssistantChatPane(
    vm: AppBuildViewModel,
    projectId: Long?,
    onApplyCodeBlock: ((String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val messages by vm.observeAiMessages(projectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val streaming by vm.streamingChatReply.collectAsStateWithLifecycle()
    val error by vm.chatError.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(cs.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = cs.tertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (projectId == null) "Global AI Coding Assistant" else "Project AI Assistant",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant
                )
            }
            if (messages.isNotEmpty()) {
                IconButton(onClick = { vm.clearChat(projectId) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear chat", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streaming == null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, cs.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Ask anything in English, Hindi, or Hinglish", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text(
                                "Explain code, write functions, fix errors, design schemas, or optimize performance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val codeSnippet = if (!isUser) vm.extractCodeBlock(msg.content) else null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 16.dp
                        ),
                        color = if (isUser) cs.primaryContainer else cs.surfaceContainer,
                        border = BorderStroke(1.dp, if (isUser) cs.primary.copy(alpha = 0.4f) else cs.outlineVariant),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) cs.onPrimaryContainer else cs.onSurface
                            )
                            if (codeSnippet != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cs.surfaceContainerHigh,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("code", codeSnippet))
                                                vm.notifyToast("Code copied")
                                            }
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = cs.primary, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Copy Code", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                        }
                                    }
                                    if (onApplyCodeBlock != null) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = cs.primaryContainer,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onApplyCodeBlock(codeSnippet) }
                                        ) {
                                            Text(
                                                "Apply to File",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onPrimaryContainer,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (streaming != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, cs.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = streaming!!.ifBlank { "Thinking..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface
                            )
                        }
                    }
                }
            }

            if (error != null) {
                item {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = cs.error)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surface)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask AI assistant...") },
                modifier = Modifier.weight(1f).testTag("chat_input"),
                maxLines = 3,
                shape = RoundedCornerShape(14.dp)
            )
            IconButton(
                onClick = {
                    val text = input.trim()
                    if (text.isNotEmpty()) {
                        vm.sendChatMessage(projectId, text, messages)
                        input = ""
                    }
                },
                enabled = input.isNotBlank() && streaming == null,
                modifier = Modifier.testTag("chat_send_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (input.isNotBlank() && streaming == null) cs.primary else cs.onSurfaceVariant
                )
            }
        }
    }
}
