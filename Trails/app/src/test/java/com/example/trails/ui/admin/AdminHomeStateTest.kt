// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.04.01, 03.05.01, 03.07.01, 03.08.01, 03.06.01, 03.03.01
// PURPOSE: Unit tests for buildAdminHomeState() and greeting() on the admin home, including the
//   notifications sent this week and the Images tile count.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.ImageFolder
import com.example.trails.data.repository.StoredImage
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.Date
import java.util.concurrent.TimeUnit

/** Unit tests for the admin home's state. */
class AdminHomeStateTest {

    private lateinit var admin: User
    private lateinit var users: List<User>
    private lateinit var campsites: List<Campsite>
    private val now = Timestamp(Date(1_800_000_000_000L))

    /** A report filed [days] days before [now], against Daniel unless another owner is given. */
    private fun report(days: Long, status: ReportStatus = ReportStatus.OPEN, ownerId: String = "device-daniel") =
        Report(
            ownerId = ownerId, campsiteId = "campsite-banff-tunnel", reason = "Misleading photos",
            ruleBroken = "Accurate listings", status = status,
            createdAt = Timestamp(Date(now.toDate().time - TimeUnit.DAYS.toMillis(days)))
        )

    @Before
    fun setUp() {
        admin = User(
            deviceId = "device-admin-maya", name = "Maya Singh",
            roles = listOf(Role.ENTRANT, Role.ADMIN), activeMode = Role.ADMIN
        )
        users = listOf(
            admin,
            User(deviceId = "device-daniel", name = "Daniel Whitehorse"),
            User(deviceId = "device-ava", name = "Ava Patel")
        )
        campsites = listOf(
            Campsite(
                id = "campsite-banff-tunnel", ownerId = "device-daniel", name = "Tunnel Mountain Site 14",
                locationName = "Banff, AB", maxOccupancy = 6
            ),
            Campsite(
                id = "campsite-jasper-whistlers", ownerId = "device-daniel", name = "Whistlers Loop Site 22",
                locationName = "Jasper, AB", maxOccupancy = 4
            )
        )
    }

    // This checks that hours before noon, including the first and last, greet with "Good morning" and the first name.
    @Test
    fun morningHour_goodMorning() {
        assertEquals("Good morning", greeting(0))
        assertEquals("Good morning", greeting(11))
        assertEquals("Good morning, Maya", buildAdminHomeState(admin, campsites, users, 9).greeting)
    }

    // This checks that 12:00 up to just before 17:00 greets with "Good afternoon".
    @Test
    fun afternoonHour_goodAfternoon() {
        assertEquals("Good afternoon", greeting(12))
        assertEquals("Good afternoon", greeting(16))
        assertEquals("Good afternoon, Maya", buildAdminHomeState(admin, campsites, users, 14).greeting)
    }

    // This checks that 17:00 and later greets with "Good evening".
    @Test
    fun eveningHour_goodEvening() {
        assertEquals("Good evening", greeting(17))
        assertEquals("Good evening", greeting(23))
        assertEquals("Good evening, Maya", buildAdminHomeState(admin, campsites, users, 20).greeting)
    }

    // This checks that the tiles count every campsite and every user profile in the lists.
    @Test
    fun counts_matchLists() {
        val state = buildAdminHomeState(admin, campsites, users, 9)
        assertEquals(2, state.campsiteCount)
        assertEquals(3, state.profileCount)
    }

    // This checks that a missing profile or a blank name gives the greeting with no trailing comma.
    @Test
    fun missingUser_greetingWithoutName() {
        assertEquals("Good morning", buildAdminHomeState(null, campsites, users, 9).greeting)
        assertEquals(
            "Good evening",
            buildAdminHomeState(admin.copy(name = "  "), campsites, users, 19).greeting
        )
    }

    // This checks that the Needs review card counts only open reports from the last 30 days and
    // says how long the oldest of them has waited.
    @Test
    fun openReports_countedWithOldest() {
        val reports = listOf(
            report(2),
            report(5, ownerId = "device-ava"),
            report(1),
            report(3, status = ReportStatus.DISMISSED),
            report(10, status = ReportStatus.OWNER_REMOVED),
            report(45)
        )
        val state = buildAdminHomeState(admin, campsites, users, 9, reports, now)
        assertEquals(3, state.openReportCount)
        assertEquals("3 policy reports", state.reportCountLine)
        assertEquals("Oldest report: 5 days ago", state.oldestReportLine)
    }

    // This checks that one open report uses the singular "1 policy report".
    @Test
    fun oneOpenReport_singular() {
        val state = buildAdminHomeState(admin, campsites, users, 9, listOf(report(0)), now)
        assertEquals(1, state.openReportCount)
        assertEquals("1 policy report", state.reportCountLine)
        assertEquals("Oldest report: today", state.oldestReportLine)
    }

    // This checks that with no open reports the count is 0, so the Needs review card is hidden.
    @Test
    fun noOpenReports_countZero() {
        val closed = listOf(report(2, status = ReportStatus.DISMISSED))
        assertEquals(0, buildAdminHomeState(admin, campsites, users, 9, closed, now).openReportCount)
        val none = buildAdminHomeState(admin, campsites, users, 9, emptyList(), now)
        assertEquals(0, none.openReportCount)
        assertNull(none.oldestReportLine)
    }

    // This checks that reports against an owner who no longer has a profile aren't counted,
    // matching the Policy reports list.
    @Test
    fun reportAgainstRemovedOwner_notCounted() {
        val reports = listOf(report(2, ownerId = "device-gone"))
        assertEquals(0, buildAdminHomeState(admin, campsites, users, 9, reports, now).openReportCount)
    }

    // This checks that the Notification logs card counts everyone's notifications from the last
    // 7 days and leaves older ones out.
    @Test
    fun notificationsThisWeek_counted() {
        fun sent(daysAgo: Long, recipient: String) = Notification(
            recipient = recipient, title = "Reservation Confirmed",
            timestamp = Timestamp(Date(now.toDate().time - TimeUnit.DAYS.toMillis(daysAgo))),
            type = NotificationType.RESERVE_CONFIRM
        )
        val notifications = listOf(sent(0, "device-ava"), sent(6, "device-daniel"), sent(8, "device-ava"))
        val state = buildAdminHomeState(admin, campsites, users, 9, now = now, notifications = notifications)
        assertEquals(2, state.notificationsThisWeek)
    }

    // This checks that the Images tile counts the same images the Images screen lists under All:
    // stored files plus photos campsites and profiles use, each once.
    @Test
    fun imageCount_matchesImageList() {
        val banff = StoredImage(
            url = "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/campsite-images%2Fbanff.jpg?alt=media",
            folder = ImageFolder.CAMPSITES,
            path = "campsite-images/banff.jpg"
        )
        val leftover = StoredImage(
            url = "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/campsite-images%2Fold.jpg?alt=media",
            folder = ImageFolder.CAMPSITES,
            path = "campsite-images/old.jpg"
        )
        val photoCampsites = listOf(
            campsites[0].copy(imageUrl = banff.url),
            campsites[1].copy(imageUrl = "android.resource://com.example.quadletrails/2131230901")
        )
        val photoUsers = users.map {
            if (it.deviceId == "device-ava") it.copy(profileImageUrl = "https://api.dicebear.com/9.x/notionists/png?seed=Ava") else it
        }
        val stored = listOf(banff, leftover)

        val state = buildAdminHomeState(admin, photoCampsites, photoUsers, 9, now = now, storedImages = stored)

        assertEquals(buildAdminImages(stored, photoCampsites, photoUsers).size, state.imageCount)
        assertEquals(4, state.imageCount)
    }
}
