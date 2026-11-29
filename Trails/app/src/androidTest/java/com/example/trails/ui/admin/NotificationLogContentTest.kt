// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: UI (intent) tests for the admin's Notification logs screen and its detail dialog.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.trails.data.fake.TestUsers
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Reservation
import com.example.trails.ui.theme.TrailsTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

/** UI tests for [NotificationLogContent], driven with fixed states. */
class NotificationLogContentTest {

    /** Hosts the composable under test. */
    @get:Rule
    val composeRule = createComposeRule()

    private fun may(day: Int, hour: Int = 12, minute: Int = 0) =
        Timestamp(GregorianCalendar(2026, Calendar.MAY, day, hour, minute).time)

    private val longContent = "Date Block - All May Weekends\nYour next trip is one step closer.\n" +
        "Select your dates to complete your booking before Friday."

    private val won = Notification(
        recipient = TestUsers.ENTRANT_ID,
        title = "You've won the lottery for Tunnel Mountain Site 14",
        content = longContent,
        timestamp = may(14, 14, 15),
        type = NotificationType.LOTTERY_SINGLE,
        related = Reservation(startDate = may(22), endDate = may(24))
    )
    private val cancelled = Notification(
        recipient = "device-removed",
        title = "Reservation Cancelled",
        timestamp = may(12, 9, 5),
        type = NotificationType.RESERVE_CANCEL
    )
    private val loaded = buildNotificationLogState(
        listOf(won, cancelled), TestUsers.all, "", NotificationLogFilter.ALL
    )

    private fun show(
        state: NotificationLogUiState,
        onQuery: (String) -> Unit = {},
        onFilter: (NotificationLogFilter) -> Unit = {},
        onOpen: (NotificationLogItem) -> Unit = {},
        onClose: () -> Unit = {}
    ) = composeRule.setContent {
        TrailsTheme { NotificationLogContent(state, onQuery, onFilter, onOpen, onClose, onBack = {}) }
    }

    /** Finds [text] inside the element tagged [tag]. */
    private fun textIn(tag: String, text: String) = composeRule.onNode(
        hasText(text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true
    )

    // This checks that each card shows its title, recipient, type chip and time, and that a
    // recipient with no profile is shown as an unknown user.
    @Test
    fun showsCardsWithTitleRecipientTypeAndTime() {
        show(loaded)
        val first = NotificationLogTags.item(0)
        textIn(first, "You've won the lottery for Tunnel Mountain Site 14").assertIsDisplayed()
        textIn(first, "To Priya Sharma").assertIsDisplayed()
        textIn(first, "Lottery won").assertIsDisplayed()
        textIn(first, "May 14, 14:15").assertIsDisplayed()
        val second = NotificationLogTags.item(1)
        textIn(second, "Reservation Cancelled").assertIsDisplayed()
        textIn(second, "To an unknown user").assertIsDisplayed()
        textIn(second, "Booking cancelled").assertIsDisplayed()
        textIn(second, "May 12, 09:05").assertIsDisplayed()
    }

    // This checks that typing in the search box passes the text up to the ViewModel.
    @Test
    fun typingSearch_reportsQuery() {
        var query = ""
        show(loaded, onQuery = { query = it })
        composeRule.onNodeWithTag(NotificationLogTags.SEARCH).performTextInput("Tunnel")
        assertEquals("Tunnel", query)
    }

    // This checks that All starts selected and tapping any chip, even one off the right edge,
    // reports its filter.
    @Test
    fun tapChip_reportsFilter() {
        var filter: NotificationLogFilter? = null
        show(loaded, onFilter = { filter = it })
        composeRule.onNodeWithTag(NotificationLogTags.chip(NotificationLogFilter.ALL)).assertIsSelected()
        NotificationLogFilter.entries.forEach {
            composeRule.onNodeWithTag(NotificationLogTags.chip(it)).performScrollTo().performClick()
            assertEquals(it, filter)
        }
    }

    // This checks that tapping a card reports that notification so its details can open.
    @Test
    fun tapCard_reportsItem() {
        var opened: NotificationLogItem? = null
        show(loaded, onOpen = { opened = it })
        composeRule.onNodeWithTag(NotificationLogTags.item(1)).performClick()
        assertEquals(loaded.items[1], opened)
    }

    // This checks that the dialog shows the type, recipient, full time, title, full content and
    // the related reservation's dates.
    @Test
    fun selected_showsDetailWithFullText() {
        show(loaded.copy(selected = loaded.items[0]))
        composeRule.onNodeWithTag(NotificationLogTags.DETAIL).assertIsDisplayed()
        val detail = NotificationLogTags.DETAIL
        textIn(detail, "You've won the lottery for Tunnel Mountain Site 14").assertIsDisplayed()
        textIn(detail, "Lottery won").assertIsDisplayed()
        textIn(detail, "To Priya Sharma").assertIsDisplayed()
        textIn(detail, "May 14, 2026, 14:15").assertIsDisplayed()
        textIn(detail, "Reservation: May 22, 2026 – May 24, 2026").assertIsDisplayed()
        textIn(detail, longContent).assertIsDisplayed()
    }

    // This checks that tapping Close asks to close the dialog.
    @Test
    fun tapClose_reportsClose() {
        var closes = 0
        show(loaded.copy(selected = loaded.items[0]), onClose = { closes++ })
        composeRule.onNodeWithTag(NotificationLogTags.DETAIL_CLOSE).performClick()
        assertEquals(1, closes)
    }

    // This checks that with nothing ever sent, "No notifications yet" is shown instead of a list.
    @Test
    fun empty_showsEmptyText() {
        show(buildNotificationLogState(emptyList(), TestUsers.all, "", NotificationLogFilter.ALL))
        composeRule.onNodeWithTag(NotificationLogTags.EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText("No notifications yet").assertIsDisplayed()
        composeRule.onNodeWithTag(NotificationLogTags.LIST).assertDoesNotExist()
    }

    // This checks that when notifications exist but none match, the no-match text is shown.
    @Test
    fun noMatch_showsNoMatchText() {
        show(buildNotificationLogState(listOf(won), TestUsers.all, "Jasper", NotificationLogFilter.ALL))
        composeRule.onNodeWithTag(NotificationLogTags.NO_MATCH).assertIsDisplayed()
        composeRule.onNodeWithText("No notifications match your search").assertIsDisplayed()
        composeRule.onNodeWithTag(NotificationLogTags.LIST).assertDoesNotExist()
    }

    // This checks that the line above the list counts the notifications and says the order.
    @Test
    fun countLine_shown() {
        show(loaded)
        composeRule.onNodeWithTag(NotificationLogTags.COUNT).assertTextEquals("2 notifications · newest first")
    }
}
