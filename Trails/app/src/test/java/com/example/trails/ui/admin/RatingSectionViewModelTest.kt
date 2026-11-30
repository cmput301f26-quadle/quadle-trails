// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.13.01, 01.13.02
// PURPOSE: Unit tests for how RatingSectionViewModel combines the campsite, its ratings, the user
//   profiles and the sheet into one state.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.fake.FakeCampsiteRepository
import com.example.trails.data.fake.FakeRatingRepository
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Rating
import com.example.trails.data.model.User
import com.example.trails.data.repository.UserRepository
import com.google.firebase.Timestamp
import java.io.IOException
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.awaitCancellation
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
class RatingSectionViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val pines = Campsite(id = "jasper-pines", ownerId = "device-maya", name = "Jasper Pines")
    private val priya = User(deviceId = "device-priya", name = "Priya Sharma")
    private val ava = User(deviceId = "device-ava", name = "Ava Chen")
    private val priyasRating = Rating(
        userId = "device-priya", campsiteId = "jasper-pines", score = 4,
        review = "Clean washrooms.", createdAt = Timestamp(Date(1_000_000L))
    )
    private val avasRating = Rating(
        userId = "device-ava", campsiteId = "jasper-pines", score = 5,
        review = "Woke up to elk.", createdAt = Timestamp(Date(2_000_000L))
    )

    private lateinit var campsites: FakeCampsiteRepository
    private lateinit var ratings: FakeRatingRepository
    private lateinit var users: FakeUserRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        campsites = FakeCampsiteRepository(initial = listOf(pines))
        ratings = FakeRatingRepository(initial = listOf(priyasRating, avasRating))
        users = FakeUserRepository(initial = listOf(priya, ava))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        userId: String = "device-priya",
        campsiteId: String = "jasper-pines",
        userRepository: UserRepository = users
    ) = RatingSectionViewModel(
        campsiteId = campsiteId,
        userId = userId,
        ratingRepository = ratings,
        campsiteRepository = campsites,
        userRepository = userRepository
    )

    /** Keeps the state collected for the whole test, as the screen would, then returns the view model. */
    private fun TestScope.watched(vm: RatingSectionViewModel): RatingSectionViewModel {
        vm.state.launchIn(backgroundScope)
        testScheduler.runCurrent()
        return vm
    }

    /** A user repository whose profile list is [profiles] and everything else is the fake's. */
    private fun usersWith(profiles: Flow<List<User>>): UserRepository =
        object : UserRepository by users {
            override fun observeAll(): Flow<List<User>> = profiles
        }

    // This checks that nothing is loaded and nobody can rate before the state is watched.
    @Test
    fun notWatchedYet_isLoading() = runTest(dispatcher) {
        assertEquals(RatingSectionUiState(isLoading = true), viewModel().state.value)
    }

    // This checks that a camper's own rating and everyone's reviews are filled in, theirs first, with names.
    @Test
    fun loaded_fillsMyRatingAndNamedReviews() = runTest(dispatcher) {
        val state = watched(viewModel()).state.value
        assertFalse(state.isLoading)
        assertTrue(state.canRate)
        assertEquals(priyasRating, state.myRating)
        assertEquals(listOf("Priya Sharma", "Ava Chen"), state.reviews.map { it.reviewerName })
        assertEquals(listOf(true, false), state.reviews.map { it.isMine })
    }

    // This checks that the campsite's owner can't rate but still gets the reviews.
    @Test
    fun owner_cannotRateButGetsReviews() = runTest(dispatcher) {
        val state = watched(viewModel(userId = "device-maya")).state.value
        assertFalse(state.canRate)
        assertNull(state.myRating)
        assertEquals(listOf("device-ava", "device-priya"), state.reviews.map { it.userId })
    }

    // This checks that a campsite that doesn't exist can't be rated and has no reviews.
    @Test
    fun missingCampsite_cannotRate() = runTest(dispatcher) {
        val state = watched(viewModel(campsiteId = "gone")).state.value
        assertFalse(state.isLoading)
        assertFalse(state.canRate)
        assertTrue(state.reviews.isEmpty())
    }

    // This checks that profiles that never load don't hold up rating or the reviews, which show as "Camper".
    @Test
    fun profilesNeverLoad_stillShowsRatingAndReviews() = runTest(dispatcher) {
        val state = watched(viewModel(userRepository = usersWith(flow { awaitCancellation() }))).state.value
        assertTrue(state.canRate)
        assertEquals(priyasRating, state.myRating)
        assertEquals(listOf("Camper", "Camper"), state.reviews.map { it.reviewerName })
    }

    // This checks that a failed profile load doesn't crash the section; reviewers show as "Camper".
    @Test
    fun profilesFail_stillShowsRatingAndReviews() = runTest(dispatcher) {
        val failing = usersWith(flow { throw IOException("no network") })
        val state = watched(viewModel(userRepository = failing)).state.value
        assertTrue(state.canRate)
        assertEquals(listOf("Camper", "Camper"), state.reviews.map { it.reviewerName })
    }

    // This checks that a reviewer's new name shows without reopening the page.
    @Test
    fun profileRenamed_updatesReviewerName() = runTest(dispatcher) {
        val vm = watched(viewModel())
        users.save(ava.copy(name = "Ava Wong"))
        testScheduler.runCurrent()
        assertEquals("Ava Wong", vm.state.value.reviews.last().reviewerName)
    }

    // This checks that another camper's review appears without reopening the page.
    @Test
    fun otherCamperPosts_addsTheirReview() = runTest(dispatcher) {
        ratings.delete("jasper-pines", "device-ava")
        val vm = watched(viewModel())
        assertEquals(listOf("device-priya"), vm.state.value.reviews.map { it.userId })
        ratings.save(avasRating)
        testScheduler.runCurrent()
        assertEquals(listOf("device-priya", "device-ava"), vm.state.value.reviews.map { it.userId })
    }

    // This checks that a review an admin removes leaves the list, while the camper's rating stays.
    @Test
    fun adminRemovesMyReview_leavesListButKeepsRating() = runTest(dispatcher) {
        val vm = watched(viewModel())
        ratings.save(priyasRating.copy(review = "", reviewRemoved = true))
        testScheduler.runCurrent()
        assertEquals(listOf("device-ava"), vm.state.value.reviews.map { it.userId })
        assertTrue(vm.state.value.myRating!!.reviewRemoved)
    }

    // This checks that opening the sheet starts from the saved rating and keeps the reviews in the state.
    @Test
    fun openSheet_prefillsDraftAndKeepsReviews() = runTest(dispatcher) {
        val vm = watched(viewModel())
        vm.onOpenSheet()
        testScheduler.runCurrent()
        val state = vm.state.value
        assertTrue(state.isSheetOpen)
        assertEquals(4, state.draftScore)
        assertEquals("Clean washrooms.", state.draftReview)
        assertEquals(2, state.reviews.size)
    }

    // This checks that submitting from the sheet closes it and puts the new review first, marked as mine.
    @Test
    fun submit_addsMyReviewFirst() = runTest(dispatcher) {
        ratings.delete("jasper-pines", "device-priya")
        val vm = watched(viewModel())
        vm.onOpenSheet()
        vm.onStarClick(3)
        vm.onReviewChange("Nice and quiet.")
        vm.onSubmit()
        testScheduler.runCurrent()
        val state = vm.state.value
        assertFalse(state.isSheetOpen)
        assertTrue(state.justSubmitted)
        assertEquals("Nice and quiet.", state.reviews.first().review)
        assertTrue(state.reviews.first().isMine)
        assertEquals(2, state.reviews.size)
    }
}
