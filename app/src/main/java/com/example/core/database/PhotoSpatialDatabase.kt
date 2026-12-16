package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.database.dao.AuditEventDao
import com.example.core.database.dao.CaptureSessionDao
import com.example.core.database.dao.ProjectDao
import com.example.core.database.entity.AuditEventEntity
import com.example.core.database.entity.CaptureSessionEntity
import com.example.core.database.entity.ProjectEntity

@Database(
    entities = [
        ProjectEntity::class,
        CaptureSessionEntity::class,
        AuditEventEntity::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = false,
)
abstract class PhotoSpatialDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun captureSessionDao(): CaptureSessionDao
    abstract fun auditEventDao(): AuditEventDao

    companion object {
        const val DATABASE_NAME = "photospatial.db"

        fun build(context: Context): PhotoSpatialDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PhotoSpatialDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}

const val SCHEMA_VERSION = 1
