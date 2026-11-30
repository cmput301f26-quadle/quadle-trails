// Read/write access to campsite listings.
// OWNER: Ibrahim (ibr2309) — Campsite Management
// Implemented by FirestoreCampsiteRepository (used by the app) and FakeCampsiteRepository (tests).
// Outstanding issues: none. Photo upload moved to the shared ImageRepository (US 01.08.02).
// AI assistance: written in assistance with Claude AI by Anthropic.
package com.example.trails.data.repository

import com.example.trails.data.model.Campsite
import kotlinx.coroutines.flow.Flow

/**
 * Storage for [Campsite] listings. Screens depend on this, never on Firestore directly.
 *
 * Written in assistance with Claude AI by Anthropic.
 */
interface CampsiteRepository {
    /** Emits every campsite, and again whenever any of them changes. */
    fun observeAll(): Flow<List<Campsite>>

    /** Emits the campsites owned by [ownerId], and again on every change (US 02.03.01). */
    fun observeByOwner(ownerId: String): Flow<List<Campsite>>

    /** Emits the campsite with [id] (null if it doesn't exist), and again on every change (US 02.01.04). */
    fun observeById(id: String): Flow<Campsite?>

    /** Returns the campsite with [id], or null if it does not exist (US 02.01.04). */
    suspend fun getById(id: String): Campsite?

    /**
     * Creates the campsite if [Campsite.id] is blank (US 02.01.01), otherwise overwrites
     * the existing one (US 02.01.03).
     *
     * @return the campsite's id, newly generated when it was created.
     */
    suspend fun save(campsite: Campsite): String

    /**
     * Sets only the campsite's ratingAverage and ratingCount (US 01.13.01, 03.09.01).
     *
     * The default reads the campsite and writes it back; Firestore overrides it with a
     * single update so other fields are never rewritten.
     *
     * @param id id of the rated campsite.
     * @param average the new mean score.
     * @param count the new number of ratings.
     * @throws NoSuchElementException if the campsite does not exist.
     * @throws Exception if the write fails.
     */
    suspend fun updateRatingStats(id: String, average: Double, count: Int) {
        val campsite = getById(id) ?: throw NoSuchElementException("No campsite for $id.")
        save(campsite.copy(ratingAverage = average, ratingCount = count))
    }

    /**
     * Deletes the campsite with [id]; does nothing if it doesn't exist (US 03.01.01).
     * Callers take it out of any lotteries first, so none are left pointing at it.
     *
     * @param id id of the campsite to delete.
     */
    suspend fun delete(id: String)
}
