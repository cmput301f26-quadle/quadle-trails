// OWNER: Ibrahim (bug fix) — Waitlist registration period
// USER STORIES: US 01.02.01, 02.04.03
// PURPOSE: Decides whether a lottery's waitlist is open to join right now, from its registration period.
// Outstanding issues: none.
// Written in assistance with Claude AI by Anthropic.
package com.example.trails.ui.waitlist

import com.example.trails.data.model.Lottery
import com.example.trails.ui.lottery.formatDateTime
import com.google.firebase.Timestamp

/** Where now falls against a lottery's registration period (US 02.04.03). */
enum class RegistrationWindow { NOT_OPEN, OPEN, CLOSED }

/**
 * Whether entrants can join [lottery]'s waitlist at [now]. Before registrationStart it's not
 * open yet; from registrationEnd on (or once drawn) it's closed, since the draw only counts
 * people who joined before the cutoff. A missing date doesn't limit that side.
 *
 * @param lottery the lottery; null counts as open (nothing to check against).
 * @param now the current time; replaceable in tests.
 */
fun registrationWindow(lottery: Lottery?, now: Timestamp = Timestamp.now()): RegistrationWindow {
    if (lottery == null) return RegistrationWindow.OPEN
    val start = lottery.registrationStart
    val end = lottery.registrationEnd
    return when {
        start != null && now < start -> RegistrationWindow.NOT_OPEN
        lottery.drawStatus != "PENDING" -> RegistrationWindow.CLOSED
        end != null && now >= end -> RegistrationWindow.CLOSED
        else -> RegistrationWindow.OPEN
    }
}

/**
 * The join button's text when registration isn't open, e.g. "Registration opens Dec 5, 09:00"
 * or "Registration closed"; null while it's open.
 *
 * @param lottery the lottery.
 * @param now the current time; replaceable in tests.
 */
fun registrationClosedLabel(lottery: Lottery?, now: Timestamp = Timestamp.now()): String? =
    when (registrationWindow(lottery, now)) {
        RegistrationWindow.NOT_OPEN ->
            lottery?.registrationStart?.let { "Registration opens ${formatDateTime(it.toDate().time)}" }
                ?: "Registration not open yet"
        RegistrationWindow.CLOSED -> "Registration closed"
        RegistrationWindow.OPEN -> null
    }
