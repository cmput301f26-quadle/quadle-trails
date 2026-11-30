// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.01.01, 03.02.01, 03.07.01, 03.09.01, 03.10.01, 03.06.01, 03.03.01
// PURPOSE: Unit tests for AdminRemoval, which removes a campsite or a user
//   profile together with the campsites, lotteries and waitlist entries that
//   depend on it (including the campsite's ratings), closes policy reports against a reviewed owner, and removes
//   single ratings while keeping the campsite's average and count right, or
//   only a rating's review text while keeping its stars, and removes uploaded
//   images, clearing what uses them and notifying the owner.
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
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Rating
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.repository.ImageFolder
import com.example.trails.data.repository.RatingRepository
import com.example.trails.data.repository.ReportRepository
import com.example.trails.data.repository.StoredImage
import com.google.firebase.Timestamp
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdminRemovalTest {

    private val jasperPines = Campsite(
        id = "jasper-pines",
        ownerId = "device-maya",
        name = "Jasper Pines",
        locationName = "Jasper, AB",
        maxOccupancy = 6,
        pricePerNight = 40.0
    )
    private val wapitiFlats = Campsite(
        id = "wapiti-flats",
        ownerId = "device-maya",
        name = "Wapiti Flats",
        locationName = "Jasper, AB",
        maxOccupancy = 4,
        pricePerNight = 35.0
    )
    private val tunnelMountain = Campsite(
        id = "tunnel-mountain",
        ownerId = "device-omar",
        name = "Tunnel Mountain Village",
        locationName = "Banff, AB",
        maxOccupancy = 8,
        pricePerNight = 55.0
    )

    /** Only covers Jasper Pines, so it goes when Jasper Pines is removed. */
    private val pinesSummer = Lottery(
        id = "pines-summer",
        ownerId = "device-maya",
        name = "Jasper Pines July long weekend",
        campsiteIds = listOf("jasper-pines"),
        numWinners = 2
    )

    /** Covers both of Maya's sites, so it stays with just Wapiti Flats. */
    private val jasperFall = Lottery(
        id = "jasper-fall",
        ownerId = "device-maya",
        name = "Jasper fall colours",
        campsiteIds = listOf("jasper-pines", "wapiti-flats"),
        numWinners = 3
    )

    /** Has nothing to do with Jasper Pines. */
    private val banffWinter = Lottery(
        id = "banff-winter",
        ownerId = "device-omar",
        name = "Banff winter camping",
        campsiteIds = listOf("tunnel-mountain")
    )

    private fun entry(lotteryId: String, userId: String, name: String, party: Int) = WaitlistEntry(
        userId = userId,
        userName = name,
        lotteryId = lotteryId,
        partySize = party,
        joinedAt = Timestamp.now(),
        rulesAcceptedAt = Timestamp.now()
    )

    private val priyaPines = entry("pines-summer", "device-priya", "Priya Sharma", 3)
    private val avaPines = entry("pines-summer", "device-ava", "Ava Chen", 2)
    private val priyaFall = entry("jasper-fall", "device-priya", "Priya Sharma", 3)
    private val avaBanff = entry("banff-winter", "device-ava", "Ava Chen", 2)

    private val maya = User(
        deviceId = "device-maya",
        name = "Maya Thompson",
        email = "maya.thompson@gmail.com",
        roles = listOf(Role.ENTRANT, Role.OWNER),
        activeMode = Role.OWNER
    )
    private val omar = User(
        deviceId = "device-omar",
        name = "Omar Haddad",
        email = "omar.haddad@outlook.com",
        roles = listOf(Role.ENTRANT, Role.OWNER),
        activeMode = Role.OWNER
    )
    private val priya = User(deviceId = "device-priya", name = "Priya Sharma", email = "priya.sharma@ualberta.ca")
    private val ava = User(deviceId = "device-ava", name = "Ava Chen", email = "ava.chen@gmail.com")

    /** The administrator doing the removals. */
    private val jordan = User(
        deviceId = "device-jordan",
        name = "Jordan Lee",
        email = "jordan.lee@trails.ca",
        roles = listOf(Role.ENTRANT, Role.ADMIN),
        activeMode = Role.ADMIN
    )

    private fun report(id: String, ownerId: String, campsiteId: String, status: ReportStatus = ReportStatus.OPEN) =
        Report(
            id = id,
            ownerId = ownerId,
            campsiteId = campsiteId,
            reason = "Misleading photos",
            ruleBroken = "Accurate listings",
            status = status,
            createdAt = Timestamp.now()
        )

    private val mayaPhotos = report("maya-photos", "device-maya", "jasper-pines")
    private val mayaBooking = report("maya-booking", "device-maya", "wapiti-flats")
    private val mayaOld = report("maya-old", "device-maya", "jasper-pines", ReportStatus.DISMISSED)
    private val omarPhotos = report("omar-photos", "device-omar", "tunnel-mountain")

    private fun rating(campsiteId: String, userId: String, score: Int, review: String) = Rating(
        userId = userId,
        campsiteId = campsiteId,
        score = score,
        review = review,
        createdAt = Timestamp.now()
    )

    /** Tunnel Mountain has three ratings; Priya's 1-star rant is the one that breaks policy. */
    private val priyaTunnelRating = rating(
        "tunnel-mountain", "device-priya", 1, "The owner is a crook, call him at 403-555-0199 and tell him."
    )
    private val avaTunnelRating = rating("tunnel-mountain", "device-ava", 4, "Clean washrooms, a bit close to the road.")
    private val mayaTunnelRating = rating("tunnel-mountain", "device-maya", 5, "Woke up to elk wandering past the site.")

    /** Jasper Pines has a single rating. */
    private val avaPinesRating = rating("jasper-pines", "device-ava", 3, "Nice trees, noisy neighbours.")

    private val tunnelRated = tunnelMountain.copy(ratingAverage = 10.0 / 3, ratingCount = 3)
    private val pinesRated = jasperPines.copy(ratingAverage = 3.0, ratingCount = 1)

    private lateinit var campsites: FakeCampsiteRepository
    private lateinit var lotteries: FakeLotteryRepository
    private lateinit var waitlist: FakeWaitlistRepository
    private lateinit var users: FakeUserRepository
    private lateinit var reports: FakeReportRepository
    private lateinit var ratings: FakeRatingRepository
    private lateinit var images: FakeImageRepository
    private lateinit var notifications: FakeNotificationRepository
    private lateinit var removal: AdminRemoval

    private fun storage(folder: ImageFolder, name: String) = StoredImage(
        url = "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/${folder.path}%2F$name?alt=media",
        folder = folder,
        path = "${folder.path}/$name"
    )

    /** Maya's photo, used by both of her campsites. */
    private val mayaSitePhoto = storage(ImageFolder.CAMPSITES, "jasper-pines.jpg")

    /** Omar's photo of Tunnel Mountain. */
    private val tunnelPhoto = storage(ImageFolder.CAMPSITES, "tunnel-mountain.jpg")

    /** Priya's profile photo. */
    private val priyaPhoto = storage(ImageFolder.PROFILES, "priya.jpg")

    /** An upload nothing uses any more. */
    private val leftoverPhoto = storage(ImageFolder.CAMPSITES, "old-listing.jpg")

    /** Gives the campsites and Priya their photos, for the removeImage tests. */
    private suspend fun withPhotos() {
        campsites.save(pinesRated.copy(imageUrl = mayaSitePhoto.url))
        campsites.save(wapitiFlats.copy(imageUrl = mayaSitePhoto.url))
        campsites.save(tunnelRated.copy(imageUrl = tunnelPhoto.url))
        users.updateProfileImage("device-priya", priyaPhoto.url)
    }

    @Before
    fun setUp() {
        campsites = FakeCampsiteRepository(initial = listOf(pinesRated, wapitiFlats, tunnelRated))
        lotteries = FakeLotteryRepository(initial = listOf(pinesSummer, jasperFall, banffWinter))
        waitlist = FakeWaitlistRepository(initial = listOf(priyaPines, avaPines, priyaFall, avaBanff))
        users = FakeUserRepository(initial = listOf(maya, omar, priya, ava, jordan))
        reports = FakeReportRepository(initial = listOf(mayaPhotos, mayaBooking, mayaOld, omarPhotos))
        ratings = FakeRatingRepository(initial = listOf(priyaTunnelRating, avaTunnelRating, mayaTunnelRating, avaPinesRating))
        images = FakeImageRepository(initial = listOf(mayaSitePhoto, tunnelPhoto, priyaPhoto, leftoverPhoto))
        notifications = FakeNotificationRepository(initial = emptyList())
        removal = AdminRemoval(campsites, lotteries, waitlist, users, reports, ratings, images, notifications, { "device-jordan" })
    }

    // This checks that removing a campsite succeeds and the campsite is gone afterwards.
    @Test
    fun removeCampsite_deletesCampsite() = runBlocking {
        val result = removal.removeCampsite("jasper-pines")
        assertTrue(result.isSuccess)
        assertNull(campsites.getById("jasper-pines"))
    }

    // This checks that a lottery covering only the removed campsite is deleted along with all its entries.
    @Test
    fun removeCampsite_singleCampsiteLottery_deletesLotteryAndEntries() = runBlocking {
        removal.removeCampsite("jasper-pines")
        assertNull(lotteries.getById("pines-summer"))
        assertTrue(waitlist.getEntriesForLottery("pines-summer").isEmpty())
    }

    // This checks that a lottery covering other campsites too is kept, with only the removed id taken out.
    @Test
    fun removeCampsite_multiCampsiteLottery_keepsLotteryWithoutIt() = runBlocking {
        removal.removeCampsite("jasper-pines")
        assertEquals(jasperFall.copy(campsiteIds = listOf("wapiti-flats")), lotteries.getById("jasper-fall"))
        assertEquals(listOf(priyaFall), waitlist.getEntriesForLottery("jasper-fall"))
    }

    // This checks that other campsites, their lotteries and their entries are left exactly as they were.
    @Test
    fun removeCampsite_otherCampsitesUntouched() = runBlocking {
        removal.removeCampsite("jasper-pines")
        assertEquals(wapitiFlats, campsites.getById("wapiti-flats"))
        assertEquals(tunnelRated, campsites.getById("tunnel-mountain"))
        assertEquals(banffWinter, lotteries.getById("banff-winter"))
        assertEquals(listOf(avaBanff), waitlist.getEntriesForLottery("banff-winter"))
    }

    // This checks that removing a campsite that doesn't exist fails and changes no lottery or entry.
    @Test
    fun removeCampsite_missing_fails() = runBlocking {
        val result = removal.removeCampsite("no-such-site")
        assertTrue(result.isFailure)
        assertEquals(3, campsites.observeAll().first().size)
        assertEquals(pinesSummer, lotteries.getById("pines-summer"))
        assertEquals(2, waitlist.getEntryCount("pines-summer"))
    }

    // This checks that the impact counts only the lotteries that would be deleted and the entries in them.
    @Test
    fun campsiteImpact_countsLotteriesAndEntries() = runBlocking {
        assertEquals(CampsiteImpact("Jasper Pines", 1, 2, 1), removal.campsiteImpact("jasper-pines"))
        assertEquals(CampsiteImpact("Wapiti Flats", 0, 0, 0), removal.campsiteImpact("wapiti-flats"))
        assertEquals(CampsiteImpact("Tunnel Mountain Village", 1, 1, 3), removal.campsiteImpact("tunnel-mountain"))
    }

    // This checks that the impact counts every rating of the campsite, and 0 for a campsite nobody rated.
    @Test
    fun campsiteImpact_countsRatings() = runBlocking {
        assertEquals(3, removal.campsiteImpact("tunnel-mountain")!!.ratingCount)
        assertEquals(1, removal.campsiteImpact("jasper-pines")!!.ratingCount)
        assertEquals(0, removal.campsiteImpact("wapiti-flats")!!.ratingCount)
    }

    // This checks that removing a campsite deletes every one of its ratings.
    @Test
    fun removeCampsite_deletesItsRatings() = runBlocking {
        val result = removal.removeCampsite("tunnel-mountain")
        assertTrue(result.isSuccess)
        assertTrue(ratings.observeForCampsite("tunnel-mountain").first().isEmpty())
        assertNull(ratings.getRating("tunnel-mountain", "device-priya"))
    }

    // This checks that removing a campsite keeps the ratings of other campsites, even by the same reviewers.
    @Test
    fun removeCampsite_otherCampsitesRatingsKept() = runBlocking {
        removal.removeCampsite("tunnel-mountain")
        assertEquals(avaPinesRating, ratings.getRating("jasper-pines", "device-ava"))
        assertEquals(listOf(avaPinesRating), ratings.observeForCampsite("jasper-pines").first())
    }

    // This checks that removing a campsite that doesn't exist deletes no ratings.
    @Test
    fun removeCampsite_missing_keepsRatings() = runBlocking {
        removal.removeCampsite("no-such-site")
        assertEquals(3, ratings.observeForCampsite("tunnel-mountain").first().size)
        assertEquals(1, ratings.observeForCampsite("jasper-pines").first().size)
    }

    // This checks that the impact of a campsite that doesn't exist is null.
    @Test
    fun campsiteImpact_missing_isNull() = runBlocking {
        assertNull(removal.campsiteImpact("no-such-site"))
    }

    // This checks that removing an entrant deletes their profile and their entry in every lottery.
    @Test
    fun removeProfile_deletesUserAndEntries() = runBlocking {
        val result = removal.removeProfile("device-priya", "device-jordan")
        assertTrue(result.isSuccess)
        assertNull(users.getById("device-priya"))
        assertNull(waitlist.getEntry("pines-summer", "device-priya"))
        assertNull(waitlist.getEntry("jasper-fall", "device-priya"))
    }

    // This checks that removing a campsite owner also removes their campsites and the lotteries left without one.
    @Test
    fun removeProfile_owner_alsoRemovesTheirCampsites() = runBlocking {
        val result = removal.removeProfile("device-maya", "device-jordan")
        assertTrue(result.isSuccess)
        assertNull(users.getById("device-maya"))
        assertNull(campsites.getById("jasper-pines"))
        assertNull(campsites.getById("wapiti-flats"))
        assertNull(lotteries.getById("pines-summer"))
        assertNull(lotteries.getById("jasper-fall"))
        assertTrue(waitlist.getEntriesForLottery("pines-summer").isEmpty())
        assertTrue(waitlist.getEntriesForLottery("jasper-fall").isEmpty())
    }

    // This checks that an admin can't remove their own profile, and that nothing is removed when they try.
    @Test
    fun removeProfile_self_fails_nothingRemoved() = runBlocking {
        val result = removal.removeProfile("device-maya", "device-maya")
        assertTrue(result.isFailure)
        assertEquals(maya, users.getById("device-maya"))
        assertEquals(3, campsites.observeAll().first().size)
        assertEquals(pinesSummer, lotteries.getById("pines-summer"))
        assertEquals(jasperFall, lotteries.getById("jasper-fall"))
        assertEquals(2, waitlist.getEntryCount("pines-summer"))
    }

    /** Everything sent to anyone except Jordan, the admin, who gets a copy of every removal. */
    private suspend fun sentToOthers() =
        notifications.observeAll().first().filter { it.recipient != "device-jordan" }

    // This checks that removing a profile sends that user, and nobody but the admin, one PROFILE_REMOVED
    // notification that says it was a policy violation and names them.
    @Test
    fun removeProfile_notifiesRemovedUserOnce() = runBlocking {
        assertTrue(removal.removeProfile("device-priya", "device-jordan").isSuccess)
        val sent = sentToOthers().single()
        assertEquals("device-priya", sent.recipient)
        assertEquals(NotificationType.PROFILE_REMOVED, sent.type)
        assertEquals("Profile removed due to policy violation", sent.title)
        assertEquals(
            "An admin removed the profile of Priya Sharma because it broke the app policy.",
            sent.content
        )
    }

    // This checks that Remove owner in policy review sends exactly one notification, to the owner.
    @Test
    fun removeOwner_notifiesRemovedOwnerOnce() = runBlocking {
        assertTrue(removal.removeOwner("device-maya", "device-jordan").isSuccess)
        val sent = sentToOthers().single()
        assertEquals("device-maya", sent.recipient)
        assertEquals(NotificationType.PROFILE_REMOVED, sent.type)
    }

    // This checks that a user who opted out is still removed but gets no notification (US 01.10.01).
    @Test
    fun removeProfile_optedOutUser_notNotified() = runBlocking {
        users.updateNotificationsOptOut("device-priya", true)
        assertTrue(removal.removeProfile("device-priya", "device-jordan").isSuccess)
        assertNull(users.getById("device-priya"))
        assertTrue(sentToOthers().isEmpty())
    }

    // This checks that a removal that fails notifies nobody.
    @Test
    fun removeProfile_fails_nobodyNotified() = runBlocking {
        assertTrue(removal.removeProfile("device-maya", "device-maya").isFailure)
        assertTrue(removal.removeProfile("device-nobody", "device-jordan").isFailure)
        assertTrue(notifications.observeAll().first().isEmpty())
    }

    // This checks that removing a user who doesn't exist fails and leaves every user in place.
    @Test
    fun removeProfile_missingUser_fails() = runBlocking {
        val result = removal.removeProfile("device-nobody", "device-jordan")
        assertTrue(result.isFailure)
        assertEquals(5, users.observeAll().first().size)
        assertEquals(2, waitlist.getEntryCount("pines-summer"))
    }

    // This checks that other users, their campsites and their entries are left exactly as they were.
    @Test
    fun removeProfile_otherUsersUntouched() = runBlocking {
        removal.removeProfile("device-priya", "device-jordan")
        assertEquals(ava, users.getById("device-ava"))
        assertEquals(maya, users.getById("device-maya"))
        assertNotNull(users.getById("device-jordan"))
        assertEquals(3, campsites.observeAll().first().size)
        assertEquals(listOf(avaPines), waitlist.getEntriesForLottery("pines-summer"))
        assertEquals(listOf(avaBanff), waitlist.getEntriesForLottery("banff-winter"))
        assertEquals(jasperFall, lotteries.getById("jasper-fall"))
    }

    // This checks that the impact counts the campsites a user owns and their entries across all lotteries.
    @Test
    fun profileImpact_countsCampsitesAndEntries() = runBlocking {
        assertEquals(ProfileImpact("Maya Thompson", 2, 0), removal.profileImpact("device-maya"))
        assertEquals(ProfileImpact("Omar Haddad", 1, 0), removal.profileImpact("device-omar"))
        assertEquals(ProfileImpact("Priya Sharma", 0, 2), removal.profileImpact("device-priya"))
        assertEquals(ProfileImpact("Ava Chen", 0, 2), removal.profileImpact("device-ava"))
    }

    // This checks that the impact of a user who doesn't exist is null.
    @Test
    fun profileImpact_missing_isNull() = runBlocking {
        assertNull(removal.profileImpact("device-nobody"))
    }

    /** Each report's status by id, for comparing whole sets at once. */
    private suspend fun statuses() = reports.observeAll().first().associate { it.id to it.status }

    // This checks that removing a reported owner deletes them and marks only their open reports as resolved.
    @Test
    fun removeOwner_removesUserAndResolvesReports() = runBlocking {
        val result = removal.removeOwner("device-maya", "device-jordan")
        assertTrue(result.isSuccess)
        assertNull(users.getById("device-maya"))
        assertNull(campsites.getById("jasper-pines"))
        assertEquals(
            mapOf(
                "maya-photos" to ReportStatus.OWNER_REMOVED,
                "maya-booking" to ReportStatus.OWNER_REMOVED,
                "maya-old" to ReportStatus.DISMISSED,
                "omar-photos" to ReportStatus.OPEN
            ),
            statuses()
        )
    }

    private fun imageReport(id: String, ownerId: String, campsiteId: String, url: String) =
        report(id, ownerId, campsiteId).copy(targetType = ReportTarget.IMAGE, imageUrl = url)

    // This checks that removing an image closes every OPEN report about that image and no other.
    @Test
    fun removeImage_resolvesOpenImageReports() = runBlocking {
        withPhotos()
        reports.save(imageReport("tunnel-image", "device-omar", "tunnel-mountain", tunnelPhoto.url))
        reports.save(imageReport("pines-image", "device-maya", "jasper-pines", mayaSitePhoto.url))
        assertTrue(removal.removeImage(tunnelPhoto.url).isSuccess)
        val after = statuses()
        assertEquals(ReportStatus.CONTENT_REMOVED, after["tunnel-image"])
        assertEquals(ReportStatus.OPEN, after["pines-image"])
        assertEquals(ReportStatus.OPEN, after["omar-photos"])
    }

    // This checks that removing a campsite closes its OPEN reports, and leaves already closed ones
    // and other campsites' reports alone.
    @Test
    fun removeCampsite_resolvesOpenCampsiteReports() = runBlocking {
        assertTrue(removal.removeCampsite("jasper-pines").isSuccess)
        assertEquals(
            mapOf(
                "maya-photos" to ReportStatus.CONTENT_REMOVED,
                "maya-booking" to ReportStatus.OPEN,
                "maya-old" to ReportStatus.DISMISSED,
                "omar-photos" to ReportStatus.OPEN
            ),
            statuses()
        )
    }

    // This checks that a report about a removed campsite's photo stays open while another campsite
    // still shows that photo, and closes when nothing shows it any more.
    @Test
    fun removeCampsite_sharedPhoto_keepsImageReportOpen() = runBlocking {
        withPhotos()
        reports.save(imageReport("shared-image", "device-maya", "jasper-pines", mayaSitePhoto.url))
        reports.save(imageReport("tunnel-image", "device-omar", "tunnel-mountain", tunnelPhoto.url))
        removal.removeCampsite("jasper-pines")
        removal.removeCampsite("tunnel-mountain")
        assertEquals(ReportStatus.OPEN, statuses()["shared-image"])
        assertEquals(ReportStatus.CONTENT_REMOVED, statuses()["tunnel-image"])
    }

    // This checks that a campsite that couldn't be removed keeps its reports open.
    @Test
    fun removeCampsite_fails_reportsStayOpen() = runBlocking {
        assertTrue(removal.removeCampsite("no-such-site").isFailure)
        assertEquals(ReportStatus.OPEN, statuses()["maya-photos"])
    }

    // This checks that if closing the reports fails after the campsite is gone, the removal still
    // succeeds, since trying again could never work.
    @Test
    fun removeCampsite_resolvingFails_stillSucceeds() = runBlocking {
        val broken = object : ReportRepository by reports {
            override suspend fun setStatus(reportId: String, status: ReportStatus) = throw IOException("offline")
        }
        val adminRemoval = AdminRemoval(campsites, lotteries, waitlist, users, broken, ratings, images, notifications, { "device-jordan" })
        assertTrue(adminRemoval.removeCampsite("jasper-pines").isSuccess)
        assertNull(campsites.getById("jasper-pines"))
        assertEquals(ReportStatus.OPEN, statuses()["maya-photos"])
    }

    // This checks that removing a reported owner deletes the ratings of their campsites, and keeps
    // other owners' campsite ratings and the ratings the removed owner wrote of other campsites.
    @Test
    fun removeOwner_deletesRatingsOfTheirCampsites() = runBlocking {
        val result = removal.removeOwner("device-maya", "device-jordan")
        assertTrue(result.isSuccess)
        assertTrue(ratings.observeForCampsite("jasper-pines").first().isEmpty())
        assertTrue(ratings.observeForCampsite("wapiti-flats").first().isEmpty())
        assertEquals(3, ratings.observeForCampsite("tunnel-mountain").first().size)
        assertEquals(mayaTunnelRating, ratings.getRating("tunnel-mountain", "device-maya"))
    }

    // This checks that an admin can't remove themselves as a reported owner, and their reports stay open.
    @Test
    fun removeOwner_self_fails_reportsStayOpen() = runBlocking {
        val result = removal.removeOwner("device-maya", "device-maya")
        assertTrue(result.isFailure)
        assertEquals(maya, users.getById("device-maya"))
        assertEquals(ReportStatus.OPEN, statuses()["maya-photos"])
        assertEquals(ReportStatus.OPEN, statuses()["maya-booking"])
    }

    // This checks that dismissing reports only changes that owner's open reports.
    @Test
    fun dismissReports_onlyThatOwner() = runBlocking {
        val result = removal.dismissReports("device-maya")
        assertTrue(result.isSuccess)
        assertEquals(
            mapOf(
                "maya-photos" to ReportStatus.DISMISSED,
                "maya-booking" to ReportStatus.DISMISSED,
                "maya-old" to ReportStatus.DISMISSED,
                "omar-photos" to ReportStatus.OPEN
            ),
            statuses()
        )
    }

    // This checks that dismissing reports leaves the owner, their campsites and their lotteries in place.
    @Test
    fun dismissReports_keepsUserAndCampsites() = runBlocking {
        removal.dismissReports("device-maya")
        assertEquals(maya, users.getById("device-maya"))
        assertEquals(pinesRated, campsites.getById("jasper-pines"))
        assertEquals(wapitiFlats, campsites.getById("wapiti-flats"))
        assertEquals(pinesSummer, lotteries.getById("pines-summer"))
        assertEquals(jasperFall, lotteries.getById("jasper-fall"))
    }

    // This checks that removing a rating deletes it and saves the average and count of the ratings left.
    @Test
    fun removeRating_deletesAndUpdatesAverage() = runBlocking {
        val result = removal.removeRating("tunnel-mountain", "device-priya")
        assertTrue(result.isSuccess)
        assertNull(ratings.getRating("tunnel-mountain", "device-priya"))
        val saved = campsites.getById("tunnel-mountain")!!
        assertEquals(4.5, saved.ratingAverage, 0.0001)
        assertEquals(2, saved.ratingCount)
        assertEquals(tunnelMountain.copy(ratingAverage = 4.5, ratingCount = 2), saved)
    }

    // This checks that removing a campsite's only rating sets its average and count back to zero.
    @Test
    fun removeRating_lastRating_averageZeroCountZero() = runBlocking {
        val result = removal.removeRating("jasper-pines", "device-ava")
        assertTrue(result.isSuccess)
        assertTrue(ratings.observeForCampsite("jasper-pines").first().isEmpty())
        val saved = campsites.getById("jasper-pines")!!
        assertEquals(0.0, saved.ratingAverage, 0.0)
        assertEquals(0, saved.ratingCount)
    }

    // This checks that removing a rating of a campsite that doesn't exist fails and changes no rating or campsite.
    @Test
    fun removeRating_missing_fails_nothingChanged() = runBlocking {
        assertTrue(removal.removeRating("no-such-site", "device-priya").isFailure)
        assertEquals(tunnelRated, campsites.getById("tunnel-mountain"))
        assertEquals(3, ratings.observeForCampsite("tunnel-mountain").first().size)
    }

    // This checks that a rating whose campsite is gone fails and is left in storage.
    @Test
    fun removeRating_campsiteMissing_keepsRating() = runBlocking {
        campsites.delete("jasper-pines")
        assertTrue(removal.removeRating("jasper-pines", "device-ava").isFailure)
        assertEquals(avaPinesRating, ratings.getRating("jasper-pines", "device-ava"))
    }

    // This checks that removing one rating leaves the other ratings and other campsites exactly as they were.
    @Test
    fun removeRating_otherRatingsUntouched() = runBlocking {
        removal.removeRating("tunnel-mountain", "device-priya")
        assertEquals(avaTunnelRating, ratings.getRating("tunnel-mountain", "device-ava"))
        assertEquals(mayaTunnelRating, ratings.getRating("tunnel-mountain", "device-maya"))
        assertEquals(avaPinesRating, ratings.getRating("jasper-pines", "device-ava"))
        assertEquals(pinesRated, campsites.getById("jasper-pines"))
        assertEquals(wapitiFlats, campsites.getById("wapiti-flats"))
    }

    // This checks that when the ratings can't be read, the removal fails, the campsite keeps its average and
    // count instead of getting 0, and the rating stays listed so the admin can press Remove again.
    @Test
    fun removeRating_readFails_doesNotOverwriteAverage() = runTest {
        val unreadable = object : RatingRepository by ratings {
            override suspend fun getAllForCampsite(campsiteId: String): List<Rating> = throw IOException("no network")
        }
        val adminRemoval = AdminRemoval(campsites, lotteries, waitlist, users, reports, unreadable, images, notifications, { "device-jordan" })
        val result = adminRemoval.removeRating("tunnel-mountain", "device-priya")
        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(tunnelRated, campsites.getById("tunnel-mountain"))
        assertEquals(priyaTunnelRating, ratings.getRating("tunnel-mountain", "device-priya"))
    }

    // This checks that when deleting the rating fails, pressing Remove again removes it and the average is right.
    @Test
    fun removeRating_deleteFails_retryRemovesRating() = runTest {
        val undeletable = object : RatingRepository by ratings {
            override suspend fun delete(campsiteId: String, userId: String): Unit = throw IOException("no network")
        }
        val adminRemoval = AdminRemoval(campsites, lotteries, waitlist, users, reports, undeletable, images, notifications, { "device-jordan" })
        assertTrue(adminRemoval.removeRating("tunnel-mountain", "device-priya").isFailure)
        assertEquals(priyaTunnelRating, ratings.getRating("tunnel-mountain", "device-priya"))

        assertTrue(removal.removeRating("tunnel-mountain", "device-priya").isSuccess)
        assertNull(ratings.getRating("tunnel-mountain", "device-priya"))
        assertEquals(tunnelMountain.copy(ratingAverage = 4.5, ratingCount = 2), campsites.getById("tunnel-mountain"))
    }

    // This checks that removing a rating that is already gone still recalculates a stale average.
    @Test
    fun removeRating_ratingAlreadyGone_stillRecalculatesAverage() = runTest {
        ratings.delete("tunnel-mountain", "device-priya")
        assertEquals(tunnelRated, campsites.getById("tunnel-mountain"))

        assertTrue(removal.removeRating("tunnel-mountain", "device-priya").isSuccess)
        assertEquals(tunnelMountain.copy(ratingAverage = 4.5, ratingCount = 2), campsites.getById("tunnel-mountain"))
    }

    // ---- Remove review (US 03.10.01) ----

    // This checks that removing a review empties the text and marks it removed, but keeps the score and date.
    @Test
    fun removeReview_clearsTextKeepsScore() = runBlocking {
        val result = removal.removeReview("tunnel-mountain", "device-priya")
        assertTrue(result.isSuccess)
        val saved = ratings.getRating("tunnel-mountain", "device-priya")!!
        assertEquals("", saved.review)
        assertTrue(saved.reviewRemoved)
        assertEquals(priyaTunnelRating.copy(review = "", reviewRemoved = true), saved)
        assertEquals(1, saved.score)
        assertEquals(priyaTunnelRating.createdAt, saved.createdAt)
    }

    // This checks that removing a review leaves the campsite's average, count and the other ratings as they were.
    @Test
    fun removeReview_averageUnchanged() = runBlocking {
        removal.removeReview("tunnel-mountain", "device-priya")
        assertEquals(tunnelRated, campsites.getById("tunnel-mountain"))
        val stats = ratingStats(ratings.observeForCampsite("tunnel-mountain").first())
        assertEquals(10.0 / 3, stats.average, 0.0001)
        assertEquals(3, stats.count)
        assertEquals(avaTunnelRating, ratings.getRating("tunnel-mountain", "device-ava"))
        assertEquals(mayaTunnelRating, ratings.getRating("tunnel-mountain", "device-maya"))
    }

    // This checks that a rating with no review text can't have its review removed, and is left as it was.
    @Test
    fun removeReview_noReviewText_fails() = runBlocking {
        val starsOnly = rating("jasper-pines", "device-jordan", 2, "")
        ratings.save(starsOnly)
        assertTrue(removal.removeReview("jasper-pines", "device-jordan").isFailure)
        assertEquals(starsOnly, ratings.getRating("jasper-pines", "device-jordan"))

        removal.removeReview("tunnel-mountain", "device-priya")
        assertTrue(removal.removeReview("tunnel-mountain", "device-priya").isFailure)
    }

    // This checks that removing the review of a rating that doesn't exist fails and changes nothing.
    @Test
    fun removeReview_missing_fails() = runBlocking {
        assertTrue(removal.removeReview("tunnel-mountain", "device-jordan").isFailure)
        assertTrue(removal.removeReview("no-such-site", "device-priya").isFailure)
        assertNull(ratings.getRating("tunnel-mountain", "device-jordan"))
        assertEquals(3, ratings.observeForCampsite("tunnel-mountain").first().size)
        assertEquals(tunnelRated, campsites.getById("tunnel-mountain"))
    }

    // This checks that removing a campsite photo clears it from the campsite and deletes the file.
    @Test
    fun removeImage_campsitePhoto_clearsImageUrlAndDeletesFile() = runBlocking {
        withPhotos()
        assertTrue(removal.removeImage(tunnelPhoto.url).isSuccess)
        assertNull(campsites.getById("tunnel-mountain")?.imageUrl)
        assertEquals(listOf(tunnelPhoto.url), images.deleted)
        assertFalse(images.listAll().any { it.url == tunnelPhoto.url })
    }

    // This checks that removing a profile photo clears it from the user's profile.
    @Test
    fun removeImage_profilePhoto_clearsProfileImage() = runBlocking {
        withPhotos()
        assertTrue(removal.removeImage(priyaPhoto.url).isSuccess)
        assertNull(users.getById("device-priya")?.profileImageUrl)
        assertEquals(listOf(priyaPhoto.url), images.deleted)
        val sent = notifications.getNotif("device-priya").single()
        assertEquals("An admin removed your profile photo because it broke the app policy.", sent.content)
    }

    // This checks that an owner whose two campsites share the removed photo gets exactly one
    // IMAGE_REMOVED notification naming both, and nobody else is notified.
    @Test
    fun removeImage_notifiesOwnerOnce() = runBlocking {
        withPhotos()
        removal.removeImage(mayaSitePhoto.url)
        val sent = notifications.getNotif("device-maya").single()
        assertEquals(NotificationType.IMAGE_REMOVED, sent.type)
        assertEquals("Image removed due to policy violation", sent.title)
        assertEquals(
            "An admin removed the photo on Jasper Pines, Wapiti Flats because it broke the app policy.",
            sent.content
        )
        assertTrue(notifications.getNotif("device-omar").isEmpty())
        assertTrue(notifications.getNotif("device-priya").isEmpty())
    }

    // This checks that a user who opted out of notifications still loses the photo but gets no
    // notification (US 01.10.01).
    @Test
    fun removeImage_optedOutUser_notNotified() = runBlocking {
        withPhotos()
        users.updateNotificationsOptOut("device-priya", true)
        assertTrue(removal.removeImage(priyaPhoto.url).isSuccess)
        assertNull(users.getById("device-priya")?.profileImageUrl)
        assertTrue(notifications.getNotif("device-priya").isEmpty())
    }

    // This checks that removing a file nothing uses deletes only the file: no campsite or profile
    // changes and nobody is notified.
    @Test
    fun removeImage_unusedFile_deletesFileOnly() = runBlocking {
        withPhotos()
        val campsitesBefore = campsites.observeAll().first()
        val usersBefore = users.observeAll().first()
        assertTrue(removal.removeImage(leftoverPhoto.url).isSuccess)
        assertEquals(listOf(leftoverPhoto.url), images.deleted)
        assertEquals(campsitesBefore, campsites.observeAll().first())
        assertEquals(usersBefore, users.observeAll().first())
        assertTrue(listOf("device-maya", "device-omar", "device-priya").all { notifications.getNotif(it).isEmpty() })
    }

    // This checks that clearing a campsite's photo leaves every other field, such as its rating
    // average and count, exactly as it was.
    @Test
    fun removeImage_otherCampsiteFieldsUnchanged() = runBlocking {
        withPhotos()
        removal.removeImage(tunnelPhoto.url)
        assertEquals(tunnelRated.copy(imageUrl = null), campsites.getById("tunnel-mountain"))
        assertEquals(wapitiFlats.copy(imageUrl = mayaSitePhoto.url), campsites.getById("wapiti-flats"))
    }

    // This checks that a blank URL or one no campsite, profile or file has fails with nothing
    // changed, deleted or sent.
    @Test
    fun removeImage_unknownUrl_fails_nothingChanged() = runBlocking {
        withPhotos()
        val campsitesBefore = campsites.observeAll().first()
        val usersBefore = users.observeAll().first()
        assertTrue(removal.removeImage("https://firebasestorage.googleapis.com/v0/b/x/o/gone.jpg").isFailure)
        assertTrue(removal.removeImage("  ").isFailure)
        assertTrue(images.deleted.isEmpty())
        assertEquals(4, images.listAll().size)
        assertEquals(campsitesBefore, campsites.observeAll().first())
        assertEquals(usersBefore, users.observeAll().first())
        assertTrue(notifications.getNotif("device-maya").isEmpty())
    }

    // This checks that if deleting the file fails, the failure is returned with nothing changed and
    // nobody notified, and that trying again removes the photo and notifies the owner.
    @Test
    fun removeImage_deleteFails_returnsFailure() = runBlocking {
        withPhotos()
        images.deleteFailure = IllegalStateException("Storage unavailable")
        assertTrue(removal.removeImage(tunnelPhoto.url).isFailure)
        assertEquals(tunnelPhoto.url, campsites.getById("tunnel-mountain")?.imageUrl)
        assertTrue(images.listAll().any { it.url == tunnelPhoto.url })
        assertTrue(notifications.observeAll().first().isEmpty())

        images.deleteFailure = null
        assertTrue(removal.removeImage(tunnelPhoto.url).isSuccess)
        assertNull(campsites.getById("tunnel-mountain")?.imageUrl)
        assertEquals(1, notifications.getNotif("device-omar").size)
    }

    // A shared lottery that's locked (accepted collaborators, drawn, or closed) refuses the owner's
    // save(), like Firestore does; the admin removal must still take the campsite out of it.
    @Test
    fun removeCampsite_lockedSharedLottery_stillRemoved() = runBlocking {
        val locked = object : com.example.trails.data.repository.LotteryRepository by lotteries {
            override suspend fun save(lottery: Lottery): String =
                throw IllegalArgumentException("This lottery's settings are locked.")
        }
        val adminRemoval = AdminRemoval(campsites, locked, waitlist, users, reports, ratings, images, notifications, { "device-jordan" })

        val result = adminRemoval.removeCampsite("jasper-pines")

        assertTrue(result.isSuccess)
        assertNull(campsites.getById("jasper-pines"))
        assertEquals(listOf("wapiti-flats"), lotteries.getById("jasper-fall")?.campsiteIds)
    }
}
