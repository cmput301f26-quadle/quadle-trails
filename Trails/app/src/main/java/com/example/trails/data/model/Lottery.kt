// A booking lottery for one or more campsites, stored in the lotteries collection.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// edited by chitkarsh rathi for rolling lottery feature for wow factor
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help add the outstanding issues line to this header.
package com.example.trails.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// rolling lottery feature: default cutoff days before booking start and 24h invite acceptance window
/** Default days before [Lottery.bookingStart] when rolling lottery refills stop. */
const val DEFAULT_ROLLING_CUTOFF_DAYS = 2

/** Maximum configurable cutoff days before [Lottery.bookingStart]. */
const val MAX_ROLLING_CUTOFF_DAYS = 30

/** Default invitation acceptance window (24 hours) before a rolling lottery spot rolls to the next entrant. */
const val DEFAULT_INVITE_WINDOW_MS = 24L * 60L * 60L * 1000L

/**
 * A lottery an owner runs to decide who gets to book one or more campsites.
 *
 * @property id Firestore document id.
 * @property ownerId Device id of the owner running the lottery.
 * @property name Display name of the lottery.
 * @property campsiteIds Ids of the campsites the lottery covers.
 * @property registrationStart When entrants can start joining the waitlist.
 * @property registrationEnd When the waitlist closes and the draw can run.
 * @property bookingStart First day of the stay being booked.
 * @property bookingEnd Last day of the stay being booked.
 * @property numWinners How many entrants are drawn.
 * @property waitlistCapacity Maximum waitlist size, or null for unlimited.
 */
data class Lottery(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val campsiteIds: List<String> = emptyList(),
    val registrationStart: Timestamp? = null,
    val registrationEnd: Timestamp? = null,
    val bookingStart: Timestamp? = null,
    val bookingEnd: Timestamp? = null,
    val numWinners: Int = 1,
    val waitlistCapacity: Int? = null,   // null = unlimited
    val participantOwnerIds: List<String> = emptyList(),
    val collaborationLocked: Boolean = false,
    val drawStatus: String = "PENDING",
    val winnerIds: List<String> = emptyList(),
    val drawEntrantCount: Int = 0,
    val drawnAt: Timestamp? = null,
    val rollingCutoffDaysBeforeBooking: Int = DEFAULT_ROLLING_CUTOFF_DAYS
)

/** The creator manages settings; accepted collaborators can also view the lottery. */
fun Lottery.includesOwner(id: String): Boolean = ownerId == id || id in participantOwnerIds

// rolling lottery feature: helpers for computing rolling cutoff date, window check, and 24h invite deadline
/**
 * Epoch milliseconds when rolling lottery refills stop ([rollingCutoffDaysBeforeBooking] days
 * before [Lottery.bookingStart]), or null if [Lottery.bookingStart] is not set.
 */
fun Lottery.rollingCutoffMillis(): Long? {
    val startMs = bookingStart?.toDate()?.time ?: return null
    val days = rollingCutoffDaysBeforeBooking.coerceIn(0, MAX_ROLLING_CUTOFF_DAYS).toLong()
    return startMs - days * 24L * 60L * 60L * 1000L
}

/** True if rolling lottery draws may still run at [nowMillis] before the booking cutoff. */
fun Lottery.isWithinRollingWindow(nowMillis: Long = System.currentTimeMillis()): Boolean {
    val cutoff = rollingCutoffMillis() ?: return true
    return nowMillis < cutoff
}

/** Computes the invitation expiration timestamp (24h from [nowMillis], capped at the rolling cutoff). */
fun Lottery.computeInviteExpiryMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val defaultExpiry = nowMillis + DEFAULT_INVITE_WINDOW_MS
    val cutoff = rollingCutoffMillis()
    return if (cutoff != null && cutoff > nowMillis) minOf(defaultExpiry, cutoff) else defaultExpiry
}

/** Formats a rolling cutoff or deadline timestamp cleanly as a calendar date (e.g. "Jun 28, 2026"). */
fun formatRollingDate(millis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))

/** Formats an invitation deadline timestamp with date and time (e.g. "Jun 28, 2:30 PM"). */
fun formatRollingDateTime(millis: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
