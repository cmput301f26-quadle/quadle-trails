// edited by chitkarsh rathi for rolling lottery feature for wow factor
package com.example.trails.ui.testing

import androidx.lifecycle.SavedStateHandle
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.fake.TestUsers
import com.example.trails.data.model.Role
import com.example.trails.data.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TestingRoleViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val users = FakeUserRepository()
    private var activatedId: String? = null

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun freshLaunch_waitsForSelection() = runTest {
        val controller = TestingRoleViewModel(SavedStateHandle(), users, signIn = {}) { activatedId = it }
        advanceUntilIdle()
        assertFalse(controller.state.value.ready)
        assertNull(activatedId)
    }

    @Test fun everyRole_selectsItsUserAndRestoresTheRequestedMode() = runTest {
        for ((role, id) in listOf(
            Role.ENTRANT to TestUsers.ENTRANT_ID,
            Role.OWNER to TestUsers.OWNER_ID,
            Role.ADMIN to TestUsers.ADMIN_ID
        )) {
            users.updateActiveMode(id, Role.ENTRANT)
            val controller = TestingRoleViewModel(SavedStateHandle(), users, signIn = {}) {
                // Activation must happen only after the mode has been saved.
                activatedId = it
            }
            controller.selectRole(role)
            advanceUntilIdle()
            assertEquals(id, activatedId)
            assertEquals(role, users.getById(id)?.activeMode)
            assertTrue(controller.state.value.ready)
        }
    }

    @Test fun deletedSample_canBeSelectedAgain() = runTest {
        users.delete(TestUsers.OWNER_ID)
        val controller = TestingRoleViewModel(SavedStateHandle(), users, signIn = {}) { activatedId = it }
        controller.selectRole(Role.OWNER)
        advanceUntilIdle()
        assertTrue(controller.state.value.ready)
        assertEquals(Role.OWNER, users.getById(TestUsers.OWNER_ID)?.activeMode)
    }

    @Test fun savedSelection_restoresSessionAfterProcessDeath() = runTest {
        val saved = SavedStateHandle()
        val first = TestingRoleViewModel(saved, users, signIn = {}) { activatedId = it }
        first.selectRole(Role.ADMIN)
        advanceUntilIdle()
        activatedId = null
        val restored = TestingRoleViewModel(saved, FakeUserRepository(), signIn = {}) { activatedId = it }
        advanceUntilIdle()
        assertTrue(restored.state.value.ready)
        assertEquals(TestUsers.ADMIN_ID, activatedId)
    }

    @Test fun failure_keepsAppClosedAndAllowsRetry() = runTest {
        var fail = true
        val flaky = object : UserRepository by users {
            override suspend fun updateActiveMode(deviceId: String, mode: Role) {
                if (fail) error("Could not save mode")
                users.updateActiveMode(deviceId, mode)
            }
        }
        val controller = TestingRoleViewModel(SavedStateHandle(), flaky, signIn = {}) { activatedId = it }
        controller.selectRole(Role.ADMIN)
        advanceUntilIdle()
        assertTrue(controller.state.value.failed)
        assertFalse(controller.state.value.ready)
        assertNull(activatedId)
        fail = false
        controller.selectRole(Role.ADMIN)
        advanceUntilIdle()
        assertTrue(controller.state.value.ready)
        assertEquals(TestUsers.ADMIN_ID, activatedId)
    }

    @Test fun repeatedTaps_cannotStartTwoSessions() = runTest {
        val activations = mutableListOf<String>()
        val controller = TestingRoleViewModel(SavedStateHandle(), users, signIn = {}) { activations.add(it) }
        controller.selectRole(Role.OWNER)
        controller.selectRole(Role.ADMIN)
        advanceUntilIdle()
        assertEquals(listOf(TestUsers.OWNER_ID), activations)
    }

    // US 01.09.01: real device identity in a debug build

    // "This device" switches to the real identity and does not start a sample session.
    @Test fun thisDevice_usesRealIdentityWithoutTouchingSamples() = runTest {
        var deviceSelected = 0
        val controller = TestingRoleViewModel(
            SavedStateHandle(), users,
            useThisDevice = { deviceSelected++ },
            signIn = {},
            activateUser = { activatedId = it }
        )
        controller.selectThisDevice()
        advanceUntilIdle()
        assertEquals(1, deviceSelected)
        assertNull(activatedId)
        assertTrue(controller.state.value.ready)
        assertTrue(controller.state.value.usesDevice)
    }

    // "This device" is remembered if Android kills and restores the app.
    @Test fun thisDevice_restoredAfterProcessDeath() = runTest {
        val saved = SavedStateHandle()
        TestingRoleViewModel(saved, users, useThisDevice = {}, signIn = {}, activateUser = {}).selectThisDevice()
        var deviceSelected = 0
        val restored = TestingRoleViewModel(saved, users, useThisDevice = { deviceSelected++ }, signIn = {}, activateUser = {})
        advanceUntilIdle()
        assertEquals(1, deviceSelected)
        assertTrue(restored.state.value.usesDevice)
    }

    // Picking any sample role puts all three sample profiles back into an empty database.
    @Test fun anySampleRole_restoresAllMissingSampleProfiles() = runTest {
        val empty = FakeUserRepository(emptyList())
        val controller = TestingRoleViewModel(SavedStateHandle(), empty, signIn = {}) { activatedId = it }
        controller.selectRole(Role.ENTRANT)
        advanceUntilIdle()
        for (sample in TestUsers.all) assertNotNull(empty.getById(sample.deviceId))
    }

    // Firebase session for sample users, so rules that need request.auth work

    @Test fun sampleRole_signsInToFirebaseBeforeStartingTheSession() = runTest {
        val order = mutableListOf<String>()
        val controller = TestingRoleViewModel(
            SavedStateHandle(), users,
            signIn = { order.add("signIn") },
            activateUser = { order.add("activate") }
        )
        controller.selectRole(Role.OWNER)
        advanceUntilIdle()
        assertEquals(listOf("signIn", "activate"), order)
        assertTrue(controller.state.value.ready)
    }

    @Test fun sampleRole_signInFailure_stillStartsTheSession() = runTest {
        val controller = TestingRoleViewModel(
            SavedStateHandle(), users,
            signIn = { throw java.io.IOException("offline") },
            activateUser = { activatedId = it }
        )
        controller.selectRole(Role.ENTRANT)
        advanceUntilIdle()
        assertTrue(controller.state.value.ready)
        assertEquals(TestUsers.ENTRANT_ID, activatedId)
    }

    @Test fun thisDevice_doesNotUseTheSampleSignIn() = runTest {
        var signIns = 0
        val controller = TestingRoleViewModel(
            SavedStateHandle(), users,
            useThisDevice = {},
            signIn = { signIns++ },
            activateUser = {}
        )
        controller.selectThisDevice()
        advanceUntilIdle()
        assertEquals(0, signIns)
        assertTrue(controller.state.value.usesDevice)
    }

    // rolling lottery feature: verify activating second sample camper (alex) in entrant mode
    @Test fun selectSecondCamper_activatesEntrant2InEntrantMode() = runTest {
        val controller = TestingRoleViewModel(SavedStateHandle(), users, signIn = {}) { activatedId = it }
        controller.selectSecondCamper()
        advanceUntilIdle()
        assertEquals(TestUsers.ENTRANT_2_ID, activatedId)
        assertEquals(Role.ENTRANT, users.getById(TestUsers.ENTRANT_2_ID)?.activeMode)
        assertTrue(controller.state.value.ready)
    }
}
