// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.09.01, 03.10.01, 03.01.01
// PURPOSE: Unit tests for the admin Campsite page's controller: what the admin, the public reviews
//   list and the campsite's average show after a rating or a review is removed.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.fake.FakeCampsiteRepository
import com.example.trails.data.fake.FakeImageRepository
import com.example.trails.data.fake.FakeLotteryRepository
import com.example.trails.data.fake.FakeNotificationRepository
import com.example.trails.data.fake.FakeRatingRepository
import com.example.trails.data.fake.FakeReportRepository
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.fake.FakeWaitlistRepository
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Rating
import com.example.trails.data.model.User
import com.example.trails.data.repository.RatingRepository
import com.google.firebase.Timestamp
import java.io.IOException
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminCampsiteViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val priya = Rating("device-priya", "pines", 1, "Rude words", Timestamp(Date(1_000)))
    private val ava = Rating("device-ava", "pines", 5, "Lovely", Timestamp(Date(2_000)))

    private val campsites = FakeCampsiteRepository(
        initial = listOf(
            Campsite(id = "pines", ownerId = "device-maya", name = "Jasper Pines", ratingAverage = 3.0, ratingCount = 2)
        )
    )
    private val users = FakeUserRepository(
        initial = listOf(
            User(deviceId = "device-priya", name = "Priya Sharma"), User(deviceId = "device-ava", name = "Ava Chen"),
            User(deviceId = "device-maya", name = "Maya Thompson")
        )
    )
    private val ratings = FakeRatingRepository(initial = listOf(priya, ava))
    private val notifications = FakeNotificationRepository(initial = emptyList())
    private val lotteries = FakeLotteryRepository(initial = emptyList())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.page(ratingRepository: RatingRepository = ratings): AdminCampsiteViewModel {
        val reports = FakeReportRepository(initial = emptyList())
        val vm = AdminCampsiteViewModel(
            "pines", campsites, users, lotteries, ratingRepository,
            AdminRemoval(
                campsites, lotteries, FakeWaitlistRepository(initial = emptyList()), users, reports, ratingRepository,
                FakeImageRepository(), notifications, { "device-jordan" }
            ),
            "device-jordan", AdminFlagging(reports)
        )
        vm.state.launchIn(backgroundScope)
        return vm
    }

    private fun AdminCampsiteViewModel.loaded() = state.value as AdminCampsiteUiState.Loaded

    private suspend fun publicReviews() =
        buildCampsiteReviews(ratings.observeForCampsite("pines").first(), users.observeAll().first(), "device-maya")

    // This checks that the page lists every rating with its reviewer, and nothing is removed until
    // the admin confirms.
    @Test
    fun removeRating_needsConfirmation() = runTest(dispatcher) {
        val page = page()
        assertEquals(listOf("Ava Chen", "Priya Sharma"), page.loaded().ratings.map { it.reviewerName })
        page.onConfirmRemoveRating() // no dialog open
        page.onRemoveRatingClick("device-priya")
        assertEquals("device-priya", page.ratingRemoveState.value.confirmingUserId)
        page.onDismiss()
        assertNull(page.ratingRemoveState.value.confirmingUserId)
        page.onConfirmRemoveRating()
        assertEquals(2, page.loaded().ratings.size)
    }

    // US 03.09.01: a confirmed removal takes the rating off the admin page and the public reviews,
    // recalculates the average and count, leaves other ratings alone and notifies the admin.
    @Test
    fun removeRating_goneEverywhereAndAverageUpdated() = runTest(dispatcher) {
        val page = page()
        page.onRemoveRatingClick("device-priya")
        page.onConfirmRemoveRating()
        assertEquals(AdminRatingRemoveState(), page.ratingRemoveState.value)
        assertEquals(listOf(ava), page.loaded().ratings.map { it.rating })
        assertEquals(listOf("device-ava"), publicReviews().map { it.userId })
        assertEquals(5.0, page.loaded().campsite.ratingAverage, 0.0)
        assertEquals(1, page.loaded().campsite.ratingCount)
        assertEquals(NotificationType.RATING_REMOVED, notifications.getNotif("device-jordan").single().type)
    }

    // US 03.10.01: a confirmed review removal hides the text from the admin page and the public
    // reviews but keeps the stars, average and count, and notifies the admin.
    @Test
    fun removeReview_textGoneStarsStay() = runTest(dispatcher) {
        val page = page()
        page.onRemoveReviewClick("device-priya")
        assertTrue(page.ratingRemoveState.value.reviewOnly)
        page.onConfirmRemoveReview()
        val kept = page.loaded().ratings.single { it.rating.userId == "device-priya" }.rating
        assertEquals("", kept.review)
        assertTrue(kept.reviewRemoved)
        assertEquals(1, kept.score)
        assertEquals(listOf("device-ava"), publicReviews().map { it.userId })
        assertEquals(3.0, page.loaded().campsite.ratingAverage, 0.0)
        assertEquals(2, page.loaded().campsite.ratingCount)
        assertFalse(page.ratingRemoveState.value.failed)
        assertEquals(NotificationType.REVIEW_REMOVED, notifications.getNotif("device-jordan").single().type)
    }

    // This checks that the Remove button of one dialog never does the other dialog's removal.
    @Test
    fun dialogsDontMixUp() = runTest(dispatcher) {
        val page = page()
        page.onRemoveReviewClick("device-priya")
        page.onConfirmRemoveRating()
        page.onRemoveRatingClick("device-priya")
        page.onConfirmRemoveReview()
        assertEquals(listOf(ava, priya), page.loaded().ratings.map { it.rating })
    }

    // This checks that failed removals show an error, keep the rating and tell nobody, and that the
    // rating can still be removed afterwards.
    @Test
    fun failure_showsErrorAndCanRetry() = runTest(dispatcher) {
        var offline = true
        val flaky = object : RatingRepository by ratings {
            override suspend fun save(rating: Rating) = if (offline) throw IOException("offline") else ratings.save(rating)
            override suspend fun delete(campsiteId: String, userId: String) =
                if (offline) throw IOException("offline") else ratings.delete(campsiteId, userId)
        }
        val page = page(flaky)
        page.onRemoveReviewClick("device-priya")
        page.onConfirmRemoveReview()
        assertTrue(page.ratingRemoveState.value.failed)
        page.onRemoveRatingClick("device-priya")
        page.onConfirmRemoveRating()
        assertTrue(page.ratingRemoveState.value.failed)
        assertEquals(priya, ratings.getRating("pines", "device-priya"))
        assertTrue(notifications.getNotif("device-jordan").isEmpty())

        offline = false
        page.onRemoveRatingClick("device-priya")
        page.onConfirmRemoveRating()
        assertNull(ratings.getRating("pines", "device-priya"))
        assertFalse(page.ratingRemoveState.value.failed)
    }

    // US 03.01.01: this checks that removing the campsite finishes and notifies the admin.
    @Test
    fun removeCampsite_removedAndAdminNotified() = runTest(dispatcher) {
        val page = page()
        page.onConfirmRemove()
        assertTrue(page.removeState.value.removed)
        assertEquals(AdminCampsiteUiState.NotFound, page.state.value)
        assertEquals(NotificationType.CAMPSITE_REMOVED, notifications.getNotif("device-jordan").single().type)
    }
}
