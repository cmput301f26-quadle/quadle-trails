// Whether a campsite's lottery can be joined right now, for Explore's sections and cards (US 01.01.03, 01.01.04).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the registration status.
package com.example.trails.ui.discovery

import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.ui.waitlist.RegistrationWindow
import com.example.trails.ui.waitlist.registrationWindow
import com.google.firebase.Timestamp

/**
 * A campsite's registration.
 *
 * @property status where it stands.
 * @property opens when it opens, if it has not yet.
 * @property closes when it closes, or closed.
 */
data class CampRegistration(val status: Status, val opens: Timestamp? = null, val closes: Timestamp? = null) {

    /** The stages of registration. */
    enum class Status { OPEN, NOT_OPEN, CLOSED, NONE }

    /** True once joining is over; these campsites are listed apart. */
    val isClosed: Boolean get() = status == Status.CLOSED
}

/**
 * The registration of [campsite]'s current lottery.
 *
 * @param lottery that lottery, or null if there is none.
 * @param now the current time.
 */
fun campRegistration(campsite: Campsite, lottery: Lottery?, now: Timestamp = Timestamp.now()): CampRegistration {
    if (campsite.activeLotteryId.isNullOrBlank() || lottery == null) return CampRegistration(CampRegistration.Status.NONE)
    val status = when (registrationWindow(lottery, now)) {
        RegistrationWindow.OPEN -> CampRegistration.Status.OPEN
        RegistrationWindow.NOT_OPEN -> CampRegistration.Status.NOT_OPEN
        RegistrationWindow.CLOSED -> CampRegistration.Status.CLOSED
    }
    return CampRegistration(status, lottery.registrationStart, lottery.registrationEnd)
}
