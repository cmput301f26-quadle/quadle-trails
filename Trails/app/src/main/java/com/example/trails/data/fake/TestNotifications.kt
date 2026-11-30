// OWNER: Kasey (kcstarlight7)
// USER STORIES: US 01.05.01, US 01.05.02, US 01.07.02
// PURPOSE: To provide fake/testing notifications when testing the display of notifications related to reservation confirmation/cancellation.
// OUTSTANDING ISSUES: May no longer work with current version. Testing later in the production shifted to using the Firebase database entirely instead.
// bugs were fixed by chitkarsh rathi

package com.example.trails.data.fake

import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking

val currentTime = Timestamp.now()
val minutesPrevious = Timestamp(currentTime.seconds - 120, currentTime.nanoseconds)
val hourPrevious = Timestamp(currentTime.seconds - 3600, currentTime.nanoseconds)
val dayPrevious = Timestamp(currentTime.seconds - 86400, currentTime.nanoseconds)


object TestNotifications {

    fun getAll(): List<Notification> {
        var campsite : Campsite? = null
        runBlocking {
            //campsite = //TODO: ReservationRepository.getById("1")
        }

         return listOf(
            // bug fixed by chitkarsh rathi: add multi site lottery win notification matching figma 367:2409 for testing
            Notification(
                recipient = TestUsers.ENTRANT_ID,
                title = "You're a multi site winner!",
                content = "Rockies Summer 2027\nYou won access to this lottery. Select which campsite and dates to book.",
                timestamp = minutesPrevious,
                type = NotificationType.LOTTERY_MULTI,
                related = null,
                lotteryId = TestLotteries.LOTTERY_ID,
                campsiteId = "campsite-1"
            ),
            Notification(
                recipient = TestUsers.ENTRANT_ID,
                title = "You've won the lottery for Two Jack Lakeside Campground",
                content = "Date Block - All May Weekends\nYour next trip is one step closer. Select your dates to complete your booking.",
                timestamp = hourPrevious,
                type = NotificationType.LOTTERY_SINGLE,
                related = null,
                lotteryId = TestLotteries.LOTTERY_ID,
                campsiteId = "campsite-1"
            ),
            Notification(
                recipient = TestUsers.ENTRANT_ID,
                title = "Lottery not picked for Jasper Pines this time",
                content = "Date Block - All May Weekends\nYou were not selected for Jasper Pines this time.",
                timestamp = dayPrevious,
                type = NotificationType.LOTTERY_LOST,
                related = null
            ),
//            Notification(
//                recipient = TestUsers.ENTRANT_ID,
//                title = "Reservation Confirmed",
//                content = "",
//                timestamp = minutesPrevious,
//                type = NotificationType.RESERVE_CONFIRM,
//                related = null
//            )
        )
    }
}