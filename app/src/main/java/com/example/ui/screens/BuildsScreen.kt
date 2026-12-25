package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.BuildJobEntity
import com.example.data.local.ProjectEntity
import com.example.domain.ArchiveManager
import com.example.domain.StaticIssue
import com.example.ui.AppBuildViewModel
import com.example.ui.components.BuildStatusBadge
import com.example.ui.components.formatShortTime
import com.example.ui.components.shareArtifact
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import java.io.File

@Composable
fun BuildsScreen(
    vm: AppBuildViewModel,
    projects: List<ProjectEntity>,
    jobs: List<BuildJobEntity>,
    artifacts: List<BuildArtifactEntity>
) {
    val cs = MaterialTheme.colorScheme
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Build Center", "Error Fixer", "Downloads", "History")

    Column(modifier = Modifier.fillMaxSize().background(cs.background)) {
        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 12.dp,
            containerColor = cs.surface
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    modifier = Modifier.testTag("builds_tab_$idx"),
                    text = { Text(label, maxLines = 1) }
                )
            }
        }
        when (tab) {
            0 -> LiveBuildCenterPane(vm, projects, jobs)
            1 -> ErrorFixCenterPane(vm, jobs)
            2 -> DownloadCenterPane(vm, artifacts)
            3 -> BuildHistoryPane(vm, jobs)
        }
    }
}

@Composable
private fun LiveBuildCenterPane(
    vm: AppBuildViewModel,
    projects: List<ProjectEntity>,
    jobs: List<BuildJobEntity>
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val activeJob by vm.activeBuildJob.collectAsStateWithLifecycle()
    val displayJob = activeJob ?: jobs.firstOrNull()
    var selectedProject by remember(projects) { mutableStateOf(projects.firstOrNull()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Run Build Pipeline", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    }
                    if (projects.isEmpty()) {
                        Text("Create or import a project first to run validation & build packaging.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            projects.forEach { proj ->
                                FilterChip(
                                    selected = selectedProject?.id == proj.id,
                                    onClick = { selectedProject = proj },
                                    label = { Text(proj.name, maxLines = 1) }
                                )
                            }
                        }
                        selectedProject?.let { proj ->
                            Text("Target Output: ${proj.outputSupport}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Button(
                                onClick = { vm.runBuild(proj.id) },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_build_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Build '${proj.name}'")
                            }
                        }
                    }
                }
            }
        }

        if (displayJob != null) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        when (displayJob.status) {
                            "COMPLETED" -> extras.success
                            "FAILED" -> cs.error
                            else -> cs.primary
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayJob.projectName, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                Text("Job ${displayJob.jobCode} • ${displayJob.targetOutput}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            BuildStatusBadge(displayJob.status)
                        }
                        Text("Stage: ${displayJob.stage} (${displayJob.progressPercent}%)", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        LinearProgressIndicator(
                            progress = { displayJob.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (displayJob.durationMs > 0) {
                            Text("Elapsed: ${displayJob.durationMs} ms", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        if (displayJob.errorSummary.isNotBlank()) {
                            Surface(color = cs.errorContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = "${displayJob.errorFile}:${displayJob.errorLine} — ${displayJob.errorSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Text("Build Console Logs", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        Surface(
                            color = extras.codeBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, cs.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayJob.logs.ifBlank { "Waiting for logs..." },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorFixCenterPane(
    vm: AppBuildViewModel,
    jobs: List<BuildJobEntity>
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current
    val failedJobs = jobs.filter { it.status == "FAILED" }
    val proposal by vm.fixProposal.collectAsStateWithLifecycle()
    val fixLoading by vm.fixLoading.collectAsStateWithLifecycle()
    val fixError by vm.fixError.collectAsStateWithLifecycle()
    var activeProjectId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (failedJobs.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No Build Errors Found", style = MaterialTheme.typography.titleMedium, color = extras.success)
                        Text(
                            "Run a build on any project. If syntax, JSON, HTML tag, or structure errors occur, they appear here for one-tap AI diagnosis and safe patching.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(failedJobs, key = { it.id }) { job ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BugReport, contentDescription = null, tint = cs.error, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(job.projectName, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                            Text(job.jobCode, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        if (job.errorFile.isNotBlank()) {
                            Text("File: ${job.errorFile} (Line ${job.errorLine})", style = MaterialTheme.typography.labelMedium, color = cs.error)
                        }
                        Text(job.errorSummary.ifBlank { "Build failed — inspect logs." }, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    activeProjectId = job.projectId
                                    val issue = StaticIssue(
                                        severity = "ERROR",
                                        filePath = job.errorFile.ifBlank { "index.html" },
                                        line = job.errorLine.coerceAtLeast(1),
                                        title = job.errorSummary.substringBefore(":"),
                                        detail = job.errorSummary
                                    )
                                    vm.requestAiErrorFix(job.projectId, issue, job.logs)
                                },
                                enabled = !fixLoading
                            ) {
                                if (fixLoading && activeProjectId == job.projectId) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Propose AI Fix")
                            }
                            OutlinedButton(onClick = { vm.runBuild(job.projectId) }) {
                                Text("Retry Build")
                            }
                        }
                    }
                }
            }
        }

        if (fixError != null) {
            item {
                Text(fixError!!, style = MaterialTheme.typography.bodySmall, color = cs.error)
            }
        }
    }

    if (proposal != null && activeProjectId != null) {
        val p = proposal!!
        AlertDialog(
            onDismissRequest = { vm.clearFixProposal() },
            title = { Text("Proposed Fix: ${p.title}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("File: ${p.filePath} (Line ${p.line})", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    Text("Root cause: ${p.rootCause}", style = MaterialTheme.typography.bodySmall)
                    Text("Change: ${p.explanation}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text("A backup snapshot of your previous version is saved automatically before applying.", style = MaterialTheme.typography.labelSmall, color = extras.success)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.applyFixAndOptionallyRebuild(activeProjectId!!, p, rebuildAfter = true)
                }) { Text("Apply & Rebuild") }
            },
            dismissButton = {
                TextButton(onClick = { vm.clearFixProposal() }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DownloadCenterPane(
    vm: AppBuildViewModel,
    artifacts: List<BuildArtifactEntity>
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var pendingSave by remember { mutableStateOf<BuildArtifactEntity?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val art = pendingSave
        pendingSave = null
        if (uri != null && art != null) {
            val file = File(art.absolutePath)
            if (file.exists()) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    vm.notifyToast("Saved ${art.fileName}")
                }.onFailure {
                    vm.notifyToast("Save failed: ${it.localizedMessage}")
                }
            } else {
                vm.notifyToast("Artifact file is no longer available.")
            }
        }
    }

    if (artifacts.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
            Text("No downloads ready yet", style = MaterialTheme.typography.titleMedium, color = cs.onBackground)
            Text("Build a project or export a ZIP to see real SHA-256 verified artifacts here.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(artifacts, key = { it.id }) { art ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(art.fileName, style = MaterialTheme.typography.labelLarge, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${art.projectName} • ${art.format} • ${ArchiveManager.formatBytes(art.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        }
                        IconButton(onClick = { vm.deleteArtifact(art) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete artifact", tint = cs.error, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text("SHA-256: ${art.sha256.take(24)}…  •  ${formatShortTime(art.createdAt)}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pendingSave = art
                                saveLauncher.launch(art.fileName)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save File")
                        }
                        OutlinedButton(
                            onClick = {
                                if (!shareArtifact(ctx, art)) vm.notifyToast("File unavailable on disk.")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildHistoryPane(
    vm: AppBuildViewModel,
    jobs: List<BuildJobEntity>
) {
    val cs = MaterialTheme.colorScheme
    if (jobs.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No build history yet", style = MaterialTheme.typography.titleMedium, color = cs.onBackground)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { vm.clearBuildHistory() }) {
                    Text("Clear History", color = cs.error)
                }
            }
        }
        items(jobs, key = { it.id }) { job ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${job.projectName} • ${job.jobCode}", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        Text("${job.stage} • ${job.durationMs}ms • ${formatShortTime(job.startedAt)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    BuildStatusBadge(job.status)
                }
            }
        }
    }
}
