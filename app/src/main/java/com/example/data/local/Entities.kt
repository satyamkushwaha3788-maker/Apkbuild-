package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val projectType: String,       // WEB, ANDROID_KOTLIN, ANDROID_JAVA, FLUTTER, REACT_NATIVE, PYTHON, CPP, NODE, OTHER
    val primaryLanguage: String,   // HTML/CSS/JS, Kotlin, Java, Dart, Python, TypeScript, etc.
    val source: String,            // AI, UPLOAD, GITHUB, PASTE, STARTER
    val packageName: String = "",
    val versionName: String = "1.0.0",
    val githubUrl: String = "",
    val githubBranch: String = "",
    val lastBuildStatus: String = "NONE", // NONE, RUNNING, COMPLETED, FAILED, VALIDATED
    val outputSupport: String = "Web Build ZIP / Live Preview",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_files",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class ProjectFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val path: String,
    val content: String,
    val language: String,
    val sizeBytes: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_versions",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class ProjectVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val versionLabel: String,
    val summary: String,
    val snapshotJson: String, // JSON array of {path, content, language}
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "build_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class BuildJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobCode: String,
    val projectId: Long,
    val projectName: String,
    val targetOutput: String,    // WEB_ZIP, SOURCE_ZIP, TERMUX_SCRIPT, STATIC_CHECK
    val status: String,          // RUNNING, COMPLETED, FAILED
    val stage: String,
    val progressPercent: Int,
    val logs: String,
    val errorSummary: String = "",
    val errorFile: String = "",
    val errorLine: Int = 0,
    val durationMs: Long = 0L,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long = 0L
)

@Entity(
    tableName = "build_artifacts",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class BuildArtifactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val buildJobId: Long,
    val projectName: String,
    val fileName: String,
    val format: String,          // WEB_ZIP, SOURCE_ZIP, TERMUX_SH, LOG_TXT
    val absolutePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val versionName: String,
    val packageName: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val type: String, // INFO, SUCCESS, WARNING, ERROR
    val projectId: Long? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val role: String, // user, model
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)
