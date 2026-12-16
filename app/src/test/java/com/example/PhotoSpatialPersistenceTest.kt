package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.DataStoreSettingsRepository
import com.example.core.data.LocalProjectRepository
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.SpatialOrientationSample
import com.example.core.sensors.SpatialSensorTracker
import com.example.core.storage.ProjectStorageManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoSpatialPersistenceTest {

    private lateinit var context: Context
    private lateinit var database: PhotoSpatialDatabase
    private lateinit var storageManager: ProjectStorageManager
    private lateinit var repository: LocalProjectRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PhotoSpatialDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storageManager = ProjectStorageManager(context)
        repository = LocalProjectRepository(database, storageManager)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `create save reopen update and verify manifest integrity`() = runBlocking {
        val created = repository.createProject(
            name = "Alte Pinakothek Courtyard",
            description = "Freeform mixed orientation capture plan",
            locationName = "Munich",
            author = "Architect",
            license = SharingLicense.CC_BY,
            tags = listOf("architecture", "courtyard"),
        ).getOrThrow()

        assertTrue(created.storageBytes > 0L)
        assertTrue(repository.verifyIntegrity(created.id))

        val projectDir = storageManager.resolveProjectDir(created.id)
        assertTrue(File(projectDir, "manifest.json").exists())
        assertTrue(File(projectDir, "originals").isDirectory)
        assertTrue(File(projectDir, "checksums/manifest.sha256").exists())

        // Reopen from Room
        val reopened = repository.observeProject(created.id).first()
        assertNotNull(reopened)
        assertEquals("Alte Pinakothek Courtyard", reopened?.name)
        assertEquals(listOf("architecture", "courtyard"), reopened?.tags)

        val sessions = repository.observeSessions(created.id).first()
        assertEquals(1, sessions.size)

        // Update properties
        val updated = repository.updateProjectProperties(
            projectId = created.id,
            name = "Alte Pinakothek East Wing",
            description = "Updated notes",
            locationName = "Munich, DE",
            latitude = null,
            longitude = null,
            author = "Architect",
            license = SharingLicense.CC_BY_NC_SA,
            tags = listOf("architecture"),
        ).getOrThrow()

        assertEquals("Alte Pinakothek East Wing", updated.name)
        assertTrue(repository.verifyIntegrity(updated.id))

        // Archive and restore
        repository.setArchived(created.id, true).getOrThrow()
        assertEquals(ProjectStatus.ARCHIVED, repository.observeProject(created.id).first()?.status)

        // Delete removes Room record and storage directory
        repository.deleteProject(created.id).getOrThrow()
        assertNull(repository.observeProject(created.id).first())
        assertEquals(false, projectDir.exists())
    }

    @Test
    fun `record and delete captured original photo updates room counts and manifest`() = runBlocking {
        val created = repository.createProject(
            name = "CameraX Test Courtyard",
            description = "Original JPEG + IMU capture test",
            locationName = "Munich",
            author = "Photographer",
            license = SharingLicense.CC_BY_NC_ND,
            tags = listOf("camerax", "spatial"),
        ).getOrThrow()

        val sessions = repository.observeSessions(created.id).first()
        val sessionId = sessions.first().id

        val photoFile = repository.prepareOriginalPhotoFile(created.id, "frame_001.jpg")
        val bitmap = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
        }
        FileOutputStream(photoFile).use { stream ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream))
        }
        bitmap.recycle()

        val sample = SpatialOrientationSample(
            qw = 0.93f,
            qx = 0.01f,
            qy = 0.36f,
            qz = -0.05f,
            yawDeg = 42.5f,
            pitchDeg = -8.0f,
            rollDeg = 1.5f,
            sensorAvailable = true,
        )

        val asset = repository.recordCapturedPhoto(
            projectId = created.id,
            photoFile = photoFile,
            orientation = sample,
        ).getOrThrow()

        assertEquals(16, asset.width)
        assertEquals(12, asset.height)
        assertTrue(asset.fileSizeBytes > 0L)
        assertEquals(42.5f, asset.orientation.yawDeg, 0.01f)
        assertTrue(File(asset.absolutePath).exists())

        val updatedProject = repository.observeProject(created.id).first()
        assertNotNull(updatedProject)
        assertEquals(1, updatedProject?.nodeCount)
        assertEquals(ProjectStatus.CAPTURED, updatedProject?.status)
        assertTrue(repository.verifyIntegrity(created.id))

        val assets = repository.observeProjectImages(created.id).first()
        assertEquals(1, assets.size)

        // Delete captured photo and verify cleanup
        repository.deleteCapturedPhoto(created.id, asset.id).getOrThrow()
        assertFalse(photoFile.exists())
        assertEquals(0, repository.observeProjectImages(created.id).first().size)
        val afterDeleteProject = repository.observeProject(created.id).first()
        assertEquals(0, afterDeleteProject?.nodeCount)
        assertEquals(ProjectStatus.DRAFT, afterDeleteProject?.status)

        repository.deleteProject(created.id).getOrThrow()
    }

    @Test
    fun `sensor tracker handles missing imu gracefully`() {
        val tracker = SpatialSensorTracker(context)
        tracker.start()
        val sample = tracker.orientation.value
        assertEquals(1f, sample.qw, 0.001f)
        tracker.stop()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `storage manager blocks path traversal`() {
        storageManager.resolveProjectDir("../../etc/passwd")
    }

    @Test
    fun `settings repository persists and restores defaults`() = runBlocking {
        val settingsRepo = DataStoreSettingsRepository(context)
        settingsRepo.setCaptureHintsEnabled(false)
        settingsRepo.setLocationServicesEnabled(true)
        settingsRepo.setQualityProfile(QualityProfile.HIGH_QUALITY)

        val updated = settingsRepo.settings.first()
        assertEquals(false, updated.captureHintsEnabled)
        assertEquals(true, updated.locationServicesEnabled)
        assertEquals(QualityProfile.HIGH_QUALITY, updated.qualityProfile)

        settingsRepo.restoreDefaults()
        val restored = settingsRepo.settings.first()
        assertEquals(true, restored.captureHintsEnabled)
        assertEquals(false, restored.locationServicesEnabled)
        assertEquals(QualityProfile.BALANCED, restored.qualityProfile)
    }
}
