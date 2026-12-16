package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "hotspots",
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
    ],
)
data class HotspotEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "shape_type")
    val shapeType: String,
    @ColumnInfo(name = "target_node_id")
    val targetNodeId: String?,
    @ColumnInfo(name = "is_visible")
    val isVisible: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(
    tableName = "hotspot_anchors",
    foreignKeys = [
        ForeignKey(
            entity = HotspotEntity::class,
            parentColumns = ["id"],
            childColumns = ["hotspot_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["hotspot_id"]),
        Index(value = ["panorama_id"]),
        Index(value = ["image_id"]),
    ],
)
data class HotspotAnchorEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "hotspot_id")
    val hotspotId: String,
    @ColumnInfo(name = "anchor_space")
    val anchorSpace: String,
    @ColumnInfo(name = "panorama_id")
    val panoramaId: String?,
    @ColumnInfo(name = "image_id")
    val imageId: String?,
    @ColumnInfo(name = "norm_x")
    val normX: Double,
    @ColumnInfo(name = "norm_y")
    val normY: Double,
    @ColumnInfo(name = "norm_width")
    val normWidth: Double?,
    @ColumnInfo(name = "norm_height")
    val normHeight: Double?,
    @ColumnInfo(name = "world_x")
    val worldX: Double?,
    @ColumnInfo(name = "world_y")
    val worldY: Double?,
    @ColumnInfo(name = "world_z")
    val worldZ: Double?,
)

@Entity(
    tableName = "media_assets",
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
    ],
)
data class MediaAssetEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "media_type")
    val mediaType: String,
    @ColumnInfo(name = "relative_path")
    val relativePath: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,
    @ColumnInfo(name = "sha256")
    val sha256: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "hotspot_contents",
    foreignKeys = [
        ForeignKey(
            entity = HotspotEntity::class,
            parentColumns = ["id"],
            childColumns = ["hotspot_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MediaAssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["media_asset_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["hotspot_id"]),
        Index(value = ["media_asset_id"]),
    ],
)
data class HotspotContentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "hotspot_id")
    val hotspotId: String,
    @ColumnInfo(name = "content_type")
    val contentType: String,
    @ColumnInfo(name = "text_value")
    val textValue: String?,
    @ColumnInfo(name = "url_value")
    val urlValue: String?,
    @ColumnInfo(name = "media_asset_id")
    val mediaAssetId: String?,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
)
