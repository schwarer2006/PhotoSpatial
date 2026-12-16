package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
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

        val reopened = repository.observeProject(created.id).first()
        assertNotNull(reopened)
        assertEquals("Alte Pinakothek Courtyard", reopened?.name)
        assertEquals(listOf("architecture", "courtyard"), reopened?.tags)

        val sessions = repository.observeSessions(created.id).first()
        assertEquals(1, sessions.size)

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

        repository.setArchived(created.id, true).getOrThrow()
        assertEquals(ProjectStatus.ARCHIVED, repository.observeProject(created.id).first()?.status)

        repository.deleteProject(created.id).getOrThrow()
        assertNull(repository.observeProject(created.id).first())
        assertEquals(false, projectDir.exists())
    }

    @Test
    fun `duplicate project preserves original images and sha256 checksums`(): Unit = runBlocking {
        val created = repository.createProject(name = "Original Project").getOrThrow()
        val photoFile = repository.prepareOriginalPhotoFile(created.id, "orig_01.jpg")
        writeTinyJpeg(photoFile, Color.BLUE)
        val asset = repository.recordCapturedPhoto(
            created.id,
            photoFile,
            SpatialOrientationSample(sensorTimestampNs = 987654321L),
        ).getOrThrow()

        val copied = repository.duplicateProject(created.id).getOrThrow()
        assertEquals(1, copied.nodeCount)
        assertEquals(ProjectStatus.CAPTURED, copied.status)

        val copiedAssets = repository.observeProjectImages(copied.id).first()
        assertEquals(1, copiedAssets.size)
        assertEquals(asset.sha256, copiedAssets.first().sha256)
        assertTrue(File(copiedAssets.first().absolutePath).exists())
        assertEquals(987654321L, asset.orientation.sensorTimestampNs)

        repository.deleteProject(created.id).getOrThrow()
        repository.deleteProject(copied.id).getOrThrow()
    }

    @Test
    fun `storage reconciliation recovers orphaned originals and detects tampering`(): Unit = runBlocking {
        val created = repository.createProject(name = "Recovery Test").getOrThrow()
        val trackedFile = repository.prepareOriginalPhotoFile(created.id, "tracked.jpg")
        writeTinyJpeg(trackedFile, Color.RED)
        repository.recordCapturedPhoto(created.id, trackedFile, SpatialOrientationSample()).getOrThrow()

        // Drop an untracked image directly into originals/
        val orphanFile = repository.prepareOriginalPhotoFile(created.id, "orphan_recovered.jpg")
        writeTinyJpeg(orphanFile, Color.YELLOW)

        val report = repository.reconcileAndVerifyOriginals(created.id).getOrThrow()
        assertTrue(report.allIntact)
        assertEquals(1, report.recoveredOrphans)
        assertEquals(2, repository.observeProjectImages(created.id).first().size)

        // Mutate tracked file on disk -> integrity check catches mismatch
        writeTinyJpeg(trackedFile, Color.BLACK)
        val tamperedReport = repository.reconcileAndVerifyOriginals(created.id).getOrThrow()
        assertFalse(tamperedReport.allIntact)
        assertTrue("tracked.jpg" in tamperedReport.checksumMismatches)

        repository.deleteProject(created.id).getOrThrow()
    }

    @Test
    fun `room v2 to v3 migration preserves existing projects and creates all 13 new tables`() = runBlocking {
        val dbName = "migration_v2_to_v3_test.db"
        context.deleteDatabase(dbName)

        // Build real SQLite schema v2 database directly via FrameworkSQLiteOpenHelperFactory
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE `projects` (
                            `id` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL,
                            `location_name` TEXT NOT NULL, `latitude` REAL, `longitude` REAL,
                            `author` TEXT NOT NULL, `license_key` TEXT NOT NULL, `tags_csv` TEXT NOT NULL,
                            `status` TEXT NOT NULL, `node_count` INTEGER NOT NULL, `edge_count` INTEGER NOT NULL,
                            `session_count` INTEGER NOT NULL, `storage_bytes` INTEGER NOT NULL,
                            `schema_version` INTEGER NOT NULL, `app_version` TEXT NOT NULL,
                            `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("CREATE INDEX `index_projects_updated_at` ON `projects` (`updated_at`)")
                    db.execSQL("CREATE INDEX `index_projects_status` ON `projects` (`status`)")
                    db.execSQL("CREATE INDEX `index_projects_name` ON `projects` (`name`)")

                    db.execSQL(
                        """
                        CREATE TABLE `capture_sessions` (
                            `id` TEXT NOT NULL, `project_id` TEXT NOT NULL, `session_index` INTEGER NOT NULL,
                            `label` TEXT NOT NULL, `notes` TEXT NOT NULL, `created_at` INTEGER NOT NULL,
                            PRIMARY KEY(`id`),
                            FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("CREATE INDEX `index_capture_sessions_project_id` ON `capture_sessions` (`project_id`)")
                    db.execSQL("CREATE INDEX `index_capture_sessions_created_at` ON `capture_sessions` (`created_at`)")

                    db.execSQL(
                        """
                        CREATE TABLE `audit_events` (
                            `id` TEXT NOT NULL, `project_id` TEXT NOT NULL, `event_type` TEXT NOT NULL,
                            `details` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`),
                            FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("CREATE INDEX `index_audit_events_project_id` ON `audit_events` (`project_id`)")
                    db.execSQL("CREATE INDEX `index_audit_events_timestamp` ON `audit_events` (`timestamp`)")

                    PhotoSpatialDatabase.MIGRATION_1_2.migrate(db)

                    // Seed existing v2 project, session, and original photo
                    db.execSQL(
                        """
                        INSERT INTO projects VALUES (
                            '11111111-1111-1111-1111-111111111111', 'Legacy v2 Courtyard', 'Preserved description',
                            'Munich', NULL, NULL, 'Tester', 'cc_by', 'heritage', 'CAPTURED',
                            1, 0, 1, 2048, 2, '0.0.2', 1000, 2000
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        INSERT INTO capture_sessions VALUES (
                            '22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111',
                            1, 'Session 1', 'Initial', 1000
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        INSERT INTO image_assets VALUES (
                            '33333333-3333-3333-3333-333333333333',
                            '11111111-1111-1111-1111-111111111111',
                            '22222222-2222-2222-2222-222222222222',
                            'legacy_01.jpg', 'originals/legacy_01.jpg',
                            1920, 1080, 0, 102400,
                            1.0, 0.0, 0.0, 0.0, 15.0, 1.0, 0.0, 1, 1500
                        )
                        """.trimIndent(),
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v2Helper = FrameworkSQLiteOpenHelperFactory().create(config)
        v2Helper.writableDatabase.close()
        v2Helper.close()

        // Open with Room v3 + MIGRATION_2_3 (Room verifies exact schema match on open!)
        val migratedDb = Room.databaseBuilder(context, PhotoSpatialDatabase::class.java, dbName)
            .addMigrations(PhotoSpatialDatabase.MIGRATION_1_2, PhotoSpatialDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val preservedProject = migratedDb.projectDao().getProjectById("11111111-1111-1111-1111-111111111111")
            assertNotNull(preservedProject)
            assertEquals("Legacy v2 Courtyard", preservedProject?.name)

            val preservedAsset = migratedDb.imageAssetDao().getAssetById("33333333-3333-3333-3333-333333333333")
            assertNotNull(preservedAsset)
            assertEquals("legacy_01.jpg", preservedAsset?.fileName)
            assertEquals(1, preservedAsset?.exifTagOrientation)
            assertEquals("", preservedAsset?.sha256)

            // Verify all 13 new tables exist cleanly
            val expectedTables = listOf(
                "image_registrations", "image_transformations", "stitching_runs", "stitching_results",
                "panoramas", "processing_jobs", "spatial_nodes", "camera_poses", "navigation_edges",
                "hotspots", "hotspot_contents", "hotspot_anchors", "media_assets",
            )
            val sqlite = migratedDb.openHelper.readableDatabase
            expectedTables.forEach { tbl ->
                val cursor = sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'")
                assertTrue("Expected migrated table $tbl to exist", cursor.moveToFirst())
                cursor.close()
            }
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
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

    private fun writeTinyJpeg(file: File, color: Int) {
        val bitmap = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        FileOutputStream(file).use { stream ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream))
        }
        bitmap.recycle()
    }
}
