package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.BuildArtifactEntity
import com.example.data.local.ProjectEntity
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.SyntaxCommentDark
import com.example.ui.theme.SyntaxKeywordDark
import com.example.ui.theme.SyntaxNumberDark
import com.example.ui.theme.SyntaxStringDark
import com.example.ui.theme.SyntaxTagDark
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppBuildLogoMark(size: Dp = 36.dp, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val transition = rememberInfiniteTransition(label = "logo_glow")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_shift"
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    colors = listOf(primary.copy(alpha = 0.2f), tertiary.copy(alpha = 0.24f)),
                    start = Offset(0f, size.value * shift * 2f),
                    end = Offset(size.value * 2f, size.value)
                )
            )
            .drawBehind {
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(primary, tertiary)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(this.size.width * 0.28f),
                    style = Stroke(width = 2.5f)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = "App Build logo",
            tint = primary,
            modifier = Modifier.size(size * 0.58f)
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun BuildStatusBadge(status: String) {
    val extras = LocalStudioColors.current
    val cs = MaterialTheme.colorScheme
    val (label, fg, bg) = when (status) {
        "COMPLETED" -> Triple("BUILT", extras.success, extras.successContainer)
        "FAILED" -> Triple("FAILED", cs.error, cs.errorContainer)
        "RUNNING" -> Triple("RUNNING", cs.primary, cs.primaryContainer)
        else -> Triple("READY", cs.onSurfaceVariant, cs.surfaceContainerHighest)
    }
    StatusPill(label, fg, bg)
}

fun projectTypeIcon(type: String): ImageVector = when (type) {
    "WEB" -> Icons.Rounded.Language
    "ANDROID_KOTLIN", "ANDROID_JAVA", "REACT_NATIVE" -> Icons.Rounded.Android
    "FLUTTER" -> Icons.Rounded.FlutterDash
    "PYTHON", "CPP", "NODE" -> Icons.Rounded.Terminal
    else -> Icons.Rounded.Code
}

@Composable
fun projectTypeColor(type: String): Color = when (type) {
    "WEB" -> MaterialTheme.colorScheme.primary
    "ANDROID_KOTLIN", "ANDROID_JAVA" -> LocalStudioColors.current.success
    "FLUTTER" -> Color(0xFF60A5FA)
    "REACT_NATIVE" -> MaterialTheme.colorScheme.tertiary
    "PYTHON" -> LocalStudioColors.current.warning
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun ProjectCard(
    project: ProjectEntity,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = projectTypeColor(project.projectType)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = projectTypeIcon(project.projectType),
                    contentDescription = project.projectType,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    BuildStatusBadge(project.lastBuildStatus)
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = project.description.ifBlank { project.outputSupport },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = project.primaryLanguage,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = "• ${project.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• ${formatShortTime(project.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.testTag("project_more_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Project actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

fun formatShortTime(millis: Long): String {
    if (millis <= 0L) return "now"
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}

fun buildHighlightedCode(code: String, language: String): AnnotatedString {
    val keywordRegex = Regex(
        """\b(fun|val|var|class|object|interface|return|if|else|when|for|while|import|package|suspend|data|private|public|const|let|function|export|async|await|def|from|true|false|null|final|void|int|String|bool|Widget|extends|implements|override|new|try|catch|throw|DOCTYPE)\b"""
    )
    val stringRegex = Regex("""("([^"\\]|\\.)*"|'([^'\\]|\\.)*')""")
    val numberRegex = Regex("""\b\d+(\.\d+)?\b""")
    val tagRegex = Regex("""</?[a-zA-Z][a-zA-Z0-9-]*""")
    val commentRegex = Regex("""(//[^\n]*|/\*[\s\S]*?\*/|#[^\n]*|<!--[\s\S]*?-->)""")

    return buildAnnotatedString {
        append(code)
        if (language.contains("HTML", true) || language.contains("XML", true)) {
            tagRegex.findAll(code).forEach {
                addStyle(SpanStyle(color = SyntaxTagDark, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1)
            }
        }
        keywordRegex.findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxKeywordDark, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1)
        }
        numberRegex.findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxNumberDark), it.range.first, it.range.last + 1)
        }
        stringRegex.findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxStringDark), it.range.first, it.range.last + 1)
        }
        commentRegex.findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxCommentDark), it.range.first, it.range.last + 1)
        }
    }
}

fun shareArtifact(context: Context, artifact: BuildArtifactEntity): Boolean {
    val file = File(artifact.absolutePath)
    if (!file.exists()) return false
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mime = when {
        artifact.fileName.endsWith(".zip", true) -> "application/zip"
        artifact.fileName.endsWith(".sh", true) -> "text/x-shellscript"
        else -> "text/plain"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, artifact.fileName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share ${artifact.fileName}"))
    return true
}
