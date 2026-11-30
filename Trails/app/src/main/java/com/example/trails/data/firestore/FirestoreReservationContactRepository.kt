// Stores booking contact details in the Firestore reservationContacts collection (US 01.05.01, 02.07.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: Not unit-tested (needs a live Firestore). Its security rule is written but not published yet.
// AI assistance: Used AI to help implement the repository.
package com.example.trails.data.firestore

import com.example.trails.data.model.Collections
import com.example.trails.data.model.ReservationContact
import com.example.trails.data.repository.ReservationContactRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed contact details. Firebase is only touched on first use.
 *
 * @param db the Firestore instance.
 */
class FirestoreReservationContactRepository(
    db: Lazy<FirebaseFirestore> = lazy { FirebaseFirestore.getInstance() }
) : ReservationContactRepository {

    private val contacts by lazy { db.value.collection(Collections.RESERVATION_CONTACTS) }

    override suspend fun save(contact: ReservationContact) {
        require(contact.reservationId.isNotBlank()) { "Contact details need a reservation id." }
        contacts.document(contact.reservationId).set(contact).await()
    }

    override fun observeForOwner(ownerId: String): Flow<List<ReservationContact>> = callbackFlow {
        if (ownerId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = contacts.whereEqualTo("ownerId", ownerId).addSnapshotListener { snapshot, error ->
            if (error != null) close(error)
            else trySend(snapshot?.toObjects(ReservationContact::class.java).orEmpty())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun getById(reservationId: String): ReservationContact? {
        if (reservationId.isBlank()) return null
        return contacts.document(reservationId).get().await().toObject(ReservationContact::class.java)
    }

    override suspend fun delete(reservationId: String) {
        if (reservationId.isNotBlank()) contacts.document(reservationId).delete().await()
    }
}
