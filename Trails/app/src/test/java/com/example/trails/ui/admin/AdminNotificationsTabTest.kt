// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: Unit tests that the admin sees every notification, whoever it was sent to and whatever
//   its type, and that only someone acting as an admin gets that view.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.fake.FakeNotificationRepository
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.fake.TestUsers
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.UserRepository
import com.example.trails.ui.notification.NotificationsTabViewModel
import com.example.trails.ui.notification.NotificationsUiState
import com.google.firebase.Timestamp
import java.io.IOException
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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
class AdminNotificationsTabTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun note(recipient: String, type: NotificationType, atMs: Long) =
        Notification(recipient = recipient, title = "$type", timestamp = Timestamp(Date(atMs)), type = type)

    private val camperWin = note(TestUsers.ENTRANT_ID, NotificationType.LOTTERY_SINGLE, 1_000)
    private val camperBooking = note(TestUsers.ENTRANT_ID, NotificationType.RESERVE_CONFIRM, 2_000)
    private val ownerImage = note(TestUsers.OWNER_ID, NotificationType.IMAGE_REMOVED, 3_000)
    private val adminCopy = note(TestUsers.ADMIN_ID, NotificationType.RATING_REMOVED, 4_000)
    private val removedUsers = note("device-removed", NotificationType.PROFILE_REMOVED, 5_000)
    private val everything = listOf(camperWin, camperBooking, ownerImage, adminCopy, removedUsers)

    private fun TestScope.logOf(repository: FakeNotificationRepository): NotificationLogViewModel =
        NotificationLogViewModel(repository, FakeUserRepository()).also { it.state.launchIn(backgroundScope) }

    private fun NotificationLogViewModel.shown() =
        (state.value as NotificationLogUiState.Loaded).items.map { it.notification }

    // This checks that the admin's list has the camper's, owner's, admin's and a removed user's
    // notifications, newest first, with names for everyone who still has a profile.
    @Test
    fun log_showsEveryRecipient() = runTest(dispatcher) {
        val log = logOf(FakeNotificationRepository(everything))
        assertEquals(everything.reversed(), log.shown())
        val names = (log.state.value as NotificationLogUiState.Loaded).items.map { it.recipientName }
        fun name(id: String) = TestUsers.all.single { it.deviceId == id }.name
        assertEquals(
            listOf(
                "an unknown user", name(TestUsers.ADMIN_ID), name(TestUsers.OWNER_ID),
                name(TestUsers.ENTRANT_ID), name(TestUsers.ENTRANT_ID)
            ),
            names
        )
    }

    // This checks that a notification of every type is listed, so no type is left out of the log.
    @Test
    fun log_showsEveryType() = runTest(dispatcher) {
        val one = NotificationType.entries.mapIndexed { i, type -> note(TestUsers.ENTRANT_ID, type, i * 1_000L) }
        assertEquals(NotificationType.entries.toSet(), logOf(FakeNotificationRepository(one)).shown().map { it.type }.toSet())
    }

    // This checks that a notification sent while the log is open appears by itself, whoever it's for.
    @Test
    fun log_updatesLive() = runTest(dispatcher) {
        val repository = FakeNotificationRepository(emptyList())
        val log = logOf(repository)
        assertTrue(log.shown().isEmpty())
        repository.sendNotif(TestUsers.ENTRANT_ID, "To camper", "", NotificationType.OWNER_MESSAGE, null)
        repository.sendNotif(TestUsers.OWNER_ID, "To owner", "", NotificationType.IMAGE_REMOVED, null)
        assertEquals(setOf("To camper", "To owner"), log.shown().map { it.title }.toSet())
    }

    // This checks that Moderation lists all five kinds of removal and nothing else.
    @Test
    fun log_moderation_listsEveryRemoval() = runTest(dispatcher) {
        val one = NotificationType.entries.mapIndexed { i, type -> note(TestUsers.ADMIN_ID, type, i * 1_000L) }
        val log = logOf(FakeNotificationRepository(one))
        log.onFilterChange(NotificationLogFilter.MODERATION)
        assertEquals(
            setOf(
                NotificationType.IMAGE_REMOVED, NotificationType.PROFILE_REMOVED, NotificationType.CAMPSITE_REMOVED,
                NotificationType.RATING_REMOVED, NotificationType.REVIEW_REMOVED
            ),
            log.shown().map { it.type }.toSet()
        )
    }

    // This checks that Mine (and a camper's or owner's own tab) still has only that user's notifications.
    @Test
    fun ownTab_showsOnlyOwn() = runTest(dispatcher) {
        fun own(id: String): List<Notification> {
            val tab = NotificationsTabViewModel(id, FakeNotificationRepository(everything), syncLotteryResults = {})
            return (tab.uiState.value as NotificationsUiState.Loaded).items
        }
        assertEquals(listOf(adminCopy), own(TestUsers.ADMIN_ID))
        assertEquals(listOf(ownerImage), own(TestUsers.OWNER_ID))
        assertEquals(listOf(camperBooking, camperWin), own(TestUsers.ENTRANT_ID))
    }

    // This checks that holding the admin role isn't enough: the user must be in admin mode, and a
    // user without the role never counts, even if their mode says admin.
    @Test
    fun isActingAsAdmin_needsRoleAndMode() {
        val both = User(roles = listOf(Role.ENTRANT, Role.ADMIN), activeMode = Role.ADMIN)
        assertTrue(isActingAsAdmin(both))
        assertFalse(isActingAsAdmin(both.copy(activeMode = Role.ENTRANT)))
        assertFalse(isActingAsAdmin(both.copy(roles = listOf(Role.ENTRANT))))
        assertFalse(isActingAsAdmin(null))
    }

    // This checks that the tab follows a mode switch without being reopened.
    @Test
    fun adminMode_followsModeSwitch() = runTest(dispatcher) {
        val users = FakeUserRepository(
            listOf(User(deviceId = "me", roles = listOf(Role.ENTRANT, Role.ADMIN), activeMode = Role.ENTRANT))
        )
        val mode = AdminModeViewModel("me", users)
        assertNull(mode.isAdmin.value)
        mode.isAdmin.launchIn(backgroundScope)
        assertEquals(false, mode.isAdmin.value)
        users.updateActiveMode("me", Role.ADMIN)
        assertEquals(true, mode.isAdmin.value)
    }

    // This checks that a profile that can't be read is treated as not an admin instead of crashing.
    @Test
    fun adminMode_readFails_isNotAdmin() = runTest(dispatcher) {
        val broken = object : UserRepository by FakeUserRepository() {
            override fun observe(deviceId: String): Flow<User?> = flow { throw IOException("denied") }
        }
        val mode = AdminModeViewModel("me", broken)
        mode.isAdmin.launchIn(backgroundScope)
        assertEquals(false, mode.isAdmin.value)
    }
}
