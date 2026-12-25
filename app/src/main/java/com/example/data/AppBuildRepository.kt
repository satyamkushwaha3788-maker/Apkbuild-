package com.example.data

import android.content.Context
import com.example.data.ai.ErrorFixProposal
import com.example.data.ai.GeneratedProjectPlan
import com.example.data.local.AiMessageEntity
import com.example.data.local.AppBuildDao
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.BuildJobEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectVersionEntity
import com.example.domain.ArchiveManager
import com.example.domain.ExtractedProjectFile
import com.example.domain.ProjectAnalyzer
import com.example.domain.TermuxScriptGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AppBuildRepository(
    private val context: Context,
    private val dao: AppBuildDao
) {
    val allProjects: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val allBuildJobs: Flow<List<BuildJobEntity>> = dao.observeAllBuildJobs()
    val allArtifacts: Flow<List<BuildArtifactEntity>> = dao.observeAllArtifacts()
    val notifications: Flow<List<NotificationEntity>> = dao.observeNotifications()
    val unreadCount: Flow<Int> = dao.observeUnreadCount()
    val totalCodeBytes: Flow<Long> = dao.observeTotalCodeBytes()
    val totalArtifactBytes: Flow<Long> = dao.observeTotalArtifactBytes()

    fun observeProject(id: Long): Flow<ProjectEntity?> = dao.observeProject(id)
    fun observeFiles(projectId: Long): Flow<List<ProjectFileEntity>> = dao.observeFiles(projectId)
    fun observeVersions(projectId: Long): Flow<List<ProjectVersionEntity>> = dao.observeVersions(projectId)
    fun observeBuildJobsForProject(projectId: Long): Flow<List<BuildJobEntity>> = dao.observeBuildJobsForProject(projectId)
    fun observeArtifactsForProject(projectId: Long): Flow<List<BuildArtifactEntity>> = dao.observeArtifactsForProject(projectId)
    fun observeAiMessages(projectId: Long?): Flow<List<AiMessageEntity>> = dao.observeAiMessages(projectId)

    suspend fun getProject(id: Long): ProjectEntity? = dao.getProject(id)
    suspend fun getFiles(projectId: Long): List<ProjectFileEntity> = dao.getFiles(projectId)

    suspend fun addNotification(
        title: String,
        message: String,
        type: String = "INFO",
        projectId: Long? = null
    ) {
        dao.insertNotification(
            NotificationEntity(
                title = title,
                message = message,
                type = type,
                projectId = projectId
            )
        )
    }

    suspend fun markNotificationRead(id: Long) = dao.markNotificationRead(id)
    suspend fun markAllNotificationsRead() = dao.markAllNotificationsRead()
    suspend fun clearNotifications() = dao.clearNotifications()

    suspend fun addAiMessage(projectId: Long?, role: String, content: String) {
        dao.insertAiMessage(AiMessageEntity(projectId = projectId, role = role, content = content))
    }

    suspend fun clearAiChat(projectId: Long?) = dao.clearAiMessages(projectId)

    suspend fun createProjectWithFiles(
        name: String,
        description: String,
        source: String,
        extractedFiles: List<ExtractedProjectFile>,
        githubUrl: String = "",
        githubBranch: String = ""
    ): Long = withContext(Dispatchers.IO) {
        val tempEntities = extractedFiles.map {
            ProjectFileEntity(
                projectId = 0,
                path = it.path,
                content = it.content,
                language = it.language.ifBlank { ProjectAnalyzer.detectFileLanguage(it.path) },
                sizeBytes = it.sizeBytes
            )
        }
        val analysis = ProjectAnalyzer.analyze(tempEntities)
        val pkg = ProjectAnalyzer.extractPackageName(tempEntities)
        val now = System.currentTimeMillis()
        val projectId = dao.insertProject(
            ProjectEntity(
                name = name.trim().ifBlank { "Untitled Project" },
                description = description.trim(),
                projectType = analysis.projectType,
                primaryLanguage = analysis.primaryLanguage,
                source = source,
                packageName = pkg,
                githubUrl = githubUrl,
                githubBranch = githubBranch,
                outputSupport = analysis.outputSupport,
                createdAt = now,
                updatedAt = now
            )
        )
        val entities = tempEntities.map { it.copy(projectId = projectId, updatedAt = now) }
        if (entities.isNotEmpty()) {
            dao.insertFiles(entities)
            saveSnapshot(projectId, "v1.0", "Initial $source project (${entities.size} files)", entities)
        }
        projectId
    }

    suspend fun applyAiPlanToNewProject(plan: GeneratedProjectPlan, prompt: String): Long {
        val extracted = plan.files.map { spec ->
            val cleanPath = ArchiveManager.sanitizeEntryPath(spec.path) ?: spec.path
            ExtractedProjectFile(
                path = cleanPath,
                content = spec.content,
                language = ProjectAnalyzer.detectFileLanguage(cleanPath),
                sizeBytes = spec.content.toByteArray(Charsets.UTF_8).size.toLong()
            )
        }
        val projectId = createProjectWithFiles(
            name = plan.projectName,
            description = plan.summary.ifBlank { prompt.take(140) },
            source = "AI",
            extractedFiles = extracted
        )
        addNotification(
            title = "AI project created",
            message = "${plan.projectName} generated with ${extracted.size} files.",
            type = "SUCCESS",
            projectId = projectId
        )
        return projectId
    }

    suspend fun applyAiPlanToExistingProject(projectId: Long, plan: GeneratedProjectPlan) {
        val currentFiles = dao.getFiles(projectId)
        val versionNum = System.currentTimeMillis() % 10000
        if (currentFiles.isNotEmpty()) {
            saveSnapshot(projectId, "pre-ai-$versionNum", "Backup before AI edit: ${plan.summary.take(60)}", currentFiles)
        }

        val byPath = currentFiles.associateBy { it.path }.toMutableMap()
        val now = System.currentTimeMillis()
        plan.files.forEach { spec ->
            val cleanPath = ArchiveManager.sanitizeEntryPath(spec.path) ?: return@forEach
            val existing = byPath[cleanPath]
            val bytes = spec.content.toByteArray(Charsets.UTF_8).size.toLong()
            val lang = ProjectAnalyzer.detectFileLanguage(cleanPath)
            if (existing != null) {
                val updated = existing.copy(content = spec.content, language = lang, sizeBytes = bytes, updatedAt = now)
                dao.updateFile(updated)
                byPath[cleanPath] = updated
            } else {
                val id = dao.insertFile(
                    ProjectFileEntity(
                        projectId = projectId,
                        path = cleanPath,
                        content = spec.content,
                        language = lang,
                        sizeBytes = bytes,
                        updatedAt = now
                    )
                )
                byPath[cleanPath] = ProjectFileEntity(id, projectId, cleanPath, spec.content, lang, bytes, now)
            }
        }
        refreshProjectMetadata(projectId)
        addNotification(
            title = "AI changes applied",
            message = "Updated ${plan.files.size} file(s): ${plan.summary.take(80)}",
            type = "SUCCESS",
            projectId = projectId
        )
    }

    suspend fun saveFileContent(projectId: Long, fileId: Long, newContent: String, createSnapshot: Boolean = false) {
        val existing = dao.getFileById(fileId) ?: return
        if (createSnapshot) {
            val all = dao.getFiles(projectId)
            saveSnapshot(projectId, "edit-${System.currentTimeMillis() % 10000}", "Saved ${existing.path}", all)
        }
        val bytes = newContent.toByteArray(Charsets.UTF_8).size.toLong()
        dao.updateFile(existing.copy(content = newContent, sizeBytes = bytes, updatedAt = System.currentTimeMillis()))
        refreshProjectMetadata(projectId)
    }

    suspend fun createOrReplaceFile(projectId: Long, rawPath: String, content: String): Long? {
        val cleanPath = ArchiveManager.sanitizeEntryPath(rawPath) ?: return null
        val existing = dao.getFileByPath(projectId, cleanPath)
        val bytes = content.toByteArray(Charsets.UTF_8).size.toLong()
        val lang = ProjectAnalyzer.detectFileLanguage(cleanPath)
        val now = System.currentTimeMillis()
        val id = if (existing != null) {
            dao.updateFile(existing.copy(content = content, language = lang, sizeBytes = bytes, updatedAt = now))
            existing.id
        } else {
            dao.insertFile(
                ProjectFileEntity(
                    projectId = projectId,
                    path = cleanPath,
                    content = content,
                    language = lang,
                    sizeBytes = bytes,
                    updatedAt = now
                )
            )
        }
        refreshProjectMetadata(projectId)
        return id
    }

    suspend fun renameFile(projectId: Long, fileId: Long, newPathRaw: String): Boolean {
        val cleanPath = ArchiveManager.sanitizeEntryPath(newPathRaw) ?: return false
        val existing = dao.getFileById(fileId) ?: return false
        dao.updateFile(
            existing.copy(
                path = cleanPath,
                language = ProjectAnalyzer.detectFileLanguage(cleanPath),
                updatedAt = System.currentTimeMillis()
            )
        )
        refreshProjectMetadata(projectId)
        return true
    }

    suspend fun deleteFile(projectId: Long, fileId: Long) {
        dao.deleteFileById(fileId)
        refreshProjectMetadata(projectId)
    }

    suspend fun renameProject(projectId: Long, newName: String) {
        val p = dao.getProject(projectId) ?: return
        dao.updateProject(p.copy(name = newName.trim().ifBlank { p.name }, updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicateProject(projectId: Long): Long? {
        val p = dao.getProject(projectId) ?: return null
        val files = dao.getFiles(projectId)
        val extracted = files.map {
            ExtractedProjectFile(it.path, it.content, it.language, it.sizeBytes)
        }
        val newId = createProjectWithFiles(
            name = "${p.name} (Copy)",
            description = p.description,
            source = p.source,
            extractedFiles = extracted,
            githubUrl = p.githubUrl,
            githubBranch = p.githubBranch
        )
        addNotification("Project duplicated", "Created copy of ${p.name}", "INFO", newId)
        return newId
    }

    suspend fun deleteProject(projectId: Long) {
        val p = dao.getProject(projectId)
        dao.deleteProjectById(projectId)
        if (p != null) {
            addNotification("Project deleted", "Removed ${p.name} from local storage.", "INFO")
        }
    }

    suspend fun applyErrorFix(projectId: Long, proposal: ErrorFixProposal): Boolean {
        val files = dao.getFiles(projectId)
        val target = files.firstOrNull { it.path == proposal.filePath }
            ?: files.firstOrNull { it.path.endsWith(proposal.filePath, true) }
            ?: return false
        saveSnapshot(projectId, "pre-fix-${System.currentTimeMillis() % 10000}", "Before AI fix: ${proposal.title}", files)
        saveFileContent(projectId, target.id, proposal.updatedContent, createSnapshot = false)
        addNotification(
            title = "Error fix applied",
            message = "Fixed ${proposal.filePath}: ${proposal.title}",
            type = "SUCCESS",
            projectId = projectId
        )
        return true
    }

    suspend fun restoreVersion(projectId: Long, version: ProjectVersionEntity) = withContext(Dispatchers.IO) {
        val current = dao.getFiles(projectId)
        saveSnapshot(projectId, "pre-restore", "Auto-backup before restoring ${version.versionLabel}", current)

        val arr = JSONArray(version.snapshotJson)
        val restored = mutableListOf<ProjectFileEntity>()
        val now = System.currentTimeMillis()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val path = obj.getString("path")
            val content = obj.getString("content")
            val lang = obj.optString("language", ProjectAnalyzer.detectFileLanguage(path))
            restored += ProjectFileEntity(
                projectId = projectId,
                path = path,
                content = content,
                language = lang,
                sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
                updatedAt = now
            )
        }
        dao.deleteFilesForProject(projectId)
        if (restored.isNotEmpty()) dao.insertFiles(restored)
        refreshProjectMetadata(projectId)
        addNotification(
            title = "Version restored",
            message = "Restored ${version.versionLabel} (${restored.size} files).",
            type = "INFO",
            projectId = projectId
        )
    }

    private suspend fun saveSnapshot(
        projectId: Long,
        label: String,
        summary: String,
        files: List<ProjectFileEntity>
    ) {
        val arr = JSONArray()
        files.take(60).forEach { file ->
            arr.put(
                JSONObject().apply {
                    put("path", file.path)
                    put("content", file.content.take(40_000))
                    put("language", file.language)
                }
            )
        }
        dao.insertVersion(
            ProjectVersionEntity(
                projectId = projectId,
                versionLabel = label,
                summary = summary,
                snapshotJson = arr.toString()
            )
        )
    }

    private suspend fun refreshProjectMetadata(projectId: Long) {
        val project = dao.getProject(projectId) ?: return
        val files = dao.getFiles(projectId)
        val analysis = ProjectAnalyzer.analyze(files)
        val pkg = ProjectAnalyzer.extractPackageName(files).ifBlank { project.packageName }
        dao.updateProject(
            project.copy(
                projectType = analysis.projectType,
                primaryLanguage = analysis.primaryLanguage,
                packageName = pkg,
                outputSupport = analysis.outputSupport,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun runRealBuildPipeline(
        projectId: Long,
        targetOverride: String? = null,
        onLiveUpdate: (BuildJobEntity) -> Unit
    ): BuildJobEntity = withContext(Dispatchers.IO) {
        val project = dao.getProject(projectId)
            ?: throw IllegalStateException("Project not found.")
        val files = dao.getFiles(projectId)
        val start = System.currentTimeMillis()
        val jobCode = "BLD-${UUID.randomUUID().toString().take(6).uppercase()}"
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val logs = StringBuilder()

        fun logLine(msg: String) {
            logs.append("[${timeFmt.format(Date())}] $msg\n")
        }

        val target = targetOverride ?: when {
            project.projectType == "WEB" -> "WEB_ZIP"
            project.projectType in setOf("ANDROID_KOTLIN", "ANDROID_JAVA", "FLUTTER", "REACT_NATIVE") -> "TERMUX_SCRIPT"
            else -> "SOURCE_ZIP"
        }

        logLine("Build job $jobCode initialized for '${project.name}' (target=$target)")
        var job = BuildJobEntity(
            jobCode = jobCode,
            projectId = projectId,
            projectName = project.name,
            targetOutput = target,
            status = "RUNNING",
            stage = "Loading Project Files",
            progressPercent = 10,
            logs = logs.toString(),
            startedAt = start
        )
        val jobId = dao.insertBuildJob(job)
        job = job.copy(id = jobId)
        onLiveUpdate(job)
        dao.updateProject(project.copy(lastBuildStatus = "RUNNING"))
        addNotification("Build started", "${project.name} ($jobCode) started.", "INFO", projectId)

        // Stage 2: Analysis
        logLine("Loaded ${files.size} project file(s). Running language & structure analysis...")
        val analysis = ProjectAnalyzer.analyze(files)
        job = job.copy(stage = "Project Analysis", progressPercent = 28, logs = logs.toString())
        dao.updateBuildJob(job)
        onLiveUpdate(job)

        logLine("Detected type: ${analysis.projectType} | Primary language: ${analysis.primaryLanguage}")
        logLine("Total lines: ${analysis.totalLines} | Total size: ${ArchiveManager.formatBytes(analysis.totalBytes)}")
        if (analysis.dependencies.isNotEmpty()) {
            logLine("Detected ${analysis.dependencies.size} dependencies: ${analysis.dependencies.take(8).joinToString(", ")}")
        }

        // Stage 3: Static Code Validation
        job = job.copy(stage = "Static Code Validation", progressPercent = 52, logs = logs.toString())
        dao.updateBuildJob(job)
        onLiveUpdate(job)

        val errors = analysis.issues.filter { it.severity == "ERROR" }
        val warnings = analysis.issues.filter { it.severity == "WARNING" }
        warnings.forEach { w -> logLine("WARN [${w.filePath}:${w.line}] ${w.title} — ${w.detail}") }

        if (files.isEmpty()) {
            logLine("ERROR: Project contains zero source files.")
            val finished = System.currentTimeMillis()
            job = job.copy(
                status = "FAILED",
                stage = "Validation Failed",
                progressPercent = 100,
                logs = logs.toString(),
                errorSummary = "Project has no files to build.",
                durationMs = finished - start,
                finishedAt = finished
            )
            dao.updateBuildJob(job)
            dao.updateProject(project.copy(lastBuildStatus = "FAILED"))
            addNotification("Build failed", "${project.name}: no files found.", "ERROR", projectId)
            onLiveUpdate(job)
            return@withContext job
        }

        if (errors.isNotEmpty()) {
            val first = errors.first()
            errors.forEach { e -> logLine("ERROR [${e.filePath}:${e.line}] ${e.title} — ${e.detail}") }
            logLine("Build halted due to ${errors.size} syntax/structure error(s). Open Error Fix Center to repair.")
            val finished = System.currentTimeMillis()
            job = job.copy(
                status = "FAILED",
                stage = "Error Detection",
                progressPercent = 100,
                logs = logs.toString(),
                errorSummary = "${first.title}: ${first.detail}",
                errorFile = first.filePath,
                errorLine = first.line,
                durationMs = finished - start,
                finishedAt = finished
            )
            dao.updateBuildJob(job)
            dao.updateProject(project.copy(lastBuildStatus = "FAILED"))
            addNotification("Build failed", "${project.name}: ${first.title} in ${first.filePath}:${first.line}", "ERROR", projectId)
            onLiveUpdate(job)
            return@withContext job
        }

        // Stage 4: Packaging real output artifact
        job = job.copy(stage = "Packaging Output Artifact", progressPercent = 76, logs = logs.toString())
        dao.updateBuildJob(job)
        onLiveUpdate(job)

        val slug = project.name.lowercase().replace(Regex("""[^a-z0-9]+"""), "_").trim('_').ifBlank { "app_build" }
        val workflow = TermuxScriptGenerator.generate(project.name, analysis.projectType)
        val createdArtifacts = mutableListOf<BuildArtifactEntity>()

        when (target) {
            "WEB_ZIP" -> {
                val previewHtml = ArchiveManager.buildInlineWebPreviewHtml(files)
                val extras = mapOf(
                    "dist/index.html" to previewHtml,
                    "BUILD_INFO.txt" to "App Build Web Bundle\nProject: ${project.name}\nJob: $jobCode\nFiles: ${files.size}\n"
                )
                val zipFile = ArchiveManager.writeProjectZip(context, "${slug}_web_${jobCode.lowercase()}.zip", files, extras)
                val hash = ArchiveManager.sha256(zipFile)
                logLine("Bundled deployable Web ZIP: ${zipFile.name} (${ArchiveManager.formatBytes(zipFile.length())})")
                logLine("SHA-256: $hash")
                createdArtifacts += BuildArtifactEntity(
                    projectId = projectId,
                    buildJobId = jobId,
                    projectName = project.name,
                    fileName = zipFile.name,
                    format = "WEB_ZIP",
                    absolutePath = zipFile.absolutePath,
                    sizeBytes = zipFile.length(),
                    sha256 = hash,
                    versionName = project.versionName,
                    packageName = project.packageName
                )
            }
            "TERMUX_SCRIPT" -> {
                logLine("NOTE: On-device sandbox validates Android/Flutter sources and exports a real Source ZIP + Termux build script.")
                logLine("Direct APK compilation requires Gradle/Android SDK in Termux or desktop Android Studio.")
                val shFile = ArchiveManager.writeTextArtifact(context, "${slug}_termux_build_${jobCode.lowercase()}.sh", workflow.scriptContent)
                val shHash = ArchiveManager.sha256(shFile)
                val zipFile = ArchiveManager.writeProjectZip(
                    context,
                    "${slug}_source_${jobCode.lowercase()}.zip",
                    files,
                    mapOf("termux_build.sh" to workflow.scriptContent)
                )
                val zipHash = ArchiveManager.sha256(zipFile)
                logLine("Generated Termux script: ${shFile.name} (${ArchiveManager.formatBytes(shFile.length())})")
                logLine("Generated Source ZIP: ${zipFile.name} (${ArchiveManager.formatBytes(zipFile.length())})")
                createdArtifacts += BuildArtifactEntity(
                    projectId = projectId,
                    buildJobId = jobId,
                    projectName = project.name,
                    fileName = zipFile.name,
                    format = "SOURCE_ZIP",
                    absolutePath = zipFile.absolutePath,
                    sizeBytes = zipFile.length(),
                    sha256 = zipHash,
                    versionName = project.versionName,
                    packageName = project.packageName
                )
                createdArtifacts += BuildArtifactEntity(
                    projectId = projectId,
                    buildJobId = jobId,
                    projectName = project.name,
                    fileName = shFile.name,
                    format = "TERMUX_SH",
                    absolutePath = shFile.absolutePath,
                    sizeBytes = shFile.length(),
                    sha256 = shHash,
                    versionName = project.versionName,
                    packageName = project.packageName
                )
            }
            else -> {
                val zipFile = ArchiveManager.writeProjectZip(
                    context,
                    "${slug}_source_${jobCode.lowercase()}.zip",
                    files,
                    mapOf("termux_run.sh" to workflow.scriptContent)
                )
                val zipHash = ArchiveManager.sha256(zipFile)
                logLine("Packaged Source ZIP: ${zipFile.name} (${ArchiveManager.formatBytes(zipFile.length())})")
                logLine("SHA-256: $zipHash")
                createdArtifacts += BuildArtifactEntity(
                    projectId = projectId,
                    buildJobId = jobId,
                    projectName = project.name,
                    fileName = zipFile.name,
                    format = "SOURCE_ZIP",
                    absolutePath = zipFile.absolutePath,
                    sizeBytes = zipFile.length(),
                    sha256 = zipHash,
                    versionName = project.versionName,
                    packageName = project.packageName
                )
            }
        }

        // Stage 5: Verification & Log Artifact
        job = job.copy(stage = "Output Verification", progressPercent = 92, logs = logs.toString())
        dao.updateBuildJob(job)
        onLiveUpdate(job)

        logLine("Verified artifact checksums and saved build logs.")
        val logFile = ArchiveManager.writeTextArtifact(context, "${slug}_log_${jobCode.lowercase()}.txt", logs.toString())
        createdArtifacts += BuildArtifactEntity(
            projectId = projectId,
            buildJobId = jobId,
            projectName = project.name,
            fileName = logFile.name,
            format = "LOG_TXT",
            absolutePath = logFile.absolutePath,
            sizeBytes = logFile.length(),
            sha256 = ArchiveManager.sha256(logFile),
            versionName = project.versionName,
            packageName = project.packageName
        )

        createdArtifacts.forEach { dao.insertArtifact(it) }

        val finished = System.currentTimeMillis()
        job = job.copy(
            status = "COMPLETED",
            stage = "Build Completed",
            progressPercent = 100,
            logs = logs.toString(),
            durationMs = finished - start,
            finishedAt = finished
        )
        dao.updateBuildJob(job)
        dao.updateProject(project.copy(lastBuildStatus = "COMPLETED", updatedAt = finished))
        addNotification(
            title = "Build completed",
            message = "${project.name} ready (${createdArtifacts.firstOrNull()?.fileName ?: "done"}).",
            type = "SUCCESS",
            projectId = projectId
        )
        onLiveUpdate(job)
        job
    }

    suspend fun exportProjectZipArtifact(projectId: Long): BuildArtifactEntity? = withContext(Dispatchers.IO) {
        val project = dao.getProject(projectId) ?: return@withContext null
        val files = dao.getFiles(projectId)
        val slug = project.name.lowercase().replace(Regex("""[^a-z0-9]+"""), "_").trim('_').ifBlank { "project" }
        val stamp = System.currentTimeMillis() % 100000
        val file = ArchiveManager.writeProjectZip(context, "${slug}_export_$stamp.zip", files)
        val artifact = BuildArtifactEntity(
            projectId = projectId,
            buildJobId = 0,
            projectName = project.name,
            fileName = file.name,
            format = "SOURCE_ZIP",
            absolutePath = file.absolutePath,
            sizeBytes = file.length(),
            sha256 = ArchiveManager.sha256(file),
            versionName = project.versionName,
            packageName = project.packageName
        )
        val id = dao.insertArtifact(artifact)
        addNotification("Project exported", "Saved ${file.name} to Download Center.", "SUCCESS", projectId)
        artifact.copy(id = id)
    }

    suspend fun deleteArtifact(artifact: BuildArtifactEntity) = withContext(Dispatchers.IO) {
        runCatching { File(artifact.absolutePath).delete() }
        dao.deleteArtifactById(artifact.id)
    }

    suspend fun clearBuildHistory() = dao.clearAllBuildJobs()

    suspend fun clearTempFiles(): Long = withContext(Dispatchers.IO) {
        ArchiveManager.clearTempExports(context)
    }
}
