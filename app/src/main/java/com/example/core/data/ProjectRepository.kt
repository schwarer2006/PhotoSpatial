package com.example.core.data

import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.core.common.AppLogger
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.database.SCHEMA_VERSION
import com.example.core.database.entity.AuditEventEntity
import com.example.core.database.entity.CaptureSessionEntity
import com.example.core.database.entity.ProjectEntity
import com.example.core.domain.model.CaptureSession
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.SpatialProject
import com.example.core.storage.ProjectStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

interface ProjectRepository {
    fun observeActiveProjects(): Flow<List<SpatialProject>>
    fun observeAllProjects(): Flow<List<SpatialProject>>
    fun observeRecentProjects(limit: Int = 5): Flow<List<SpatialProject>>
    fun observeProject(projectId: String): Flow<SpatialProject?>
    fun observeSessions(projectId: String): Flow<List<CaptureSession>>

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

    companion object {
        private const val TAG = "LocalProjectRepository"
    }
}
