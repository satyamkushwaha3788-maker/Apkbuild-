package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppBuildDao {
    // Projects
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeProject(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProject(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    // Files
    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY path ASC")
    fun observeFiles(projectId: Long): Flow<List<ProjectFileEntity>>

    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY path ASC")
    suspend fun getFiles(projectId: Long): List<ProjectFileEntity>

    @Query("SELECT * FROM project_files WHERE id = :fileId LIMIT 1")
    suspend fun getFileById(fileId: Long): ProjectFileEntity?

    @Query("SELECT * FROM project_files WHERE projectId = :projectId AND path = :path LIMIT 1")
    suspend fun getFileByPath(projectId: Long, path: String): ProjectFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: ProjectFileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFiles(files: List<ProjectFileEntity>)

    @Update
    suspend fun updateFile(file: ProjectFileEntity)

    @Query("DELETE FROM project_files WHERE id = :fileId")
    suspend fun deleteFileById(fileId: Long)

    @Query("DELETE FROM project_files WHERE projectId = :projectId")
    suspend fun deleteFilesForProject(projectId: Long)

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM project_files")
    fun observeTotalCodeBytes(): Flow<Long>

    // Versions
    @Query("SELECT * FROM project_versions WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeVersions(projectId: Long): Flow<List<ProjectVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: ProjectVersionEntity): Long

    // Build Jobs
    @Query("SELECT * FROM build_jobs ORDER BY startedAt DESC")
    fun observeAllBuildJobs(): Flow<List<BuildJobEntity>>

    @Query("SELECT * FROM build_jobs WHERE projectId = :projectId ORDER BY startedAt DESC")
    fun observeBuildJobsForProject(projectId: Long): Flow<List<BuildJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildJob(job: BuildJobEntity): Long

    @Update
    suspend fun updateBuildJob(job: BuildJobEntity)

    @Query("DELETE FROM build_jobs")
    suspend fun clearAllBuildJobs()

    // Artifacts
    @Query("SELECT * FROM build_artifacts ORDER BY createdAt DESC")
    fun observeAllArtifacts(): Flow<List<BuildArtifactEntity>>

    @Query("SELECT * FROM build_artifacts WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeArtifactsForProject(projectId: Long): Flow<List<BuildArtifactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtifact(artifact: BuildArtifactEntity): Long

    @Query("DELETE FROM build_artifacts WHERE id = :id")
    suspend fun deleteArtifactById(id: Long)

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM build_artifacts")
    fun observeTotalArtifactBytes(): Flow<Long>

    // Notifications
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC LIMIT 100")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: Long)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Query("DELETE FROM notifications")
    suspend fun clearNotifications()

    // AI Messages
    @Query("SELECT * FROM ai_messages WHERE (:projectId IS NULL AND projectId IS NULL) OR projectId = :projectId ORDER BY createdAt ASC")
    fun observeAiMessages(projectId: Long?): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiMessage(message: AiMessageEntity): Long

    @Query("DELETE FROM ai_messages WHERE (:projectId IS NULL AND projectId IS NULL) OR projectId = :projectId")
    suspend fun clearAiMessages(projectId: Long?)
}
