// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: Unit tests for the notification log's list building, filters, labels and counts.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.fake.TestUsers
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Reservation
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Unit tests for NotificationLogUiState.kt. */
class NotificationLogStateTest {

    private val users = TestUsers.all

    /** A timestamp in May 2026 in the device's time zone. */
    private fun may(day: Int, hour: Int = 12, minute: Int = 0) =
        Timestamp(GregorianCalendar(2026, Calendar.MAY, day, hour, minute).time)

    private val won = Notification(
        recipient = TestUsers.ENTRANT_ID,
        title = "You've won the lottery for Tunnel Mountain Site 14",
        content = "Select your dates to complete your booking.",
        timestamp = may(14, 14, 15),
        type = NotificationType.LOTTERY_SINGLE
    )
    private val wonMulti = won.copy(
        title = "You've won the lottery for Wildhorse Lake Site 3",
        timestamp = may(13), type = NotificationType.LOTTERY_MULTI
    )
    private val lost = Notification(
        recipient = TestUsers.OWNER_ID,
        title = "Lottery not picked for Whistlers Riverside Site 7 this time",
        content = "You were not selected.",
        timestamp = may(12),
        type = NotificationType.LOTTERY_LOST
    )
    private val confirmed = Notification(
        recipient = TestUsers.ENTRANT_ID, title = "Reservation Confirmed",
        timestamp = may(15), type = NotificationType.RESERVE_CONFIRM
    )
    private val cancelled = Notification(
        recipient = TestUsers.ADMIN_ID, title = "Reservation Cancelled",
        timestamp = may(11), type = NotificationType.RESERVE_CANCEL
    )
    private val message = Notification(
        recipient = TestUsers.ADMIN_ID, title = "Lottery draw date update",
        content = "The draw moved because of wildfire smoke.",
        timestamp = may(10), type = NotificationType.OWNER_MESSAGE
    )
    private val all = listOf(message, won, cancelled, confirmed, lost, wonMulti)

    private fun log(query: String = "", filter: NotificationLogFilter = NotificationLogFilter.ALL) =
        buildNotificationLog(all, users, query, filter).map { it.notification }

    // This checks that the log lists the newest notification first, whatever order they come in.
    @Test
    fun newestFirst() {
        assertEquals(listOf(confirmed, won, wonMulti, lost, cancelled, message), log())
    }

    // This checks that each card names its recipient using the profile with that device id.
    @Test
    fun recipientNameFromUsers() {
        val names = buildNotificationLog(listOf(won, lost), users, "", NotificationLogFilter.ALL)
            .map { it.recipientName }
        assertEquals(listOf("Priya Sharma", "Daniel Whitehorse"), names)
    }

    // This checks that a recipient with no profile, or a blank name, is "an unknown user".
    @Test
    fun missingRecipient_unknownUser() {
        val removed = won.copy(recipient = "device-removed")
        val blankName = users.map { it.copy(name = " ") }
        assertEquals(
            "an unknown user",
            buildNotificationLog(listOf(removed), users, "", NotificationLogFilter.ALL).single().recipientName
        )
        assertEquals(
            "an unknown user",
            buildNotificationLog(listOf(won), blankName, "", NotificationLogFilter.ALL).single().recipientName
        )
    }

    // This checks that the search finds a notification by recipient name, by title or by content.
    @Test
    fun search_matchesNameTitleOrContent() {
        assertEquals(listOf(lost), log("Daniel"))
        assertEquals(listOf(won), log("Tunnel Mountain"))
        assertEquals(listOf(message), log("wildfire"))
        assertTrue(log("Lake Louise").isEmpty())
    }

    // This checks that the search ignores upper/lower case and spaces around the text.
    @Test
    fun search_caseInsensitiveAndTrimmed() {
        assertEquals(listOf(message), log("  WILDFIRE "))
        assertEquals(all.size, log("   ").size)
    }

    // This checks that Lottery keeps single wins, multi wins and losses.
    @Test
    fun filter_lottery() {
        assertEquals(listOf(won, wonMulti, lost), log(filter = NotificationLogFilter.LOTTERY))
    }

    // This checks that Booking keeps confirmed and cancelled bookings.
    @Test
    fun filter_booking() {
        assertEquals(listOf(confirmed, cancelled), log(filter = NotificationLogFilter.BOOKING))
    }

    // This checks that Owner messages keeps only messages from owners, and works with a search.
    @Test
    fun filter_ownerMessages() {
        assertEquals(listOf(message), log(filter = NotificationLogFilter.OWNER_MESSAGES))
        assertTrue(log("Priya", NotificationLogFilter.OWNER_MESSAGES).isEmpty())
    }

    // This checks that Moderation keeps only image and profile removals, leaving out lottery, booking and
    // owner notifications.
    @Test
    fun filter_moderation() {
        val imageRemoved = Notification(
            recipient = TestUsers.OWNER_ID, title = "Image removed",
            timestamp = may(16), type = NotificationType.IMAGE_REMOVED
        )
        val profileRemoved = Notification(
            recipient = "device-removed", title = "Profile removed due to policy violation",
            timestamp = may(17), type = NotificationType.PROFILE_REMOVED
        )
        val shown = buildNotificationLog(
            all + imageRemoved + profileRemoved, users, "", NotificationLogFilter.MODERATION
        )
        assertEquals(listOf(profileRemoved, imageRemoved), shown.map { it.notification })
        assertEquals(listOf("Profile removed", "Image removed"), shown.map { it.typeLabel })
        assertTrue(log(filter = NotificationLogFilter.MODERATION).isEmpty())
    }

    // This checks that every type is under All and exactly one other chip, and has a label.
    @Test
    fun everyTypeHasAFilterAndLabel() {
        NotificationType.entries.forEach { type ->
            assertTrue(matchesFilter(type, NotificationLogFilter.ALL))
            val others = NotificationLogFilter.entries - NotificationLogFilter.ALL
            assertEquals("$type", 1, others.count { matchesFilter(type, it) })
            assertTrue("$type", typeLabel(type).isNotBlank())
        }
        assertEquals("Lottery won", typeLabel(NotificationType.LOTTERY_SINGLE))
        assertEquals("Lottery won", typeLabel(NotificationType.LOTTERY_MULTI))
        assertEquals("Lottery lost", typeLabel(NotificationType.LOTTERY_LOST))
        assertEquals("Booking confirmed", typeLabel(NotificationType.RESERVE_CONFIRM))
        assertEquals("Booking cancelled", typeLabel(NotificationType.RESERVE_CANCEL))
        assertEquals("Owner message", typeLabel(NotificationType.OWNER_MESSAGE))
        assertEquals("Image removed", typeLabel(NotificationType.IMAGE_REMOVED))
        assertEquals("Profile removed", typeLabel(NotificationType.PROFILE_REMOVED))
    }

    // This checks that one notification is singular and any other number is plural.
    @Test
    fun countLine_singularAndPlural() {
        assertEquals("1 notification", countLine(1))
        assertEquals("6 notifications · newest first", countLine(6))
        assertEquals("0 notifications · newest first", countLine(0))
    }

    // This checks that the count line counts the shown cards while the total ignores the filter.
    @Test
    fun filteredState_countsShownAndTotal() {
        val state = buildNotificationLogState(all, users, "", NotificationLogFilter.BOOKING)
        assertEquals("2 notifications · newest first", state.countLine)
        assertEquals(6, state.totalCount)
        assertNull(state.selected)
    }

    // This checks that times use a 24-hour clock, without the year on cards and with it in the dialog.
    @Test
    fun timeLabel_format() {
        assertEquals("May 14, 14:15", timeLabel(may(14, 14, 15), Locale.US))
        assertEquals("May 2, 09:05", timeLabel(may(2, 9, 5), Locale.US))
        assertEquals("May 14, 2026, 14:15", fullTimeLabel(may(14, 14, 15), Locale.US))
    }

    // This checks that the reservation dates are a range, a single date, or nothing when unset.
    @Test
    fun reservationDates_rangeSingleOrNull() {
        val stay = Reservation(startDate = may(14), endDate = may(17))
        assertEquals("May 14, 2026 – May 17, 2026", reservationDatesLabel(stay, Locale.US))
        assertEquals("May 14, 2026", reservationDatesLabel(stay.copy(endDate = null), Locale.US))
        assertNull(reservationDatesLabel(Reservation(), Locale.US))
        assertNull(reservationDatesLabel(null, Locale.US))
    }

    // This checks that exactly 7 days ago still counts and anything older doesn't.
    @Test
    fun sentThisWeek_countsLast7DaysOnly() {
        val now = Timestamp(Date(1_800_000_000_000L))
        val week = TimeUnit.DAYS.toMillis(7)
        fun sent(msAgo: Long) = won.copy(timestamp = Timestamp(Date(now.toDate().time - msAgo)))
        val notifications = listOf(sent(0), sent(week), sent(week + 1), sent(2 * week))
        assertEquals(2, sentThisWeek(notifications, now))
        assertEquals(0, sentThisWeek(emptyList(), now))
    }
}
