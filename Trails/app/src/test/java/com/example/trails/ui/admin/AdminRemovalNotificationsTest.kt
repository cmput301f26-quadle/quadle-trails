// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.01.01, 03.02.01, 03.03.01, 03.07.01, 03.08.01, 03.09.01, 03.10.01
// PURPOSE: Unit tests for the notifications AdminRemoval sends: the admin gets one copy of every
//   removal, the affected person is told about their image or profile, and a failed removal tells nobody.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.fake.FakeCampsiteRepository
import com.example.trails.data.fake.FakeImageRepository
import com.example.trails.data.fake.FakeLotteryRepository
import com.example.trails.data.fake.FakeNotificationRepository
import com.example.trails.data.fake.FakeRatingRepository
import com.example.trails.data.fake.FakeReportRepository
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.fake.FakeWaitlistRepository
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Rating
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.ImageFolder
import com.example.trails.data.repository.NotificationRepository
import com.example.trails.data.repository.RatingRepository
import com.example.trails.data.repository.StoredImage
import com.google.firebase.Timestamp
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminRemovalNotificationsTest {

    private val adminId = "device-jordan"
    private val photo = stored("pines.jpg")
    private val adminPhoto = stored("admin-site.jpg")
    private val facePhoto = stored("priya.jpg")
    private val unusedPhoto = stored("unused.jpg")

    private val campsites = FakeCampsiteRepository(
        initial = listOf(
            Campsite(id = "pines", ownerId = "device-maya", name = "Jasper Pines", imageUrl = photo.url),
            Campsite(id = "admin-site", ownerId = adminId, name = "Admin Site", imageUrl = adminPhoto.url)
        )
    )
    private val users = FakeUserRepository(
        initial = listOf(
            User(deviceId = "device-maya", name = "Maya Thompson", roles = listOf(Role.ENTRANT, Role.OWNER)),
            User(deviceId = "device-priya", name = "Priya Sharma", profileImageUrl = facePhoto.url),
            User(deviceId = adminId, name = "Jordan Lee", roles = listOf(Role.ENTRANT, Role.ADMIN), activeMode = Role.ADMIN)
        )
    )
    private val reports = FakeReportRepository(
        initial = listOf(
            Report(
                id = "maya-report", ownerId = "device-maya", campsiteId = "pines", reason = "Misleading",
                ruleBroken = "Accurate listings", status = ReportStatus.OPEN, createdAt = Timestamp.now(),
                targetType = ReportTarget.IMAGE, imageUrl = photo.url
            )
        )
    )
    private val ratings = FakeRatingRepository(
        initial = listOf(
            Rating("device-priya", "pines", 1, "Rude words", Timestamp.now()),
            Rating("device-gone", "pines", 5, "Lovely", Timestamp.now())
        )
    )
    private val images = FakeImageRepository(listOf(photo, adminPhoto, facePhoto, unusedPhoto))
    private val notifications = FakeNotificationRepository(initial = emptyList())

    private fun stored(name: String) = StoredImage(
        url = "https://firebasestorage.googleapis.com/v0/b/x/o/$name", folder = ImageFolder.CAMPSITES, path = name
    )

    private fun removal(
        notificationRepository: NotificationRepository = notifications,
        ratingRepository: RatingRepository = ratings,
        admin: String = adminId
    ) = AdminRemoval(
        campsites, FakeLotteryRepository(initial = emptyList()), FakeWaitlistRepository(initial = emptyList()),
        users, reports, ratingRepository, images, notificationRepository, { admin }
    )

    private suspend fun all(): List<Notification> = notifications.observeAll().first()

    /** The one notification the admin received. */
    private suspend fun adminCopy(): Notification = all().single { it.recipient == adminId }

    // This checks that removing a campsite gives the admin one copy naming the campsite.
    @Test
    fun removeCampsite_adminGetsCopy() = runBlocking {
        assertTrue(removal().removeCampsite("pines").isSuccess)
        assertEquals(NotificationType.CAMPSITE_REMOVED, adminCopy().type)
        assertEquals("Campsite removed due to policy violation", adminCopy().title)
        assertEquals("You removed the campsite Jasper Pines because it broke the app policy.", adminCopy().content)
    }

    // This checks that removing a profile gives the removed user and the admin one notification each.
    @Test
    fun removeProfile_userAndAdminNotified() = runBlocking {
        assertTrue(removal().removeProfile("device-priya", adminId).isSuccess)
        assertEquals(setOf("device-priya", adminId), all().map { it.recipient }.toSet())
        assertEquals(2, all().size)
        assertTrue(all().all { it.type == NotificationType.PROFILE_REMOVED })
        assertEquals("You removed the profile of Priya Sharma because it broke the app policy.", adminCopy().content)
    }

    // This checks that Remove owner in policy review gives the admin exactly one copy, not one for
    // each campsite that went with the owner.
    @Test
    fun removeOwner_adminGetsOneCopy() = runBlocking {
        assertTrue(removal().removeOwner("device-maya", adminId).isSuccess)
        assertEquals(NotificationType.PROFILE_REMOVED, adminCopy().type)
        assertEquals(1, all().count { it.recipient == "device-maya" })
    }

    // This checks that removing someone's campsite photo tells the owner and the admin, with a title
    // that says policy violation, and closes the report about it.
    @Test
    fun removeImage_campsitePhoto_ownerAndAdminNotified() = runBlocking {
        assertTrue(removal().removeImage(photo.url).isSuccess)
        assertEquals(2, all().size)
        assertEquals(1, all().count { it.recipient == "device-maya" })
        assertTrue(all().all { it.title == "Image removed due to policy violation" })
        assertEquals("You removed the photo on Jasper Pines because it broke the app policy.", adminCopy().content)
        assertEquals(ReportStatus.CONTENT_REMOVED, reports.observeAll().first().single().status)
    }

    // This checks that the admin's copy of a profile photo removal says whose photo it was.
    @Test
    fun removeImage_profilePhoto_adminCopyNamesUser() = runBlocking {
        assertTrue(removal().removeImage(facePhoto.url).isSuccess)
        assertEquals("You removed Priya Sharma's profile photo because it broke the app policy.", adminCopy().content)
        assertEquals(1, all().count { it.recipient == "device-priya" })
    }

    // This checks that an admin who removes the photo on their own campsite is told once, not twice.
    @Test
    fun removeImage_adminsOwnCampsite_toldOnce() = runBlocking {
        assertTrue(removal().removeImage(adminPhoto.url).isSuccess)
        assertEquals(1, all().size)
        assertEquals("An admin removed the photo on Admin Site because it broke the app policy.", adminCopy().content)
    }

    // This checks that removing a file nothing uses still gives the admin a copy.
    @Test
    fun removeImage_unusedFile_onlyAdminTold() = runBlocking {
        assertTrue(removal().removeImage(unusedPhoto.url).isSuccess)
        assertEquals(1, all().size)
        assertEquals(
            "You removed an uploaded image that wasn't in use because it broke the app policy.",
            adminCopy().content
        )
    }

    // This checks that removing a rating gives the admin a copy with the reviewer, score and campsite.
    @Test
    fun removeRating_adminGetsCopy() = runBlocking {
        assertTrue(removal().removeRating("pines", "device-priya").isSuccess)
        assertEquals(NotificationType.RATING_REMOVED, adminCopy().type)
        assertEquals("Rating removed due to policy violation", adminCopy().title)
        assertEquals(
            "You removed Priya Sharma's 1-star rating of Jasper Pines because it broke the app policy.",
            adminCopy().content
        )
    }

    // This checks that a rating whose reviewer has no profile any more is still removed and logged.
    @Test
    fun removeRating_reviewerGone_adminCopySaysUnknown() = runBlocking {
        assertTrue(removal().removeRating("pines", "device-gone").isSuccess)
        assertTrue(adminCopy().content.startsWith("You removed an unknown user's 5-star rating"))
    }

    // This checks that removing only a review's text gives the admin a copy saying the stars stay.
    @Test
    fun removeReview_adminGetsCopy() = runBlocking {
        assertTrue(removal().removeReview("pines", "device-priya").isSuccess)
        assertEquals(NotificationType.REVIEW_REMOVED, adminCopy().type)
        assertEquals("Review removed due to policy violation", adminCopy().title)
        assertEquals(
            "You removed the text of Priya Sharma's review of Jasper Pines because it broke the app policy. " +
                "Their star rating stays.",
            adminCopy().content
        )
    }

    // This checks that removals that fail, find nothing to remove, or are dismissals tell nobody.
    @Test
    fun nothingRemoved_nobodyNotified() = runBlocking {
        val removal = removal()
        assertTrue(removal.removeCampsite("missing").isFailure)
        assertTrue(removal.removeProfile("missing", adminId).isFailure)
        assertTrue(removal.removeProfile(adminId, adminId).isFailure)
        assertTrue(removal.removeOwner("missing", adminId).isFailure)
        assertTrue(removal.removeImage("missing").isFailure)
        assertTrue(removal.removeRating("missing", "device-priya").isFailure)
        assertTrue(removal.removeRating("pines", "device-nobody").isSuccess)
        assertTrue(removal.removeReview("pines", "device-nobody").isFailure)
        assertTrue(removal.dismissReports("device-maya").isSuccess)
        assertTrue(all().isEmpty())
    }

    // This checks that an admin who turned notifications off gets no copies (US 01.10.01).
    @Test
    fun adminOptedOut_noCopy() = runBlocking {
        val optOut = FakeNotificationRepository(emptyList(), optedOut = { it == adminId })
        assertTrue(removal(optOut).removeImage(photo.url).isSuccess)
        assertEquals(listOf("device-maya"), optOut.observeAll().first().map { it.recipient })
    }

    // This checks that nothing is sent to a blank recipient when there is no signed-in admin.
    @Test
    fun blankAdmin_noCopy() = runBlocking {
        assertTrue(removal(admin = "").removeCampsite("pines").isSuccess)
        assertTrue(all().isEmpty())
    }

    // This checks that every removal still succeeds when notifications can't be sent.
    @Test
    fun sendingFails_removalsStillSucceed() = runBlocking {
        val broken = object : NotificationRepository by notifications {
            override fun sendNotif(
                userId: String, title: String, content: String, type: NotificationType, related: Reservation?
            ) = throw IllegalStateException("offline")
        }
        val removal = removal(broken)
        assertTrue(removal.removeReview("pines", "device-priya").isSuccess)
        assertTrue(removal.removeRating("pines", "device-priya").isSuccess)
        assertTrue(removal.removeImage(photo.url).isSuccess)
        assertTrue(removal.removeCampsite("pines").isSuccess)
        assertTrue(removal.removeProfile("device-priya", adminId).isSuccess)
        assertNull(campsites.getById("pines"))
        assertNull(users.getById("device-priya"))
        assertNull(ratings.getRating("pines", "device-priya"))
    }

    // This checks that leaving the page while a removal is running doesn't stop it half-way: the
    // rating is still deleted and the admin still gets their copy.
    @Test
    fun leavingThePage_removalStillFinishes() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val slow = object : RatingRepository by ratings {
            override suspend fun delete(campsiteId: String, userId: String) {
                gate.await()
                ratings.delete(campsiteId, userId)
            }
        }
        val job = launch { removal(ratingRepository = slow).removeRating("pines", "device-priya") }
        job.cancel()
        gate.complete(Unit)
        job.join()
        assertNull(ratings.getRating("pines", "device-priya"))
        assertEquals(NotificationType.RATING_REMOVED, adminCopy().type)
    }

    // This checks that a removal that couldn't read the ratings tells nobody it happened.
    @Test
    fun removeRating_readFails_nobodyNotified() = runTest {
        val unreadable = object : RatingRepository by ratings {
            override suspend fun getAllForCampsite(campsiteId: String): List<Rating> = throw IOException("offline")
        }
        assertTrue(removal(ratingRepository = unreadable).removeRating("pines", "device-priya").isFailure)
        assertTrue(all().isEmpty())
    }
}
