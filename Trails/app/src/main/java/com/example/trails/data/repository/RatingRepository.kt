// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.13.01, 01.13.02, 03.01.01, 03.09.01
// PURPOSE: Read/write access to ratings, which live in Firestore under campsites/{id}/ratings.
// FIRESTORE IMPLEMENTATION: Zainab (zsaghir)
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.repository

import com.example.trails.data.model.Rating
import kotlinx.coroutines.flow.Flow

/**
 * Read/write access to campsite ratings. Each user has at most one rating per campsite.
 */
interface RatingRepository {
    /**
     * Watches every rating of one campsite.
     *
     * @param campsiteId id of the campsite whose ratings to watch.
     * @return a flow that emits the campsite's ratings now and again whenever they change.
     */
    fun observeForCampsite(campsiteId: String): Flow<List<Rating>>

    /**
     * Reads every rating of one campsite once. Unlike [observeForCampsite], whose Firestore
     * version logs a read error and emits an empty list, this throws, so a failed read is never
     * mistaken for "no ratings".
     *
     * @param campsiteId id of the campsite whose ratings to read.
     * @return the campsite's ratings as stored now.
     * @throws Exception if the read fails.
     */
    suspend fun getAllForCampsite(campsiteId: String): List<Rating>

    /**
     * Looks up one user's rating of a campsite.
     *
     * @param campsiteId id of the rated campsite.
     * @param userId device id of the reviewer.
     * @return the rating, or null if this user hasn't rated this campsite.
     */
    suspend fun getRating(campsiteId: String, userId: String): Rating?

    /**
     * Saves a rating, replacing any earlier rating by the same user of the same campsite.
     *
     * @param rating the rating to store; its campsiteId and userId pick where it goes.
     */
    suspend fun save(rating: Rating)

    /**
     * Deletes one user's rating of a campsite, e.g. when an admin removes a rating that
     * breaks app policy (US 03.09.01). Does nothing if that rating doesn't exist.
     *
     * @param campsiteId id of the rated campsite.
     * @param userId device id of the reviewer whose rating is deleted.
     */
    suspend fun delete(campsiteId: String, userId: String)

    /**
     * Deletes every rating of one campsite, e.g. when an admin removes the campsite
     * (US 03.01.01). Does nothing if the campsite has no ratings.
     *
     * @param campsiteId id of the campsite whose ratings are deleted.
     */
    suspend fun deleteForCampsite(campsiteId: String)
}
