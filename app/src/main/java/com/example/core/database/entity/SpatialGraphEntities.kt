package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "spatial_nodes",
    foreignKeys = [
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
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["image_id"]),
    ],
)
data class SpatialNodeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "image_id")
    val imageId: String?,
    @ColumnInfo(name = "node_type")
    val nodeType: String,
    @ColumnInfo(name = "label")
    val label: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "camera_poses",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SpatialNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["node_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["node_id"]),
    ],
)
data class CameraPoseEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "node_id")
    val nodeId: String,
    @ColumnInfo(name = "tx")
    val tx: Double,
    @ColumnInfo(name = "ty")
    val ty: Double,
    @ColumnInfo(name = "tz")
    val tz: Double,
    @ColumnInfo(name = "rotation_matrix_json")
    val rotationMatrixJson: String,
    @ColumnInfo(name = "confidence")
    val confidence: Double,
    @ColumnInfo(name = "pose_source")
    val poseSource: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "navigation_edges",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SpatialNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["from_node_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SpatialNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["to_node_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["from_node_id"]),
        Index(value = ["to_node_id"]),
    ],
)
data class NavigationEdgeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "from_node_id")
    val fromNodeId: String,
    @ColumnInfo(name = "to_node_id")
    val toNodeId: String,
    @ColumnInfo(name = "direction_type")
    val directionType: String,
    @ColumnInfo(name = "motion_model")
    val motionModel: String,
    @ColumnInfo(name = "transform_json")
    val transformJson: String,
    @ColumnInfo(name = "inlier_count")
    val inlierCount: Int,
    @ColumnInfo(name = "weight")
    val weight: Double,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
