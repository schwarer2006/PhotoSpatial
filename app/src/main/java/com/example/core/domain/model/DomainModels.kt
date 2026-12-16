package com.example.core.domain.model

enum class ProjectStatus {
    DRAFT,
    CAPTURED,
    PROCESSING,
    READY,
    ARCHIVED,
}

enum class QualityProfile {
    ECONOMY,
    BALANCED,
    HIGH_QUALITY,
}

enum class AppThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AppLanguage {
    SYSTEM,
    ENGLISH,
    GERMAN,
}

enum class SharingLicense(val key: String) {
    CC_BY_NC_ND("cc_by_nc_nd"),
    CC_BY_NC_SA("cc_by_nc_sa"),
    CC_BY("cc_by"),
    ALL_RIGHTS_RESERVED("all_rights_reserved"),
    ;

    companion object {
        fun fromKey(key: String): SharingLicense =
            entries.firstOrNull { it.key == key } ?: CC_BY_NC_ND
    }
}

data class SpatialProject(
    val id: String,
    val name: String,
    val description: String,
    val locationName: String,
    val latitude: Double?,
    val longitude: Double?,
    val author: String,
    val license: SharingLicense,
    val tags: List<String>,
    val status: ProjectStatus,
    val nodeCount: Int,
    val edgeCount: Int,
    val sessionCount: Int,
    val storageBytes: Long,
    val schemaVersion: Int,
    val appVersion: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class CaptureSession(
    val id: String,
    val projectId: String,
    val sessionIndex: Int,
    val label: String,
    val notes: String,
    val createdAt: Long,
)

data class UserSettings(
    val captureHintsEnabled: Boolean = true,
    val autosaveOriginalPhotos: Boolean = true,
    val locationServicesEnabled: Boolean = false,
    val gyroscopeEnabled: Boolean = true,
    val sharingLicense: SharingLicense = SharingLicense.CC_BY_NC_ND,
    val qualityProfile: QualityProfile = QualityProfile.BALANCED,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
)

data class SpatialOrientationSample(
    val qw: Float = 1f,
    val qx: Float = 0f,
    val qy: Float = 0f,
    val qz: Float = 0f,
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val sensorAvailable: Boolean = false,
    val sensorTimestampNs: Long = 0L,
    val wallClockMs: Long = 0L,
    val displayRotationDeg: Int = 0,
)

data class CapturedImageAsset(
    val id: String,
    val projectId: String,
    val sessionId: String,
    val fileName: String,
    val absolutePath: String,
    val width: Int,
    val height: Int,
    val orientationDegrees: Int,
    val fileSizeBytes: Long,
    val orientation: SpatialOrientationSample,
    val capturedAt: Long,
    val sha256: String = "",
    val exifTagOrientation: Int = 1,
    val focalLengthMm: Float? = null,
)

enum class StitchingStage(val percent: Int) {
    IDLE(0),
    INITIALIZING_OPENCV(5),
    NORMALIZING_EXIF(15),
    DETECTING_FEATURES(35),
    MATCHING_PAIRS(55),
    ESTIMATING_GEOMETRY(70),
    WARPING_AND_BLENDING(88),
    SAVING_OUTPUT(96),
    COMPLETED(100),
    FAILED(0),
}

data class StitchingProgress(
    val stage: StitchingStage = StitchingStage.IDLE,
    val percent: Int = 0,
    val detail: String = "",
)

data class NormalizedPoint(
    val x: Double,
    val y: Double,
)

data class PairwiseRegistrationDiagnostic(
    val id: String,
    val sourceImageId: String,
    val targetImageId: String,
    val sourceFileName: String,
    val targetFileName: String,
    val rawMatches: Int,
    val goodMatches: Int,
    val inliers: Int,
    val inlierRatio: Float,
    val reprojectionRmsePx: Double,
    val accepted: Boolean,
    val rejectionReason: String,
    val homography3x3: List<Double>,
)

data class ImagePlacementTransform(
    val imageId: String,
    val fileName: String,
    val referenceImageId: String,
    val isReference: Boolean,
    val homography3x3: List<Double>,
    val normalizedCorners: List<NormalizedPoint>,
    val residualErrorPx: Double,
)

data class PanoramaResult(
    val id: String,
    val resultId: String,
    val runId: String,
    val projectId: String,
    val title: String,
    val imageAbsolutePath: String,
    val previewAbsolutePath: String,
    val width: Int,
    val height: Int,
    val registeredImageCount: Int,
    val totalImageCount: Int,
    val meanRmsePx: Double,
    val sha256: String,
    val createdAt: Long,
    val placements: List<ImagePlacementTransform>,
)

data class StitchingRunSummary(
    val runId: String,
    val projectId: String,
    val status: String,
    val qualityProfile: QualityProfile,
    val referenceImageId: String?,
    val totalImages: Int,
    val registeredImages: Int,
    val verifiedPairs: Int,
    val rejectedPairs: Int,
    val meanRmsePx: Double,
    val message: String,
    val startedAt: Long,
    val completedAt: Long?,
)

data class OriginalIntegrityReport(
    val totalChecked: Int,
    val verifiedCount: Int,
    val missingFiles: List<String>,
    val checksumMismatches: List<String>,
    val recoveredOrphans: Int,
) {
    val allIntact: Boolean
        get() = missingFiles.isEmpty() && checksumMismatches.isEmpty()
}
