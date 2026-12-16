package com.example

import android.content.Context
import android.media.ExifInterface
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.LocalProjectRepository
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SpatialOrientationSample
import com.example.core.domain.model.StitchingProgress
import com.example.core.storage.ProjectStorageManager
import com.example.core.vision.OpenCVInitializer
import com.example.core.vision.PanoramaStitchingEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Random

/**
 * End-to-end tests executing the real OpenCV native library (ORB, Hamming KNN,
 * Lowe ratio test, RANSAC homography estimation, geometric verification,
 * perspective warping, distance-transform feather blending, and transparent RGBA PNG output).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenCVStitchingEngineTest {

    private lateinit var context: Context
    private lateinit var database: PhotoSpatialDatabase
    private lateinit var storageManager: ProjectStorageManager
    private lateinit var repository: LocalProjectRepository
    private lateinit var engine: PanoramaStitchingEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PhotoSpatialDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storageManager = ProjectStorageManager(context)
        repository = LocalProjectRepository(database, storageManager)
        engine = PanoramaStitchingEngine(database, storageManager)

        val cvInfo = OpenCVInitializer.ensureInitialized()
        assertTrue("OpenCV must initialize natively: ${cvInfo.errorMessage}", cvInfo.initialized)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `TC-001 two overlapping photographs stitch into transparent RGBA panorama with intact originals`() = runBlocking {
        val project = repository.createProject(name = "TC-001 Two Photo Overlap").getOrThrow()
        val scene = createRichArchitecturalScene(1400, 950, seed = 101L)
        try {
            val file1 = repository.prepareOriginalPhotoFile(project.id, "img_left.jpg")
            val file2 = repository.prepareOriginalPhotoFile(project.id, "img_right.jpg")

            capturePerspectiveView(
                scene = scene,
                dstFile = file1,
                centerX = 520.0,
                centerY = 475.0,
                outW = 540,
                outH = 400,
                tiltDeg = 0.0,
                perspectiveSkew = 0.0,
            )
            capturePerspectiveView(
                scene = scene,
                dstFile = file2,
                centerX = 760.0,
                centerY = 490.0,
                outW = 540,
                outH = 400,
                tiltDeg = 6.5,
                perspectiveSkew = 14.0,
            )

            val shaBefore = listOf(file1, file2).associate { it.name to storageManager.sha256File(it) }

            repository.recordCapturedPhoto(project.id, file1, SpatialOrientationSample(yawDeg = -10f)).getOrThrow()
            repository.recordCapturedPhoto(project.id, file2, SpatialOrientationSample(yawDeg = 12f)).getOrThrow()

            val stages = mutableListOf<StitchingProgress>()
            val result = engine.stitchProject(project.id, QualityProfile.BALANCED) { stages.add(it) }.getOrThrow()

            assertEquals(2, result.registeredImageCount)
            assertEquals(2, result.totalImageCount)
            assertTrue("Panorama canvas should be wider than single photo (${result.width})", result.width > 560)
            assertTrue("Reprojection RMSE should be low (was ${result.meanRmsePx})", result.meanRmsePx < 4.5)
            assertTrue("Should report multiple real engine stages", stages.map { it.stage }.distinct().size >= 5)

            // Verify real RGBA transparent PNG output
            val panoMat = Imgcodecs.imread(result.imageAbsolutePath, Imgcodecs.IMREAD_UNCHANGED)
            try {
                assertFalse(panoMat.empty())
                assertEquals(4, panoMat.channels())
                assertEquals(result.width, panoMat.cols())
                assertEquals(result.height, panoMat.rows())

                // Verify transparent alpha pixels exist in unphotographed margin and opaque inside photographed center
                val alpha = Mat()
                Core.extractChannel(panoMat, alpha, 3)
                val nonZero = Core.countNonZero(alpha)
                val totalPixels = panoMat.rows() * panoMat.cols()
                assertTrue("Photographed region must have opaque pixels", nonZero > totalPixels / 4)
                assertTrue("Irregular warp must retain transparent unphotographed areas ($nonZero < $totalPixels)", nonZero < totalPixels)
                alpha.release()
            } finally {
                panoMat.release()
            }

            // TC-007: Originals remain byte-for-byte identical
            shaBefore.forEach { (name, expectedSha) ->
                val f = storageManager.resolveRelativeFile(project.id, "originals/$name")
                assertEquals(expectedSha, storageManager.sha256File(f))
            }
            assertTrue(repository.reconcileAndVerifyOriginals(project.id).getOrThrow().allIntact)
        } finally {
            scene.release()
            repository.deleteProject(project.id)
        }
    }

    @Test
    fun `three mixed portrait and landscape EXIF-rotated photographs stitch accurately`() = runBlocking {
        val project = repository.createProject(name = "Mixed EXIF Portrait Landscape").getOrThrow()
        val scene = createRichArchitecturalScene(1500, 1100, seed = 202L)
        try {
            val f1 = repository.prepareOriginalPhotoFile(project.id, "frame_center_landscape.jpg")
            val f2 = repository.prepareOriginalPhotoFile(project.id, "frame_portrait_exif90.jpg")
            val f3 = repository.prepareOriginalPhotoFile(project.id, "frame_top_right.jpg")

            // Frame 1: Landscape
            capturePerspectiveView(scene, f1, 700.0, 560.0, 560, 420, tiltDeg = 0.0, perspectiveSkew = 0.0)
            // Frame 2: Saved rotated 90CCW on disk with EXIF ROTATE_90 -> upright becomes Portrait 420x560!
            capturePerspectiveViewWithExifRotate90(scene, f2, 520.0, 550.0, uprightW = 420, uprightH = 560, tiltDeg = -4.0)
            // Frame 3: Upper-right landscape overlap
            capturePerspectiveView(scene, f3, 860.0, 430.0, 540, 400, tiltDeg = 5.0, perspectiveSkew = 10.0)

            val a1 = repository.recordCapturedPhoto(project.id, f1, SpatialOrientationSample()).getOrThrow()
            val a2 = repository.recordCapturedPhoto(project.id, f2, SpatialOrientationSample()).getOrThrow()
            val a3 = repository.recordCapturedPhoto(project.id, f3, SpatialOrientationSample()).getOrThrow()

            assertEquals(560, a1.width)
            assertEquals(420, a1.height)
            // EXIF ROTATE_90 swaps disk 560x420 into upright portrait 420x560
            assertEquals(420, a2.width)
            assertEquals(560, a2.height)
            assertEquals(ExifInterface.ORIENTATION_ROTATE_90, a2.exifTagOrientation)
            assertEquals(540, a3.width)

            val result = engine.stitchProject(project.id, QualityProfile.BALANCED) {}.getOrThrow()
            assertEquals(3, result.registeredImageCount)
            assertTrue("Stitched mixed panorama height (${result.height}) should expand vertically", result.height >= 540)
            assertTrue("Mean RMSE must stay tight (was ${result.meanRmsePx})", result.meanRmsePx < 5.0)
        } finally {
            scene.release()
            repository.deleteProject(project.id)
        }
    }

    @Test
    fun `six overlapping freeform views stitch into irregular multi-row panorama`() = runBlocking {
        val project = repository.createProject(name = "Six View Freeform").getOrThrow()
        val scene = createRichArchitecturalScene(1700, 1200, seed = 303L)
        try {
            val specs = listOf(
                ViewSpec("c0.jpg", 850.0, 600.0, 560, 420, 0.0, 0.0),
                ViewSpec("l1.jpg", 620.0, 610.0, 520, 400, -4.0, 8.0),
                ViewSpec("l2.jpg", 420.0, 590.0, 500, 420, 3.0, 10.0),
                ViewSpec("r1.jpg", 1080.0, 595.0, 520, 400, 5.0, 10.0),
                ViewSpec("up1.jpg", 840.0, 410.0, 460, 540, -3.0, 8.0),
                ViewSpec("down1.jpg", 860.0, 790.0, 520, 400, 2.0, 8.0),
            )
            specs.forEach { s ->
                val f = repository.prepareOriginalPhotoFile(project.id, s.name)
                capturePerspectiveView(scene, f, s.cx, s.cy, s.w, s.h, s.tiltDeg, s.skewPx)
                repository.recordCapturedPhoto(project.id, f, SpatialOrientationSample()).getOrThrow()
            }

            val result = engine.stitchProject(project.id, QualityProfile.ECONOMY) {}.getOrThrow()
            assertEquals(6, result.registeredImageCount)
            assertTrue("Six-view canvas should cover wide area (${result.width}x${result.height})", result.width > 800 && result.height > 550)
            assertTrue(File(result.imageAbsolutePath).exists())
            assertTrue(File(result.previewAbsolutePath).exists())
        } finally {
            scene.release()
            repository.deleteProject(project.id)
        }
    }

    @Test
    fun `TC-002 twelve mixed portrait and landscape freeform photographs stitch and preserve originals`() = runBlocking {
        val project = repository.createProject(name = "TC-002 Twelve View Freeform").getOrThrow()
        val scene = createRichArchitecturalScene(2200, 1500, seed = 404L)
        try {
            // Central + 3 left + 2 top + 4 right + 2 bottom, mixing portrait and landscape
            val specs = listOf(
                ViewSpec("00_center.jpg", 1050.0, 750.0, 560, 420, 0.0, 0.0),
                ViewSpec("01_left_1.jpg", 840.0, 745.0, 440, 540, -3.0, 6.0),
                ViewSpec("02_left_2.jpg", 640.0, 760.0, 520, 400, 2.5, 8.0),
                ViewSpec("03_left_3.jpg", 450.0, 735.0, 440, 540, -4.0, 8.0),
                ViewSpec("04_top_1.jpg", 1030.0, 550.0, 520, 420, 3.0, 8.0),
                ViewSpec("05_top_2.jpg", 1070.0, 380.0, 440, 520, -2.0, 7.0),
                ViewSpec("06_right_1.jpg", 1260.0, 755.0, 520, 400, 4.0, 7.0),
                ViewSpec("07_right_2.jpg", 1450.0, 740.0, 440, 540, -3.5, 8.0),
                ViewSpec("08_right_3.jpg", 1640.0, 765.0, 520, 400, 3.0, 8.0),
                ViewSpec("09_right_4.jpg", 1820.0, 750.0, 440, 520, -2.5, 7.0),
                ViewSpec("10_bottom_1.jpg", 1040.0, 960.0, 540, 420, 2.0, 6.0),
                ViewSpec("11_bottom_2.jpg", 1220.0, 950.0, 460, 520, -3.0, 6.0),
            )

            val shaBefore = LinkedHashMap<String, String>()
            specs.forEach { s ->
                val f = repository.prepareOriginalPhotoFile(project.id, s.name)
                capturePerspectiveView(scene, f, s.cx, s.cy, s.w, s.h, s.tiltDeg, s.skewPx)
                shaBefore[s.name] = storageManager.sha256File(f)
                repository.recordCapturedPhoto(project.id, f, SpatialOrientationSample()).getOrThrow()
            }

            val result = engine.stitchProject(project.id, QualityProfile.BALANCED) {}.getOrThrow()
            assertEquals(12, result.totalImageCount)
            assertTrue("Expected at least 10/12 registered frames, got ${result.registeredImageCount}", result.registeredImageCount >= 10)
            assertTrue("Panorama width should span across left-to-right chain (${result.width})", result.width > 1200)

            val savedPano = repository.observeActivePanorama(project.id).first()
            assertEquals(result.id, savedPano?.id)
            assertEquals(result.registeredImageCount, savedPano?.placements?.size)

            // TC-007: Verify all 12 originals untouched
            shaBefore.forEach { (name, expectedSha) ->
                val f = storageManager.resolveRelativeFile(project.id, "originals/$name")
                assertEquals(expectedSha, storageManager.sha256File(f))
            }
        } finally {
            scene.release()
            repository.deleteProject(project.id)
        }
    }

    @Test
    fun `unreliable non-overlapping photographs are rejected cleanly with diagnostics`() = runBlocking {
        val project = repository.createProject(name = "Unrelated Pair Test").getOrThrow()
        val sceneA = createRichArchitecturalScene(900, 700, seed = 777L)
        val sceneB = createRichArchitecturalScene(900, 700, seed = 999L)
        try {
            val f1 = repository.prepareOriginalPhotoFile(project.id, "scene_a.jpg")
            val f2 = repository.prepareOriginalPhotoFile(project.id, "scene_b.jpg")
            capturePerspectiveView(sceneA, f1, 450.0, 350.0, 540, 400, 0.0, 0.0)
            capturePerspectiveView(sceneB, f2, 450.0, 350.0, 540, 400, 0.0, 0.0)

            repository.recordCapturedPhoto(project.id, f1, SpatialOrientationSample()).getOrThrow()
            repository.recordCapturedPhoto(project.id, f2, SpatialOrientationSample()).getOrThrow()

            val result = engine.stitchProject(project.id, QualityProfile.ECONOMY) {}
            assertTrue("Non-overlapping pair must fail cleanly rather than fabricating a panorama", result.isFailure)

            val latestRun = repository.observeLatestStitchingRun(project.id).first()
            assertEquals("FAILED", latestRun?.status)
            val regs = repository.observeRegistrationsForRun(latestRun!!.runId).first()
            assertEquals(1, regs.size)
            assertFalse(regs.first().accepted)
            assertTrue(regs.first().rejectionReason.isNotBlank())
        } finally {
            sceneA.release()
            sceneB.release()
            repository.deleteProject(project.id)
        }
    }

    private data class ViewSpec(
        val name: String,
        val cx: Double,
        val cy: Double,
        val w: Int,
        val h: Int,
        val tiltDeg: Double,
        val skewPx: Double,
    )

    private fun createRichArchitecturalScene(width: Int, height: Int, seed: Long): Mat {
        val img = Mat(height, width, CvType.CV_8UC3, Scalar(24.0, 34.0, 30.0))
        val rng = Random(seed)

        // Multi-scale gradient & architectural stone/mullion lines
        for (y in 0 until height step 36) {
            val lum = 35.0 + (y % 144) * 0.4
            Imgproc.line(img, Point(0.0, y.toDouble()), Point(width.toDouble(), y.toDouble()), Scalar(lum, lum + 18.0, lum + 8.0), 2)
        }
        for (x in 0 until width step 44) {
            val lum = 40.0 + (x % 176) * 0.45
            Imgproc.line(img, Point(x.toDouble(), 0.0), Point(x.toDouble(), height.toDouble()), Scalar(lum + 10.0, lum + 25.0, lum), 2)
        }

        // Dense asymmetric unique local landmarks (arches, rotated polygons, high-contrast corners, unique text)
        for (i in 0 until 260) {
            val x = 30.0 + rng.nextDouble() * (width - 60.0)
            val y = 30.0 + rng.nextDouble() * (height - 60.0)
            val r = 10.0 + rng.nextDouble() * 34.0
            val b = 40.0 + rng.nextInt(200)
            val g = 60.0 + rng.nextInt(190)
            val red = 30.0 + rng.nextInt(210)
            val color = Scalar(b, g, red)
            when (i % 4) {
                0 -> Imgproc.rectangle(img, Point(x - r, y - r * 0.6), Point(x + r, y + r * 0.6), color, 2 + (i % 3))
                1 -> Imgproc.circle(img, Point(x, y), r.toInt(), color, 2)
                2 -> {
                    Imgproc.line(img, Point(x - r, y - r * 0.5), Point(x + r, y + r * 0.8), color, 3)
                    Imgproc.line(img, Point(x + r * 0.7, y - r), Point(x - r * 0.6, y + r), Scalar(235.0, 240.0, 210.0), 2)
                }
                else -> Imgproc.putText(
                    img,
                    "P$i",
                    Point(x - 10.0, y + 5.0),
                    Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.55 + rng.nextDouble() * 0.4,
                    color,
                    2,
                )
            }
        }
        return img
    }

    private fun capturePerspectiveView(
        scene: Mat,
        dstFile: File,
        centerX: Double,
        centerY: Double,
        outW: Int,
        outH: Int,
        tiltDeg: Double,
        perspectiveSkew: Double,
    ) {
        val hw = outW * 0.5
        val hh = outH * 0.5
        val rad = Math.toRadians(tiltDeg)
        val cos = kotlin.math.cos(rad)
        val sin = kotlin.math.sin(rad)

        fun rot(dx: Double, dy: Double): Point = Point(
            centerX + dx * cos - dy * sin,
            centerY + dx * sin + dy * cos,
        )

        val srcQuad = MatOfPoint2f(
            rot(-hw, -hh),
            rot(hw + perspectiveSkew * 0.5, -hh + perspectiveSkew),
            rot(hw - perspectiveSkew * 0.4, hh - perspectiveSkew * 0.6),
            rot(-hw, hh),
        )
        val dstQuad = MatOfPoint2f(
            Point(0.0, 0.0),
            Point(outW.toDouble(), 0.0),
            Point(outW.toDouble(), outH.toDouble()),
            Point(0.0, outH.toDouble()),
        )
        val hMat = Imgproc.getPerspectiveTransform(srcQuad, dstQuad)
        val view = Mat()
        try {
            Imgproc.warpPerspective(scene, view, hMat, Size(outW.toDouble(), outH.toDouble()))
            assertTrue(Imgcodecs.imwrite(dstFile.absolutePath, view))
        } finally {
            srcQuad.release()
            dstQuad.release()
            hMat.release()
            view.release()
        }
    }

    private fun capturePerspectiveViewWithExifRotate90(
        scene: Mat,
        dstFile: File,
        centerX: Double,
        centerY: Double,
        uprightW: Int,
        uprightH: Int,
        tiltDeg: Double,
    ) {
        val uprightTmp = File.createTempFile("upright_", ".jpg")
        try {
            capturePerspectiveView(scene, uprightTmp, centerX, centerY, uprightW, uprightH, tiltDeg, 6.0)
            val uprightMat = Imgcodecs.imread(uprightTmp.absolutePath)
            val sensorRaw = Mat()
            try {
                // Simulate camera sensor storing landscape buffer + EXIF ROTATE_90
                Core.rotate(uprightMat, sensorRaw, Core.ROTATE_90_COUNTERCLOCKWISE)
                assertTrue(Imgcodecs.imwrite(dstFile.absolutePath, sensorRaw))
            } finally {
                uprightMat.release()
                sensorRaw.release()
            }
            val exif = ExifInterface(dstFile.absolutePath)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            exif.saveAttributes()
        } finally {
            uprightTmp.delete()
        }
    }
}
