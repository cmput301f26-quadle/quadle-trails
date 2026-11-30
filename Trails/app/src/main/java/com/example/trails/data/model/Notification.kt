// A notification shown in a user's Notifications tab, stored in the notifications collection
// (US 01.03.01, 01.03.02, 01.05.01, 01.07.02, 02.08.01, 02.10.01).
// OWNER: Aarav (aarav-kapoor-cs) — Notifications; first version by Kasey (kcstarlight7)
// Outstanding issues: None currently known.
// AI assistance: Used AI to help give every field a default so Firestore can read notifications back.
// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for rolling lottery feature for wow factor
package com.example.trails.data.model

import com.google.firebase.Timestamp

/**
 * One notification for one user. Every field has a default, which Firestore needs to
 * turn a stored document back into this class.
 *
 * @property recipient device id of the user it is for.
 * @property title the headline.
 * @property content the body text; may be empty.
 * @property timestamp when it was sent.
 * @property type what kind of notification it is; decides which card is shown.
 * @property related the reservation it is about, or null.
 * @property lotteryId optional lottery id for win notifications.
 * @property campsiteId optional campsite id for win notifications.
 */
data class Notification(
    val recipient: String = "",
    val title: String = "",
    val content: String = "",
    val timestamp: Timestamp = Timestamp.now(),
    val type: NotificationType = NotificationType.OWNER_MESSAGE,
    val related: Reservation? = null,
    // bug fixed by chitkarsh rathi: added lotteryid and campsiteid so win notifications link directly to booking
    val lotteryId: String = "",
    val campsiteId: String = "",
    // bug fixed by chitkarsh rathi: added expired flag to mark when an invitation link has expired
    val expired: Boolean = false,
    // rolling lottery feature: tracks invite expiration or rolling cutoff deadline timestamp on notification cards
    val expiresAt: Timestamp? = null
)
