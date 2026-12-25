package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ProjectFileEntity::class,
        ProjectVersionEntity::class,
        BuildJobEntity::class,
        BuildArtifactEntity::class,
        NotificationEntity::class,
        AiMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppBuildDatabase : RoomDatabase() {
    abstract fun dao(): AppBuildDao

    companion object {
        @Volatile
        private var INSTANCE: AppBuildDatabase? = null

        fun getInstance(context: Context): AppBuildDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppBuildDatabase::class.java,
                    "app_build_studio.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
