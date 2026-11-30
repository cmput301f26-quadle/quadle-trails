// Stores user profiles in the Firestore users collection (US 01.09.01, 01.07.03, 01.08.01, 03.11.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: Not unit-tested (needs a live Firestore). The users Security Rules are written but not
//  published yet, because the project still uses test-mode rules until Dec 31, 2026.
// AI assistance: Used AI to help implement field-limited Firestore profile updates and the become-a-host update.
package com.example.trails.data.firestore

import com.example.trails.data.model.Collections
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.UserRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Stores profiles in Firestore, one document per user, keyed by device id.
 *
 * @property db the Firestore instance.
 */
class FirestoreUserRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : UserRepository {

    private fun usersCollection() = db.collection(Collections.USERS)

    override fun observeAll(): Flow<List<User>> = callbackFlow {
        val registration = usersCollection().addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            try {
                trySend(snapshot?.toObjects(User::class.java).orEmpty().sortedBy { it.name })
            } catch (e: Exception) {
                close(e)
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observe(deviceId: String): Flow<User?> = callbackFlow {
        if (deviceId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val registration = usersCollection().document(deviceId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                try {
                    val user = if (snapshot != null && snapshot.exists()) {
                        snapshot.toObject(User::class.java)
                    } else {
                        null
                    }
                    trySend(user)
                } catch (e: Exception) {
                    close(e)
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun getById(deviceId: String): User? {
        if (deviceId.isBlank()) return null
        return usersCollection().document(deviceId).get().await().toObject(User::class.java)
    }

    override suspend fun save(user: User) {
        require(user.deviceId.isNotBlank()) { "A profile needs a device id before it can be saved." }
        usersCollection().document(user.deviceId).set(user).await()
    }

    override suspend fun signUp(profile: User) {
        require(profile.deviceId.isNotBlank()) { "A profile needs a device id before it can be saved." }
        val document = usersCollection().document(profile.deviceId)
        db.runTransaction { transaction ->
            val stored = transaction.get(document)
            if (!stored.exists()) {
                transaction.set(document, profile)
            } else if (stored.getString("name").isNullOrBlank()) {
                transaction.update(
                    document,
                    mapOf(
                        "name" to profile.name,
                        "generatedName" to profile.generatedName,
                        "mascot" to profile.mascot
                    )
                )
            }
            null
        }.await()
    }

    override suspend fun existsOnServer(deviceId: String): Boolean =
        usersCollection().document(deviceId).get(Source.SERVER).await().exists()

    override suspend fun updateProfile(deviceId: String, name: String, email: String, phone: String) {
        require(deviceId.isNotBlank()) { "A device id is required." }
        // update() writes only these fields and fails if the document does not exist,
        // so roles and activeMode can never be overwritten by an edit.
        usersCollection().document(deviceId)
            .update(mapOf("name" to name, "email" to email, "phone" to phone))
            .await()
    }

    override suspend fun updateProfileImage(deviceId: String, url: String?) {
        require(deviceId.isNotBlank()) { "A device id is required." }
        // update() writes only this field and fails if the document does not exist.
        usersCollection().document(deviceId).update("profileImageUrl", url).await()
    }

    override suspend fun updateActiveMode(deviceId: String, mode: Role) {
        val user = getById(deviceId) ?: throw NoSuchElementException("No profile for $deviceId.")
        require(mode in user.roles) { "Profile $deviceId does not hold the $mode role." }
        usersCollection().document(deviceId).update("activeMode", mode.name).await()
    }

    override suspend fun updateNotificationsOptOut(deviceId: String, optOut: Boolean) {
        require(deviceId.isNotBlank()) { "A device id is required." }
        usersCollection().document(deviceId).update("notificationsOptOut", optOut).await()
    }

    override suspend fun becomeHost(deviceId: String) {
        require(deviceId.isNotBlank()) { "A device id is required." }
        // One update: arrayUnion adds OWNER only if it is missing, and nothing else is touched.
        usersCollection().document(deviceId)
            .update(
                mapOf(
                    "roles" to FieldValue.arrayUnion(Role.OWNER.name),
                    "activeMode" to Role.OWNER.name
                )
            )
            .await()
    }

    override suspend fun delete(deviceId: String) {
        if (deviceId.isBlank()) return
        usersCollection().document(deviceId).delete().await()
    }
}
