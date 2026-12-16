package com.example.core.data

import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.core.common.AppLogger
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.database.SCHEMA_VERSION
import com.example.core.database.entity.AuditEventEntity
import com.example.core.database.entity.CaptureSessionEntity
import com.example.core.database.entity.ImageAssetEntity
import com.example.core.database.entity.ProjectEntity
import com.example.core.domain.model.CaptureSession
import com.example.core.domain.model.CapturedImageAsset
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.SpatialOrientationSample
import com.example.core.domain.model.SpatialProject
import com.example.core.storage.ProjectStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

interface ProjectRepository {
    fun observeActiveProjects(): Flow<List<SpatialProject>>
    fun observeAllProjects(): Flow<List<SpatialProject>>
    fun observeRecentProjects(limit: Int = 5): Flow<List<SpatialProject>>
    fun observeProject(projectId: String): Flow<SpatialProject?>
    fun observeSessions(projectId: String): Flow<List<CaptureSession>>
    fun observeProjectImages(projectId: String): Flow<List<CapturedImageAsset>>

    suspend fun createProject(
        name: String,
        description: String = "",
        locationName: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        author: String = "",
        license: SharingLicense = SharingLicense.CC_BY_NC_ND,
        tags: List<String> = emptyList(),
    ): Result<SpatialProject>

    suspend fun updateProjectProperties(
        projectId: String,
        name: String,
        description: String,
        locationName: String,
        latitude: Double?,
        longitude: Double?,
        author: String,
        license: SharingLicense,
        tags: List<String>,
    ): Result<SpatialProject>

    suspend fun prepareOriginalPhotoFile(projectId: String, fileName: String): File

    suspend fun recordCapturedPhoto(
        projectId: String,
        photoFile: File,
        orientation: SpatialOrientationSample,
    ): Result<CapturedImageAsset>

    suspend fun deleteCapturedPhoto(projectId: String, assetId: String): Result<Unit>

    suspend fun duplicateProject(projectId: String): Result<SpatialProject>
    suspend fun setArchived(projectId: String, archived: Boolean): Result<Unit>
    suspend fun deleteProject(projectId: String): Result<Unit>
    suspend fun verifyIntegrity(projectId: String): Boolean
}

class LocalProjectRepository(
    private val database: PhotoSpatialDatabase,
    private val storageManager: ProjectStorageManager,
) : ProjectRepository {

    private val projectDao = database.projectDao()
    private val sessionDao = database.captureSessionDao()
    private val auditDao = database.auditEventDao()
    private val imageAssetDao = database.imageAssetDao()

    override fun observeActiveProjects(): Flow<List<SpatialProject>> =
        projectDao.observeActiveProjects().map { list -> list.map { it.toDomain() } }

    override fun observeAllProjects(): Flow<List<SpatialProject>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toDomain() } }

    override fun observeRecentProjects(limit: Int): Flow<List<SpatialProject>> =
        projectDao.observeRecentProjects(limit).map { list -> list.map { it.toDomain() } }

    override fun observeProject(projectId: String): Flow<SpatialProject?> =
        projectDao.observeProjectById(projectId).map { it?.toDomain() }

    override fun observeSessions(projectId: String): Flow<List<CaptureSession>> =
        sessionDao.observeSessionsForProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeProjectImages(projectId: String): Flow<List<CapturedImageAsset>> =
        imageAssetDao.observeAssetsForProject(projectId).map { list ->
            list.map { entity -> entity.toDomain() }
        }

    override suspend fun createProject(
        name: String,
        description: String,
        locationName: String,
        latitude: Double?,
        longitude: Double?,
        author: String,
        license: SharingLicense,
        tags: List<String>,
    ): Result<SpatialProject> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedName = name.trim()
            require(trimmedName.isNotEmpty()) { "Project name must not be blank" }

            val now = System.currentTimeMillis()
            val projectId = UUID.randomUUID().toString()
            val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

            val draft = SpatialProject(
                id = projectId,
                name = trimmedName,
                description = description.trim(),
                locationName = locationName.trim(),
                latitude = latitude,
                longitude = longitude,
                author = author.trim(),
                license = license,
                tags = cleanTags,
                status = ProjectStatus.DRAFT,
                nodeCount = 0,
                edgeCount = 0,
                sessionCount = 1,
                storageBytes = 0L,
                schemaVersion = SCHEMA_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = now,
                updatedAt = now,
            )

            val bytes = storageManager.initializeProjectStructure(draft)
            val persisted = draft.copy(storageBytes = bytes)

            database.withTransaction {
                projectDao.insertProject(persisted.toEntity())
                sessionDao.insertSession(
                    CaptureSessionEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        sessionIndex = 1,
                        label = "Session 1",
                        notes = "Initial project workspace",
                        createdAt = now,
                    ),
                )
                auditDao.insertEvent(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        eventType = "PROJECT_CREATED",
                        details = "Created offline project '${persisted.name}'",
                        timestamp = now,
                    ),
                )
            }
            AppLogger.i(TAG, "Created project ${persisted.id} ('${persisted.name}')")
            persisted
        }.onFailure {
            AppLogger.e(TAG, "Failed to create project", it)
        }
    }

    override suspend fun updateProjectProperties(
        projectId: String,
        name: String,
        description: String,
        locationName: String,
        latitude: Double?,
        longitude: Double?,
        author: String,
        license: SharingLicense,
        tags: List<String>,
    ): Result<SpatialProject> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedName = name.trim()
            require(trimmedName.isNotEmpty()) { "Project name must not be blank" }
            val existing = projectDao.getProjectById(projectId)?.toDomain()
                ?: error("Project not found: $projectId")

            val now = System.currentTimeMillis()
            val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val updated = existing.copy(
                name = trimmedName,
                description = description.trim(),
                locationName = locationName.trim(),
                latitude = latitude,
                longitude = longitude,
                author = author.trim(),
                license = license,
                tags = cleanTags,
                updatedAt = now,
            )
            val bytes = storageManager.updateManifest(updated)
            val finalProject = updated.copy(storageBytes = bytes)

            database.withTransaction {
                projectDao.updateProject(finalProject.toEntity())
                auditDao.insertEvent(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        eventType = "PROPERTIES_UPDATED",
                        details = "Updated metadata for '${finalProject.name}'",
                        timestamp = now,
                    ),
                )
            }
            AppLogger.i(TAG, "Updated project $projectId")
            finalProject
        }.onFailure {
            AppLogger.e(TAG, "Failed to update project $projectId", it)
        }
    }

    override suspend fun prepareOriginalPhotoFile(projectId: String, fileName: String): File =
        withContext(Dispatchers.IO) {
            storageManager.createOriginalPhotoFile(projectId, fileName)
        }

    override suspend fun recordCapturedPhoto(
        projectId: String,
        photoFile: File,
        orientation: SpatialOrientationSample,
    ): Result<CapturedImageAsset> = withContext(Dispatchers.IO) {
        runCatching {
            require(photoFile.exists() && photoFile.length() > 0L) {
                "Captured photo file is missing or empty: ${photoFile.name}"
            }
            val existingProject = projectDao.getProjectById(projectId)?.toDomain()
                ?: error("Project not found: $projectId")
            val sessions = sessionDao.getSessionsForProject(projectId)
            val sessionId = sessions.lastOrNull()?.id ?: run {
                val createdSessionId = UUID.randomUUID().toString()
                sessionDao.insertSession(
                    CaptureSessionEntity(
                        id = createdSessionId,
                        projectId = projectId,
                        sessionIndex = 1,
                        label = "Session 1",
                        notes = "CameraX capture session",
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                createdSessionId
            }

            val (width, height, orientationDeg) = readImageDimensionsAndExif(photoFile)
            val now = System.currentTimeMillis()
            val assetId = UUID.randomUUID().toString()
            val relPath = "originals/${photoFile.name}"

            val entity = ImageAssetEntity(
                id = assetId,
                projectId = projectId,
                sessionId = sessionId,
                fileName = photoFile.name,
                relativePath = relPath,
                width = width,
                height = height,
                orientationDegrees = orientationDeg,
                fileSizeBytes = photoFile.length(),
                qw = orientation.qw,
                qx = orientation.qx,
                qy = orientation.qy,
                qz = orientation.qz,
                yawDeg = orientation.yawDeg,
                pitchDeg = orientation.pitchDeg,
                rollDeg = orientation.rollDeg,
                sensorAvailable = orientation.sensorAvailable,
                capturedAt = now,
            )

            database.withTransaction {
                imageAssetDao.insertAsset(entity)
                val newCount = imageAssetDao.countAssetsForProject(projectId)
                val nextStatus = if (existingProject.status == ProjectStatus.DRAFT) {
                    ProjectStatus.CAPTURED
                } else {
                    existingProject.status
                }
                val updatedProject = existingProject.copy(
                    status = nextStatus,
                    nodeCount = newCount,
                    updatedAt = now,
                )
                val totalBytes = storageManager.updateManifest(updatedProject)
                projectDao.updateProject(updatedProject.copy(storageBytes = totalBytes).toEntity())
                auditDao.insertEvent(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        eventType = "PHOTO_CAPTURED",
                        details = "Captured ${photoFile.name} (${width}x${height}, ${orientationDeg}deg)",
                        timestamp = now,
                    ),
                )
            }
            AppLogger.i(TAG, "Recorded captured photo ${photoFile.name} for project $projectId")
            entity.toDomain()
        }.onFailure {
            AppLogger.e(TAG, "Failed to record captured photo for $projectId", it)
        }
    }

    override suspend fun deleteCapturedPhoto(projectId: String, assetId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val asset = imageAssetDao.getAssetById(assetId) ?: return@runCatching
                val file = storageManager.resolveRelativeFile(projectId, asset.relativePath)
                if (file.exists()) {
                    file.delete()
                }
                val existingProject = projectDao.getProjectById(projectId)?.toDomain()
                val now = System.currentTimeMillis()
                database.withTransaction {
                    imageAssetDao.deleteAssetById(assetId)
                    if (existingProject != null) {
                        val remaining = imageAssetDao.countAssetsForProject(projectId)
                        val nextStatus = if (remaining == 0 && existingProject.status == ProjectStatus.CAPTURED) {
                            ProjectStatus.DRAFT
                        } else {
                            existingProject.status
                        }
                        val updated = existingProject.copy(
                            status = nextStatus,
                            nodeCount = remaining,
                            updatedAt = now,
                        )
                        val totalBytes = storageManager.updateManifest(updated)
                        projectDao.updateProject(updated.copy(storageBytes = totalBytes).toEntity())
                    }
                    auditDao.insertEvent(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            projectId = projectId,
                            eventType = "PHOTO_DELETED",
                            details = "Removed ${asset.fileName}",
                            timestamp = now,
                        ),
                    )
                }
                AppLogger.i(TAG, "Deleted photo ${asset.fileName} from project $projectId")
            }.onFailure {
                AppLogger.e(TAG, "Failed to delete captured photo $assetId", it)
            }
        }

    override suspend fun duplicateProject(projectId: String): Result<SpatialProject> =
        withContext(Dispatchers.IO) {
            runCatching {
                val original = projectDao.getProjectById(projectId)?.toDomain()
                    ?: error("Project not found: $projectId")
                createProject(
                    name = "${original.name} (Copy)",
                    description = original.description,
                    locationName = original.locationName,
                    latitude = original.latitude,
                    longitude = original.longitude,
                    author = original.author,
                    license = original.license,
                    tags = original.tags,
                ).getOrThrow()
            }
        }

    override suspend fun setArchived(projectId: String, archived: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val existing = projectDao.getProjectById(projectId)?.toDomain()
                    ?: error("Project not found: $projectId")
                val now = System.currentTimeMillis()
                val nextStatus = if (archived) ProjectStatus.ARCHIVED else ProjectStatus.DRAFT
                val updated = existing.copy(status = nextStatus, updatedAt = now)
                val bytes = storageManager.updateManifest(updated)
                database.withTransaction {
                    projectDao.updateProject(updated.copy(storageBytes = bytes).toEntity())
                    auditDao.insertEvent(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            projectId = projectId,
                            eventType = if (archived) "PROJECT_ARCHIVED" else "PROJECT_RESTORED",
                            details = "Status changed to ${nextStatus.name}",
                            timestamp = now,
                        ),
                    )
                }
            }
        }

    override suspend fun deleteProject(projectId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                projectDao.deleteProjectById(projectId)
                storageManager.deleteProjectStorage(projectId)
                AppLogger.i(TAG, "Deleted project $projectId")
            }.onFailure {
                AppLogger.e(TAG, "Failed to delete project $projectId", it)
            }
        }

    override suspend fun verifyIntegrity(projectId: String): Boolean =
        withContext(Dispatchers.IO) {
            storageManager.verifyProjectIntegrity(projectId)
        }

    private fun readImageDimensionsAndExif(file: File): Triple<Int, Int, Int> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val width = opts.outWidth.coerceAtLeast(0)
        val height = opts.outHeight.coerceAtLeast(0)

        val orientationDeg = runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
        return Triple(width, height, orientationDeg)
    }

    private fun ProjectEntity.toDomain(): SpatialProject = SpatialProject(
        id = id,
        name = name,
        description = description,
        locationName = locationName,
        latitude = latitude,
        longitude = longitude,
        author = author,
        license = SharingLicense.fromKey(licenseKey),
        tags = if (tagsCsv.isBlank()) emptyList() else tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        status = runCatching { ProjectStatus.valueOf(status) }.getOrDefault(ProjectStatus.DRAFT),
        nodeCount = nodeCount,
        edgeCount = edgeCount,
        sessionCount = sessionCount,
        storageBytes = storageBytes,
        schemaVersion = schemaVersion,
        appVersion = appVersion,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun SpatialProject.toEntity(): ProjectEntity = ProjectEntity(
        id = id,
        name = name,
        description = description,
        locationName = locationName,
        latitude = latitude,
        longitude = longitude,
        author = author,
        licenseKey = license.key,
        tagsCsv = tags.joinToString(","),
        status = status.name,
        nodeCount = nodeCount,
        edgeCount = edgeCount,
        sessionCount = sessionCount,
        storageBytes = storageBytes,
        schemaVersion = schemaVersion,
        appVersion = appVersion,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun CaptureSessionEntity.toDomain(): CaptureSession = CaptureSession(
        id = id,
        projectId = projectId,
        sessionIndex = sessionIndex,
        label = label,
        notes = notes,
        createdAt = createdAt,
    )

    private fun ImageAssetEntity.toDomain(): CapturedImageAsset = CapturedImageAsset(
        id = id,
        projectId = projectId,
        sessionId = sessionId,
        fileName = fileName,
        absolutePath = storageManager.resolveRelativeFile(projectId, relativePath).absolutePath,
        width = width,
        height = height,
        orientationDegrees = orientationDegrees,
        fileSizeBytes = fileSizeBytes,
        orientation = SpatialOrientationSample(
            qw = qw,
            qx = qx,
            qy = qy,
            qz = qz,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            sensorAvailable = sensorAvailable,
        ),
        capturedAt = capturedAt,
    )

    companion object {
        private const val TAG = "LocalProjectRepository"
    }
}
