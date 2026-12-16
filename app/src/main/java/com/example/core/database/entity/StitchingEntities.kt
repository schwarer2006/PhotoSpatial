package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "stitching_runs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["started_at"]),
    ],
)
data class StitchingRunEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "quality_profile")
    val qualityProfile: String,
    @ColumnInfo(name = "reference_image_id")
    val referenceImageId: String?,
    @ColumnInfo(name = "total_images")
    val totalImages: Int,
    @ColumnInfo(name = "registered_images")
    val registeredImages: Int,
    @ColumnInfo(name = "verified_pairs")
    val verifiedPairs: Int,
    @ColumnInfo(name = "rejected_pairs")
    val rejectedPairs: Int,
    @ColumnInfo(name = "mean_rmse_px")
    val meanRmsePx: Double,
    @ColumnInfo(name = "message")
    val message: String,
    @ColumnInfo(name = "started_at")
    val startedAt: Long,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long?,
)

@Entity(
    tableName = "processing_jobs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StitchingRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["run_id"]),
    ],
)
data class ProcessingJobEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "run_id")
    val runId: String,
    @ColumnInfo(name = "stage")
    val stage: String,
    @ColumnInfo(name = "progress_percent")
    val progressPercent: Int,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "details")
    val details: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(
    tableName = "image_registrations",
    foreignKeys = [
        ForeignKey(
            entity = StitchingRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ImageAssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_image_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ImageAssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["target_image_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["run_id"]),
        Index(value = ["project_id"]),
        Index(value = ["source_image_id"]),
        Index(value = ["target_image_id"]),
    ],
)
data class ImageRegistrationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "run_id")
    val runId: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "source_image_id")
    val sourceImageId: String,
    @ColumnInfo(name = "target_image_id")
    val targetImageId: String,
    @ColumnInfo(name = "raw_matches")
    val rawMatches: Int,
    @ColumnInfo(name = "good_matches")
    val goodMatches: Int,
    @ColumnInfo(name = "inliers")
    val inliers: Int,
    @ColumnInfo(name = "inlier_ratio")
    val inlierRatio: Float,
    @ColumnInfo(name = "reprojection_rmse_px")
    val reprojectionRmsePx: Double,
    @ColumnInfo(name = "accepted")
    val accepted: Boolean,
    @ColumnInfo(name = "rejection_reason")
    val rejectionReason: String,
    @ColumnInfo(name = "homography_json")
    val homographyJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "image_transformations",
    foreignKeys = [
        ForeignKey(
            entity = StitchingRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ImageAssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["image_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["run_id"]),
        Index(value = ["project_id"]),
        Index(value = ["image_id"]),
    ],
)
data class ImageTransformationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "run_id")
    val runId: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "image_id")
    val imageId: String,
    @ColumnInfo(name = "reference_image_id")
    val referenceImageId: String,
    @ColumnInfo(name = "homography_json")
    val homographyJson: String,
    @ColumnInfo(name = "normalized_corners_json")
    val normalizedCornersJson: String,
    @ColumnInfo(name = "scale_factor")
    val scaleFactor: Double,
    @ColumnInfo(name = "residual_error_px")
    val residualErrorPx: Double,
    @ColumnInfo(name = "is_reference")
    val isReference: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "stitching_results",
    foreignKeys = [
        ForeignKey(
            entity = StitchingRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["run_id"]),
        Index(value = ["project_id"]),
        Index(value = ["created_at"]),
    ],
)
data class StitchingResultEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "run_id")
    val runId: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "relative_image_path")
    val relativeImagePath: String,
    @ColumnInfo(name = "preview_relative_path")
    val previewRelativePath: String,
    @ColumnInfo(name = "canvas_width")
    val canvasWidth: Int,
    @ColumnInfo(name = "canvas_height")
    val canvasHeight: Int,
    @ColumnInfo(name = "scale_to_working")
    val scaleToWorking: Double,
    @ColumnInfo(name = "registered_image_count")
    val registeredImageCount: Int,
    @ColumnInfo(name = "mean_rmse_px")
    val meanRmsePx: Double,
    @ColumnInfo(name = "sha256")
    val sha256: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "panoramas",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StitchingResultEntity::class,
            parentColumns = ["id"],
            childColumns = ["result_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StitchingRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["result_id"]),
        Index(value = ["run_id"]),
        Index(value = ["is_active"]),
    ],
)
data class PanoramaEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "result_id")
    val resultId: String,
    @ColumnInfo(name = "run_id")
    val runId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "relative_image_path")
    val relativeImagePath: String,
    @ColumnInfo(name = "preview_relative_path")
    val previewRelativePath: String,
    @ColumnInfo(name = "width")
    val width: Int,
    @ColumnInfo(name = "height")
    val height: Int,
    @ColumnInfo(name = "projection_type")
    val projectionType: String,
    @ColumnInfo(name = "min_x")
    val minX: Double,
    @ColumnInfo(name = "min_y")
    val minY: Double,
    @ColumnInfo(name = "max_x")
    val maxX: Double,
    @ColumnInfo(name = "max_y")
    val maxY: Double,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
