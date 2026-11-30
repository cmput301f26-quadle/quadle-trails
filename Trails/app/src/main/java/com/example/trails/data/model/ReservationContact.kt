// The contact details a guest gave when booking (US 01.05.01, 02.07.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help design the separate contact record.
package com.example.trails.data.model

import com.google.firebase.firestore.DocumentId

/**
 * Who to contact about a booking. Kept apart from [Reservation], which every camper reads
 * to see booked dates, so only the guest and the campsite's owner can read it.
 *
 * @property reservationId the reservation's id; also the document id.
 * @property userId the guest's device id.
 * @property ownerId the campsite owner's device id.
 * @property name the name given for the booking.
 * @property email contact email.
 * @property phone contact phone number.
 */
data class ReservationContact(
    @DocumentId val reservationId: String = "",
    val userId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = ""
)
