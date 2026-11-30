// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01
// PURPOSE: UI (intent) tests for the admin's Images grid: captions, filter chips, opening a tile,
//   the count line and the empty state.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AdminImagesContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tunnelUrl =
        "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/campsite-images%2Fbanff.jpg?alt=media"
    private val danielUrl =
        "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/profile-images%2Fdaniel.jpg?alt=media"
    private val leftoverUrl =
        "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/campsite-images%2Fold.jpg?alt=media"

    private val items = listOf(
        AdminImageItem(
            url = tunnelUrl, kind = ImageKind.CAMPSITE, title = "Tunnel Mountain Site 14",
            subtitle = "by Daniel Whitehorse", campsiteId = "campsite-banff-tunnel",
            ownerId = "device-owner-001", ownerName = "Daniel Whitehorse"
        ),
        AdminImageItem(
            url = danielUrl, kind = ImageKind.PROFILE, title = "Daniel Whitehorse", subtitle = "Profile photo",
            userId = "device-owner-001", ownerId = "device-owner-001", ownerName = "Daniel Whitehorse"
        ),
        AdminImageItem(url = leftoverUrl, kind = ImageKind.UNUSED, title = "Not in use", subtitle = "Uploaded file")
    )

    private val loaded = AdminImagesUiState.Loaded(items, ImageFilter.ALL, "3 images")

    private fun show(
        state: AdminImagesUiState = loaded,
        onFilterChange: (ImageFilter) -> Unit = {},
        onOpenImage: (String) -> Unit = {}
    ) = composeRule.setContent {
        TrailsTheme {
            AdminImagesContent(state, onFilterChange = onFilterChange, onOpenImage = onOpenImage, onBack = {})
        }
    }

    // This checks that the title, the grid and each tile's two caption lines are shown.
    @Test
    fun showsGridWithCaptions() {
        show()
        composeRule.onNodeWithText("Uploaded images").assertIsDisplayed()
        composeRule.onNodeWithTag(AdminImagesTags.GRID).assertIsDisplayed()
        composeRule.onNodeWithText("Tunnel Mountain Site 14", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("by Daniel Whitehorse", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Profile photo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Not in use", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Uploaded file", useUnmergedTree = true).assertIsDisplayed()
    }

    // This checks that All, Campsites and Profiles chips are shown and each reports its own filter.
    @Test
    fun chipFilters_reportFilter() {
        val picked = mutableListOf<ImageFilter>()
        show(onFilterChange = { picked += it })
        composeRule.onNodeWithTag(AdminImagesTags.chip(ImageFilter.CAMPSITES)).performClick()
        composeRule.onNodeWithTag(AdminImagesTags.chip(ImageFilter.PROFILES)).performClick()
        composeRule.onNodeWithTag(AdminImagesTags.chip(ImageFilter.ALL)).performClick()
        assertEquals(listOf(ImageFilter.CAMPSITES, ImageFilter.PROFILES, ImageFilter.ALL), picked)
    }

    // This checks that tapping a tile reports that tile's image URL.
    @Test
    fun tapTile_reportsUrl() {
        var opened: String? = null
        show(onOpenImage = { opened = it })
        composeRule.onNodeWithTag(AdminImagesTags.tile(1)).performClick()
        assertEquals(danielUrl, opened)
    }

    // This checks that with no images the grid is replaced by "No uploaded images".
    @Test
    fun empty_showsEmptyText() {
        show(AdminImagesUiState.Loaded(emptyList(), ImageFilter.ALL, "0 images"))
        composeRule.onNodeWithTag(AdminImagesTags.EMPTY).assertTextEquals("No uploaded images")
        composeRule.onNodeWithTag(AdminImagesTags.GRID).assertDoesNotExist()
    }

    // This checks that the muted count line above the grid is shown.
    @Test
    fun countLine_shown() {
        show()
        composeRule.onNodeWithTag(AdminImagesTags.COUNT).assertTextEquals("3 images")
    }
}
