package com.example.core.storage

import android.content.Context
import com.example.core.common.AppLogger
import com.example.core.domain.model.SpatialProject
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Manages the portable, versioned on-device directory structure for each SpatialProject.
 * Uses canonical path verification to block path traversal and streaming SHA-256 verification.
 */
class ProjectStorageManager(private val appContext: Context) {

    private val projectsRoot: File
        get() = File(appContext.filesDir, "projects").apply { mkdirs() }

    private val requiredSubdirectories = listOf(
        "metadata",
        "originals",
        "previews",
        "thumbnails",
        "features",
        "reconstruction",
        "camera-poses",
        "navigation",
        "panoramas",
        "tiles",
        "hotspots",
        "annotations",
        "media/images",
        "media/audio",
        "media/video",
        "media/documents",
        "diagnostics",
        "checksums",
    )

    fun resolveProjectDir(projectId: String): File {
        require(UUID_REGEX.matches(projectId)) {
            "Invalid project UUID format: $projectId"
        }
        val rootCanonical = projectsRoot.canonicalFile
        val target = File(rootCanonical, projectId).canonicalFile
        require(target.parentFile == rootCanonical) {
            "Path traversal blocked for projectId=$projectId"
        }
        return target
    }

    fun initializeProjectStructure(project: SpatialProject): Long {
        val projectDir = resolveProjectDir(project.id)
        projectDir.mkdirs()
        requiredSubdirectories.forEach { rel ->
            File(projectDir, rel).mkdirs()
        }
        writeManifest(projectDir, project)
        val totalBytes = calculateDirectorySize(projectDir)
        AppLogger.i(TAG, "Initialized project storage at ${projectDir.name} (${totalBytes}B)")
        return totalBytes
    }

    fun updateManifest(project: SpatialProject): Long {
        val projectDir = resolveProjectDir(project.id)
        if (!projectDir.exists()) {
            return initializeProjectStructure(project)
        }
        writeManifest(projectDir, project)
        return calculateDirectorySize(projectDir)
    }

    fun verifyProjectIntegrity(projectId: String): Boolean {
        val projectDir = resolveProjectDir(projectId)
        val manifest = File(projectDir, "manifest.json")
        val checksumFile = File(projectDir, "checksums/manifest.sha256")
        if (!manifest.exists() || !checksumFile.exists()) return false
        val expected = checksumFile.readText().trim()
        val actual = sha256Hex(manifest.readBytes())
        return expected == actual
    }

    fun createOriginalPhotoFile(projectId: String, fileName: String): File =
        createScopedFile(projectId, "originals", fileName)

    fun createPanoramaFile(projectId: String, fileName: String): File =
        createScopedFile(projectId, "panoramas", fileName)

    fun createPreviewFile(projectId: String, fileName: String): File =
        createScopedFile(projectId, "previews", fileName)

    fun saveDiagnosticsReport(projectId: String, fileName: String, content: String): File {
        val file = createScopedFile(projectId, "diagnostics", fileName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    private fun createScopedFile(projectId: String, subdir: String, fileName: String): File {
        val projectDir = resolveProjectDir(projectId)
        val targetDir = File(projectDir, subdir).apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val target = File(targetDir, safeName).canonicalFile
        require(target.parentFile == targetDir.canonicalFile) {
            "Path traversal blocked for fileName=$fileName"
        }
        return target
    }

    fun listOriginalFiles(projectId: String): List<File> {
        val originalsDir = File(resolveProjectDir(projectId), "originals")
        if (!originalsDir.exists() || !originalsDir.isDirectory) return emptyList()
        return originalsDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    fun resolveRelativeFile(projectId: String, relativePath: String): File {
        val projectDir = resolveProjectDir(projectId).canonicalFile
        val target = File(projectDir, relativePath).canonicalFile
        require(target.path.startsWith(projectDir.path + File.separator)) {
            "Path traversal blocked for relativePath=$relativePath"
        }
        return target
    }

    fun copyOriginalFiles(sourceProjectId: String, targetProjectId: String): Map<String, File> {
        val sourceOriginals = File(resolveProjectDir(sourceProjectId), "originals")
        val targetOriginals = File(resolveProjectDir(targetProjectId), "originals").apply { mkdirs() }
        val copied = mutableMapOf<String, File>()
        sourceOriginals.listFiles()?.filter { it.isFile }?.forEach { src ->
            val dst = File(targetOriginals, src.name).canonicalFile
            require(dst.parentFile == targetOriginals.canonicalFile) {
                "Path traversal blocked while duplicating ${src.name}"
            }
            src.copyTo(dst, overwrite = true)
            copied["originals/${src.name}"] = dst
        }
        return copied
    }

    fun deleteProjectStorage(projectId: String) {
        val projectDir = resolveProjectDir(projectId)
        if (projectDir.exists()) {
            projectDir.deleteRecursively()
            AppLogger.i(TAG, "Deleted project storage for $projectId")
        }
    }

    fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun writeManifest(projectDir: File, project: SpatialProject) {
        val json = JSONObject().apply {
            put("formatVersion", "1.0.0")
            put("schemaVersion", project.schemaVersion)
            put("appVersion", project.appVersion)
            put("projectId", project.id)
            put("name", project.name)
            put("description", project.description)
            put("locationName", project.locationName)
            put("latitude", project.latitude ?: JSONObject.NULL)
            put("longitude", project.longitude ?: JSONObject.NULL)
            put("author", project.author)
            put("license", project.license.key)
            put("tags", JSONArray(project.tags))
            put("status", project.status.name)
            put("nodeCount", project.nodeCount)
            put("edgeCount", project.edgeCount)
            put("sessionCount", project.sessionCount)
            put("createdAt", project.createdAt)
            put("updatedAt", project.updatedAt)
        }
        val manifestFile = File(projectDir, "manifest.json")
        val bytes = json.toString(2).toByteArray(Charsets.UTF_8)
        manifestFile.writeBytes(bytes)

        val checksumsDir = File(projectDir, "checksums").apply { mkdirs() }
        File(checksumsDir, "manifest.sha256").writeText(sha256Hex(bytes))
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "ProjectStorageManager"
        private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    }
}
