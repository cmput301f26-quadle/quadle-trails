// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.13.01, 01.13.02, 03.09.01, 03.10.01
// PURPOSE: Saves a user's campsite rating and review in Firestore (campsites/{id}/ratings), and keeps the campsite's average and count in sync.
//   syncRatingStats is also used by AdminRemoval.removeRating (US 03.09.01).
//   Keeps an admin's review removal (US 03.10.01) until the user writes a new review.
// Outstanding issues: the rating and the campsite are saved in two steps,
//   not one Firestore transaction, so two people rating at the same moment
//   could briefly leave a stale average. A failed sync (after one automatic retry) leaves the
//   average stale until the user or admin retries.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.AppContainer
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.RatingRepository
import com.example.trails.data.model.Rating
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Submits ratings. Plain class with no Android parts, so it can be unit-tested with fakes.
 *
 * @param ratingRepository where ratings are stored.
 * @param campsiteRepository where campsites (and their ratingAverage/ratingCount) are stored.
 */
class RatingSubmitter(
    private val ratingRepository: RatingRepository = AppContainer.ratingRepository,
    private val campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository
) {
    /**
     * Saves [userId]'s rating of a campsite, replacing any earlier one by the same user,
     * then updates only the campsite's ratingAverage and ratingCount. If an admin removed the
     * user's earlier review (US 03.10.01), reviewRemoved stays true until they write a new
     * review; writing one sets it back to false.
     *
     * @param campsiteId id of the campsite being rated.
     * @param userId device id of the user rating it.
     * @param score star score, 1 to 5.
     * @param review written review; trimmed and cut to [MAX_REVIEW_LENGTH] characters.
     * @return the campsite's new stats, or a failure if the score is invalid, the campsite
     *   doesn't exist, or the user isn't allowed to rate it. Nothing is saved on failure.
     * @throws Exception if a read or write fails; the campsite's stats are then left as they were,
     *   and submitting again recalculates them.
     */
    suspend fun submit(
        campsiteId: String,
        userId: String,
        score: Int,
        review: String
    ): Result<RatingStats> {
        if (!isValidScore(score)) {
            return Result.failure(IllegalArgumentException("Score must be between 1 and 5"))
        }
        val campsite = campsiteRepository.getById(campsiteId)
            ?: return Result.failure(IllegalArgumentException("Campsite not found"))
        if (!canRate(userId, campsite)) {
            return Result.failure(IllegalStateException("You can't rate this campsite"))
        }

        val text = review.trim().take(MAX_REVIEW_LENGTH)
        val wasRemoved = ratingRepository.getRating(campsiteId, userId)?.reviewRemoved ?: false
        ratingRepository.save(
            Rating(
                userId = userId,
                campsiteId = campsiteId,
                score = score,
                review = text,
                createdAt = Timestamp.now(),
                reviewRemoved = wasRemoved && text.isEmpty()
            )
        )

        return Result.success(syncRatingStats(campsiteId, ratingRepository, campsiteRepository))
    }
}

/** How long [syncRatingStats] waits before reading the ratings a second time. */
private const val SYNC_RETRY_DELAY_MS = 500L

/**
 * Recalculates a campsite's ratingAverage and ratingCount from the ratings stored for it now,
 * and saves only those two fields. Shared by rating submission
 * (US 01.13.01) and admin rating removal (US 03.09.01) so both keep the stats the same way.
 * If the ratings can't be read, they are read once more after a short delay.
 *
 * @param campsiteId id of the rated campsite.
 * @param ratingRepository where the campsite's ratings are read from.
 * @param campsiteRepository where the new stats are saved.
 * @param withoutUserId device id of a reviewer whose rating is about to be deleted and isn't
 *   counted, or null to count every rating.
 * @return the campsite's new stats.
 * @throws Exception if the ratings can't be read twice in a row (nothing is saved) or the stats can't be saved.
 */
internal suspend fun syncRatingStats(
    campsiteId: String,
    ratingRepository: RatingRepository,
    campsiteRepository: CampsiteRepository,
    withoutUserId: String? = null
): RatingStats {
    val ratings = try {
        ratingRepository.getAllForCampsite(campsiteId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        delay(SYNC_RETRY_DELAY_MS)
        ratingRepository.getAllForCampsite(campsiteId)
    }
    val stats = ratingStats(ratings.filter { it.userId != withoutUserId })
    campsiteRepository.updateRatingStats(campsiteId, stats.average, stats.count)
    return stats
}
