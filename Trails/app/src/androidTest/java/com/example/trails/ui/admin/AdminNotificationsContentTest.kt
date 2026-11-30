// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: UI (intent) tests for the admin's Notifications tab: it opens on everyone's notifications
//   and switches to the admin's own and back.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.trails.data.fake.TestUsers
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.ui.notification.NotificationsUiState
import com.example.trails.ui.shell.NotificationsContent
import com.example.trails.ui.shell.NotificationsTags
import com.example.trails.ui.theme.TrailsTheme
import androidx.compose.material3.Text
import org.junit.Rule
import org.junit.Test

/** UI tests for [AdminNotificationsContent], driven with fixed states. */
class AdminNotificationsContentTest {

    /** Hosts the composable under test. */
    @get:Rule
    val composeRule = createComposeRule()

    private val toCamper = Notification(TestUsers.ENTRANT_ID, "Lottery for the camper", type = NotificationType.LOTTERY_LOST)
    private val toOwner = Notification(TestUsers.OWNER_ID, "Photo of the owner", type = NotificationType.IMAGE_REMOVED)
    private val toAdmin = Notification(TestUsers.ADMIN_ID, "Copy for the admin", type = NotificationType.RATING_REMOVED)

    private fun show(mine: List<Notification>) = composeRule.setContent {
        TrailsTheme {
            AdminNotificationsContent(
                everyone = {
                    NotificationLogBody(
                        buildNotificationLogState(
                            listOf(toCamper, toOwner, toAdmin), TestUsers.all, "", NotificationLogFilter.ALL
                        ),
                        {}, {}, {}, {}
                    )
                },
                mine = {
                    NotificationsContent(
                        state = NotificationsUiState.Loaded(mine), showTitle = false,
                        listContent = { items -> items.forEach { Text(it.title) } }
                    )
                }
            )
        }
    }

    // This checks that the tab opens on All users with the camper's, owner's and admin's notifications.
    @Test
    fun opensOnEveryonesNotifications() {
        show(listOf(toAdmin))
        composeRule.onNodeWithText("Notifications").assertIsDisplayed()
        composeRule.onNodeWithTag(AdminNotificationsTags.ALL).assertIsSelected()
        listOf(toCamper, toOwner, toAdmin).forEach { composeRule.onNodeWithText(it.title).assertIsDisplayed() }
    }

    // This checks that Mine shows only the admin's own, and All users brings the rest back.
    @Test
    fun mine_showsOnlyOwn_andBack() {
        show(listOf(toAdmin))
        composeRule.onNodeWithTag(AdminNotificationsTags.MINE).performClick()
        composeRule.onNodeWithText(toAdmin.title).assertIsDisplayed()
        composeRule.onNodeWithText(toCamper.title).assertDoesNotExist()
        composeRule.onNodeWithTag(AdminNotificationsTags.ALL).performClick()
        composeRule.onNodeWithText(toCamper.title).assertIsDisplayed()
    }

    // This checks that Mine with nothing in it says so, under a single title.
    @Test
    fun mine_empty_showsMessage() {
        show(emptyList())
        composeRule.onNodeWithTag(AdminNotificationsTags.MINE).performClick()
        composeRule.onNodeWithTag(NotificationsTags.EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText("Notifications").assertIsDisplayed()
    }
}
