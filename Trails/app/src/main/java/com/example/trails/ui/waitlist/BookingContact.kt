// The contact details typed while booking, on their way to the confirmation screen (US 01.05.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write this holder.
package com.example.trails.ui.waitlist

/**
 * Who the owner should contact about a booking.
 *
 * @property name the guest's real name.
 * @property email contact email.
 * @property phone contact phone number.
 */
data class BookingContact(val name: String, val email: String, val phone: String) {
    /** True when all three are filled in. */
    val isComplete: Boolean get() = name.isNotBlank() && email.isNotBlank() && phone.isNotBlank()
}
