// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.04.01, 03.05.01, 03.07.01, 03.11.01, 03.08.01, 03.06.01, 03.03.01
// PURPOSE: UI (intent) tests for the admin home screen, including the Images tile and the
//   Notification logs card.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.trails.data.model.Role
import com.example.trails.ui.profile.ModePillChip
import com.example.trails.ui.profile.ModePillTags
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** UI tests for [AdminHomeContent], driven with fixed states. */
class AdminHomeContentTest {

    /** Hosts the composable under test. */
    @get:Rule
    val composeRule = createComposeRule()

    private val state = AdminHomeUiState(greeting = "Good morning, Maya", campsiteCount = 12, profileCount = 48)

    private val withReports = state.copy(
        openReportCount = 3, reportCountLine = "3 policy reports", oldestReportLine = "Oldest report: 2 days ago"
    )

    private fun show(
        onCampsites: () -> Unit = {},
        onProfiles: () -> Unit = {},
        onNeedsReview: () -> Unit = {},
        shown: AdminHomeUiState = state,
        modePill: @Composable () -> Unit = {}
    ) = composeRule.setContent {
        TrailsTheme {
            AdminHomeContent(
                state = shown,
                onCampsitesClick = onCampsites,
                onProfilesClick = onProfiles,
                onNeedsReviewClick = onNeedsReview,
                modePill = modePill
            )
        }
    }

    // This checks that the greeting, the muted line and both tiles with their counts are on screen.
    @Test
    fun showsGreetingAndCounts() {
        show()
        composeRule.onNodeWithText("Good morning, Maya").assertIsDisplayed()
        composeRule.onNodeWithText("Here's what needs your attention today.").assertIsDisplayed()
        composeRule.onNodeWithText("12").assertIsDisplayed()
        composeRule.onNodeWithText("Campsites ›").assertIsDisplayed()
        composeRule.onNodeWithText("48").assertIsDisplayed()
        composeRule.onNodeWithText("Profiles ›").assertIsDisplayed()
    }

    // This checks that tapping the Campsites tile reports a campsites click and nothing else.
    @Test
    fun tapCampsites_reportsClick() {
        var campsites = 0
        var profiles = 0
        show(onCampsites = { campsites++ }, onProfiles = { profiles++ })
        composeRule.onNodeWithTag(AdminHomeTags.CAMPSITES).performClick()
        assertEquals(1, campsites)
        assertEquals(0, profiles)
    }

    // This checks that tapping the Profiles tile reports a profiles click and nothing else.
    @Test
    fun tapProfiles_reportsClick() {
        var campsites = 0
        var profiles = 0
        show(onCampsites = { campsites++ }, onProfiles = { profiles++ })
        composeRule.onNodeWithTag(AdminHomeTags.PROFILES).performClick()
        assertEquals(0, campsites)
        assertEquals(1, profiles)
    }

    // This checks that the mode pill can be tapped while the admin home is still loading.
    @Test
    fun modeSelector_remainsAvailableWhileAdminDataLoads() {
        var clicks = 0
        composeRule.setContent {
            TrailsTheme {
                AdminHomeContent(null, {}, {}, modePill = {
                    ModePillChip(Role.ADMIN, onClick = { clicks++ })
                })
            }
        }
        composeRule.onNodeWithTag(ModePillTags.PILL).assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    // This checks that with open reports the Needs review card shows its chip, count and oldest report.
    @Test
    fun openReports_showsNeedsReviewCard() {
        show(shown = withReports)
        composeRule.onNodeWithTag(AdminHomeTags.NEEDS_REVIEW).assertIsDisplayed()
        composeRule.onNodeWithText("Needs review").assertIsDisplayed()
        composeRule.onNodeWithTag(AdminHomeTags.NEEDS_REVIEW_COUNT, useUnmergedTree = true).assertTextEquals("3 policy reports")
        composeRule.onNodeWithTag(AdminHomeTags.NEEDS_REVIEW_OLDEST, useUnmergedTree = true).assertTextEquals("Oldest report: 2 days ago")
    }

    // This checks that tapping the Needs review card reports a needs-review click and nothing else.
    @Test
    fun tapNeedsReview_reportsClick() {
        var campsites = 0
        var profiles = 0
        var review = 0
        show(onCampsites = { campsites++ }, onProfiles = { profiles++ }, onNeedsReview = { review++ }, shown = withReports)
        composeRule.onNodeWithTag(AdminHomeTags.NEEDS_REVIEW).performClick()
        assertEquals(1, review)
        assertEquals(0, campsites)
        assertEquals(0, profiles)
    }

    // This checks that with no open reports the Needs review card is hidden.
    @Test
    fun noOpenReports_hidesNeedsReviewCard() {
        show()
        composeRule.onNodeWithTag(AdminHomeTags.NEEDS_REVIEW).assertDoesNotExist()
        composeRule.onNodeWithText("Needs review").assertDoesNotExist()
    }

    // This checks that the mode pill slot is shown in the header and its pill can be tapped (US 03.11.01).
    @Test
    fun modePillSlot_isShownAndTappable() {
        var taps = 0
        show(modePill = { ModePillChip(Role.ADMIN, onClick = { taps++ }) })
        composeRule.onNodeWithTag(AdminHomeTags.MODE_PILL).assertIsDisplayed()
        composeRule.onNodeWithTag(ModePillTags.PILL).assertIsDisplayed().performClick()
        assertEquals(1, taps)
    }

    // This checks that the Notification logs card shows this week's count and a chevron, can be
    // reached with the Needs review card showing, and reports its click and nothing else.
    @Test
    fun notificationLogCard_showsCount_andReportsClick() {
        var campsites = 0
        var messageLog = 0
        var notificationLog = 0
        composeRule.setContent {
            TrailsTheme {
                AdminHomeContent(
                    state = withReports.copy(notificationsThisWeek = 5),
                    onCampsitesClick = { campsites++ },
                    onProfilesClick = {},
                    onMessageLogClick = { messageLog++ },
                    onNotificationLogClick = { notificationLog++ }
                )
            }
        }
        composeRule.onNodeWithTag(AdminHomeTags.NOTIFICATION_LOG).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Notification logs", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("5 sent this week", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(
            hasText("›") and hasAnyAncestor(hasTestTag(AdminHomeTags.NOTIFICATION_LOG)), useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag(AdminHomeTags.NOTIFICATION_LOG).performClick()
        assertEquals(1, notificationLog)
        assertEquals(0, campsites)
        assertEquals(0, messageLog)
    }

    // This checks that the Images tile shows the image count and reports an images click and
    // nothing else.
    @Test
    fun imagesTile_showsCount_andReportsClick() {
        var campsites = 0
        var profiles = 0
        var images = 0
        composeRule.setContent {
            TrailsTheme {
                AdminHomeContent(
                    state = state.copy(imageCount = 7),
                    onCampsitesClick = { campsites++ },
                    onProfilesClick = { profiles++ },
                    onImagesClick = { images++ }
                )
            }
        }
        composeRule.onNodeWithText("7", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Images ›", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(AdminHomeTags.IMAGES).performClick()
        assertEquals(1, images)
        assertEquals(0, campsites)
        assertEquals(0, profiles)
    }
}
