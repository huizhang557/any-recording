package com.example.any_recording

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.any_recording.data.BrowserSettings
import com.example.any_recording.ui.home.SettingsScreen
import com.example.any_recording.ui.theme.AnyrecordingTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith


@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<TestActivity>()

    private fun setSettingsContent() {
        composeRule.activity.setContent {
            AnyrecordingTheme {
                SettingsScreen(
                    browserSettings = BrowserSettings(),
                    onBrowserSettingsChange = {},
                    onOpenBrowser = {},
                    onFolders = {},
                    onBackup = {},
                    onAbout = {},
                    onNavigateToNotes = {},
                    onNavigateToFavorites = {},
                    onNavigateToTodo = {},
                    onNavigateToBrowser = {},
                    favoriteColor = "#FFFFF0BF",
                    pinnedColor = "#FFD7E8FF",
                    onFavoriteColorChange = {},
                    onPinnedColorChange = {},
                    eyeComfortEnabled = true,
                    eyeComfortStrength = 0.35f,
                    onEyeComfortEnabledChange = {},
                    onEyeComfortStrengthChange = {}
                )
            }
        }
    }

    @Test
    fun settingsContentCanScrollToPinnedColorAndApplicationInformation() {
        setSettingsContent()
        composeRule.onNodeWithTag("pinned_color_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("保存置顶色").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("eye_comfort_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("护眼强度 35%").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_information_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("关于").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun favoriteAndPinnedColorInputsAreBothEditable() {
        setSettingsContent()
        composeRule.onNodeWithTag("favorite_color_input").performScrollTo().performClick()
        composeRule.onNodeWithTag("favorite_color_input").performTextClearance()
        composeRule.onNodeWithTag("favorite_color_input").performTextInput("#112233")
        composeRule.onNodeWithText("保存收藏色").performScrollTo().performClick()

        composeRule.onNodeWithTag("pinned_color_input").performScrollTo().performClick()
        composeRule.onNodeWithTag("pinned_color_input").performTextClearance()
        composeRule.onNodeWithTag("pinned_color_input").performTextInput("#445566")
        composeRule.onNodeWithText("保存置顶色").performScrollTo().performClick()
        composeRule.onNodeWithTag("pinned_color_input").assertIsDisplayed()
    }
}
