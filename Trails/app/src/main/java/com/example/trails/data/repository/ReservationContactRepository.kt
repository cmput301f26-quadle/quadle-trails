// Read and write access to booking contact details (US 01.05.01, 02.07.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help define the operations.
package com.example.trails.data.repository

import com.example.trails.data.model.ReservationContact
import kotlinx.coroutines.flow.Flow

/** Contact details for bookings, keyed by reservation id. */
interface ReservationContactRepository {

    /**
     * Saves or replaces the details for a reservation.
     *
     * @throws IllegalArgumentException if the reservation id is blank.
     * @throws Exception if the write fails.
     */
    suspend fun save(contact: ReservationContact)

    /**
     * @param ownerId the campsite owner.
     * @return a flow of the details for every booking at their campsites.
     */
    fun observeForOwner(ownerId: String): Flow<List<ReservationContact>>

    /**
     * @return the details for one reservation, or null if there are none (older bookings).
     */
    suspend fun getById(reservationId: String): ReservationContact?

    /** Removes the details for one reservation; does nothing if there are none. */
    suspend fun delete(reservationId: String)
}
