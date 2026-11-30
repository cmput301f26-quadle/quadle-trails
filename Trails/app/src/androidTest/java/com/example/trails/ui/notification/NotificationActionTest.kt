// bugs were fixed by chitkarsh rathi
// OWNER: Chitkarsh (chitkarshrathi) — Notifications Action Buttons Test
// PURPOSE: Verify that lottery win notifications render action buttons matching Figma 367:2409.
// OUTSTANDING ISSUES: None.

package com.example.trails.ui.notification

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.fake.FakeReservationRepository
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.example.trails.ui.theme.TrailsTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationActionTest {

    @get:Rule
    val composeRule = createComposeRule()

    // bug fixed by chitkarsh rathi: verify single-site win notification shows select dates button
    @Test
    fun lotterySingleWin_showsSelectDatesButton() {
        var clicked = false
        val singleWin = Notification(
            recipient = "test-user",
            title = "You've won the lottery for Banff",
            content = "Select your dates to complete booking.",
            type = NotificationType.LOTTERY_SINGLE,
            lotteryId = "lottery-1",
            campsiteId = "campsite-1",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(singleWin)
                )
            }
        }

        composeRule.onNodeWithText("Select Dates").assertIsDisplayed()
    }

    // bug fixed by chitkarsh rathi: verify multi-site win notification shows choose site button
    @Test
    fun lotteryMultiWin_showsChooseSiteButton() {
        val multiWin = Notification(
            recipient = "test-user",
            title = "You're a multi site winner!",
            content = "Select which campsite and dates to book.",
            type = NotificationType.LOTTERY_MULTI,
            lotteryId = "lottery-multi",
            campsiteId = "campsite-1",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(multiWin)
                )
            }
        }

        composeRule.onNodeWithText("Choose Site").assertIsDisplayed()
    }

    // bug fixed by chitkarsh rathi: verify single-site won lottery notification displays title and select dates button
    @Test
    fun singleSiteWonNotification_displaysTitleAndSelectDatesButton() {
        val wonNotification = Notification(
            recipient = "test-user",
            title = "You've won the lottery for Tunnel Mountain Site 14",
            content = "May long weekend\nYour next trip is one step closer. Select your dates to complete your booking.",
            type = NotificationType.LOTTERY_SINGLE,
            lotteryId = "lottery-banff-spring",
            campsiteId = "campsite-banff-tunnel",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(wonNotification)
                )
            }
        }

        composeRule.onNodeWithText("You've won the lottery for Tunnel Mountain Site 14").assertIsDisplayed()
        composeRule.onNodeWithText("Select Dates").assertIsDisplayed()
    }

    // bug fixed by chitkarsh rathi: verify reserve card renders with proper guest and total price
    @Test
    fun reserveCard_rendersProperGuestAndPriceText() {
        val reservation = Reservation(
            id = "res-test",
            userId = "test-user",
            campsiteId = "campsite-test",
            lotteryId = "lottery-test",
            startDate = Timestamp(java.util.Date(1_700_000_000_000L)),
            endDate = Timestamp(java.util.Date(1_700_172_800_000L)),
            partySize = 4,
            totalPrice = 130.0,
            status = ReservationStatus.ACTIVE
        )
        val reserveNotification = Notification(
            recipient = "test-user",
            title = "Reservation Confirmed",
            content = "",
            type = NotificationType.RESERVE_CONFIRM,
            related = reservation,
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(reserveNotification)
                )
            }
        }

        composeRule.onNodeWithText("Reservation Confirmed").assertIsDisplayed()
        composeRule.onNodeWithText("4 guests · $130 total").assertIsDisplayed()
        composeRule.onNodeWithText("My Reservations").assertIsDisplayed()
        composeRule.onNodeWithText("CSV").assertIsDisplayed()
    }

    // bug fixed by chitkarsh rathi: verify multi-site win notification shows disabled expired button when invitation expired
    @Test
    fun lotteryMultiWin_expired_showsDisabledExpiredButton() {
        val expiredWin = Notification(
            recipient = CurrentUser.id(),
            title = "You're a multi site winner!",
            content = "Select which campsite and dates to book.",
            type = NotificationType.LOTTERY_MULTI,
            lotteryId = "lottery-multi-expired",
            campsiteId = "campsite-1",
            timestamp = Timestamp.now(),
            expired = true
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(expiredWin)
                )
            }
        }

        composeRule.onNodeWithText("Expired").assertIsDisplayed().assertIsNotEnabled()
    }

    // bug fixed by chitkarsh rathi: verify win notification automatically expires when entrant has an active reservation
    @Test
    fun lotteryWin_alreadyBooked_showsDisabledExpiredButton() {
        val currentUserId = CurrentUser.id()
        val bookedLotteryId = "lottery-booked-123"
        val activeReservation = Reservation(
            id = "res-booked-1",
            userId = currentUserId,
            campsiteId = "campsite-1",
            lotteryId = bookedLotteryId,
            status = ReservationStatus.ACTIVE
        )
        val fakeRepo = FakeReservationRepository(initial = listOf(activeReservation))

        val winNotification = Notification(
            recipient = currentUserId,
            title = "You're a multi site winner!",
            content = "Select which campsite and dates to book.",
            type = NotificationType.LOTTERY_MULTI,
            lotteryId = bookedLotteryId,
            campsiteId = "campsite-1",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(winNotification),
                    reservationRepository = fakeRepo
                )
            }
        }

        composeRule.onNodeWithText("Expired").assertIsDisplayed().assertIsNotEnabled()
    }

    // bug fixed by chitkarsh rathi: verify lottery not won notification displays title and content
    @Test
    fun lotteryLost_displaysTitleAndMessage() {
        val lostNotification = Notification(
            recipient = CurrentUser.id(),
            title = "Lottery not picked for Whistlers Riverside Site 7 this time",
            content = "Spring opening\nYou were not selected for Whistlers Riverside Site 7 this time.",
            type = NotificationType.LOTTERY_LOST,
            lotteryId = "lottery-lost-test",
            campsiteId = "campsite-jasper-whistlers",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(lostNotification)
                )
            }
        }

        composeRule.onNodeWithText("Lottery not picked for Whistlers Riverside Site 7 this time").assertIsDisplayed()
        composeRule.onNodeWithText("Spring opening\nYou were not selected for Whistlers Riverside Site 7 this time.").assertIsDisplayed()
    }

    // bug fixed by chitkarsh rathi: verify multiple reservation confirmed notifications with same title are not collapsed
    @Test
    fun multipleReserveConfirmNotifications_areBothDisplayed() {
        val firstReservation = Reservation(
            id = "res-1",
            userId = "test-user",
            campsiteId = "campsite-1",
            startDate = Timestamp(java.util.Date(1_700_000_000_000L)),
            endDate = Timestamp(java.util.Date(1_700_172_800_000L)),
            partySize = 2,
            totalPrice = 80.0,
            status = ReservationStatus.ACTIVE
        )
        val secondReservation = Reservation(
            id = "res-2",
            userId = "test-user",
            campsiteId = "campsite-2",
            startDate = Timestamp(java.util.Date(1_700_259_200_000L)),
            endDate = Timestamp(java.util.Date(1_700_432_000_000L)),
            partySize = 3,
            totalPrice = 120.0,
            status = ReservationStatus.ACTIVE
        )
        val notifications = listOf(
            Notification(
                recipient = "test-user",
                title = "Reservation Confirmed",
                type = NotificationType.RESERVE_CONFIRM,
                related = firstReservation,
                timestamp = Timestamp.now()
            ),
            Notification(
                recipient = "test-user",
                title = "Reservation Confirmed",
                type = NotificationType.RESERVE_CONFIRM,
                related = secondReservation,
                timestamp = Timestamp.now()
            )
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = notifications
                )
            }
        }

        composeRule.onAllNodesWithText("Reservation Confirmed").assertCountEquals(2)
    }
}
