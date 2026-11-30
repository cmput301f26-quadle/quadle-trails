// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for rolling lottery feature for wow factor
package com.example.trails.data.testing

import com.example.trails.data.fake.TestCampsites
import com.example.trails.data.fake.TestLotteries
import com.example.trails.data.fake.TestUsers
import com.example.trails.data.firestore.campsiteToDocument
import com.example.trails.data.model.Collections
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.data.model.formatRollingDate
import com.example.trails.data.model.formatRollingDateTime
import com.example.trails.data.model.rollingCutoffMillis
import com.example.trails.ui.notification.lotteryResultKey
import com.example.trails.ui.waitlist.RollingLotteryConstants
import com.example.trails.ui.waitlist.isRollingLottery
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Date

/**
 * Utility to seed genuine Firestore documents for multi-site and single-site lotteries,
 * waitlist entries, and winner notifications for entrant testing without waiting for draws.
 */
object FirebaseTestSeeder {

    // bug fixed by chitkarsh rathi: calculate timestamps offset by day count
    private fun daysFromNow(days: Int): Timestamp {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return Timestamp(cal.time)
    }

    // bug fixed by chitkarsh rathi: seed multi-site and single-site lotteries, entries and notifications into firestore
    suspend fun seedAll(db: FirebaseFirestore = FirebaseFirestore.getInstance()): Result<String> {
        return runCatching {
            val testEntrantIds = listOf(TestUsers.ENTRANT_ID, TestUsers.ENTRANT_2_ID)

            // bug fixed by chitkarsh rathi: clean up any legacy sample keys and prior reservations before seeding
            val legacyKeys = listOf(
                "sample-multi-site-win-${TestUsers.ENTRANT_ID}",
                "sample-single-site-win-${TestUsers.ENTRANT_ID}",
                lotteryResultKey(TestLotteries.LOTTERY_ID, TestUsers.ENTRANT_2_ID),
                lotteryResultKey(TestLotteries.SCHEDULED_LOTTERY_ID, TestUsers.ENTRANT_2_ID),
                "lottery-roll-${TestLotteries.LOTTERY_ID}-${TestUsers.ENTRANT_2_ID}",
                "lottery-roll-${TestLotteries.SCHEDULED_LOTTERY_ID}-${TestUsers.ENTRANT_2_ID}",
                lotteryResultKey(TestLotteries.CLOSED_LOTTERY_ID, TestUsers.ENTRANT_ID)
            )
            for (key in legacyKeys) {
                try {
                    db.collection(Collections.NOTIFICATIONS).document(key).delete().await()
                } catch (_: Exception) {}
            }

            for (uid in testEntrantIds) {
                try {
                    val existingReservations = db.collection(Collections.RESERVATIONS)
                        .whereEqualTo("userId", uid)
                        .get()
                        .await()
                    for (doc in existingReservations.documents) {
                        doc.reference.delete().await()
                    }
                } catch (_: Exception) {}
            }

            // rolling lottery feature: ensure both test campers exist and enable rolling lottery on banff site
            for (user in TestUsers.all) {
                db.collection(Collections.USERS)
                    .document(user.deviceId)
                    .set(user)
                    .await()
            }

            // 1. Seed campsites so all referenced campsite ids exist in firestore (Banff has Rolling Lottery enabled)
            for (campsite in TestCampsites.all) {
                val seededCampsite = if (campsite.id == TestCampsites.BANFF_ID && !isRollingLottery(campsite.tags)) {
                    campsite.copy(tags = campsite.tags + RollingLotteryConstants.TAG)
                } else {
                    campsite
                }
                db.collection(Collections.CAMPSITES)
                    .document(seededCampsite.id)
                    .set(campsiteToDocument(seededCampsite))
                    .await()
            }

            // 2. Multi-site lottery with Tunnel Mountain and Whistlers Riverside
            val inviteExpiry = daysFromNow(1)
            val inviteExpiryText = formatRollingDateTime(inviteExpiry.toDate().time)
            val multiLottery = Lottery(
                id = TestLotteries.LOTTERY_ID,
                ownerId = TestUsers.OWNER_ID,
                name = "Summer Rockies Long Weekend",
                campsiteIds = listOf(TestCampsites.BANFF_ID, TestCampsites.JASPER_ID),
                registrationStart = daysFromNow(-10),
                registrationEnd = daysFromNow(-3),
                bookingStart = daysFromNow(30),
                bookingEnd = daysFromNow(33),
                numWinners = 2,
                waitlistCapacity = 50,
                drawStatus = "COMPLETED",
                rollingCutoffDaysBeforeBooking = 2
            )
            db.collection(Collections.LOTTERIES)
                .document(multiLottery.id)
                .set(multiLottery)
                .await()

            // 3. Multi-site waitlist entry for Priya (WON with 24h invite deadline)
            val multiEntry = WaitlistEntry(
                userId = TestUsers.ENTRANT_ID,
                userName = "Priya Sharma",
                lotteryId = multiLottery.id,
                partySize = 2,
                status = WaitlistStatus.WON,
                joinedAt = daysFromNow(-8),
                rulesAcceptedAt = daysFromNow(-8),
                inviteExpiresAt = inviteExpiry
            )
            db.collection(Collections.LOTTERIES)
                .document(multiLottery.id)
                .collection(Collections.ENTRIES)
                .document(TestUsers.ENTRANT_ID)
                .set(multiEntry)
                .await()

            // rolling lottery feature: seed second lost camper (alex) and 24h deadlines for rolling refill tests
            val multiLostEntry = WaitlistEntry(
                userId = TestUsers.ENTRANT_2_ID,
                userName = "Alex Rivera",
                lotteryId = multiLottery.id,
                partySize = 2,
                status = WaitlistStatus.LOST,
                joinedAt = daysFromNow(-7),
                rulesAcceptedAt = daysFromNow(-7)
            )
            db.collection(Collections.LOTTERIES)
                .document(multiLottery.id)
                .collection(Collections.ENTRIES)
                .document(TestUsers.ENTRANT_2_ID)
                .set(multiLostEntry)
                .await()

            // 4. Single-site lottery with Tunnel Mountain
            val singleLottery = Lottery(
                id = TestLotteries.SCHEDULED_LOTTERY_ID,
                ownerId = TestUsers.OWNER_ID,
                name = "May long weekend",
                campsiteIds = listOf(TestCampsites.BANFF_ID),
                registrationStart = daysFromNow(-12),
                registrationEnd = daysFromNow(-5),
                bookingStart = daysFromNow(15),
                bookingEnd = daysFromNow(18),
                numWinners = 1,
                waitlistCapacity = 20,
                drawStatus = "COMPLETED",
                rollingCutoffDaysBeforeBooking = 2
            )
            db.collection(Collections.LOTTERIES)
                .document(singleLottery.id)
                .set(singleLottery)
                .await()

            // 5. Single-site waitlist entry for Priya (WON with 24h invite deadline)
            val singleEntry = WaitlistEntry(
                userId = TestUsers.ENTRANT_ID,
                userName = "Priya Sharma",
                lotteryId = singleLottery.id,
                partySize = 2,
                status = WaitlistStatus.WON,
                joinedAt = daysFromNow(-10),
                rulesAcceptedAt = daysFromNow(-10),
                inviteExpiresAt = inviteExpiry
            )
            db.collection(Collections.LOTTERIES)
                .document(singleLottery.id)
                .collection(Collections.ENTRIES)
                .document(TestUsers.ENTRANT_ID)
                .set(singleEntry)
                .await()

            // 5b. Single-site waitlist entry for Alex (LOST — gets promoted when Priya declines)
            val singleLostEntry = WaitlistEntry(
                userId = TestUsers.ENTRANT_2_ID,
                userName = "Alex Rivera",
                lotteryId = singleLottery.id,
                partySize = 2,
                status = WaitlistStatus.LOST,
                joinedAt = daysFromNow(-9),
                rulesAcceptedAt = daysFromNow(-9)
            )
            db.collection(Collections.LOTTERIES)
                .document(singleLottery.id)
                .collection(Collections.ENTRIES)
                .document(TestUsers.ENTRANT_2_ID)
                .set(singleLostEntry)
                .await()

            // 6. Multi-site win notification for Priya
            val multiNotifKey = lotteryResultKey(multiLottery.id, TestUsers.ENTRANT_ID)
            val multiNotification = Notification(
                recipient = TestUsers.ENTRANT_ID,
                title = "You're a multi site winner!",
                content = "${multiLottery.name}\nYou won access to this lottery. Select which campsite and dates to book.\nRespond by $inviteExpiryText or your spot rolls to the next camper.",
                timestamp = Timestamp.now(),
                type = NotificationType.LOTTERY_MULTI,
                lotteryId = multiLottery.id,
                campsiteId = TestCampsites.BANFF_ID,
                expiresAt = inviteExpiry
            )
            db.collection(Collections.NOTIFICATIONS)
                .document(multiNotifKey)
                .set(multiNotification)
                .await()

            // 7. Single-site win notification for Priya (dynamically uses actual campsite name!)
            val singleNotifKey = lotteryResultKey(singleLottery.id, TestUsers.ENTRANT_ID)
            val singleNotification = Notification(
                recipient = TestUsers.ENTRANT_ID,
                title = "You've won the lottery for Tunnel Mountain Site 14",
                content = "${singleLottery.name}\nYour next trip is one step closer. Select your dates to complete your booking.\nRespond by $inviteExpiryText or your spot rolls to the next camper.",
                timestamp = Timestamp.now(),
                type = NotificationType.LOTTERY_SINGLE,
                lotteryId = singleLottery.id,
                campsiteId = TestCampsites.BANFF_ID,
                expiresAt = inviteExpiry
            )
            db.collection(Collections.NOTIFICATIONS)
                .document(singleNotifKey)
                .set(singleNotification)
                .await()

            // 7b. Initial Rolling Lottery "Not picked yet" notifications for Alex (Stay by default, Withdraw optional)
            val multiCutoffMs = multiLottery.rollingCutoffMillis()!!
            val multiCutoffText = formatRollingDate(multiCutoffMs)
            val alexMultiLostKey = lotteryResultKey(multiLottery.id, TestUsers.ENTRANT_2_ID)
            db.collection(Collections.NOTIFICATIONS)
                .document(alexMultiLostKey)
                .set(
                    Notification(
                        recipient = TestUsers.ENTRANT_2_ID,
                        title = "Not picked yet for ${multiLottery.name}",
                        content = "${multiLottery.name}\nYou weren't picked in the initial draw, but this site uses Rolling Lottery — you stay eligible for openings until $multiCutoffText unless you withdraw.",
                        timestamp = daysFromNow(-1),
                        type = NotificationType.LOTTERY_LOST,
                        lotteryId = multiLottery.id,
                        campsiteId = TestCampsites.BANFF_ID,
                        expiresAt = Timestamp(Date(multiCutoffMs))
                    )
                )
                .await()

            val singleCutoffMs = singleLottery.rollingCutoffMillis()!!
            val singleCutoffText = formatRollingDate(singleCutoffMs)
            val alexSingleLostKey = lotteryResultKey(singleLottery.id, TestUsers.ENTRANT_2_ID)
            db.collection(Collections.NOTIFICATIONS)
                .document(alexSingleLostKey)
                .set(
                    Notification(
                        recipient = TestUsers.ENTRANT_2_ID,
                        title = "Not picked yet for Tunnel Mountain Site 14",
                        content = "${singleLottery.name}\nYou weren't picked in the initial draw, but this site uses Rolling Lottery — you stay eligible for openings until $singleCutoffText unless you withdraw.",
                        timestamp = daysFromNow(-1),
                        type = NotificationType.LOTTERY_LOST,
                        lotteryId = singleLottery.id,
                        campsiteId = TestCampsites.BANFF_ID,
                        expiresAt = Timestamp(Date(singleCutoffMs))
                    )
                )
                .await()

            // bug fixed by chitkarsh rathi: seed lottery not won documents and notification for entrant
            val lostLottery = Lottery(
                id = TestLotteries.CLOSED_LOTTERY_ID,
                ownerId = TestUsers.OWNER_ID,
                name = "Spring opening",
                campsiteIds = listOf(TestCampsites.JASPER_ID),
                registrationStart = daysFromNow(-20),
                registrationEnd = daysFromNow(-10),
                bookingStart = daysFromNow(20),
                bookingEnd = daysFromNow(23),
                numWinners = 1,
                waitlistCapacity = 30,
                drawStatus = "COMPLETED"
            )
            db.collection(Collections.LOTTERIES)
                .document(lostLottery.id)
                .set(lostLottery)
                .await()

            val lostEntry = WaitlistEntry(
                userId = TestUsers.ENTRANT_ID,
                userName = "Priya Sharma",
                lotteryId = lostLottery.id,
                partySize = 2,
                status = WaitlistStatus.LOST,
                joinedAt = daysFromNow(-18),
                rulesAcceptedAt = daysFromNow(-18)
            )
            db.collection(Collections.LOTTERIES)
                .document(lostLottery.id)
                .collection(Collections.ENTRIES)
                .document(TestUsers.ENTRANT_ID)
                .set(lostEntry)
                .await()

            val lostNotifKey = lotteryResultKey(lostLottery.id, TestUsers.ENTRANT_ID)
            val lostNotification = Notification(
                recipient = TestUsers.ENTRANT_ID,
                title = "Lottery not picked for Whistlers Riverside Site 7 this time",
                content = "${lostLottery.name}\nYou were not selected for Whistlers Riverside Site 7 this time.",
                timestamp = Timestamp.now(),
                type = NotificationType.LOTTERY_LOST,
                lotteryId = lostLottery.id,
                campsiteId = TestCampsites.JASPER_ID
            )
            db.collection(Collections.NOTIFICATIONS)
                .document(lostNotifKey)
                .set(lostNotification)
                .await()

            "Successfully seeded Firestore with test lotteries and notifications!"
        }
    }

    // bug fixed by chitkarsh rathi: clean up all test lotteries, entries and winner notifications from firestore to return to default
    suspend fun cleanAll(db: FirebaseFirestore = FirebaseFirestore.getInstance()): Result<String> {
        return runCatching {
            // 1. Delete specific known test notification documents
            val multiNotifKey = lotteryResultKey(TestLotteries.LOTTERY_ID, TestUsers.ENTRANT_ID)
            val singleNotifKey = lotteryResultKey(TestLotteries.SCHEDULED_LOTTERY_ID, TestUsers.ENTRANT_ID)
            val lostNotifKey = lotteryResultKey(TestLotteries.CLOSED_LOTTERY_ID, TestUsers.ENTRANT_ID)
            val notifKeys = listOf(
                multiNotifKey,
                singleNotifKey,
                lostNotifKey,
                "lottery-roll-${TestLotteries.LOTTERY_ID}-${TestUsers.ENTRANT_2_ID}",
                "lottery-roll-${TestLotteries.SCHEDULED_LOTTERY_ID}-${TestUsers.ENTRANT_2_ID}",
                lotteryResultKey(TestLotteries.LOTTERY_ID, TestUsers.ENTRANT_2_ID),
                lotteryResultKey(TestLotteries.SCHEDULED_LOTTERY_ID, TestUsers.ENTRANT_2_ID),
                "sample-multi-site-win-${TestUsers.ENTRANT_ID}",
                "sample-single-site-win-${TestUsers.ENTRANT_ID}"
            )
            for (key in notifKeys) {
                try {
                    db.collection(Collections.NOTIFICATIONS).document(key).delete().await()
                } catch (_: Exception) {}
            }

            // 2. Query and delete any remaining lottery notifications for both test campers
            for (uid in listOf(TestUsers.ENTRANT_ID, TestUsers.ENTRANT_2_ID)) {
                try {
                    val entrantNotifs = db.collection(Collections.NOTIFICATIONS)
                        .whereEqualTo("recipient", uid)
                        .get()
                        .await()
                    for (doc in entrantNotifs.documents) {
                        val type = doc.getString("type")
                        val title = doc.getString("title").orEmpty()
                        if (type == NotificationType.LOTTERY_MULTI.name ||
                            type == NotificationType.LOTTERY_SINGLE.name ||
                            type == NotificationType.LOTTERY_LOST.name ||
                            type == NotificationType.RESERVE_CONFIRM.name ||
                            type == NotificationType.RESERVE_CANCEL.name ||
                            title.contains("lottery", ignoreCase = true) ||
                            title.contains("reservation", ignoreCase = true) ||
                            doc.id.startsWith("sample-") ||
                            doc.id.startsWith("lottery-") ||
                            doc.id.startsWith("reservation-")
                        ) {
                            doc.reference.delete().await()
                        }
                    }
                } catch (_: Exception) {}
            }

            // 3. Delete waitlist entries and lottery documents
            val lotteryIds = listOf(TestLotteries.LOTTERY_ID, TestLotteries.SCHEDULED_LOTTERY_ID, TestLotteries.CLOSED_LOTTERY_ID)
            for (lotteryId in lotteryIds) {
                for (uid in listOf(TestUsers.ENTRANT_ID, TestUsers.ENTRANT_2_ID)) {
                    try {
                        db.collection(Collections.LOTTERIES)
                            .document(lotteryId)
                            .collection(Collections.ENTRIES)
                            .document(uid)
                            .delete()
                            .await()
                    } catch (_: Exception) {}
                }

                try {
                    db.collection(Collections.LOTTERIES)
                        .document(lotteryId)
                        .delete()
                        .await()
                } catch (_: Exception) {}
            }

            // bug fixed by chitkarsh rathi: delete all reservations for test campers and test lotteries to clear bookings on reset
            for (uid in listOf(TestUsers.ENTRANT_ID, TestUsers.ENTRANT_2_ID)) {
                try {
                    val entrantReservations = db.collection(Collections.RESERVATIONS)
                        .whereEqualTo("userId", uid)
                        .get()
                        .await()
                    for (doc in entrantReservations.documents) {
                        doc.reference.delete().await()
                    }
                } catch (_: Exception) {}
            }

            for (lotteryId in lotteryIds) {
                try {
                    val lotteryReservations = db.collection(Collections.RESERVATIONS)
                        .whereEqualTo("lotteryId", lotteryId)
                        .get()
                        .await()
                    for (doc in lotteryReservations.documents) {
                        doc.reference.delete().await()
                    }
                } catch (_: Exception) {}
            }

            "Cleaned all test lotteries, notifications, and reservations from Firebase!"
        }
    }
}
