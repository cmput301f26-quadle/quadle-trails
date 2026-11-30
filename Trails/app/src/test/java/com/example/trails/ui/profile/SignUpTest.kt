// Unit tests for signing up on a new device (US 01.09.01, 01.07.03, 01.08.02).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the sign up ViewModel tests.
package com.example.trails.ui.profile

import com.example.trails.data.fake.FakeImageRepository
import com.example.trails.data.fake.FakeLotteryRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SignUpTest {

    private val testDispatcher = StandardTestDispatcher()
    private val deviceId = "firebase-uid-7a2f"
    private val picked = "content://media/picker/0/7"

    private lateinit var repo: FlakyUserRepository
    private lateinit var images: FakeImageRepository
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
    private fun TestScope.start(stored: List<User> = emptyList()): Job {
        repo = FlakyUserRepository(FakeUserRepository(stored))
        images = FakeImageRepository()
        viewModel = ProfileViewModel(
            repository = repo,
            deviceId = deviceId,
            lotteryRepository = FakeLotteryRepository(emptyList()),
            waitlistRepository = FakeWaitlistRepository(emptyList()),
            deleteIdentity = {},
            startNewSession = {},
            images = images,
            reservations = { FakeReservationRepository(emptyList()) }
        )
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        return job
    }

    private fun fillIn(name: String = "Aarav Kapoor", email: String = "aarav@example.com", phone: String = "") {
        viewModel.onNameChange(name)
        viewModel.onEmailChange(email)
        viewModel.onPhoneChange(phone)
    }

    @Test
    fun newDevice_startsWithNoProfile() = runTest(testDispatcher) {
        val job = start()
        assertEquals(ProfileUiState.NoProfile, viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun signUp_savesTheDetailsUnderTheDeviceId() = runTest(testDispatcher) {
        val job = start()
        fillIn(name = "  Aarav Kapoor ", phone = "780-555-0100")
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        val saved = repo.getById(deviceId)
        assertNotNull(saved)
        assertEquals("Aarav Kapoor", saved!!.name)
        assertEquals("aarav@example.com", saved.email)
        assertEquals("780-555-0100", saved.phone)
        assertEquals(listOf(Role.ENTRANT), saved.roles)
        assertEquals(SaveState.Saved, viewModel.saveState.value)
        assertEquals(ProfileUiState.Loaded(saved), viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun signUp_withInvalidEmail_savesNothing() = runTest(testDispatcher) {
        val job = start()
        fillIn(email = "aarav-at-example")
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        assertNull(repo.getById(deviceId))
        assertEquals(ProfileFieldError.EMAIL_INVALID, viewModel.errors.value.email)
        assertEquals(ProfileUiState.NoProfile, viewModel.uiState.value)
        job.cancel()
    }

    @Test
    fun signUp_withPhoto_uploadsItAndSavesItsUrl() = runTest(testDispatcher) {
        val job = start()
        fillIn()
        viewModel.onSignUpPhotoPicked(picked)
        assertEquals(picked, viewModel.signUpPhoto.value)
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        assertEquals(picked, repo.getById(deviceId)?.profileImageUrl)
        assertNull(viewModel.signUpPhoto.value)
        job.cancel()
    }

    @Test
    fun removedPhoto_isNotUploaded() = runTest(testDispatcher) {
        val job = start()
        fillIn()
        viewModel.onSignUpPhotoPicked(picked)
        viewModel.onSignUpPhotoRemoved()
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        assertNull(repo.getById(deviceId)?.profileImageUrl)
        assertTrue(images.listAll().isEmpty())
        job.cancel()
    }

    @Test
    fun saveFailure_keepsTheFormAndRemovesTheUploadedPhoto() = runTest(testDispatcher) {
        val job = start()
        fillIn()
        viewModel.onSignUpPhotoPicked(picked)
        repo.saveFailure = IOException("offline")
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        assertEquals(SaveState.Failed("offline"), viewModel.saveState.value)
        assertEquals("Aarav Kapoor", viewModel.form.value.name)
        assertEquals(listOf(picked), images.deleted)
        assertNull(repo.getById(deviceId))
        job.cancel()
    }

    @Test
    fun uploadFailure_savesNoProfile() = runTest(testDispatcher) {
        val job = start()
        fillIn()
        viewModel.onSignUpPhotoPicked(picked)
        images.uploadFailure = IOException("storage down")
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        assertEquals(SaveState.Failed("storage down"), viewModel.saveState.value)
        assertNull(repo.getById(deviceId))
        job.cancel()
    }

    @Test
    fun oldEmptyProfile_mustSignUp_andKeepsItsRoles() = runTest(testDispatcher) {
        val job = start(listOf(User(deviceId = deviceId, roles = listOf(Role.ENTRANT, Role.OWNER), activeMode = Role.OWNER)))
        assertEquals(ProfileUiState.NoProfile, viewModel.uiState.value)

        fillIn()
        viewModel.onSignUpClicked()
        advanceUntilIdle()

        val saved = repo.getById(deviceId)!!
        assertEquals("Aarav Kapoor", saved.name)
        assertEquals(listOf(Role.ENTRANT, Role.OWNER), saved.roles)
        assertEquals(ProfileUiState.Loaded(saved), viewModel.uiState.value)
        job.cancel()
    }
}
