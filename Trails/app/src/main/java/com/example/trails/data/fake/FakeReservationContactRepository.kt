// In-memory booking contact details for tests and previews (US 01.05.01, 02.07.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the fake.
package com.example.trails.data.fake

import com.example.trails.data.model.ReservationContact
import com.example.trails.data.repository.ReservationContactRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Keeps contact details in memory.
 *
 * @param initial the details to start with.
 */
class FakeReservationContactRepository(initial: List<ReservationContact> = emptyList()) : ReservationContactRepository {
    private val contacts = MutableStateFlow(initial)

    override suspend fun save(contact: ReservationContact) {
        require(contact.reservationId.isNotBlank()) { "Contact details need a reservation id." }
        contacts.update { list -> list.filterNot { it.reservationId == contact.reservationId } + contact }
    }

    override fun observeForOwner(ownerId: String): Flow<List<ReservationContact>> =
        contacts.map { list -> list.filter { it.ownerId == ownerId } }

    override suspend fun getById(reservationId: String): ReservationContact? =
        contacts.value.find { it.reservationId == reservationId }

    override suspend fun delete(reservationId: String) {
        contacts.update { list -> list.filterNot { it.reservationId == reservationId } }
    }
}
