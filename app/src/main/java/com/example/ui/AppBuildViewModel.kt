package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppBuildRepository
import com.example.data.ai.ErrorFixProposal
import com.example.data.ai.GeminiCodeEngine
import com.example.data.local.AiMessageEntity
import com.example.data.local.AppBuildDatabase
import com.example.data.local.AppSettings
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.BuildJobEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.SettingsRepository
import com.example.domain.ArchiveManager
import com.example.domain.ExtractedProjectFile
import com.example.domain.GitHubImporter
import com.example.domain.GitHubRepoMeta
import com.example.domain.ProjectAnalysis
import com.example.domain.ProjectAnalyzer
import com.example.domain.StaticIssue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AppBuildViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Working(val status: String) : AiTaskState
    data class Success(val message: String, val projectId: Long? = null) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface GitHubState {
    data object Idle : GitHubState
    data object Loading : GitHubState
    data class MetaLoaded(val meta: GitHubRepoMeta) : GitHubState
    data class Imported(val projectId: Long, val summary: String) : GitHubState
    data class Error(val message: String) : GitHubState
}

data class DashboardMetrics(
    val totalProjects: Int = 0,
    val completedBuilds: Int = 0,
    val failedBuilds: Int = 0,
    val activeBuilds: Int = 0,
    val totalStorageBytes: Long = 0L
)

class AppBuildViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppBuildDatabase.getInstance(application)
    val repo = AppBuildRepository(application, db.dao())
    val settingsRepo = SettingsRepository(application)
    private val ai = GeminiCodeEngine()

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val projects: StateFlow<List<ProjectEntity>> = repo.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val buildJobs: StateFlow<List<BuildJobEntity>> = repo.allBuildJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artifacts: StateFlow<List<BuildArtifactEntity>> = repo.allArtifacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = repo.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadCount: StateFlow<Int> = repo.unreadCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        repo.allProjects,
        repo.allBuildJobs,
        repo.totalCodeBytes,
        repo.totalArtifactBytes
    ) { projList, jobList, codeBytes, artBytes ->
        DashboardMetrics(
            totalProjects = projList.size,
            completedBuilds = jobList.count { it.status == "COMPLETED" },
            failedBuilds = jobList.count { it.status == "FAILED" },
            activeBuilds = jobList.count { it.status == "RUNNING" },
            totalStorageBytes = codeBytes + artBytes
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    private val _aiBuilderState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiBuilderState: StateFlow<AiTaskState> = _aiBuilderState.asStateFlow()

    private val _githubState = MutableStateFlow<GitHubState>(GitHubState.Idle)
    val githubState: StateFlow<GitHubState> = _githubState.asStateFlow()

    private val _activeBuildJob = MutableStateFlow<BuildJobEntity?>(null)
    val activeBuildJob: StateFlow<BuildJobEntity?> = _activeBuildJob.asStateFlow()

    private val _streamingChatReply = MutableStateFlow<String?>(null)
    val streamingChatReply: StateFlow<String?> = _streamingChatReply.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _editorAiResult = MutableStateFlow<String?>(null)
    val editorAiResult: StateFlow<String?> = _editorAiResult.asStateFlow()

    private val _editorAiLoading = MutableStateFlow(false)
    val editorAiLoading: StateFlow<Boolean> = _editorAiLoading.asStateFlow()

    private val _fixProposal = MutableStateFlow<ErrorFixProposal?>(null)
    val fixProposal: StateFlow<ErrorFixProposal?> = _fixProposal.asStateFlow()

    private val _fixLoading = MutableStateFlow(false)
    val fixLoading: StateFlow<Boolean> = _fixLoading.asStateFlow()

    private val _fixError = MutableStateFlow<String?>(null)
    val fixError: StateFlow<String?> = _fixError.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    private val _openProjectEvent = MutableSharedFlow<Long>()
    val openProjectEvent = _openProjectEvent.asSharedFlow()

    fun observeProject(id: Long): Flow<ProjectEntity?> = repo.observeProject(id)
    fun observeFiles(id: Long): Flow<List<ProjectFileEntity>> = repo.observeFiles(id)
    fun observeVersions(id: Long): Flow<List<ProjectVersionEntity>> = repo.observeVersions(id)
    fun observeAiMessages(projectId: Long?): Flow<List<AiMessageEntity>> = repo.observeAiMessages(projectId)

    fun resetAiBuilderState() {
        _aiBuilderState.value = AiTaskState.Idle
    }

    fun resetGitHubState() {
        _githubState.value = GitHubState.Idle
    }

    fun clearEditorAiResult() {
        _editorAiResult.value = null
    }

    fun clearFixProposal() {
        _fixProposal.value = null
        _fixError.value = null
    }

    fun extractCodeBlock(text: String): String? = ai.extractFirstCodeBlock(text)

    fun notifyToast(msg: String) {
        viewModelScope.launch { _toastMessage.emit(msg) }
    }

    // --- AI APP BUILDER (Create or Modify Existing) ---
    fun buildProjectWithAi(
        prompt: String,
        targetType: String,
        modifyProjectId: Long? = null
    ) {
        if (prompt.isBlank()) {
            _aiBuilderState.value = AiTaskState.Error("Enter a description of what you want to build.")
            return
        }
        viewModelScope.launch {
            _aiBuilderState.value = AiTaskState.Working("Preparing workspace...")
            try {
                val existingFiles = if (modifyProjectId != null) repo.getFiles(modifyProjectId) else emptyList()
                val plan = ai.generateOrModifyProject(
                    userPrompt = prompt,
                    targetType = targetType,
                    existingFiles = existingFiles,
                    appLanguage = settings.value.language,
                    onStatus = { status -> _aiBuilderState.value = AiTaskState.Working(status) }
                )
                val targetId = if (modifyProjectId != null) {
                    repo.applyAiPlanToExistingProject(modifyProjectId, plan)
                    modifyProjectId
                } else {
                    repo.applyAiPlanToNewProject(plan, prompt)
                }
                _aiBuilderState.value = AiTaskState.Success(
                    message = "${plan.projectName}: ${plan.summary}",
                    projectId = targetId
                )
                _openProjectEvent.emit(targetId)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI builder timed out", e)
                _aiBuilderState.value = AiTaskState.Error("AI generation timed out. Try a shorter prompt or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI builder failed", e)
                _aiBuilderState.value = AiTaskState.Error(
                    e.localizedMessage ?: "AI generation failed. Check your connection and try again."
                )
            }
        }
    }

    // --- AI CODING ASSISTANT CHAT ---
    fun sendChatMessage(projectId: Long?, userMessage: String, currentHistory: List<AiMessageEntity>) {
        if (userMessage.isBlank()) return
        viewModelScope.launch {
            _chatError.value = null
            _streamingChatReply.value = ""
            try {
                repo.addAiMessage(projectId, "user", userMessage)
                val files = if (projectId != null) repo.getFiles(projectId) else emptyList()
                val historyPairs = currentHistory.map { it.role to it.content }
                val reply = ai.streamChat(
                    historyPairs = historyPairs,
                    userMessage = userMessage,
                    projectContext = files,
                    appLanguage = settings.value.language,
                    onChunk = { accumulated -> _streamingChatReply.value = accumulated }
                )
                _streamingChatReply.value = null
                if (reply.isNotBlank()) {
                    repo.addAiMessage(projectId, "model", reply)
                } else {
                    _chatError.value = "Model returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _streamingChatReply.value = null
                _chatError.value = "Response timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _streamingChatReply.value = null
                _chatError.value = e.localizedMessage ?: "AI assistant request failed."
            }
        }
    }

    fun clearChat(projectId: Long?) {
        viewModelScope.launch { repo.clearAiChat(projectId) }
    }

    // --- CODE EDITOR AI ACTION ---
    fun runEditorAiAction(action: String, filePath: String, code: String) {
        viewModelScope.launch {
            _editorAiLoading.value = true
            _editorAiResult.value = ""
            try {
                val out = ai.runEditorAction(
                    action = action,
                    filePath = filePath,
                    code = code,
                    appLanguage = settings.value.language,
                    onChunk = { _editorAiResult.value = it }
                )
                _editorAiResult.value = out.ifBlank { "No response returned." }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Editor AI action failed", e)
                _editorAiResult.value = "Error: ${e.localizedMessage ?: "AI action failed."}"
            } finally {
                _editorAiLoading.value = false
            }
        }
    }

    // --- AUTOMATIC ERROR FIXER ---
    fun requestAiErrorFix(projectId: Long, issue: StaticIssue, buildLogs: String = "") {
        viewModelScope.launch {
            _fixLoading.value = true
            _fixError.value = null
            _fixProposal.value = null
            try {
                val files = repo.getFiles(projectId)
                val targetFile = files.firstOrNull { it.path == issue.filePath }
                    ?: files.firstOrNull { it.path.endsWith(issue.filePath, true) }
                    ?: files.firstOrNull()
                    ?: throw IllegalStateException("No matching file found to fix.")

                val proposal = ai.proposeErrorFix(
                    errorTitle = issue.title,
                    errorDetail = issue.detail,
                    buildLogs = buildLogs,
                    file = targetFile,
                    appLanguage = settings.value.language
                )
                _fixProposal.value = proposal
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI error fix failed", e)
                _fixError.value = e.localizedMessage ?: "Failed to generate fix proposal."
            } finally {
                _fixLoading.value = false
            }
        }
    }

    fun applyFixAndOptionallyRebuild(projectId: Long, proposal: ErrorFixProposal, rebuildAfter: Boolean) {
        viewModelScope.launch {
            val applied = repo.applyErrorFix(projectId, proposal)
            if (applied) {
                _fixProposal.value = null
                _toastMessage.emit("Fix applied safely (previous version backed up).")
                if (rebuildAfter) runBuild(projectId)
            } else {
                _fixError.value = "Could not locate ${proposal.filePath} inside this project."
            }
        }
    }

    // --- PASTE CODE PROJECT ---
    fun createProjectFromPastedCode(
        projectName: String,
        fileName: String,
        code: String
    ) {
        if (code.isBlank()) {
            notifyToast("Paste some code first.")
            return
        }
        viewModelScope.launch {
            val safeFile = ArchiveManager.sanitizeEntryPath(fileName) ?: "main.html"
            val extracted = listOf(
                ExtractedProjectFile(
                    path = safeFile,
                    content = code,
                    language = ProjectAnalyzer.detectFileLanguage(safeFile),
                    sizeBytes = code.toByteArray(Charsets.UTF_8).size.toLong()
                )
            )
            val id = repo.createProjectWithFiles(
                name = projectName.ifBlank { safeFile.substringBeforeLast('.') },
                description = "Created from pasted ${ProjectAnalyzer.detectFileLanguage(safeFile)} code",
                source = "PASTE",
                extractedFiles = extracted
            )
            repo.addNotification("Project created", "Saved pasted code as $safeFile.", "SUCCESS", id)
            _openProjectEvent.emit(id)
        }
    }

    // --- BLANK / STARTER PROJECT ---
    fun createStarterProject(name: String, template: String) {
        viewModelScope.launch {
            val files = when (template) {
                "WEB" -> listOf(
                    fileSpec("index.html", """
                        <!DOCTYPE html>
                        <html lang="en">
                        <head>
                          <meta charset="UTF-8" />
                          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                          <title>$name</title>
                          <link rel="stylesheet" href="styles.css" />
                        </head>
                        <body>
                          <main class="card">
                            <h1>$name</h1>
                            <p>Built with App Build. Edit HTML, CSS, or JS and preview live.</p>
                            <button id="btn">Tap Me (0)</button>
                          </main>
                          <script src="app.js"></script>
                        </body>
                        </html>
                    """.trimIndent()),
                    fileSpec("styles.css", """
                        body { margin: 0; font-family: system-ui, sans-serif; background: #090d16; color: #f1f5f9; display: grid; place-items: center; min-height: 100vh; }
                        .card { background: #101624; border: 1px solid #2b3a57; padding: 28px; border-radius: 18px; max-width: 360px; text-align: center; }
                        button { background: #38bdf8; color: #041e2e; border: none; padding: 12px 20px; border-radius: 12px; font-weight: 700; cursor: pointer; }
                    """.trimIndent()),
                    fileSpec("app.js", """
                        let count = 0;
                        document.getElementById('btn').addEventListener('click', (e) => {
                          count += 1;
                          e.target.textContent = 'Tap Me (' + count + ')';
                        });
                    """.trimIndent())
                )
                "ANDROID_KOTLIN" -> listOf(
                    fileSpec("settings.gradle.kts", """rootProject.name = "${name.ifBlank { "MyApp" }}"\ninclude(":app")"""),
                    fileSpec("app/build.gradle.kts", """
                        plugins { id("com.android.application") }
                        android {
                            namespace = "com.example.myapp"
                            compileSdk = 35
                            defaultConfig {
                                applicationId = "com.example.myapp"
                                minSdk = 24
                                targetSdk = 35
                                versionCode = 1
                                versionName = "1.0"
                            }
                        }
                    """.trimIndent()),
                    fileSpec("app/src/main/AndroidManifest.xml", """
                        <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                            <application android:label="$name">
                                <activity android:name=".MainActivity" android:exported="true">
                                    <intent-filter>
                                        <action android:name="android.intent.action.MAIN" />
                                        <category android:name="android.intent.category.LAUNCHER" />
                                    </intent-filter>
                                </activity>
                            </application>
                        </manifest>
                    """.trimIndent()),
                    fileSpec("app/src/main/java/com/example/myapp/MainActivity.kt", """
                        package com.example.myapp
                        import android.app.Activity
                        import android.os.Bundle
                        import android.widget.TextView

                        class MainActivity : Activity() {
                            override fun onCreate(savedInstanceState: Bundle?) {
                                super.onCreate(savedInstanceState)
                                setContentView(TextView(this).apply { text = "Hello from $name!" })
                            }
                        }
                    """.trimIndent())
                )
                "FLUTTER" -> listOf(
                    fileSpec("pubspec.yaml", """
                        name: my_flutter_app
                        description: Starter Flutter app
                        version: 1.0.0+1
                        environment:
                          sdk: '>=3.3.0 <4.0.0'
                        dependencies:
                          flutter:
                            sdk: flutter
                    """.trimIndent()),
                    fileSpec("lib/main.dart", """
                        import 'package:flutter/material.dart';
                        void main() => runApp(const MyApp());
                        class MyApp extends StatelessWidget {
                          const MyApp({super.key});
                          @override
                          Widget build(BuildContext context) {
                            return const MaterialApp(
                              home: Scaffold(body: Center(child: Text('$name'))),
                            );
                          }
                        }
                    """.trimIndent())
                )
                else -> listOf(
                    fileSpec("main.py", "print('Hello from $name!')\n")
                )
            }
            val id = repo.createProjectWithFiles(
                name = name.ifBlank { "$template Starter" },
                description = "$template starter project created locally",
                source = "STARTER",
                extractedFiles = files
            )
            repo.addNotification("New project ready", "Created ${name.ifBlank { template }} starter.", "SUCCESS", id)
            _openProjectEvent.emit(id)
        }
    }

    private fun fileSpec(path: String, content: String) = ExtractedProjectFile(
        path = path,
        content = content,
        language = ProjectAnalyzer.detectFileLanguage(path),
        sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong()
    )

    // --- FILE & ZIP IMPORT (Zero-permission SAF URIs) ---
    fun importUrisAsProject(projectName: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            try {
                val (files, skipped) = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val collected = mutableListOf<ExtractedProjectFile>()
                    val skippedList = mutableListOf<String>()
                    uris.forEach { uri ->
                        val displayName = resolveFileName(uri) ?: "imported_file.txt"
                        if (displayName.endsWith(".zip", true)) {
                            resolver.openInputStream(uri)?.use { stream ->
                                val report = ArchiveManager.extractZip(stream)
                                collected += report.files
                                skippedList += report.skippedUnsupported
                                skippedList += report.skippedTooLarge.map { "$it (too large)" }
                            }
                        } else if (ProjectAnalyzer.isSupportedFile(displayName)) {
                            val text = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                            if (text.length <= 512 * 1024) {
                                collected += fileSpec(displayName, text)
                            } else {
                                skippedList += "$displayName (exceeds 512KB limit)"
                            }
                        } else {
                            skippedList += "$displayName (unsupported format)"
                        }
                    }
                    collected to skippedList
                }
                if (files.isEmpty()) {
                    val detail = if (skipped.isNotEmpty()) "Skipped: ${skipped.take(3).joinToString()}" else "No valid files found."
                    _toastMessage.emit("Import failed. $detail")
                    return@launch
                }
                val finalName = projectName.ifBlank {
                    resolveFileName(uris.first())?.substringBeforeLast('.') ?: "Imported Project"
                }
                val id = repo.createProjectWithFiles(
                    name = finalName,
                    description = "Imported ${files.size} file(s)" + if (skipped.isNotEmpty()) " • ${skipped.size} skipped" else "",
                    source = "UPLOAD",
                    extractedFiles = files
                )
                val skipNote = if (skipped.isNotEmpty()) " Skipped ${skipped.size} unsupported/large file(s)." else ""
                repo.addNotification("Project uploaded", "Imported ${files.size} file(s) into $finalName.$skipNote", "SUCCESS", id)
                _toastMessage.emit("Imported ${files.size} file(s).$skipNote")
                _openProjectEvent.emit(id)
            } catch (e: Exception) {
                Log.e(TAG, "Import failed", e)
                _toastMessage.emit("Upload error: ${e.localizedMessage ?: "Could not read file"}")
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    // --- GITHUB IMPORT ---
    fun inspectGitHubRepo(url: String) {
        viewModelScope.launch {
            _githubState.value = GitHubState.Loading
            GitHubImporter.fetchRepoMeta(url)
                .onSuccess { _githubState.value = GitHubState.MetaLoaded(it) }
                .onFailure { _githubState.value = GitHubState.Error(it.message ?: "Failed to inspect repo.") }
        }
    }

    fun importGitHubRepo(url: String, branch: String?) {
        viewModelScope.launch {
            _githubState.value = GitHubState.Loading
            GitHubImporter.downloadAndExtractRepo(url, branch)
                .onSuccess { res ->
                    val id = repo.createProjectWithFiles(
                        name = res.meta.repo,
                        description = res.meta.description.ifBlank { "Imported from ${res.meta.owner}/${res.meta.repo} (${res.branch})" },
                        source = "GITHUB",
                        extractedFiles = res.report.files,
                        githubUrl = "https://github.com/${res.meta.owner}/${res.meta.repo}",
                        githubBranch = res.branch
                    )
                    val skippedNote = if (res.report.skippedUnsupported.isNotEmpty()) {
                        " (${res.report.skippedUnsupported.size} skipped)"
                    } else ""
                    val msg = "Imported ${res.report.files.size} files from ${res.meta.owner}/${res.meta.repo}$skippedNote"
                    repo.addNotification("GitHub repo imported", msg, "SUCCESS", id)
                    _githubState.value = GitHubState.Imported(id, msg)
                    _openProjectEvent.emit(id)
                }
                .onFailure { _githubState.value = GitHubState.Error(it.message ?: "GitHub import failed.") }
        }
    }

    // --- BUILD PIPELINE ---
    fun runBuild(projectId: Long, targetOverride: String? = null) {
        viewModelScope.launch {
            try {
                repo.runRealBuildPipeline(projectId, targetOverride) { live ->
                    _activeBuildJob.value = live
                }
            } catch (e: Exception) {
                Log.e(TAG, "Build failed", e)
                _toastMessage.emit("Build error: ${e.localizedMessage}")
            }
        }
    }

    fun analyzeFiles(files: List<ProjectFileEntity>): ProjectAnalysis = ProjectAnalyzer.analyze(files)

    // --- FILE & PROJECT OPS ---
    fun saveFile(projectId: Long, fileId: Long, content: String, snapshot: Boolean = true) {
        viewModelScope.launch {
            repo.saveFileContent(projectId, fileId, content, createSnapshot = snapshot)
            _toastMessage.emit("File saved.")
        }
    }

    fun createFile(projectId: Long, path: String, content: String = "") {
        viewModelScope.launch {
            val id = repo.createOrReplaceFile(projectId, path, content)
            if (id != null) _toastMessage.emit("Created $path")
            else _toastMessage.emit("Invalid file path.")
        }
    }

    fun renameFile(projectId: Long, fileId: Long, newPath: String) {
        viewModelScope.launch {
            if (repo.renameFile(projectId, fileId, newPath)) _toastMessage.emit("Renamed to $newPath")
            else _toastMessage.emit("Invalid file path.")
        }
    }

    fun deleteFile(projectId: Long, fileId: Long) {
        viewModelScope.launch { repo.deleteFile(projectId, fileId) }
    }

    fun renameProject(projectId: Long, newName: String) {
        viewModelScope.launch { repo.renameProject(projectId, newName) }
    }

    fun duplicateProject(projectId: Long) {
        viewModelScope.launch { repo.duplicateProject(projectId) }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch { repo.deleteProject(projectId) }
    }

    fun restoreVersion(projectId: Long, version: ProjectVersionEntity) {
        viewModelScope.launch {
            repo.restoreVersion(projectId, version)
            _toastMessage.emit("Restored ${version.versionLabel}.")
        }
    }

    fun exportProjectZip(projectId: Long) {
        viewModelScope.launch {
            val artifact = repo.exportProjectZipArtifact(projectId)
            if (artifact != null) _toastMessage.emit("Exported ${artifact.fileName} to Downloads.")
        }
    }

    fun deleteArtifact(artifact: BuildArtifactEntity) {
        viewModelScope.launch { repo.deleteArtifact(artifact) }
    }

    fun markNotificationRead(id: Long) = viewModelScope.launch { repo.markNotificationRead(id) }
    fun markAllRead() = viewModelScope.launch { repo.markAllNotificationsRead() }
    fun clearNotifications() = viewModelScope.launch { repo.clearNotifications() }
    fun clearBuildHistory() = viewModelScope.launch {
        repo.clearBuildHistory()
        _toastMessage.emit("Build history cleared.")
    }

    fun clearTempFiles() = viewModelScope.launch {
        val freed = repo.clearTempFiles()
        _toastMessage.emit("Cleared ${ArchiveManager.formatBytes(freed)} of temp files.")
    }
}
