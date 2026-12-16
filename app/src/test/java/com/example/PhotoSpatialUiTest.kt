package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.domain.model.SpatialOrientationSample
import com.example.core.vision.OpenCVInitializer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoSpatialUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `navigate home new project detail processing capture library and settings`() {
        composeRule.waitForIdle()

        // Home screen displays primary New Project card
        composeRule.onNodeWithTag("home_new_project_card").assertIsDisplayed()

        // Navigate to New Project screen
        composeRule.onNodeWithTag("home_new_project_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("new_project_name_input").performTextInput("Test Spatial Hall")
        composeRule.onNodeWithTag("new_project_location_input").performTextInput("Berlin")
        composeRule.onNodeWithTag("new_project_create_button").performScrollTo().performClick()

        // Wait for async Room + storage creation and navigation to Project Detail
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("project_detail_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Verify Create Panorama + Diagnostics card exist on Project Detail
        composeRule.onNodeWithTag("project_detail_create_panorama_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("project_detail_diagnostics_card").performScrollTo().assertIsDisplayed()

        // Navigate to ProcessingScreen -> verify OpenCV status & integrity indicators
        composeRule.onNodeWithTag("project_detail_create_panorama_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("processing_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("processing_opencv_status").assertIsDisplayed()
        composeRule.onNodeWithTag("processing_start_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("processing_diagnostics_card").performScrollTo().assertIsDisplayed()

        // Navigate from Processing into CameraX Spatial Capture screen
        composeRule.onNodeWithTag("processing_add_photos_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("capture_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("capture_grant_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_shutter_button").assertIsDisplayed()

        // Finish capture routes into ProcessingScreen per PS-CR-001 A5
        composeRule.onNodeWithTag("capture_finish_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("processing_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Navigate back to Project Detail -> Home -> Library -> Settings
        composeRule.onNodeWithTag("processing_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("project_detail_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("project_detail_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_library").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_search_input").assertIsDisplayed()
        composeRule.onNodeWithText("Test Spatial Hall").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_capture_hints_switch").assertIsDisplayed()
    }

    @Test
    fun `processing screen stitches real photos and opens interactive panorama viewer`() {
        val app = ApplicationProvider.getApplicationContext<PhotoSpatialApplication>()
        assertTrue(OpenCVInitializer.ensureInitialized().initialized)
        val repository = app.container.projectRepository

        val projectId = runBlocking {
            val project = repository.createProject(name = "UI Viewer Stitch Hall", locationName = "Munich").getOrThrow()
            val scene = Mat(700, 1000, CvType.CV_8UC3, Scalar(22.0, 34.0, 28.0))
            for (y in 0 until 700 step 36) {
                Imgproc.line(scene, Point(0.0, y.toDouble()), Point(1000.0, y.toDouble()), Scalar(55.0, 72.0, 62.0), 2)
            }
            for (x in 0 until 1000 step 44) {
                Imgproc.line(scene, Point(x.toDouble(), 0.0), Point(x.toDouble(), 700.0), Scalar(62.0, 80.0, 58.0), 2)
            }
            val rng = Random(88L)
            for (i in 0 until 220) {
                val x = 20.0 + rng.nextDouble() * 960.0
                val y = 20.0 + rng.nextDouble() * 660.0
                val c = Scalar(40.0 + rng.nextInt(200), 60.0 + rng.nextInt(180), 50.0 + rng.nextInt(190))
                when (i % 3) {
                    0 -> Imgproc.rectangle(scene, Point(x - 16, y - 12), Point(x + 16, y + 12), c, 2)
                    1 -> Imgproc.circle(scene, Point(x, y), 14, c, 2)
                    else -> Imgproc.putText(scene, "U$i", Point(x, y), Imgproc.FONT_HERSHEY_SIMPLEX, 0.55, c, 2)
                }
            }
            val left = Mat(scene, org.opencv.core.Rect(80, 140, 480, 360))
            val right = Mat(scene, org.opencv.core.Rect(280, 150, 480, 360))
            val f1 = repository.prepareOriginalPhotoFile(project.id, "ui_left.jpg")
            val f2 = repository.prepareOriginalPhotoFile(project.id, "ui_right.jpg")
            assertTrue(Imgcodecs.imwrite(f1.absolutePath, left))
            assertTrue(Imgcodecs.imwrite(f2.absolutePath, right))
            left.release()
            right.release()
            scene.release()

            repository.recordCapturedPhoto(project.id, f1, SpatialOrientationSample()).getOrThrow()
            repository.recordCapturedPhoto(project.id, f2, SpatialOrientationSample()).getOrThrow()
            project.id
        }

        try {
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_library").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("library_project_$projectId").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("library_project_$projectId").performScrollTo().performClick()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("project_detail_create_panorama_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("project_detail_create_panorama_button").performScrollTo()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("project_detail_create_panorama_button").performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag("processing_back_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag("processing_start_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("processing_start_button").performScrollTo().performClick()

            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag("processing_open_viewer_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("processing_open_viewer_button").performScrollTo().performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag("viewer_canvas").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("viewer_canvas").assertIsDisplayed()
            composeRule.onNodeWithTag("viewer_fit_button").assertIsDisplayed().performClick()
            composeRule.onNodeWithTag("viewer_reset_button").assertIsDisplayed().performClick()
            composeRule.onNodeWithTag("viewer_boundaries_button").assertIsDisplayed().performClick()
            composeRule.onNodeWithTag("viewer_originals_button").assertIsDisplayed().performClick()
            composeRule.onNodeWithTag("viewer_fullscreen_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("viewer_exit_fullscreen_button").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("viewer_back_button").assertIsDisplayed().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("processing_back_button").fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            runBlocking { repository.deleteProject(projectId) }
        }
    }
}
