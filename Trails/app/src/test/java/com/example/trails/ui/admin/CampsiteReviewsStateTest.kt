// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.13.02
// PURPOSE: Unit tests for the public reviews list on a campsite's details page: which ratings
//   are listed, their order and names, and the heading text.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.model.Rating
import com.example.trails.data.model.User
import com.google.firebase.Timestamp
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampsiteReviewsStateTest {

    /** A timestamp at noon local time on the given day. */
    private fun on(year: Int, month: Int, day: Int): Timestamp {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0)
        }
        return Timestamp(cal.time)
    }

    private val priya = User(deviceId = "device-priya", name = "Priya Sharma")
    private val ava = User(deviceId = "device-ava", name = "Ava Chen")
    private val noah = User(deviceId = "device-noah", name = "Noah Kim")
    private val users = listOf(priya, ava, noah)

    private val priyaOldest = Rating(
        userId = "device-priya", campsiteId = "tunnel-mountain", score = 4,
        review = "Clean washrooms.", createdAt = on(2026, 9, 14)
    )
    private val avaNewest = Rating(
        userId = "device-ava", campsiteId = "tunnel-mountain", score = 5,
        review = "Woke up to elk.", createdAt = on(2026, 11, 2)
    )
    private val noahMiddle = Rating(
        userId = "device-noah", campsiteId = "tunnel-mountain", score = 2,
        review = "Too close to the road.", createdAt = on(2026, 10, 3)
    )

    // This checks that a rating with no review text, or only spaces, is not listed as a review.
    @Test
    fun starsOnlyRating_isNotListed() {
        val ratings = listOf(priyaOldest.copy(review = ""), noahMiddle.copy(review = "   "), avaNewest)
        assertEquals(listOf("device-ava"), buildCampsiteReviews(ratings, users, "device-priya").map { it.userId })
    }

    // This checks that a review an admin removed is not listed, even to the person who wrote it.
    @Test
    fun removedReview_isNotListed() {
        val ratings = listOf(priyaOldest.copy(reviewRemoved = true), avaNewest)
        assertEquals(listOf("device-ava"), buildCampsiteReviews(ratings, users, "device-priya").map { it.userId })
    }

    // This checks that my review comes first even when it is the oldest, and is the only one marked mine.
    @Test
    fun myReview_isFirstAndMarkedMine() {
        val items = buildCampsiteReviews(listOf(noahMiddle, avaNewest, priyaOldest), users, "device-priya")
        assertEquals(
            ReviewItem("device-priya", "Priya Sharma", "PS", 4, "Clean washrooms.", "Sep 14, 2026", isMine = true),
            items.first()
        )
        assertEquals(listOf("device-priya", "device-ava", "device-noah"), items.map { it.userId })
        assertEquals(listOf(true, false, false), items.map { it.isMine })
    }

    // This checks that other people's reviews are listed newest first, with undated ones last.
    @Test
    fun othersReviews_newestFirst() {
        val undated = priyaOldest.copy(userId = "device-undated", createdAt = null)
        val items = buildCampsiteReviews(listOf(undated, priyaOldest, avaNewest, noahMiddle), users, "device-me")
        assertEquals(
            listOf("device-ava", "device-noah", "device-priya", "device-undated"),
            items.map { it.userId }
        )
        assertEquals("", items.last().dateLabel)
    }

    // This checks that a reviewer with no profile, or a blank name, is shown as "Camper".
    @Test
    fun missingUser_showsCamper() {
        val blankName = User(deviceId = "device-ava", name = " ")
        val items = buildCampsiteReviews(listOf(avaNewest, noahMiddle), listOf(blankName), "device-priya")
        assertEquals(listOf("Camper", "Camper"), items.map { it.reviewerName })
        assertEquals(listOf("C", "C"), items.map { it.initials })
    }

    // This checks that a campsite with no ratings gives no reviews.
    @Test
    fun noReviews_returnsEmptyList() {
        assertTrue(buildCampsiteReviews(emptyList(), users, "device-priya").isEmpty())
    }

    // This checks that the heading has no count for zero reviews and the count in brackets otherwise.
    @Test
    fun reviewsHeading_zeroOneMany() {
        assertEquals("Reviews", reviewsHeading(0))
        assertEquals("Reviews (1)", reviewsHeading(1))
        assertEquals("Reviews (3)", reviewsHeading(3))
    }
}
