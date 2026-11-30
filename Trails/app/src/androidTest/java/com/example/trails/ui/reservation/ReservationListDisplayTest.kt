// OWNER: Kasey (kcstarlight7)
// PURPOSE: To test tab switching in the Reservation list screen.
// Also tests entering the screen from the notifications list.
// OUTSTANDING ISSUES: None known.
// bugs were fixed by chitkarsh rathi

package com.example.trails.ui.reservation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.trails.ui.navigation.TrailsApp
import com.example.trails.ui.testing.TestingRoleGate
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ReservationListDisplayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Before
    fun enterReservationsList() {
        composeRule.setContent {
            TestingRoleGate { TrailsApp() }
        }
        composeRule.onNodeWithTag("testing_role_ENTRANT").performClick()

        composeRule.waitUntilAtLeastOneExists(
            matcher = hasTestTag("bottom_bar_tab_notifications"),
            timeoutMillis = 10000L
        )
        composeRule.onNodeWithTag("bottom_bar_tab_notifications").performClick()
        composeRule.onAllNodesWithTag("my_reservations")[0].performClick()
    }

    @Test
    fun switchTabs() {
        // opens on Active
        composeRule.onNodeWithTag(ReservationTags.CHOSEN_ACTIVE_TAB, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(ReservationTags.PASSIVE_PAST_TAB, useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag(ReservationTags.PASSIVE_PAST_TAB, useUnmergedTree = true).performClick()

        composeRule.onNodeWithTag(ReservationTags.PASSIVE_ACTIVE_TAB, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(ReservationTags.CHOSEN_PAST_TAB, useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag(ReservationTags.PASSIVE_ACTIVE_TAB, useUnmergedTree = true).performClick()

        composeRule.onNodeWithTag(ReservationTags.CHOSEN_ACTIVE_TAB, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(ReservationTags.PASSIVE_PAST_TAB, useUnmergedTree = true).assertExists()
    }

    // bug fixed by chitkarsh rathi: verify that tapping notifications tab while on my reservations returns to notifications
    @Test
    fun onReservations_clickingNotificationTab_returnsToNotifications() {
        composeRule.onNodeWithTag("bottom_bar_tab_notifications").performClick()
        composeRule.onAllNodesWithTag("my_reservations")[0].assertExists()
    }
}