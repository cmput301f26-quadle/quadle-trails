// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.13.02
// PURPOSE: State and display logic for the public reviews list in the rating section on a
//   campsite's details page.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.model.Rating
import com.example.trails.data.model.User
import java.util.Locale

/**
 * One public review of a campsite, as shown on its details page.
 *
 * @property userId device id of the reviewer.
 * @property reviewerName display name of the reviewer, or "Camper" if it isn't known.
 * @property initials up to two initials of [reviewerName] for the avatar circle.
 * @property score star score, 1 to 5.
 * @property review the written review; never blank.
 * @property dateLabel when it was submitted, e.g. "Oct 3, 2026", or "" if unknown.
 * @property isMine true when the person using the app wrote this review.
 */
data class ReviewItem(
    val userId: String,
    val reviewerName: String,
    val initials: String,
    val score: Int,
    val review: String,
    val dateLabel: String,
    val isMine: Boolean
)

/**
 * Turns a campsite's ratings into the public reviews list: the current user's review first, then
 * everyone else's newest first, with undated ones last. Ratings with stars only and reviews an
 * admin removed are left out.
 *
 * @param ratings every rating of one campsite.
 * @param users every user profile, used to look up reviewer names by device id.
 * @param currentUserId device id of the person using the app.
 * @param locale locale used for the month name; defaults to US English.
 * @return one [ReviewItem] per review that can be shown.
 */
fun buildCampsiteReviews(
    ratings: List<Rating>,
    users: List<User>,
    currentUserId: String,
    locale: Locale = Locale.US
): List<ReviewItem> =
    nameAndDateRatings(
        ratings = ratings.filter { it.review.isNotBlank() && !it.reviewRemoved },
        users = users,
        unknownName = "Camper",
        locale = locale
    ).map { item ->
        ReviewItem(
            userId = item.rating.userId,
            reviewerName = item.reviewerName,
            initials = profileInitials(item.reviewerName),
            score = item.rating.score,
            review = item.rating.review,
            dateLabel = item.dateLabel,
            isMine = item.rating.userId == currentUserId
        )
    }.sortedByDescending { it.isMine } // a stable sort, so everyone else stays newest first

/**
 * The heading above the reviews list.
 *
 * @param count number of reviews listed.
 * @return "Reviews" for 0, otherwise the count in brackets, e.g. "Reviews (3)".
 */
fun reviewsHeading(count: Int): String = if (count == 0) "Reviews" else "Reviews ($count)"
