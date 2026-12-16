package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.DataStoreSettingsRepository
import com.example.core.data.LocalProjectRepository
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SharingLicense
import com.example.core.storage.ProjectStorageManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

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
