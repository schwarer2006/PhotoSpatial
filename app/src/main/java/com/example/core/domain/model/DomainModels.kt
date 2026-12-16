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
)

