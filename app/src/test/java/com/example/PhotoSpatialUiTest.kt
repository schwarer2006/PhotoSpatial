package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoSpatialUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `navigate home new project camerax capture library and settings`() {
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

        composeRule.onNodeWithTag("project_detail_save_button").performScrollTo().assertIsDisplayed()

        // Navigate into CameraX Spatial Capture screen and verify runtime permission flow renders
        composeRule.onNodeWithTag("project_detail_capture_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("capture_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("capture_grant_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_shutter_button").assertIsDisplayed()

        // Navigate back from Capture -> Project Detail -> Home -> Library -> Settings
        composeRule.onNodeWithTag("capture_back_button").performClick()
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
}
