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
import com.example.core.database.dao.StitchingDao
import com.example.core.database.entity.AuditEventEntity
import com.example.core.database.entity.CameraPoseEntity
import com.example.core.database.entity.CaptureSessionEntity
import com.example.core.database.entity.HotspotAnchorEntity
import com.example.core.database.entity.HotspotContentEntity
import com.example.core.database.entity.HotspotEntity
import com.example.core.database.entity.ImageAssetEntity
import com.example.core.database.entity.ImageRegistrationEntity
import com.example.core.database.entity.ImageTransformationEntity
import com.example.core.database.entity.MediaAssetEntity
import com.example.core.database.entity.NavigationEdgeEntity
import com.example.core.database.entity.PanoramaEntity
import com.example.core.database.entity.ProcessingJobEntity
import com.example.core.database.entity.ProjectEntity
import com.example.core.database.entity.SpatialNodeEntity
import com.example.core.database.entity.StitchingResultEntity
import com.example.core.database.entity.StitchingRunEntity

@Database(
    entities = [
        ProjectEntity::class,
        CaptureSessionEntity::class,
        AuditEventEntity::class,
        ImageAssetEntity::class,
        StitchingRunEntity::class,
        ProcessingJobEntity::class,
        ImageRegistrationEntity::class,
        ImageTransformationEntity::class,
        StitchingResultEntity::class,
        PanoramaEntity::class,
        SpatialNodeEntity::class,
        CameraPoseEntity::class,
        NavigationEdgeEntity::class,
        HotspotEntity::class,
        HotspotAnchorEntity::class,
        MediaAssetEntity::class,
        HotspotContentEntity::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = false,
)
abstract class PhotoSpatialDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun captureSessionDao(): CaptureSessionDao
    abstract fun auditEventDao(): AuditEventDao
    abstract fun imageAssetDao(): ImageAssetDao
    abstract fun stitchingDao(): StitchingDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive additions to image_assets
                db.execSQL("ALTER TABLE `image_assets` ADD COLUMN `sha256` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `image_assets` ADD COLUMN `exif_tag_orientation` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `image_assets` ADD COLUMN `focal_length_mm` REAL")
                db.execSQL("ALTER TABLE `image_assets` ADD COLUMN `sensor_timestamp_ns` INTEGER NOT NULL DEFAULT 0")

                // Work Package A tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stitching_runs` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `quality_profile` TEXT NOT NULL,
                        `reference_image_id` TEXT,
                        `total_images` INTEGER NOT NULL,
                        `registered_images` INTEGER NOT NULL,
                        `verified_pairs` INTEGER NOT NULL,
                        `rejected_pairs` INTEGER NOT NULL,
                        `mean_rmse_px` REAL NOT NULL,
                        `message` TEXT NOT NULL,
                        `started_at` INTEGER NOT NULL,
                        `completed_at` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stitching_runs_project_id` ON `stitching_runs` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stitching_runs_started_at` ON `stitching_runs` (`started_at`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `processing_jobs` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `run_id` TEXT NOT NULL,
                        `stage` TEXT NOT NULL,
                        `progress_percent` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`run_id`) REFERENCES `stitching_runs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_processing_jobs_project_id` ON `processing_jobs` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_processing_jobs_run_id` ON `processing_jobs` (`run_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `image_registrations` (
                        `id` TEXT NOT NULL,
                        `run_id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `source_image_id` TEXT NOT NULL,
                        `target_image_id` TEXT NOT NULL,
                        `raw_matches` INTEGER NOT NULL,
                        `good_matches` INTEGER NOT NULL,
                        `inliers` INTEGER NOT NULL,
                        `inlier_ratio` REAL NOT NULL,
                        `reprojection_rmse_px` REAL NOT NULL,
                        `accepted` INTEGER NOT NULL,
                        `rejection_reason` TEXT NOT NULL,
                        `homography_json` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`run_id`) REFERENCES `stitching_runs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`source_image_id`) REFERENCES `image_assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`target_image_id`) REFERENCES `image_assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_registrations_run_id` ON `image_registrations` (`run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_registrations_project_id` ON `image_registrations` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_registrations_source_image_id` ON `image_registrations` (`source_image_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_registrations_target_image_id` ON `image_registrations` (`target_image_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `image_transformations` (
                        `id` TEXT NOT NULL,
                        `run_id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `image_id` TEXT NOT NULL,
                        `reference_image_id` TEXT NOT NULL,
                        `homography_json` TEXT NOT NULL,
                        `normalized_corners_json` TEXT NOT NULL,
                        `scale_factor` REAL NOT NULL,
                        `residual_error_px` REAL NOT NULL,
                        `is_reference` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`run_id`) REFERENCES `stitching_runs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`image_id`) REFERENCES `image_assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_transformations_run_id` ON `image_transformations` (`run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_transformations_project_id` ON `image_transformations` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_transformations_image_id` ON `image_transformations` (`image_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stitching_results` (
                        `id` TEXT NOT NULL,
                        `run_id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `relative_image_path` TEXT NOT NULL,
                        `preview_relative_path` TEXT NOT NULL,
                        `canvas_width` INTEGER NOT NULL,
                        `canvas_height` INTEGER NOT NULL,
                        `scale_to_working` REAL NOT NULL,
                        `registered_image_count` INTEGER NOT NULL,
                        `mean_rmse_px` REAL NOT NULL,
                        `sha256` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`run_id`) REFERENCES `stitching_runs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stitching_results_run_id` ON `stitching_results` (`run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stitching_results_project_id` ON `stitching_results` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stitching_results_created_at` ON `stitching_results` (`created_at`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `panoramas` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `result_id` TEXT NOT NULL,
                        `run_id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `relative_image_path` TEXT NOT NULL,
                        `preview_relative_path` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `projection_type` TEXT NOT NULL,
                        `min_x` REAL NOT NULL,
                        `min_y` REAL NOT NULL,
                        `max_x` REAL NOT NULL,
                        `max_y` REAL NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`result_id`) REFERENCES `stitching_results`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`run_id`) REFERENCES `stitching_runs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_panoramas_project_id` ON `panoramas` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_panoramas_result_id` ON `panoramas` (`result_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_panoramas_run_id` ON `panoramas` (`run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_panoramas_is_active` ON `panoramas` (`is_active`)")

                // Spatial Graph tables (Work Package C)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `spatial_nodes` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `image_id` TEXT,
                        `node_type` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`image_id`) REFERENCES `image_assets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_spatial_nodes_project_id` ON `spatial_nodes` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_spatial_nodes_image_id` ON `spatial_nodes` (`image_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `camera_poses` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `node_id` TEXT NOT NULL,
                        `tx` REAL NOT NULL,
                        `ty` REAL NOT NULL,
                        `tz` REAL NOT NULL,
                        `rotation_matrix_json` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `pose_source` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`node_id`) REFERENCES `spatial_nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_camera_poses_project_id` ON `camera_poses` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_camera_poses_node_id` ON `camera_poses` (`node_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `navigation_edges` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `from_node_id` TEXT NOT NULL,
                        `to_node_id` TEXT NOT NULL,
                        `direction_type` TEXT NOT NULL,
                        `motion_model` TEXT NOT NULL,
                        `transform_json` TEXT NOT NULL,
                        `inlier_count` INTEGER NOT NULL,
                        `weight` REAL NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`from_node_id`) REFERENCES `spatial_nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`to_node_id`) REFERENCES `spatial_nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_navigation_edges_project_id` ON `navigation_edges` (`project_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_navigation_edges_from_node_id` ON `navigation_edges` (`from_node_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_navigation_edges_to_node_id` ON `navigation_edges` (`to_node_id`)")

                // Hotspot Engine tables (Work Package D)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hotspots` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `shape_type` TEXT NOT NULL,
                        `target_node_id` TEXT,
                        `is_visible` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hotspots_project_id` ON `hotspots` (`project_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hotspot_anchors` (
                        `id` TEXT NOT NULL,
                        `hotspot_id` TEXT NOT NULL,
                        `anchor_space` TEXT NOT NULL,
                        `panorama_id` TEXT,
                        `image_id` TEXT,
                        `norm_x` REAL NOT NULL,
                        `norm_y` REAL NOT NULL,
                        `norm_width` REAL,
                        `norm_height` REAL,
                        `world_x` REAL,
                        `world_y` REAL,
                        `world_z` REAL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`hotspot_id`) REFERENCES `hotspots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hotspot_anchors_hotspot_id` ON `hotspot_anchors` (`hotspot_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hotspot_anchors_panorama_id` ON `hotspot_anchors` (`panorama_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hotspot_anchors_image_id` ON `hotspot_anchors` (`image_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_assets` (
                        `id` TEXT NOT NULL,
                        `project_id` TEXT NOT NULL,
                        `media_type` TEXT NOT NULL,
                        `relative_path` TEXT NOT NULL,
                        `mime_type` TEXT NOT NULL,
                        `file_size_bytes` INTEGER NOT NULL,
                        `sha256` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_assets_project_id` ON `media_assets` (`project_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hotspot_contents` (
                        `id` TEXT NOT NULL,
                        `hotspot_id` TEXT NOT NULL,
                        `content_type` TEXT NOT NULL,
                        `text_value` TEXT,
                        `url_value` TEXT,
                        `media_asset_id` TEXT,
                        `sort_order` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`hotspot_id`) REFERENCES `hotspots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`media_asset_id`) REFERENCES `media_assets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hotspot_contents_hotspot_id` ON `hotspot_contents` (`hotspot_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hotspot_contents_media_asset_id` ON `hotspot_contents` (`media_asset_id`)")
            }
        }

        fun build(context: Context): PhotoSpatialDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PhotoSpatialDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

const val SCHEMA_VERSION = 3
