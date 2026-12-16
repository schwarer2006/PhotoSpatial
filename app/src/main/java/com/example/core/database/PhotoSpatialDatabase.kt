package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.database.dao.AuditEventDao
import com.example.core.database.dao.CaptureSessionDao
import com.example.core.database.dao.ImageAssetDao
import com.example.core.database.dao.ProjectDao
import com.example.core.database.entity.AuditEventEntity
import com.example.core.database.entity.CaptureSessionEntity
import com.example.core.database.entity.ImageAssetEntity
import com.example.core.database.entity.ProjectEntity

@Database(
    entities = [
        ProjectEntity::class,
        CaptureSessionEntity::class,
        AuditEventEntity::class,
        ImageAssetEntity::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = false,
)
abstract class PhotoSpatialDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun captureSessionDao(): CaptureSessionDao
    abstract fun auditEventDao(): AuditEventDao
    abstract fun imageAssetDao(): ImageAssetDao

    companion object {
        const val DATABASE_NAME = "photospatial.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `image_assets` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `session_id` TEXT NOT NULL,
                        `file_name` TEXT NOT NULL,
                        `relative_path` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `orientation_degrees` INTEGER NOT NULL,
                        `file_size_bytes` INTEGER NOT NULL,
                        `qw` REAL NOT NULL,
                        `qx` REAL NOT NULL,
                        `qy` REAL NOT NULL,
                        `qz` REAL NOT NULL,
                        `yaw_deg` REAL NOT NULL,
                        `pitch_deg` REAL NOT NULL,
                        `roll_deg` REAL NOT NULL,
                        `sensor_available` INTEGER NOT NULL,
                        `captured_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`session_id`) REFERENCES `capture_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_assets_project_id` ON `image_assets` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_assets_session_id` ON `image_assets` (`session_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_assets_captured_at` ON `image_assets` (`captured_at`)")
            }
        }

        fun build(context: Context): PhotoSpatialDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PhotoSpatialDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}

const val SCHEMA_VERSION = 2
