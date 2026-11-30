// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: State and display logic for the admin's Notification logs screen: filtering, searching,
//   labels and counts. Plain Kotlin, so it can be unit-tested directly.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.User
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** The filter chips above the notification log. */
enum class NotificationLogFilter {
    /** Every notification. */
    ALL,

    /** Lottery wins and losses. */
    LOTTERY,

    /** Confirmed and cancelled bookings. */
    BOOKING,

    /** Messages owners sent to a waitlist. */
    OWNER_MESSAGES,

    /** Notices that an admin removed something. */
    MODERATION
}

/**
 * One card on the notification log.
 *
 * @property notification the stored notification.
 * @property recipientName who it was sent to, or "an unknown user".
 * @property typeLabel the type chip's text, e.g. "Lottery won".
 * @property timeLabel when it was sent, e.g. "May 14, 14:15".
 */
data class NotificationLogItem(
    val notification: Notification,
    val recipientName: String,
    val typeLabel: String,
    val timeLabel: String
)

/** Every situation the Notification logs screen can be in. */
sealed interface NotificationLogUiState {

    /** The notifications are loading. */
    data object Loading : NotificationLogUiState

    /**
     * The notifications are loaded.
     *
     * @property items notifications matching [query] and [filter], newest first.
     * @property query the current search text.
     * @property filter the selected filter chip.
     * @property countLine the muted line above the list, counting [items].
     * @property totalCount all notifications, ignoring the search and filter.
     * @property selected the notification whose detail dialog is open, or null.
     */
    data class Loaded(
        val items: List<NotificationLogItem>,
        val query: String,
        val filter: NotificationLogFilter,
        val countLine: String,
        val totalCount: Int,
        val selected: NotificationLogItem? = null
    ) : NotificationLogUiState
}

/**
 * Whether a notification of [type] belongs under [filter]. There is no `else` branch on purpose,
 * so a new type doesn't compile until someone decides which chip it belongs under.
 *
 * @param type the notification's type.
 * @param filter the selected chip.
 * @return true if it belongs under the chip; always true for [NotificationLogFilter.ALL].
 */
fun matchesFilter(type: NotificationType, filter: NotificationLogFilter): Boolean {
    val group = when (type) {
        NotificationType.LOTTERY_SINGLE,
        NotificationType.LOTTERY_MULTI,
        NotificationType.LOTTERY_LOST -> NotificationLogFilter.LOTTERY
        NotificationType.RESERVE_CONFIRM,
        NotificationType.RESERVE_CANCEL -> NotificationLogFilter.BOOKING
        NotificationType.OWNER_MESSAGE -> NotificationLogFilter.OWNER_MESSAGES
        NotificationType.IMAGE_REMOVED,
        NotificationType.PROFILE_REMOVED,
        NotificationType.CAMPSITE_REMOVED,
        NotificationType.RATING_REMOVED,
        NotificationType.REVIEW_REMOVED -> NotificationLogFilter.MODERATION
    }
    return filter == NotificationLogFilter.ALL || filter == group
}

/**
 * The text on a notification's type chip.
 *
 * @param type the notification's type.
 * @return e.g. "Lottery won" or "Booking confirmed".
 */
fun typeLabel(type: NotificationType): String = when (type) {
    NotificationType.LOTTERY_SINGLE,
    NotificationType.LOTTERY_MULTI -> "Lottery won"
    NotificationType.LOTTERY_LOST -> "Lottery lost"
    NotificationType.RESERVE_CONFIRM -> "Booking confirmed"
    NotificationType.RESERVE_CANCEL -> "Booking cancelled"
    NotificationType.OWNER_MESSAGE -> "Owner message"
    NotificationType.IMAGE_REMOVED -> "Image removed"
    NotificationType.PROFILE_REMOVED -> "Profile removed"
    NotificationType.CAMPSITE_REMOVED -> "Campsite removed"
    NotificationType.RATING_REMOVED -> "Rating removed"
    NotificationType.REVIEW_REMOVED -> "Review removed"
}

/**
 * The short time shown on a card.
 *
 * @param timestamp when the notification was sent.
 * @param locale locale used for the month name; defaults to US English.
 * @return e.g. "May 14, 14:15", in the device's time zone.
 */
fun timeLabel(timestamp: Timestamp, locale: Locale = Locale.US): String =
    SimpleDateFormat("MMM d, HH:mm", locale).format(timestamp.toDate())

/**
 * The full time shown in the detail dialog.
 *
 * @param timestamp when the notification was sent.
 * @param locale locale used for the month name; defaults to US English.
 * @return e.g. "May 14, 2026, 14:15", in the device's time zone.
 */
fun fullTimeLabel(timestamp: Timestamp, locale: Locale = Locale.US): String =
    SimpleDateFormat("MMM d, yyyy, HH:mm", locale).format(timestamp.toDate())

/**
 * The dates of a notification's related reservation.
 *
 * @param reservation the related reservation, or null if there is none.
 * @param locale locale used for the month names; defaults to US English.
 * @return e.g. "May 14, 2026 – May 17, 2026", just one date if only one is set, or null if there
 *   is no reservation or it has no dates.
 */
fun reservationDatesLabel(reservation: Reservation?, locale: Locale = Locale.US): String? {
    val format = SimpleDateFormat("MMM d, yyyy", locale)
    return listOfNotNull(reservation?.startDate, reservation?.endDate)
        .joinToString(" – ") { format.format(it.toDate()) }
        .ifEmpty { null }
}

/**
 * The muted line above the list.
 *
 * @param n number of notifications shown.
 * @return "1 notification" for one, otherwise "N notifications · newest first".
 */
fun countLine(n: Int): String =
    if (n == 1) "1 notification" else "$n notifications · newest first"

/**
 * How many notifications were sent in the last 7 days. One stamped slightly after [now], by a
 * sender whose clock runs fast, still counts.
 *
 * @param notifications every notification sent to anyone.
 * @param now the current time.
 * @return the number sent at or after 7 days before [now].
 */
fun sentThisWeek(notifications: List<Notification>, now: Timestamp): Int {
    val weekAgo = Date(now.toDate().time - TimeUnit.DAYS.toMillis(7))
    return notifications.count { !it.timestamp.toDate().before(weekAgo) }
}

/**
 * Turns notifications into the log's cards: looks up recipients, applies the filter and search,
 * and sorts.
 *
 * @param notifications every notification sent to anyone.
 * @param users every user profile, used to look up recipient names by device id.
 * @param query search text matched against recipient name, title and content, ignoring case and
 *   surrounding spaces.
 * @param filter which types to keep.
 * @param locale locale used for the times; defaults to US English.
 * @return the matching notifications, newest first.
 */
fun buildNotificationLog(
    notifications: List<Notification>,
    users: List<User>,
    query: String,
    filter: NotificationLogFilter,
    locale: Locale = Locale.US
): List<NotificationLogItem> {
    val names = users.associate { it.deviceId to it.name }
    val q = query.trim()
    return notifications
        .filter { matchesFilter(it.type, filter) }
        .sortedByDescending { it.timestamp }
        .map { notification ->
            NotificationLogItem(
                notification = notification,
                recipientName = names[notification.recipient]?.takeIf { it.isNotBlank() } ?: "an unknown user",
                typeLabel = typeLabel(notification.type),
                timeLabel = timeLabel(notification.timestamp, locale)
            )
        }
        .filter {
            q.isEmpty() ||
                it.recipientName.contains(q, ignoreCase = true) ||
                it.notification.title.contains(q, ignoreCase = true) ||
                it.notification.content.contains(q, ignoreCase = true)
        }
}

/**
 * Builds the loaded screen state.
 *
 * @param notifications every notification sent to anyone.
 * @param users every user profile, used to look up recipient names.
 * @param query the current search text.
 * @param filter the selected filter chip.
 * @param selected the notification whose detail dialog is open, or null.
 * @return the state for the given inputs.
 */
fun buildNotificationLogState(
    notifications: List<Notification>,
    users: List<User>,
    query: String,
    filter: NotificationLogFilter,
    selected: NotificationLogItem? = null
): NotificationLogUiState.Loaded {
    val items = buildNotificationLog(notifications, users, query, filter)
    return NotificationLogUiState.Loaded(
        items = items,
        query = query,
        filter = filter,
        countLine = countLine(items.size),
        totalCount = notifications.size,
        selected = selected
    )
}
