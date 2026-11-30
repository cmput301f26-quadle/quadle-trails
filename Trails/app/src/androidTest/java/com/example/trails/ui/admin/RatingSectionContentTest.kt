// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.13.01, 01.13.02, 03.10.01
// PURPOSE: UI (intent) tests for the rating section on a campsite's details page,
//   including the line shown after an admin removed the user's review and the public reviews list.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.trails.data.model.Rating
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RatingSectionContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val priyasRating = Rating(
        userId = "device-priya",
        campsiteId = "campsite-banff-tunnel",
        score = 4,
        review = "Quiet site with a great view of Rundle. Washrooms were a short walk."
    )

    private val priyasReview = ReviewItem(
        userId = "device-priya", reviewerName = "Priya Sharma", initials = "PS", score = 4,
        review = priyasRating.review, dateLabel = "Sep 14, 2026", isMine = true
    )
    private val avasReview = ReviewItem(
        userId = "device-ava", reviewerName = "Ava Chen", initials = "AC", score = 5,
        review = "Woke up to elk wandering past the site.", dateLabel = "Nov 2, 2026", isMine = false
    )

    private fun show(state: RatingSectionUiState, onRateClick: () -> Unit = {}) =
        composeRule.setContent { TrailsTheme { RatingSectionContent(state, onRateClick) } }

    // This checks that someone who hasn't rated yet sees the Rate this campsite button and no Edit button.
    @Test
    fun notRated_showsRateButton() {
        show(RatingSectionUiState(canRate = true))
        composeRule.onNodeWithTag(RatingTags.RATE_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithText("Rate this campsite").assertIsDisplayed()
        composeRule.onNodeWithTag(RatingTags.EDIT_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(RatingTags.YOUR_RATING).assertDoesNotExist()
    }

    // This checks that someone who already rated sees "Your rating", their review and an Edit rating button.
    @Test
    fun rated_showsYourRatingAndEdit() {
        show(RatingSectionUiState(canRate = true, myRating = priyasRating))
        composeRule.onNodeWithTag(RatingTags.YOUR_RATING).assertIsDisplayed()
        composeRule.onNodeWithText("Your rating").assertIsDisplayed()
        composeRule.onNodeWithText(priyasRating.review).assertIsDisplayed()
        composeRule.onNodeWithText("Edit rating").assertIsDisplayed()
        composeRule.onNodeWithTag(RatingTags.RATE_BUTTON).assertDoesNotExist()
    }

    // This checks that right after a successful submit, the thank-you message is shown.
    @Test
    fun justSubmitted_showsThanks() {
        show(RatingSectionUiState(canRate = true, myRating = priyasRating, justSubmitted = true))
        composeRule.onNodeWithTag(RatingTags.THANKS).assertIsDisplayed()
        composeRule.onNodeWithText("Thanks for your rating").assertIsDisplayed()
    }

    // This checks that tapping Rate this campsite asks to open the rating sheet.
    @Test
    fun tapRate_reportsClick() {
        var clicked = false
        show(RatingSectionUiState(canRate = true), onRateClick = { clicked = true })
        composeRule.onNodeWithTag(RatingTags.RATE_BUTTON).performClick()
        assertTrue(clicked)
    }

    // This checks that after an admin removed the user's review, the removed line shows under their stars
    // instead of the text, and they can still edit their rating.
    @Test
    fun removedReview_showsRemovedLine() {
        show(RatingSectionUiState(canRate = true, myRating = priyasRating.copy(review = "", reviewRemoved = true)))
        composeRule.onNodeWithTag(RatingTags.REVIEW_REMOVED).assertIsDisplayed()
        composeRule.onNodeWithText("Your review was removed for breaking the app policy.").assertIsDisplayed()
        composeRule.onNodeWithText(priyasRating.review).assertDoesNotExist()
        composeRule.onNodeWithTag(RatingTags.EDIT_BUTTON).assertIsDisplayed()
    }

    // This checks that other campers' reviews are listed with their name, date and text under a counted heading.
    @Test
    fun othersReviews_areListed() {
        show(RatingSectionUiState(canRate = true, reviews = listOf(avasReview)))
        composeRule.onNodeWithTag(RatingTags.REVIEWS_HEADING, useUnmergedTree = true).assertTextEquals("Reviews (1)")
        composeRule.onNodeWithTag(RatingTags.reviewItem("device-ava"), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Ava Chen", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Nov 2, 2026", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(avasReview.review, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(RatingTags.REVIEWS_EMPTY).assertDoesNotExist()
    }

    // This checks that only the user's own review has the "You" label, and Write a review is gone once they have one.
    @Test
    fun myReview_showsYouLabel() {
        show(
            RatingSectionUiState(
                canRate = true, myRating = priyasRating, reviews = listOf(priyasReview, avasReview)
            )
        )
        composeRule.onNodeWithTag(RatingTags.reviewMine("device-priya"), useUnmergedTree = true)
            .assertTextEquals("You")
        composeRule.onNodeWithTag(RatingTags.reviewMine("device-ava"), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag(RatingTags.WRITE_REVIEW).assertDoesNotExist()
    }

    // This checks that a campsite with no reviews shows the empty line under a heading with no count.
    @Test
    fun noReviews_showsEmptyState() {
        show(RatingSectionUiState(canRate = true))
        composeRule.onNodeWithTag(RatingTags.REVIEWS_HEADING).assertTextEquals("Reviews")
        composeRule.onNodeWithTag(RatingTags.REVIEWS_EMPTY)
            .assertTextEquals("No reviews yet. Be the first to share your experience.")
    }

    // This checks that someone who can't rate, like the owner, still sees the reviews but no way to rate or write one.
    @Test
    fun cannotRate_stillShowsReviews() {
        show(RatingSectionUiState(canRate = false, reviews = listOf(avasReview)))
        composeRule.onNodeWithTag(RatingTags.reviewItem("device-ava"), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(RatingTags.RATE_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(RatingTags.EDIT_BUTTON).assertDoesNotExist()
        composeRule.onNodeWithTag(RatingTags.WRITE_REVIEW).assertDoesNotExist()
    }

    // This checks that someone who gave stars only sees Write a review, and tapping it asks to open the rating sheet.
    @Test
    fun writeReviewButton_opensSheet() {
        var clicked = false
        show(
            RatingSectionUiState(canRate = true, myRating = priyasRating.copy(review = "")),
            onRateClick = { clicked = true }
        )
        composeRule.onNodeWithTag(RatingTags.WRITE_REVIEW).performClick()
        assertTrue(clicked)
    }
}
