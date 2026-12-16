package com.example.core.vision

import androidx.room.withTransaction
import com.example.core.common.AppLogger
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.database.entity.AuditEventEntity
import com.example.core.database.entity.ImageRegistrationEntity
import com.example.core.database.entity.ImageTransformationEntity
import com.example.core.database.entity.PanoramaEntity
import com.example.core.database.entity.ProcessingJobEntity
import com.example.core.database.entity.StitchingResultEntity
import com.example.core.database.entity.StitchingRunEntity
import com.example.core.domain.model.PanoramaResult
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.StitchingProgress
import com.example.core.domain.model.StitchingStage
import com.example.core.storage.ProjectStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full on-device OpenCV stitching vertical slice:
 *   1. OpenCV native init
 *   2. Read-only EXIF orientation normalization (originals untouched)
 *   3. ORB feature detection & CLAHE enhancement
 *   4. Hamming KNN matching + Lowe ratio filter + RANSAC homography + geometric verification
 *   5. Reference selection, spanning-tree transform composition & output canvas estimation
 *   6. Perspective warping, validity masks, distance-transform feather blending, transparent alpha
 *   7. Lossless RGBA PNG output + JPG preview + Room v3 persistence & diagnostics report
 */
class PanoramaStitchingEngine(
    private val database: PhotoSpatialDatabase,
    private val storageManager: ProjectStorageManager,
) {
    private val projectDao = database.projectDao()
    private val imageAssetDao = database.imageAssetDao()
    private val stitchingDao = database.stitchingDao()
    private val auditDao = database.auditEventDao()

    private val matcher = OpenCVFeatureMatcher()
    private val solver = HomographyGraphSolver()

    private data class ProfileTuning(
        val workingMaxDimPx: Int,
        val orbFeatures: Int,
        val maxCanvasSidePx: Int,
        val maxCanvasPixels: Long,
        val featherRadiusPx: Double,
    )

    private fun tuningFor(profile: QualityProfile): ProfileTuning = when (profile) {
        QualityProfile.ECONOMY -> ProfileTuning(
            workingMaxDimPx = 960,
            orbFeatures = 1400,
            maxCanvasSidePx = 2048,
            maxCanvasPixels = 3_000_000L,
            featherRadiusPx = 36.0,
        )
        QualityProfile.BALANCED -> ProfileTuning(
            workingMaxDimPx = 1280,
            orbFeatures = 2200,
            maxCanvasSidePx = 3072,
            maxCanvasPixels = 7_500_000L,
            featherRadiusPx = 48.0,
        )
        QualityProfile.HIGH_QUALITY -> ProfileTuning(
            workingMaxDimPx = 1600,
            orbFeatures = 3200,
            maxCanvasSidePx = 4096,
            maxCanvasPixels = 12_500_000L,
            featherRadiusPx = 64.0,
        )
    }

    suspend fun stitchProject(
        projectId: String,
        qualityProfile: QualityProfile,
        onProgress: (StitchingProgress) -> Unit,
    ): Result<PanoramaResult> = withContext(Dispatchers.Default) {
        val runId = UUID.randomUUID().toString()
        val jobId = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        val loadedMats = LinkedHashMap<String, LoadedOrientedMat>()
        val featureBundles = LinkedHashMap<String, ImageFeatureBundle>()

        suspend fun report(stage: StitchingStage, percent: Int, detail: String) {
            onProgress(StitchingProgress(stage = stage, percent = percent, detail = detail))
            stitchingDao.upsertJob(
                ProcessingJobEntity(
                    id = jobId,
                    projectId = projectId,
                    runId = runId,
                    stage = stage.name,
                    progressPercent = percent,
                    status = if (stage == StitchingStage.FAILED) "FAILED" else "RUNNING",
                    details = detail,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }

        runCatching {
            val projectEntity = projectDao.getProjectById(projectId)
                ?: error("Project $projectId not found")
            val assets = imageAssetDao.getAssetsForProject(projectId).sortedBy { it.capturedAt }
            require(assets.size >= 2) {
                "At least 2 captured photos are required to stitch a panorama (found ${assets.size})"
            }

            stitchingDao.upsertRun(
                StitchingRunEntity(
                    id = runId,
                    projectId = projectId,
                    status = "RUNNING",
                    qualityProfile = qualityProfile.name,
                    referenceImageId = null,
                    totalImages = assets.size,
                    registeredImages = 0,
                    verifiedPairs = 0,
                    rejectedPairs = 0,
                    meanRmsePx = 0.0,
                    message = "Starting OpenCV stitching pipeline",
                    startedAt = startedAt,
                    completedAt = null,
                ),
            )

            report(StitchingStage.INITIALIZING_OPENCV, 5, "Initializing OpenCV native core")
            val cvInfo = OpenCVInitializer.ensureInitialized()
            check(cvInfo.initialized) {
                cvInfo.errorMessage ?: "OpenCV native initialization failed"
            }

            val tuning = tuningFor(qualityProfile)

            // Step 1: Load and normalize EXIF orientation without modifying original files
            report(StitchingStage.NORMALIZING_EXIF, 15, "Normalizing EXIF orientation (${assets.size} originals)")
            for ((idx, asset) in assets.withIndex()) {
                val file = storageManager.resolveRelativeFile(projectId, asset.relativePath)
                loadedMats[asset.id] = ExifNormalizedMatLoader.loadNormalized(
                    file = file,
                    storedExifOrientation = asset.exifTagOrientation,
                    maxDimensionPx = tuning.workingMaxDimPx,
                )
                val pct = 15 + ((idx + 1) * 12 / assets.size)
                report(StitchingStage.NORMALIZING_EXIF, pct, "Decoded ${asset.fileName}")
            }

            // Step 2: Detect ORB features and descriptors
            report(StitchingStage.DETECTING_FEATURES, 30, "Detecting ORB keypoints (${tuning.orbFeatures} max/frame)")
            for ((idx, asset) in assets.withIndex()) {
                val loaded = loadedMats[asset.id]!!
                featureBundles[asset.id] = matcher.extractFeatures(
                    imageId = asset.id,
                    fileName = asset.fileName,
                    matBgr = loaded.matBgr,
                    maxFeatures = tuning.orbFeatures,
                )
                val pct = 30 + ((idx + 1) * 20 / assets.size)
                report(
                    StitchingStage.DETECTING_FEATURES,
                    pct,
                    "${asset.fileName}: ${featureBundles[asset.id]!!.keypoints.size} keypoints",
                )
            }

            // Step 3: Pairwise matching + KNN ratio + RANSAC geometric verification
            val totalPairs = (assets.size * (assets.size - 1)) / 2
            report(StitchingStage.MATCHING_PAIRS, 52, "Matching up to $totalPairs pairs via Hamming KNN + RANSAC")
            val pairResults = mutableListOf<PairwiseMatchResult>()
            var pairIdx = 0
            for (i in 0 until assets.size) {
                for (j in i + 1 until assets.size) {
                    val src = featureBundles[assets[i].id]!!
                    val dst = featureBundles[assets[j].id]!!
                    val res = matcher.matchAndVerifyPair(src, dst)
                    pairResults.add(res)
                    pairIdx++
                    if (pairIdx % max(1, totalPairs / 8) == 0 || pairIdx == totalPairs) {
                        val pct = 52 + (pairIdx * 18 / max(1, totalPairs))
                        report(
                            StitchingStage.MATCHING_PAIRS,
                            pct,
                            "Verified ${pairResults.count { it.accepted }}/$pairIdx pairs",
                        )
                    }
                }
            }

            val regEntities = pairResults.map { pair ->
                ImageRegistrationEntity(
                    id = UUID.randomUUID().toString(),
                    runId = runId,
                    projectId = projectId,
                    sourceImageId = pair.sourceImageId,
                    targetImageId = pair.targetImageId,
                    rawMatches = pair.rawMatches,
                    goodMatches = pair.goodMatches,
                    inliers = pair.inliers,
                    inlierRatio = pair.inlierRatio,
                    reprojectionRmsePx = pair.reprojectionRmsePx,
                    accepted = pair.accepted,
                    rejectionReason = pair.rejectionReason,
                    homographyJson = JSONArray(pair.homography3x3.toList()).toString(),
                    createdAt = System.currentTimeMillis(),
                )
            }

            stitchingDao.insertRegistrations(regEntities)

            // Step 4: Global graph selection, transform composition & canvas estimation
            report(StitchingStage.ESTIMATING_GEOMETRY, 72, "Selecting reference frame & estimating panorama canvas")
            val imageSizes = assets.map { asset ->
                val mat = loadedMats[asset.id]!!.matBgr
                ImageSizeInfo(asset.id, asset.fileName, mat.cols(), mat.rows())
            }
            val solution = solver.solve(
                images = imageSizes,
                pairwiseResults = pairResults,
                maxCanvasSidePx = tuning.maxCanvasSidePx,
                maxCanvasPixels = tuning.maxCanvasPixels,
            ) ?: run {
                val reasons = pairResults.filter { !it.accepted }.take(3).joinToString("; ") {
                    "${it.sourceFileName}->${it.targetFileName}: ${it.rejectionReason}"
                }
                error("No geometrically verified overlap found across images ($reasons)")
            }

            // Step 5: Perspective warping + distance-transform feather blending with transparent background
            report(
                StitchingStage.WARPING_AND_BLENDING,
                78,
                "Warping ${solution.placements.size}/${assets.size} frames onto ${solution.canvasWidth}x${solution.canvasHeight} canvas",
            )

            val resultId = UUID.randomUUID().toString()
            val panoFileName = "pano_${resultId.take(8)}.png"
            val previewFileName = "preview_${resultId.take(8)}.jpg"
            val panoFile = storageManager.createPanoramaFile(projectId, panoFileName)
            val previewFile = storageManager.createPreviewFile(projectId, previewFileName)

            val canvasSize = Size(solution.canvasWidth.toDouble(), solution.canvasHeight.toDouble())
            val accumBgr = Mat.zeros(solution.canvasHeight, solution.canvasWidth, CvType.CV_32FC3)
            val accumWeight = Mat.zeros(solution.canvasHeight, solution.canvasWidth, CvType.CV_32FC1)
            val coverageMask = Mat.zeros(solution.canvasHeight, solution.canvasWidth, CvType.CV_8UC1)

            try {
                for ((idx, placement) in solution.placements.withIndex()) {
                    val srcMat = loadedMats[placement.imageId]!!.matBgr
                    val hMat = Mat(3, 3, CvType.CV_64FC1).apply {
                        put(0, 0, *placement.canvasHomography)
                    }
                    val warpedBgr = Mat()
                    val srcOnes = Mat(srcMat.rows(), srcMat.cols(), CvType.CV_8UC1, Scalar(255.0))
                    val warpedMask = Mat()
                    val distMap = Mat()
                    val weightScalar = Mat()
                    val weight3 = Mat()
                    val warpedFloat = Mat()
                    val weightedRgb = Mat()

                    try {
                        Imgproc.warpPerspective(
                            srcMat,
                            warpedBgr,
                            hMat,
                            canvasSize,
                            Imgproc.INTER_LINEAR,
                            Core.BORDER_CONSTANT,
                            Scalar(0.0, 0.0, 0.0),
                        )
                        Imgproc.warpPerspective(
                            srcOnes,
                            warpedMask,
                            hMat,
                            canvasSize,
                            Imgproc.INTER_NEAREST,
                            Core.BORDER_CONSTANT,
                            Scalar(0.0),
                        )

                        // Compute smooth distance-transform feather weights inside valid warped footprint
                        Imgproc.distanceTransform(warpedMask, distMap, Imgproc.DIST_L2, 3)
                        // Clamp to [0..featherRadiusPx] then divide so seam regions ramp 0..1 smoothly
                        Core.min(distMap, Scalar(tuning.featherRadiusPx), distMap)
                        distMap.convertTo(weightScalar, CvType.CV_32FC1, 1.0 / tuning.featherRadiusPx)

                        // Add tiny epsilon inside mask so edge pixels retain weight when non-overlapping
                        val tinyEps = Mat.zeros(solution.canvasHeight, solution.canvasWidth, CvType.CV_32FC1)
                        try {
                            tinyEps.setTo(Scalar(1e-4), warpedMask)
                            Core.add(weightScalar, tinyEps, weightScalar)
                        } finally {
                            tinyEps.release()
                        }

                        warpedBgr.convertTo(warpedFloat, CvType.CV_32FC3)
                        Core.merge(listOf(weightScalar, weightScalar, weightScalar), weight3)
                        Core.multiply(warpedFloat, weight3, weightedRgb)

                        Core.add(accumBgr, weightedRgb, accumBgr)
                        Core.add(accumWeight, weightScalar, accumWeight)
                        Core.bitwise_or(coverageMask, warpedMask, coverageMask)
                    } finally {
                        hMat.release()
                        warpedBgr.release()
                        srcOnes.release()
                        warpedMask.release()
                        distMap.release()
                        weightScalar.release()
                        weight3.release()
                        warpedFloat.release()
                        weightedRgb.release()
                    }

                    val pct = 78 + ((idx + 1) * 16 / solution.placements.size)
                    report(
                        StitchingStage.WARPING_AND_BLENDING,
                        pct,
                        "Blended ${placement.fileName} (${idx + 1}/${solution.placements.size})",
                    )
                }

                // Normalize RGB = accumBgr / safeWeight, keep unphotographed regions alpha=0 (transparent)
                report(StitchingStage.SAVING_OUTPUT, 95, "Encoding transparent RGBA panorama & preview")
                val safeWeight = Mat()
                val safeWeight3 = Mat()
                val normalizedFloat = Mat()
                val finalBgr = Mat()
                val alphaMask = coverageMask // 255 where photographed, 0 where unphotographed
                val bgrChannels = mutableListOf<Mat>()
                val finalBgra = Mat()

                try {
                    Core.max(accumWeight, Scalar(1e-5), safeWeight)
                    Core.merge(listOf(safeWeight, safeWeight, safeWeight), safeWeight3)
                    Core.divide(accumBgr, safeWeight3, normalizedFloat)
                    normalizedFloat.convertTo(finalBgr, CvType.CV_8UC3)

                    Core.split(finalBgr, bgrChannels)
                    bgrChannels.add(alphaMask)
                    Core.merge(bgrChannels, finalBgra)

                    check(Imgcodecs.imwrite(panoFile.absolutePath, finalBgra)) {
                        "Failed writing panorama PNG to ${panoFile.absolutePath}"
                    }

                    // Write opaque preview JPEG on dark Carbon (#121212 = BGR 18,18,18) for thumbnails
                    writePreviewJpeg(finalBgr, alphaMask, previewFile)
                } finally {
                    safeWeight.release()
                    safeWeight3.release()
                    normalizedFloat.release()
                    finalBgr.release()
                    bgrChannels.forEach { it.release() }
                    finalBgra.release()
                }
            } finally {
                accumBgr.release()
                accumWeight.release()
                coverageMask.release()
            }

            // Step 6: Persist metadata, transforms, result, panorama & diagnostics report
            val now = System.currentTimeMillis()
            val panoSha = storageManager.sha256File(panoFile)
            val transformEntities = solution.placements.map { p ->
                val cornersArr = JSONArray().apply {
                    p.normalizedCorners.forEach { pt ->
                        put(JSONObject().apply { put("x", pt.x); put("y", pt.y) })
                    }
                }
                ImageTransformationEntity(
                    id = UUID.randomUUID().toString(),
                    runId = runId,
                    projectId = projectId,
                    imageId = p.imageId,
                    referenceImageId = solution.referenceImageId,
                    homographyJson = JSONArray(p.canvasHomography.toList()).toString(),
                    normalizedCornersJson = cornersArr.toString(),
                    scaleFactor = solution.outputScale,
                    residualErrorPx = p.residualErrorPx,
                    isReference = p.isReference,
                    createdAt = now,
                )
            }

            val resultRel = "panoramas/$panoFileName"
            val previewRel = "previews/$previewFileName"
            val resultEntity = StitchingResultEntity(
                id = resultId,
                runId = runId,
                projectId = projectId,
                relativeImagePath = resultRel,
                previewRelativePath = previewRel,
                canvasWidth = solution.canvasWidth,
                canvasHeight = solution.canvasHeight,
                scaleToWorking = solution.outputScale,
                registeredImageCount = solution.placements.size,
                meanRmsePx = solution.meanRmsePx,
                sha256 = panoSha,
                createdAt = now,
            )

            val panoId = UUID.randomUUID().toString()
            val panoEntity = PanoramaEntity(
                id = panoId,
                projectId = projectId,
                resultId = resultId,
                runId = runId,
                title = "${projectEntity.name} Panorama",
                relativeImagePath = resultRel,
                previewRelativePath = previewRel,
                width = solution.canvasWidth,
                height = solution.canvasHeight,
                projectionType = "PLANAR_PERSPECTIVE",
                minX = 0.0,
                minY = 0.0,
                maxX = solution.canvasWidth.toDouble(),
                maxY = solution.canvasHeight.toDouble(),
                isActive = true,
                createdAt = now,
            )

            val verifiedPairsCount = pairResults.count { it.accepted }
            val rejectedPairsCount = pairResults.count { !it.accepted }
            val summaryMsg = "Registered ${solution.placements.size}/${assets.size} images • $verifiedPairsCount verified pairs • Mean RMSE ${"%.2f".format(solution.meanRmsePx)} px"

            writeDiagnosticsJson(
                projectId = projectId,
                runId = runId,
                cvInfo = cvInfo,
                solution = solution,
                pairResults = pairResults,
            )

            database.withTransaction {
                stitchingDao.insertRegistrations(regEntities)
                stitchingDao.insertTransformations(transformEntities)
                stitchingDao.insertResult(resultEntity)
                stitchingDao.deactivatePanoramasForProject(projectId)
                stitchingDao.insertPanorama(panoEntity)

                stitchingDao.upsertRun(
                    StitchingRunEntity(
                        id = runId,
                        projectId = projectId,
                        status = "COMPLETED",
                        qualityProfile = qualityProfile.name,
                        referenceImageId = solution.referenceImageId,
                        totalImages = assets.size,
                        registeredImages = solution.placements.size,
                        verifiedPairs = verifiedPairsCount,
                        rejectedPairs = rejectedPairsCount,
                        meanRmsePx = solution.meanRmsePx,
                        message = summaryMsg,
                        startedAt = startedAt,
                        completedAt = now,
                    ),
                )
                stitchingDao.upsertJob(
                    ProcessingJobEntity(
                        id = jobId,
                        projectId = projectId,
                        runId = runId,
                        stage = StitchingStage.COMPLETED.name,
                        progressPercent = 100,
                        status = "COMPLETED",
                        details = summaryMsg,
                        updatedAt = now,
                    ),
                )

                val existingProject = projectDao.getProjectById(projectId)
                if (existingProject != null) {
                    val nextStatus = if (existingProject.status == ProjectStatus.ARCHIVED.name) {
                        ProjectStatus.ARCHIVED.name
                    } else {
                        ProjectStatus.READY.name
                    }
                    val updatedDomain = com.example.core.domain.model.SpatialProject(
                        id = existingProject.id,
                        name = existingProject.name,
                        description = existingProject.description,
                        locationName = existingProject.locationName,
                        latitude = existingProject.latitude,
                        longitude = existingProject.longitude,
                        author = existingProject.author,
                        license = com.example.core.domain.model.SharingLicense.fromKey(existingProject.licenseKey),
                        tags = if (existingProject.tagsCsv.isBlank()) emptyList() else existingProject.tagsCsv.split(","),
                        status = ProjectStatus.valueOf(nextStatus),
                        nodeCount = assets.size,
                        edgeCount = verifiedPairsCount,
                        sessionCount = existingProject.sessionCount,
                        storageBytes = existingProject.storageBytes,
                        schemaVersion = existingProject.schemaVersion,
                        appVersion = existingProject.appVersion,
                        createdAt = existingProject.createdAt,
                        updatedAt = now,
                    )
                    val totalBytes = storageManager.updateManifest(updatedDomain)
                    projectDao.updateProject(updatedDomain.copy(storageBytes = totalBytes).let {
                        existingProject.copy(
                            status = nextStatus,
                            nodeCount = assets.size,
                            edgeCount = verifiedPairsCount,
                            storageBytes = totalBytes,
                            updatedAt = now,
                        )
                    })
                }
                auditDao.insertEvent(
                    AuditEventEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        eventType = "PANORAMA_STITCHED",
                        details = summaryMsg,
                        timestamp = now,
                    ),
                )
            }

            onProgress(StitchingProgress(StitchingStage.COMPLETED, 100, summaryMsg))
            AppLogger.i(TAG, "Stitching complete: $summaryMsg -> ${panoFile.name} (${solution.canvasWidth}x${solution.canvasHeight})")

            PanoramaResult(
                id = panoId,
                resultId = resultId,
                runId = runId,
                projectId = projectId,
                title = panoEntity.title,
                imageAbsolutePath = panoFile.absolutePath,
                previewAbsolutePath = previewFile.absolutePath,
                width = solution.canvasWidth,
                height = solution.canvasHeight,
                registeredImageCount = solution.placements.size,
                totalImageCount = assets.size,
                meanRmsePx = solution.meanRmsePx,
                sha256 = panoSha,
                createdAt = now,
                placements = solution.placements.map { p ->
                    com.example.core.domain.model.ImagePlacementTransform(
                        imageId = p.imageId,
                        fileName = p.fileName,
                        referenceImageId = solution.referenceImageId,
                        isReference = p.isReference,
                        homography3x3 = p.canvasHomography.toList(),
                        normalizedCorners = p.normalizedCorners,
                        residualErrorPx = p.residualErrorPx,
                    )
                },
            )
        }.onFailure { err ->
            AppLogger.e(TAG, "Stitching run $runId failed", err)
            val now = System.currentTimeMillis()
            val reason = err.message ?: err::class.java.simpleName
            runCatching {
                stitchingDao.upsertRun(
                    StitchingRunEntity(
                        id = runId,
                        projectId = projectId,
                        status = "FAILED",
                        qualityProfile = qualityProfile.name,
                        referenceImageId = null,
                        totalImages = imageAssetDao.countAssetsForProject(projectId),
                        registeredImages = 0,
                        verifiedPairs = 0,
                        rejectedPairs = 0,
                        meanRmsePx = 0.0,
                        message = reason,
                        startedAt = startedAt,
                        completedAt = now,
                    ),
                )
                stitchingDao.upsertJob(
                    ProcessingJobEntity(
                        id = jobId,
                        projectId = projectId,
                        runId = runId,
                        stage = StitchingStage.FAILED.name,
                        progressPercent = 0,
                        status = "FAILED",
                        details = reason,
                        updatedAt = now,
                    ),
                )
            }
            onProgress(StitchingProgress(StitchingStage.FAILED, 0, reason))
        }.also {
            loadedMats.values.forEach { it.release() }
            featureBundles.values.forEach { it.release() }
        }
    }

    private fun writePreviewJpeg(finalBgr: Mat, coverageMask: Mat, previewFile: File) {
        val composited = Mat(finalBgr.rows(), finalBgr.cols(), CvType.CV_8UC3, Scalar(18.0, 18.0, 18.0))
        val resized = Mat()
        try {
            finalBgr.copyTo(composited, coverageMask)
            val maxSide = 720.0
            val factor = min(1.0, maxSide / max(composited.cols(), composited.rows()).toDouble())
            val w = max(1, (composited.cols() * factor).roundToInt())
            val h = max(1, (composited.rows() * factor).roundToInt())
            Imgproc.resize(composited, resized, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            Imgcodecs.imwrite(previewFile.absolutePath, resized)
        } finally {
            composited.release()
            resized.release()
        }
    }

    private fun writeDiagnosticsJson(
        projectId: String,
        runId: String,
        cvInfo: OpenCVRuntimeInfo,
        solution: GlobalRegistrationSolution,
        pairResults: List<PairwiseMatchResult>,
    ) {
        val root = JSONObject().apply {
            put("runId", runId)
            put("opencvVersion", cvInfo.version)
            put("opencvLoader", cvInfo.loaderMode)
            put("referenceImageId", solution.referenceImageId)
            put("canvasWidth", solution.canvasWidth)
            put("canvasHeight", solution.canvasHeight)
            put("meanRmsePx", solution.meanRmsePx)
            put("registeredCount", solution.placements.size)
            put("rejectedImages", JSONObject(solution.rejectedImageIds))
            put("pairs", JSONArray().apply {
                pairResults.forEach { p ->
                    put(JSONObject().apply {
                        put("source", p.sourceFileName)
                        put("target", p.targetFileName)
                        put("rawMatches", p.rawMatches)
                        put("goodMatches", p.goodMatches)
                        put("inliers", p.inliers)
                        put("inlierRatio", p.inlierRatio)
                        put("rmsePx", p.reprojectionRmsePx)
                        put("accepted", p.accepted)
                        put("reason", p.rejectionReason)
                    })
                }
            })
        }
        storageManager.saveDiagnosticsReport(projectId, "run_${runId.take(8)}.json", root.toString(2))
    }

    companion object {
        private const val TAG = "PanoramaStitchingEngine"
    }
}
