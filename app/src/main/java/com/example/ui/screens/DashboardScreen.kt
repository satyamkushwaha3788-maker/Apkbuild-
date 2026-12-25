package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.BuildJobEntity
import com.example.data.local.ProjectEntity
import com.example.domain.ArchiveManager
import com.example.ui.DashboardMetrics
import com.example.ui.UiStrings
import com.example.ui.components.AppBuildLogoMark
import com.example.ui.components.MetricCard
import com.example.ui.components.ProjectCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatShortTime
import com.example.ui.theme.LocalStudioColors

data class QuickTool(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    strings: UiStrings,
    metrics: DashboardMetrics,
    recentProjects: List<ProjectEntity>,
    recentBuilds: List<BuildJobEntity>,
    recentArtifacts: List<BuildArtifactEntity>,
    onOpenBuilderTab: (initialSubTab: Int) -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenProjectsTab: () -> Unit,
    onOpenBuildsTab: () -> Unit,
    onOpenTermux: () -> Unit,
    onOpenDocs: () -> Unit,
    onCreateStarter: (String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudioColors.current

    val tools = listOf(
        QuickTool("AI App Builder", "Prompt to project", Icons.Rounded.AutoAwesome, cs.primary, "qa_ai_app") { onOpenBuilderTab(0) },
        QuickTool("Website Builder", "Live HTML preview", Icons.Rounded.Language, cs.tertiary, "qa_web") { onCreateStarter("My Web App", "WEB") },
        QuickTool("Upload Project", "ZIP or source files", Icons.Rounded.FileUpload, extras.success, "qa_upload") { onOpenBuilderTab(2) },
        QuickTool("GitHub Import", "Public repo ZIP", Icons.Rounded.Source, Color(0xFF60A5FA), "qa_github") { onOpenBuilderTab(1) },
        QuickTool("Paste Code", "Quick file project", Icons.Rounded.Code, extras.warning, "qa_paste") { onOpenBuilderTab(3) },
        QuickTool("APK / Termux", "Local build script", Icons.Rounded.Android, extras.success, "qa_termux", onOpenTermux),
        QuickTool("AI Assistant", "EN • HI • Hinglish", Icons.Rounded.SmartToy, cs.tertiary, "qa_chat") { onOpenBuilderTab(4) },
        QuickTool("Error Fixer", "Diagnose & patch", Icons.Rounded.BugReport, cs.error, "qa_fixer", onOpenBuildsTab)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item {
            val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_dashboard_hero) else null
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(198.dp)) {
                    AsyncImage(
                        model = R.drawable.img_dashboard_hero,
                        contentDescription = "App Build workspace artwork",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        cs.background.copy(alpha = 0.94f),
                                        cs.background.copy(alpha = 0.72f),
                                        cs.background.copy(alpha = 0.25f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppBuildLogoMark(size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "APP BUILD",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = cs.onBackground
                                )
                                StatusPill(
                                    label = strings.guestBadge,
                                    color = extras.success,
                                    containerColor = extras.successContainer.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = strings.heroSubtitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = cs.onBackground,
                                maxLines = 2
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onOpenBuilderTab(0) },
                                    modifier = Modifier.testTag("hero_build_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = cs.primary,
                                        contentColor = cs.onPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.startBuilding)
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.surfaceContainerHigh.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, cs.outline),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("hero_docs_button")
                                        .clickable(onClick = onOpenDocs)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.MenuBook, contentDescription = "Guide", tint = cs.onSurface, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Docs", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real Backend Metrics Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard(strings.totalProjects, metrics.totalProjects.toString(), cs.primary, Modifier.weight(1f))
                    MetricCard(strings.completedBuilds, metrics.completedBuilds.toString(), extras.success, Modifier.weight(1f))
                    MetricCard(strings.failedBuilds, metrics.failedBuilds.toString(), cs.error, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard(strings.activeJobs, metrics.activeBuilds.toString(), cs.tertiary, Modifier.weight(1f))
                    MetricCard(strings.storageUsed, ArchiveManager.formatBytes(metrics.totalStorageBytes), extras.warning, Modifier.weight(1f))
                }
            }
        }

        // Quick Tools Grid
        item {
            SectionHeader(title = strings.quickActions)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tools.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { tool ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(tool.tag)
                                    .clickable(onClick = tool.onClick),
                                shape = MaterialTheme.shapes.medium,
                                color = cs.surfaceContainer,
                                border = BorderStroke(1.dp, cs.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tool.accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(tool.icon, contentDescription = tool.title, tint = tool.accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tool.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tool.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            SectionHeader(
                title = strings.recentProjects,
                actionLabel = if (recentProjects.isNotEmpty()) "View All" else null,
                onAction = onOpenProjectsTab
            )
        }

        if (recentProjects.isEmpty()) {
            item {
                val emptyPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_workspace) else null
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = R.drawable.img_empty_workspace,
                            contentDescription = "Empty workspace illustration",
                            placeholder = emptyPainter,
                            error = emptyPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .aspectRatio(4f / 3f)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No projects yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Describe an app in English, Hindi, or Hinglish — or import a ZIP or GitHub repo to get started.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onOpenBuilderTab(0) },
                            modifier = Modifier.testTag("empty_create_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.startBuilding)
                        }
                    }
                }
            }
        } else {
            items(recentProjects.take(4), key = { it.id }) { proj ->
                ProjectCard(project = proj, onClick = { onOpenProject(proj.id) })
            }
        }

        // Recent Activity & Downloads
        if (recentBuilds.isNotEmpty() || recentArtifacts.isNotEmpty()) {
            item {
                SectionHeader(title = "Recent Builds & Downloads", actionLabel = "Build Center", onAction = onOpenBuildsTab)
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        recentBuilds.take(3).forEach { job ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Icon(
                                    imageVector = Icons.Rounded.Build,
                                    contentDescription = null,
                                    tint = if (job.status == "COMPLETED") extras.success else if (job.status == "FAILED") cs.error else cs.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${job.projectName} • ${job.jobCode}", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1)
                                    Text("${job.stage} • ${formatShortTime(job.startedAt)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = job.status,
                                    color = if (job.status == "COMPLETED") extras.success else if (job.status == "FAILED") cs.error else cs.primary,
                                    containerColor = if (job.status == "COMPLETED") extras.successContainer else if (job.status == "FAILED") cs.errorContainer else cs.primaryContainer
                                )
                            }
                        }
                        recentArtifacts.take(2).forEach { art ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(art.fileName, style = MaterialTheme.typography.labelMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${art.format} • ${ArchiveManager.formatBytes(art.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local guest storage notice
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Guest projects stay on your device (clearing app data removes them). Export ZIP backups from Projects or Download Center.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
