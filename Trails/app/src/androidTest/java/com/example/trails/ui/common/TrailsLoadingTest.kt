// Intent tests for the shared loader.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the loader tests.
package com.example.trails.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrailsLoadingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun show(loader: TrailsLoader = TrailsLoader.CAMPFIRE) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { TrailsTheme { TrailsLoading(Modifier.testTag("loader"), loader) } }
    }

    @Test
    fun quickLoads_showNothing_butKeepTheSpace() {
        show()
        composeRule.mainClock.advanceTimeBy(LOADER_DELAY_MS / 2)
        composeRule.onNodeWithText("Warming up…").assertDoesNotExist()
        composeRule.onNodeWithTag("loader").assertIsDisplayed()
    }

    @Test
    fun longerLoads_showTheCaption() {
        show(TrailsLoader.COMPASS)
        composeRule.mainClock.advanceTimeBy(LOADER_DELAY_MS * 2)
        composeRule.onNodeWithText("Finding campsites…").assertIsDisplayed()
    }
}
