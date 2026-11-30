// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: Unit tests for FakeNotificationRepository.observeAll(), which feeds the admin's log.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.fake

import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/** Unit tests for observing every user's notifications. */
class FakeNotificationRepositoryObserveAllTest {

    private val priyaWon = Notification(
        recipient = TestUsers.ENTRANT_ID,
        title = "You've won the lottery for Tunnel Mountain Site 14",
        timestamp = Timestamp(Date(1_000)),
        type = NotificationType.LOTTERY_SINGLE
    )
    private val danielConfirmed = Notification(
        recipient = TestUsers.OWNER_ID,
        title = "Reservation Confirmed",
        timestamp = Timestamp(Date(3_000)),
        type = NotificationType.RESERVE_CONFIRM
    )
    private val morganMessage = Notification(
        recipient = TestUsers.ADMIN_ID,
        title = "Lottery draw date update",
        timestamp = Timestamp(Date(2_000)),
        type = NotificationType.OWNER_MESSAGE
    )

    // This checks that notifications to different users all come back, not just one user's.
    @Test
    fun allUsersNotifications_returned() = runBlocking {
        val repo = FakeNotificationRepository(listOf(priyaWon, danielConfirmed, morganMessage))
        val recipients = repo.observeAll().first().map { it.recipient }.toSet()
        assertEquals(setOf(TestUsers.ENTRANT_ID, TestUsers.OWNER_ID, TestUsers.ADMIN_ID), recipients)
    }

    // This checks that the newest notification comes first, whatever order they were stored in.
    @Test
    fun newestFirst() = runBlocking {
        val repo = FakeNotificationRepository(listOf(priyaWon, danielConfirmed, morganMessage))
        assertEquals(listOf(danielConfirmed, morganMessage, priyaWon), repo.observeAll().first())
    }

    // This checks that with nothing sent yet the list is empty.
    @Test
    fun emptyRepository_emptyList() = runBlocking {
        assertTrue(FakeNotificationRepository(emptyList()).observeAll().first().isEmpty())
    }
}
