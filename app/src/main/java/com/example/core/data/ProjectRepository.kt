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
import com.example.core.database.entity.ImageRegistrationEntity
import com.example.core.database.entity.ImageTransformationEntity
import com.example.core.database.entity.PanoramaEntity
import com.example.core.database.entity.ProjectEntity
import com.example.core.database.entity.StitchingRunEntity
import com.example.core.domain.model.CaptureSession
import com.example.core.domain.model.CapturedImageAsset
import com.example.core.domain.model.ImagePlacementTransform
import com.example.core.domain.model.NormalizedPoint
import com.example.core.domain.model.OriginalIntegrityReport
import com.example.core.domain.model.PairwiseRegistrationDiagnostic
import com.example.core.domain.model.PanoramaResult
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.SpatialOrientationSample
import com.example.core.domain.model.SpatialProject
import com.example.core.domain.model.StitchingRunSummary
import com.example.core.storage.ProjectStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

interface ProjectRepository {
    fun observeActiveProjects(): Flow<List<SpatialProject>>
    fun observeAllProjects(): Flow<List<SpatialProject>>
    fun observeRecentProjects(limit: Int = 5): Flow<List<SpatialProject>>
    fun observeProject(projectId: String): Flow<SpatialProject?>
    fun observeSessions(projectId: String): Flow<List<CaptureSession>>
    fun observeProjectImages(projectId: String): Flow<List<CapturedImageAsset>>

    fun observeLatestStitchingRun(projectId: String): Flow<StitchingRunSummary?>
    fun observeRegistrationsForRun(runId: String): Flow<List<PairwiseRegistrationDiagnostic>>
    fun observeActivePanorama(projectId: String): Flow<PanoramaResult?>

    suspend fun getProjectImages(projectId: String): List<CapturedImageAsset>
    suspend fun getPanoramaById(panoramaId: String): PanoramaResult?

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
    suspend fun reconcileAndVerifyOriginals(projectId: String): Result<OriginalIntegrityReport>
}

class LocalProjectRepository(
    private val database: PhotoSpatialDatabase,
    private val storageManager: ProjectStorageManager,
) : ProjectRepository {

    private val projectDao = database.projectDao()
    private val sessionDao = database.captureSessionDao()
    private val auditDao = database.auditEventDao()
    private val imageAssetDao = database.imageAssetDao()
    private val stitchingDao = database.stitchingDao()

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

    override suspend fun getProjectImages(projectId: String): List<CapturedImageAsset> =
        withContext(Dispatchers.IO) {
            imageAssetDao.getAssetsForProject(projectId).map { it.toDomain() }
        }

    override fun observeLatestStitchingRun(projectId: String): Flow<StitchingRunSummary?> =
        stitchingDao.observeLatestRunForProject(projectId).map { it?.toDomain() }

    override fun observeRegistrationsForRun(runId: String): Flow<List<PairwiseRegistrationDiagnostic>> =
        stitchingDao.observeRegistrationsForRun(runId).map { regs ->
            val projectId = regs.firstOrNull()?.projectId.orEmpty()
            val assets = if (projectId.isNotEmpty()) {
                imageAssetDao.getAssetsForProject(projectId).associateBy { it.id }
            } else {
                emptyMap()
            }
            regs.map { reg ->
                reg.toDomain(
                    sourceFileName = assets[reg.sourceImageId]?.fileName ?: reg.sourceImageId.take(8),
                    targetFileName = assets[reg.targetImageId]?.fileName ?: reg.targetImageId.take(8),
                )
            }
        }

    override fun observeActivePanorama(projectId: String): Flow<PanoramaResult?> =
        combine(
            stitchingDao.observeActivePanorama(projectId),
            imageAssetDao.observeAssetsForProject(projectId),
        ) { pano, assets ->
            if (pano == null) return@combine null
            val run = stitchingDao.getRunById(pano.runId)
            val result = stitchingDao.getLatestResultForProject(projectId)
            val transforms = stitchingDao.getTransformationsForRun(pano.runId)
            val fileMap = assets.associateBy { it.id }
            pano.toDomain(
                totalImageCount = run?.totalImages ?: assets.size,
                registeredImageCount = result?.registeredImageCount ?: transforms.size,
                meanRmsePx = result?.meanRmsePx ?: run?.meanRmsePx ?: 0.0,
                sha256 = result?.sha256.orEmpty(),
                placements = transforms.map { tr ->
                    tr.toDomain(fileName = fileMap[tr.imageId]?.fileName ?: tr.imageId.take(8))
                },
            )
        }

    override suspend fun getPanoramaById(panoramaId: String): PanoramaResult? =
        withContext(Dispatchers.IO) {
            val pano = stitchingDao.getPanoramaById(panoramaId) ?: return@withContext null
            val run = stitchingDao.getRunById(pano.runId)
            val result = stitchingDao.getLatestResultForProject(pano.projectId)
            val transforms = stitchingDao.getTransformationsForRun(pano.runId)
            val assets = imageAssetDao.getAssetsForProject(pano.projectId).associateBy { it.id }
            pano.toDomain(
                totalImageCount = run?.totalImages ?: assets.size,
                registeredImageCount = result?.registeredImageCount ?: transforms.size,
                meanRmsePx = result?.meanRmsePx ?: run?.meanRmsePx ?: 0.0,
                sha256 = result?.sha256.orEmpty(),
                placements = transforms.map { tr ->
                    tr.toDomain(fileName = assets[tr.imageId]?.fileName ?: tr.imageId.take(8))
                },
            )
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
            val sessionId = getOrCreateLatestSessionId(projectId)

            val exif = readFullExifAndDimensions(photoFile)
            val fileSha256 = storageManager.sha256File(photoFile)
            val now = System.currentTimeMillis()
            val assetId = UUID.randomUUID().toString()
            val relPath = "originals/${photoFile.name}"

            val entity = ImageAssetEntity(
                id = assetId,
                projectId = projectId,
                sessionId = sessionId,
                fileName = photoFile.name,
                relativePath = relPath,
                width = exif.effectiveWidth,
                height = exif.effectiveHeight,
                orientationDegrees = exif.rotationDegrees,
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
                sha256 = fileSha256,
                exifTagOrientation = exif.exifTagOrientation,
                focalLengthMm = exif.focalLengthMm,
                sensorTimestampNs = orientation.sensorTimestampNs,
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
                        details = "Captured ${photoFile.name} (${exif.effectiveWidth}x${exif.effectiveHeight}, EXIF=${exif.exifTagOrientation})",
                        timestamp = now,
                    ),
                )
            }
            AppLogger.i(TAG, "Recorded captured photo ${photoFile.name} sha256=${fileSha256.take(12)}")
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
                val copied = createProject(
                    name = "${original.name} (Copy)",
                    description = original.description,
                    locationName = original.locationName,
                    latitude = original.latitude,
                    longitude = original.longitude,
                    author = original.author,
                    license = original.license,
                    tags = original.tags,
                ).getOrThrow()

                val originalAssets = imageAssetDao.getAssetsForProject(original.id)
                val copiedFiles = storageManager.copyOriginalFiles(original.id, copied.id)
                val targetSessionId = getOrCreateLatestSessionId(copied.id)
                val now = System.currentTimeMillis()

                database.withTransaction {
                    originalAssets.forEach { srcAsset ->
                        val copiedFile = copiedFiles[srcAsset.relativePath]
                        if (copiedFile != null && copiedFile.exists()) {
                            val actualSha = srcAsset.sha256.ifBlank { storageManager.sha256File(copiedFile) }
                            imageAssetDao.insertAsset(
                                srcAsset.copy(
                                    id = UUID.randomUUID().toString(),
                                    projectId = copied.id,
                                    sessionId = targetSessionId,
                                    fileSizeBytes = copiedFile.length(),
                                    sha256 = actualSha,
                                ),
                            )
                        }
                    }
                    val count = imageAssetDao.countAssetsForProject(copied.id)
                    val finalStatus = if (count > 0) ProjectStatus.CAPTURED else ProjectStatus.DRAFT
                    val updatedCopy = copied.copy(
                        status = finalStatus,
                        nodeCount = count,
                        updatedAt = now,
                    )
                    val totalBytes = storageManager.updateManifest(updatedCopy)
                    projectDao.updateProject(updatedCopy.copy(storageBytes = totalBytes).toEntity())
                    auditDao.insertEvent(
                        AuditEventEntity(
                            id = UUID.randomUUID().toString(),
                            projectId = copied.id,
                            eventType = "PROJECT_DUPLICATED",
                            details = "Duplicated from ${original.id} with $count original photos",
                            timestamp = now,
                        ),
                    )
                }
                projectDao.getProjectById(copied.id)?.toDomain() ?: copied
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

    override suspend fun reconcileAndVerifyOriginals(projectId: String): Result<OriginalIntegrityReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                val project = projectDao.getProjectById(projectId)?.toDomain()
                    ?: error("Project not found: $projectId")
                val assets = imageAssetDao.getAssetsForProject(projectId)
                val filesOnDisk = storageManager.listOriginalFiles(projectId)
                val trackedRelPaths = assets.map { it.relativePath }.toSet()

                val missingFiles = mutableListOf<String>()
                val checksumMismatches = mutableListOf<String>()
                var verifiedCount = 0

                assets.forEach { asset ->
                    val file = storageManager.resolveRelativeFile(projectId, asset.relativePath)
                    if (!file.exists() || file.length() == 0L) {
                        missingFiles.add(asset.fileName)
                    } else {
                        val actualSha = storageManager.sha256File(file)
                        if (asset.sha256.isBlank()) {
                            imageAssetDao.updateAsset(asset.copy(sha256 = actualSha, fileSizeBytes = file.length()))
                            verifiedCount++
                        } else if (asset.sha256 == actualSha) {
                            verifiedCount++
                        } else {
                            checksumMismatches.add(asset.fileName)
                        }
                    }
                }

                // Recover any orphaned image files in originals/ not yet tracked in Room
                val orphanedFiles = filesOnDisk.filter { file ->
                    val rel = "originals/${file.name}"
                    rel !in trackedRelPaths && isSupportedImageFileName(file.name)
                }
                var recoveredCount = 0
                if (orphanedFiles.isNotEmpty()) {
                    val sessionId = getOrCreateLatestSessionId(projectId)
                    orphanedFiles.forEach { file ->
                        val exif = readFullExifAndDimensions(file)
                        if (exif.effectiveWidth > 0 && exif.effectiveHeight > 0) {
                            val sha = storageManager.sha256File(file)
                            imageAssetDao.insertAsset(
                                ImageAssetEntity(
                                    id = UUID.randomUUID().toString(),
                                    projectId = projectId,
                                    sessionId = sessionId,
                                    fileName = file.name,
                                    relativePath = "originals/${file.name}",
                                    width = exif.effectiveWidth,
                                    height = exif.effectiveHeight,
                                    orientationDegrees = exif.rotationDegrees,
                                    fileSizeBytes = file.length(),
                                    qw = 1f,
                                    qx = 0f,
                                    qy = 0f,
                                    qz = 0f,
                                    yawDeg = 0f,
                                    pitchDeg = 0f,
                                    rollDeg = 0f,
                                    sensorAvailable = false,
                                    capturedAt = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                                    sha256 = sha,
                                    exifTagOrientation = exif.exifTagOrientation,
                                    focalLengthMm = exif.focalLengthMm,
                                    sensorTimestampNs = 0L,
                                ),
                            )
                            recoveredCount++
                            verifiedCount++
                        }
                    }
                }

                if (recoveredCount > 0) {
                    val count = imageAssetDao.countAssetsForProject(projectId)
                    val updated = project.copy(
                        nodeCount = count,
                        status = if (project.status == ProjectStatus.DRAFT && count > 0) ProjectStatus.CAPTURED else project.status,
                        updatedAt = System.currentTimeMillis(),
                    )
                    val totalBytes = storageManager.updateManifest(updated)
                    projectDao.updateProject(updated.copy(storageBytes = totalBytes).toEntity())
                }

                OriginalIntegrityReport(
                    totalChecked = assets.size + recoveredCount,
                    verifiedCount = verifiedCount,
                    missingFiles = missingFiles,
                    checksumMismatches = checksumMismatches,
                    recoveredOrphans = recoveredCount,
                )
            }
        }

    private suspend fun getOrCreateLatestSessionId(projectId: String): String {
        val sessions = sessionDao.getSessionsForProject(projectId)
        return sessions.lastOrNull()?.id ?: run {
            val createdId = UUID.randomUUID().toString()
            sessionDao.insertSession(
                CaptureSessionEntity(
                    id = createdId,
                    projectId = projectId,
                    sessionIndex = 1,
                    label = "Session 1",
                    notes = "Auto-created capture session",
                    createdAt = System.currentTimeMillis(),
                ),
            )
            createdId
        }
    }

    private fun isSupportedImageFileName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
    }

    private data class ExifMetadata(
        val effectiveWidth: Int,
        val effectiveHeight: Int,
        val rotationDegrees: Int,
        val exifTagOrientation: Int,
        val focalLengthMm: Float?,
    )

    private fun readFullExifAndDimensions(file: File): ExifMetadata {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val rawW = opts.outWidth.coerceAtLeast(0)
        val rawH = opts.outHeight.coerceAtLeast(0)

        var exifOrientation = ExifInterface.ORIENTATION_NORMAL
        var focalMm: Float? = null

        runCatching {
            val exif = ExifInterface(file.absolutePath)
            exifOrientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            val focalRatio = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
            if (!focalRatio.isNullOrBlank()) {
                focalMm = parseExifRational(focalRatio)
            }
        }

        val swapsAxes = exifOrientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            exifOrientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            exifOrientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            exifOrientation == ExifInterface.ORIENTATION_TRANSVERSE

        val rotationDeg = when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
            ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
            ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }

        return ExifMetadata(
            effectiveWidth = if (swapsAxes) rawH else rawW,
            effectiveHeight = if (swapsAxes) rawW else rawH,
            rotationDegrees = rotationDeg,
            exifTagOrientation = exifOrientation,
            focalLengthMm = focalMm,
        )
    }

    private fun parseExifRational(raw: String): Float? {
        val trimmed = raw.trim()
        val slash = trimmed.indexOf('/')
        return if (slash > 0) {
            val num = trimmed.substring(0, slash).toFloatOrNull()
            val den = trimmed.substring(slash + 1).toFloatOrNull()
            if (num != null && den != null && den != 0f) num / den else null
        } else {
            trimmed.toFloatOrNull()
        }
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
            sensorTimestampNs = sensorTimestampNs,
        ),
        capturedAt = capturedAt,
        sha256 = sha256,
        exifTagOrientation = exifTagOrientation,
        focalLengthMm = focalLengthMm,
    )

    private fun StitchingRunEntity.toDomain(): StitchingRunSummary = StitchingRunSummary(
        runId = id,
        projectId = projectId,
        status = status,
        qualityProfile = runCatching { QualityProfile.valueOf(qualityProfile) }.getOrDefault(QualityProfile.BALANCED),
        referenceImageId = referenceImageId,
        totalImages = totalImages,
        registeredImages = registeredImages,
        verifiedPairs = verifiedPairs,
        rejectedPairs = rejectedPairs,
        meanRmsePx = meanRmsePx,
        message = message,
        startedAt = startedAt,
        completedAt = completedAt,
    )

    private fun ImageRegistrationEntity.toDomain(
        sourceFileName: String,
        targetFileName: String,
    ): PairwiseRegistrationDiagnostic = PairwiseRegistrationDiagnostic(
        id = id,
        sourceImageId = sourceImageId,
        targetImageId = targetImageId,
        sourceFileName = sourceFileName,
        targetFileName = targetFileName,
        rawMatches = rawMatches,
        goodMatches = goodMatches,
        inliers = inliers,
        inlierRatio = inlierRatio,
        reprojectionRmsePx = reprojectionRmsePx,
        accepted = accepted,
        rejectionReason = rejectionReason,
        homography3x3 = parseDoubleArray(homographyJson),
    )

    private fun ImageTransformationEntity.toDomain(fileName: String): ImagePlacementTransform =
        ImagePlacementTransform(
            imageId = imageId,
            fileName = fileName,
            referenceImageId = referenceImageId,
            isReference = isReference,
            homography3x3 = parseDoubleArray(homographyJson),
            normalizedCorners = parseNormalizedCorners(normalizedCornersJson),
            residualErrorPx = residualErrorPx,
        )

    private fun PanoramaEntity.toDomain(
        totalImageCount: Int,
        registeredImageCount: Int,
        meanRmsePx: Double,
        sha256: String,
        placements: List<ImagePlacementTransform>,
    ): PanoramaResult = PanoramaResult(
        id = id,
        resultId = resultId,
        runId = runId,
        projectId = projectId,
        title = title,
        imageAbsolutePath = storageManager.resolveRelativeFile(projectId, relativeImagePath).absolutePath,
        previewAbsolutePath = storageManager.resolveRelativeFile(projectId, previewRelativePath).absolutePath,
        width = width,
        height = height,
        registeredImageCount = registeredImageCount,
        totalImageCount = totalImageCount,
        meanRmsePx = meanRmsePx,
        sha256 = sha256,
        createdAt = createdAt,
        placements = placements,
    )

    private fun parseDoubleArray(json: String): List<Double> = runCatching {
        val arr = JSONArray(json)
        List(arr.length()) { idx -> arr.optDouble(idx, 0.0) }
    }.getOrDefault(emptyList())

    private fun parseNormalizedCorners(json: String): List<NormalizedPoint> = runCatching {
        val arr = JSONArray(json)
        List(arr.length()) { idx ->
            val obj = arr.optJSONObject(idx) ?: JSONObject()
            NormalizedPoint(x = obj.optDouble("x", 0.0), y = obj.optDouble("y", 0.0))
        }
    }.getOrDefault(emptyList())

    companion object {
        private const val TAG = "LocalProjectRepository"
    }
}
