package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "image_assets",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CaptureSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["project_id"]),
        Index(value = ["session_id"]),
        Index(value = ["captured_at"]),
    ],
)
data class ImageAssetEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "project_id")
    val projectId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "relative_path")
    val relativePath: String,
    @ColumnInfo(name = "width")
    val width: Int,
    @ColumnInfo(name = "height")
    val height: Int,
    @ColumnInfo(name = "orientation_degrees")
    val orientationDegrees: Int,
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,
    @ColumnInfo(name = "qw")
    val qw: Float,
    @ColumnInfo(name = "qx")
    val qx: Float,
    @ColumnInfo(name = "qy")
    val qy: Float,
    @ColumnInfo(name = "qz")
    val qz: Float,
    @ColumnInfo(name = "yaw_deg")
    val yawDeg: Float,
    @ColumnInfo(name = "pitch_deg")
    val pitchDeg: Float,
    @ColumnInfo(name = "roll_deg")
    val rollDeg: Float,
    @ColumnInfo(name = "sensor_available")
    val sensorAvailable: Boolean,
    @ColumnInfo(name = "captured_at")
    val capturedAt: Long,
    @ColumnInfo(name = "sha256", defaultValue = "")
    val sha256: String = "",
    @ColumnInfo(name = "exif_tag_orientation", defaultValue = "1")
    val exifTagOrientation: Int = 1,
    @ColumnInfo(name = "focal_length_mm")
    val focalLengthMm: Float? = null,
    @ColumnInfo(name = "sensor_timestamp_ns", defaultValue = "0")
    val sensorTimestampNs: Long = 0L,
)
