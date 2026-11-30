// Test double: a user repository whose operations can be made to fail (US 01.09.01, 01.07.03, 01.08.01, 03.11.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help make each repository operation fail on demand for error-state tests.
package com.example.trails.ui.profile

import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.UserRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Behaves like [FakeUserRepository] until one of the failure fields is set, then
 * that operation throws. Used to test error states.
 *
 * @param inner the working repository.
 */
class FlakyUserRepository(private val inner: FakeUserRepository) : UserRepository by inner {

    /** Thrown by the observe flow when set. */
    var observeFailure: Exception? = null

    /** Thrown by [updateProfile] when set. */
    var updateFailure: Exception? = null

    /** Thrown by [updateActiveMode] when set. */
    var modeFailure: Exception? = null

    /** Thrown by [updateProfileImage] when set (US 01.08.02, added by Ibrahim). */
    var photoFailure: Exception? = null

    /** Thrown by [delete] when set. */
    var deleteFailure: Exception? = null

    /** Thrown by [signUp] when set, e.g. signing up offline. */
    var signUpFailure: Exception? = null

    /** How long [signUp] takes. */
    var signUpDelayMs = 0L

    /** Number of times [signUp] was called. */
    var signUps = 0
        private set

    /** Thrown by [existsOnServer] when set, e.g. starting offline. */
    var serverFailure: Exception? = null

    override suspend fun signUp(profile: User) {
        signUps++
        delay(signUpDelayMs)
        signUpFailure?.let { throw it }
        inner.signUp(profile)
    }

    override suspend fun existsOnServer(deviceId: String): Boolean {
        serverFailure?.let { throw it }
        return inner.existsOnServer(deviceId)
    }

    override fun observe(deviceId: String): Flow<User?> {
        val failure = observeFailure ?: return inner.observe(deviceId)
        return flow { throw failure }
    }

    override suspend fun updateProfile(deviceId: String, name: String, email: String, phone: String) {
        updateFailure?.let { throw it }
        inner.updateProfile(deviceId, name, email, phone)
    }

    override suspend fun updateActiveMode(deviceId: String, mode: Role) {
        modeFailure?.let { throw it }
        inner.updateActiveMode(deviceId, mode)
    }

    override suspend fun updateProfileImage(deviceId: String, url: String?) {
        photoFailure?.let { throw it }
        inner.updateProfileImage(deviceId, url)
    }

    /** Fails with [updateFailure], like other profile edits. */
    override suspend fun updateNotificationsOptOut(deviceId: String, optOut: Boolean) {
        updateFailure?.let { throw it }
        inner.updateNotificationsOptOut(deviceId, optOut)
    }

    /** Fails with [modeFailure] too, since becoming a host also changes the mode. */
    override suspend fun becomeHost(deviceId: String) {
        modeFailure?.let { throw it }
        inner.becomeHost(deviceId)
    }

    override suspend fun delete(deviceId: String) {
        deleteFailure?.let { throw it }
        inner.delete(deviceId)
    }
}
