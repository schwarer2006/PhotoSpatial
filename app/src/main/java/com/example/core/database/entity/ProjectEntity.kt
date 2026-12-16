package com.example.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "projects",
    indices = [
        Index(value = ["updated_at"]),
        Index(value = ["status"]),
        Index(value = ["name"]),
    ],
)
data class ProjectEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "location_name")
    val locationName: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double?,
    @ColumnInfo(name = "longitude")
    val longitude: Double?,
    @ColumnInfo(name = "author")
    val author: String,
    @ColumnInfo(name = "license_key")
    val licenseKey: String,
    @ColumnInfo(name = "tags_csv")
    val tagsCsv: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "node_count")
    val nodeCount: Int,
    @ColumnInfo(name = "edge_count")
    val edgeCount: Int,
    @ColumnInfo(name = "session_count")
    val sessionCount: Int,
    @ColumnInfo(name = "storage_bytes")
    val storageBytes: Long,
    @ColumnInfo(name = "schema_version")
    val schemaVersion: Int,
    @ColumnInfo(name = "app_version")
    val appVersion: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
