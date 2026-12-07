package com.alcazar.stream

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsAndShowsDemoCatalog() {
        composeRule.onNodeWithText("ALCAZAR").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText("Big Buck Bunny").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Big Buck Bunny").fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun searchScreenOpensFromHome() {
        composeRule.onNodeWithContentDescription("Search").performClick()
        composeRule.onNodeWithText("Titles, genres, descriptions").assertExists()
    }

    @Test
    fun settingsShowsAllFourProviderSlots() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Providers").assertIsDisplayed()
        listOf("Light", "Nebula", "Polaris", "Sirius").forEach { name ->
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(name))
            composeRule.onNodeWithText(name).assertExists()
        }
    }

    @Test
    fun activityRecreationKeepsHomeVisible() {
        composeRule.onNodeWithText("ALCAZAR").assertIsDisplayed()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("ALCAZAR").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("ALCAZAR").assertIsDisplayed()
    }
}
