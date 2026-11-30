// Unit tests for signing up on a new device (US 01.09.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the sign up ViewModel tests.
package com.example.trails.ui.profile

import com.example.trails.data.fake.FakeImageRepository
import com.example.trails.data.fake.FakeLotteryRepository
import com.example.trails.data.fake.FakeReservationContactRepository
import com.example.trails.data.fake.FakeReservationRepository
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.fake.FakeWaitlistRepository
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SignUpTest {

    private val testDispatcher = StandardTestDispatcher()
    private val deviceId = "firebase-uid-7a2f"

    private lateinit var repo: FlakyUserRepository
    private lateinit var viewModel: ProfileViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Builds the ViewModel for a device with [stored] profiles and keeps uiState collected. */
    private fun TestScope.start(stored: List<User> = emptyList(), serverFailure: Exception? = null): Job {
        repo = FlakyUserRepository(FakeUserRepository(stored))
        repo.serverFailure = serverFailure
        var names = 0
        viewModel = ProfileViewModel(
            repository = repo,
            deviceId = deviceId,
            lotteryRepository = FakeLotteryRepository(emptyList()),
            waitlistRepository = FakeWaitlistRepository(emptyList()),
            deleteIdentity = {},
            startNewSession = {},
            images = FakeImageRepository(),
            reservations = { FakeReservationRepository(emptyList()) },
            contacts = { FakeReservationContactRepository() },
            makeIdentity = { GeneratedIdentity("Name ${++names}", if (names % 2 == 0) Mascot.FOX else Mascot.BEAR) }
        )
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        return job
    }

    @Test
    fun newDevice_startsWithNoProfileAndAName() = runTest(testDispatcher) {
        val job = start()
        assertEquals(ProfileUiState.NoProfile, viewModel.uiState.value)
        assertEquals("Name 1", viewModel.signUpIdentity.value.name)
        assertNull(repo.getById(deviceId))
        job.cancel()
    }

    @Test
    fun reroll_changesTheNameAndSavesNothing() = runTest(testDispatcher) {
        val job = start()
        viewModel.onReroll()
        advanceUntilIdle()
        assertEquals("Name 2", viewModel.signUpIdentity.value.name)
        assertNull(repo.getById(deviceId))
        job.cancel()
    }

    @Test
    fun signUp_savesACamperUnderTheNameOnScreen() = runTest(testDispatcher) {
        val job = start()
        viewModel.onReroll()
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        val saved = repo.getById(deviceId)!!
        assertEquals("Name 2", saved.name)
        assertEquals("Name 2", saved.generatedName)
        assertEquals("fox", saved.mascot)
        assertEquals("", saved.email)
        assertEquals(listOf(Role.ENTRANT), saved.roles)
        assertNotNull(saved.createdAt)
        assertEquals(SaveState.Saved, viewModel.signUpState.value)
        assertEquals(ProfileUiState.Loaded(saved), viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun doubleTap_signsUpOnceAndLocksTheName() = runTest(testDispatcher) {
        val job = start()
        viewModel.onSignUpClicked()
        viewModel.onSignUpClicked()
        viewModel.onReroll()
        advanceUntilIdle()

        assertEquals(1, repo.signUps)
        assertEquals("Name 1", repo.getById(deviceId)?.name)
        job.cancel()
    }

    @Test
    fun failure_keepsTheName_andRetryWorks() = runTest(testDispatcher) {
        val job = start()
        repo.signUpFailure = IOException("offline")
        viewModel.onSignUpClicked()
        advanceUntilIdle()
        assertEquals(SaveState.Failed("offline"), viewModel.signUpState.value)
        assertEquals("Name 1", viewModel.signUpIdentity.value.name)
        assertNull(repo.getById(deviceId))

        repo.signUpFailure = null
        viewModel.onSignUpClicked()
        advanceUntilIdle()
        assertEquals("Name 1", repo.getById(deviceId)?.name)
        job.cancel()
    }

    @Test
    fun noAnswer_failsAfterTheTimeout() = runTest(testDispatcher) {
        val job = start()
        repo.signUpDelayMs = SIGN_UP_TIMEOUT_MS * 2
        viewModel.onSignUpClicked()
        advanceUntilIdle()
        assertEquals(SaveState.Failed(null), viewModel.signUpState.value)
        job.cancel()
    }

    @Test
    fun returningDevice_opensItsProfile_evenWithoutAnEmail() = runTest(testDispatcher) {
        val stored = User(deviceId = deviceId, name = "Mossy Otter")
        val job = start(listOf(stored))
        assertEquals(ProfileUiState.Loaded(stored), viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun offlineWithNothingCached_showsErrorNotSignUp() = runTest(testDispatcher) {
        val job = start(serverFailure = IOException("offline"))
        assertEquals(ProfileUiState.Error("offline"), viewModel.uiState.value)

        repo.serverFailure = null
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(ProfileUiState.NoProfile, viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun oldEmptyProfile_mustSignUp_andKeepsItsRoles() = runTest(testDispatcher) {
        val job = start(listOf(User(deviceId = deviceId, roles = listOf(Role.ENTRANT, Role.OWNER), activeMode = Role.OWNER)))
        assertEquals(ProfileUiState.NoProfile, viewModel.uiState.value)

        viewModel.onSignUpClicked()
        advanceUntilIdle()

        val saved = repo.getById(deviceId)!!
        assertEquals("Name 1", saved.name)
        assertEquals("bear", saved.mascot)
        assertEquals(listOf(Role.ENTRANT, Role.OWNER), saved.roles)
        assertEquals(Role.OWNER, saved.activeMode)
        job.cancel()
    }

    @Test
    fun repositorySignUp_neverOverwritesANamedProfile() = runTest(testDispatcher) {
        val stored = User(deviceId = deviceId, name = "Priya Sharma", email = "p@example.com")
        val users = FakeUserRepository(listOf(stored))
        users.signUp(newProfileFor(deviceId, GeneratedIdentity("Mossy Fox", Mascot.FOX)))
        assertEquals(stored, users.getById(deviceId))
    }
}
