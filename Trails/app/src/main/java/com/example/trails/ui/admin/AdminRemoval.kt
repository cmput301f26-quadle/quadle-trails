// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.01.01, 03.02.01, 03.07.01, 03.09.01, 03.10.01, 03.06.01, 03.03.01
// PURPOSE: Removes campsites and user profiles an administrator takes down,
//   and everything that depends on them, so no lottery or waitlist entry is
//   left pointing at something that no longer exists. Also closes policy
//   reports when the admin removes a reported owner, campsite or image, or dismisses the reports,
//   removes single ratings that break app policy, keeping the campsite's
//   average and count in step, or only a rating's review text, keeping its stars,
//   and removes uploaded images, clearing every campsite or profile that uses one
//   and notifying its owner. A removed user is notified too, and the admin gets a copy of every
//   removal in their own notifications.
// Outstanding issues:
//   - Guests with reservations aren't notified and reservations aren't cancelled
//     (needs reservations and notifications, Part 4).
//   - The removed user's ratings stay in storage.
//   - The steps are separate writes, not one Firestore batch, so a failure
//     part-way through can leave some lotteries already changed, some of a
//     removed campsite's ratings already deleted (or, if deleting a rating fails
//     after the campsite's average was saved, an average that leaves that rating
//     out). A failed sync leaves the average stale until the admin retries.
//   - removeImage is also separate writes: if clearing a campsite or profile fails after the file
//     was deleted, it returns the failure and removing it again clears the rest, but owners whose
//     campsites were cleared the first time aren't notified.
//   - Closing the reports about a removed campsite or image is best effort: the content is already
//     gone, so if it fails (or another admin's report hasn't reached this device yet) the removal
//     still succeeds and the report stays open until an admin dismisses it.
//   - removeProfile leaves the user's reports OPEN; policy review hides them because the user is gone.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.ImageRepository
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.data.repository.NotificationRepository
import com.example.trails.data.repository.RatingRepository
import com.example.trails.data.repository.ReportRepository
import com.example.trails.data.repository.UserRepository
import com.example.trails.data.repository.WaitlistRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * What removing a campsite takes with it, shown in the confirmation dialog.
 *
 * @property name the campsite's display name.
 * @property lotteryCount lotteries that will be deleted because this is their only campsite.
 * @property entryCount waitlist entries in those lotteries, deleted with them.
 * @property ratingCount the campsite's ratings, deleted with it.
 */
data class CampsiteImpact(val name: String, val lotteryCount: Int, val entryCount: Int, val ratingCount: Int = 0)

/**
 * What removing a user profile takes with it, shown in the confirmation dialog.
 *
 * @property name the user's display name.
 * @property campsiteCount campsites the user owns, removed with them.
 * @property entryCount the user's own waitlist entries across all lotteries.
 */
data class ProfileImpact(val name: String, val campsiteCount: Int, val entryCount: Int)

/** Headline of the notification sent when an admin removes someone's image. */
const val IMAGE_REMOVED_TITLE = "Image removed due to policy violation"

/** Headline of the notification sent when an admin removes someone's profile. */
const val PROFILE_REMOVED_TITLE = "Profile removed due to policy violation"

/** Headline of the notification an admin gets after removing a campsite. */
const val CAMPSITE_REMOVED_TITLE = "Campsite removed due to policy violation"

/** Headline of the notification an admin gets after removing a rating. */
const val RATING_REMOVED_TITLE = "Rating removed due to policy violation"

/** Headline of the notification an admin gets after removing a review's text. */
const val REVIEW_REMOVED_TITLE = "Review removed due to policy violation"

/**
 * Administrator removals. Plain class with no Android parts, so it can be unit-tested with fakes.
 *
 * @param campsiteRepository where campsites are stored.
 * @param lotteryRepository where lotteries are stored.
 * @param waitlistRepository where each lottery's waitlist entries are stored.
 * @param userRepository where user profiles are stored.
 * @param reportRepository where policy reports against owners are stored.
 * @param ratingRepository where campsite ratings are stored.
 * @param imageRepository where uploaded images are stored.
 * @param notificationRepository used to tell people their photo or profile was removed, and the
 *   admin about everything they removed.
 * @param adminId returns the device id of the admin doing the removals, who gets the copies.
 */
class AdminRemoval(
    private val campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    private val lotteryRepository: LotteryRepository = AppContainer.lotteryRepository,
    private val waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository,
    private val userRepository: UserRepository = AppContainer.userRepository,
    private val reportRepository: ReportRepository = AppContainer.reportRepository,
    private val ratingRepository: RatingRepository = AppContainer.ratingRepository,
    private val imageRepository: ImageRepository = AppContainer.imageRepository,
    private val notificationRepository: NotificationRepository = AppContainer.notificationRepository,
    private val adminId: () -> String = { CurrentUser.id() }
) {
    /**
     * Counts what [removeCampsite] would delete, without changing anything.
     *
     * @param campsiteId id of the campsite the admin is about to remove.
     * @return the campsite's name with the number of lotteries, waitlist entries and ratings
     *   that go with it, or null if the campsite doesn't exist.
     */
    suspend fun campsiteImpact(campsiteId: String): CampsiteImpact? {
        val campsite = campsiteRepository.getById(campsiteId) ?: return null
        val doomed = lotteriesFor(campsiteId).filter { it.campsiteIds.size == 1 }
        val entries = doomed.sumOf { waitlistRepository.getEntryCount(it.id) }
        val ratings = ratingRepository.observeForCampsite(campsiteId).first().size
        return CampsiteImpact(campsite.name, doomed.size, entries, ratings)
    }

    /**
     * Removes a campsite for everyone (US 03.01.01). Each lottery covering it either loses
     * it from [com.example.trails.data.model.Lottery.campsiteIds], or, if it was the
     * lottery's only campsite, is deleted together with every waitlist entry in it.
     * Then every rating of the campsite is deleted, and the campsite itself is deleted last.
     * Afterwards its OPEN reports are marked CONTENT_REMOVED (US 03.07.01), except ones about a
     * photo that another campsite or a profile still shows, and the admin gets a copy.
     *
     * @param campsiteId id of the campsite to remove.
     * @return success, or a failure if the campsite doesn't exist or a write fails; a failure to
     *   close the reports doesn't count.
     */
    suspend fun removeCampsite(campsiteId: String): Result<Unit> = toTheEnd {
        val name = campsiteRepository.getById(campsiteId)?.let(::campsiteName)
        deleteCampsite(campsiteId)
        tellAdmin(
            adminId(), CAMPSITE_REMOVED_TITLE,
            "You removed the campsite $name because it broke the app policy.", NotificationType.CAMPSITE_REMOVED
        )
        bestEffort {
            val shown = campsiteRepository.observeAll().first().filter { it.id != campsiteId }.map { it.imageUrl } +
                userRepository.observeAll().first().map { it.profileImageUrl }
            resolveReports {
                it.campsiteId == campsiteId && (it.targetType != ReportTarget.IMAGE || it.imageUrl !in shown)
            }
        }
    }

    /**
     * Deletes a campsite with its lotteries, entries and ratings, leaving its reports alone.
     *
     * @param campsiteId id of the campsite to delete.
     * @throws Exception if the campsite doesn't exist or a write fails.
     */
    private suspend fun deleteCampsite(campsiteId: String) {
        campsiteRepository.getById(campsiteId)
            ?: throw IllegalArgumentException("Campsite not found")
        for (lottery in lotteriesFor(campsiteId)) {
            if (lottery.campsiteIds.size == 1) {
                waitlistRepository.getEntriesForLottery(lottery.id).forEach {
                    waitlistRepository.deleteEntry(lottery.id, it.userId)
                }
                lotteryRepository.delete(lottery.id)
            } else {
                // not save(): that's the owner's edit and refuses locked or drawn lotteries
                lotteryRepository.removeCampsite(lottery.id, campsiteId)
            }
        }
        ratingRepository.deleteForCampsite(campsiteId)
        campsiteRepository.delete(campsiteId)
    }

    /**
     * Counts what [removeProfile] would delete, without changing anything.
     *
     * @param userId device id of the user the admin is about to remove.
     * @return the user's name with the number of campsites they own and their waitlist
     *   entries across all lotteries, or null if the user doesn't exist.
     */
    suspend fun profileImpact(userId: String): ProfileImpact? {
        val user = userRepository.getById(userId) ?: return null
        val campsites = campsiteRepository.observeByOwner(userId).first()
        val entries = lotteryRepository.observeAll().first()
            .count { waitlistRepository.getEntry(it.id, userId) != null }
        return ProfileImpact(user.name, campsites.size, entries)
    }

    /**
     * Removes a user profile for everyone (US 03.02.01). Each campsite the user owns is
     * removed like [removeCampsite] but keeping its reports as they are, then the user's waitlist
     * entries in every lottery are deleted, and the profile itself is deleted last. Then one
     * PROFILE_REMOVED notification is sent to them, unless they opted out (US 01.10.01); it also
     * shows the removal in the admin notification log. The admin gets a copy. A failure to send
     * either doesn't count.
     *
     * @param userId device id of the user to remove.
     * @param currentUserId device id of the admin doing the removal; an admin can't remove
     *   their own profile.
     * @return success, or a failure (with nothing removed) if [userId] is the admin's own id
     *   or the user doesn't exist, or a failure if a write fails.
     */
    suspend fun removeProfile(userId: String, currentUserId: String): Result<Unit> = toTheEnd {
        require(userId != currentUserId) { "An admin can't remove their own profile" }
        val user = userRepository.getById(userId) ?: throw IllegalArgumentException("User not found")
        for (campsite in campsiteRepository.observeByOwner(userId).first()) {
            deleteCampsite(campsite.id)
        }
        for (lottery in lotteryRepository.observeAll().first()) {
            if (waitlistRepository.getEntry(lottery.id, userId) != null) {
                waitlistRepository.deleteEntry(lottery.id, userId)
            }
        }
        userRepository.delete(userId)

        // The opt-out is taken from the profile read above: it can't be looked up once deleted.
        // The name is in the text because the log can't look up a deleted user's name.
        if (!user.notificationsOptOut) bestEffort {
            notificationRepository.sendNotif(
                userId,
                PROFILE_REMOVED_TITLE,
                "An admin removed the profile of ${adminProfileDisplayName(user)} because it broke the app policy.",
                NotificationType.PROFILE_REMOVED,
                null
            )
        }
        tellAdmin(
            currentUserId, PROFILE_REMOVED_TITLE,
            "You removed the profile of ${adminProfileDisplayName(user)} because it broke the app policy.",
            NotificationType.PROFILE_REMOVED
        )
    }

    /**
     * Removes a reported campsite owner after policy review (US 03.07.01): the owner is removed
     * with [removeProfile], then their OPEN reports are marked OWNER_REMOVED.
     *
     * @param ownerId device id of the reported owner.
     * @param currentUserId device id of the admin doing the removal.
     * @return success, or the failure from [removeProfile], in which case the reports stay OPEN;
     *   or a failure if updating the reports fails.
     */
    suspend fun removeOwner(ownerId: String, currentUserId: String): Result<Unit> = toTheEnd {
        removeProfile(ownerId, currentUserId).getOrThrow()
        reportRepository.setStatusForOwner(ownerId, ReportStatus.OPEN, ReportStatus.OWNER_REMOVED)
    }

    /**
     * Dismisses every OPEN report against one owner after policy review found no violation
     * (US 03.07.01). The owner, their campsites and their entries are left as they are.
     *
     * @param ownerId device id of the reported owner.
     * @return success, or a failure if the write fails.
     */
    suspend fun dismissReports(ownerId: String): Result<Unit> = toTheEnd {
        reportRepository.setStatusForOwner(ownerId, ReportStatus.OPEN, ReportStatus.DISMISSED)
    }

    /**
     * Removes one rating that violates app policy (US 03.09.01). First the campsite's
     * ratingAverage and ratingCount are recalculated without it and only those two fields are
     * saved, then the rating is deleted. In this order, a failure leaves the rating on the admin's
     * page, so pressing Remove again fixes it. If the rating is already gone, the stats are still
     * recalculated. Otherwise the admin gets a copy.
     *
     * @param campsiteId id of the rated campsite.
     * @param userId device id of the reviewer whose rating is removed.
     * @return success, or a failure (with nothing changed) if the campsite doesn't exist, or a
     *   failure if a read or write fails; the rating is then still in storage.
     */
    suspend fun removeRating(campsiteId: String, userId: String): Result<Unit> = toTheEnd {
        val campsite = campsiteRepository.getById(campsiteId)
            ?: throw IllegalArgumentException("Campsite not found")
        val rating = ratingRepository.getRating(campsiteId, userId)
        syncRatingStats(campsiteId, ratingRepository, campsiteRepository, withoutUserId = userId)
        if (rating != null) {
            ratingRepository.delete(campsiteId, userId)
            tellAdmin(
                adminId(), RATING_REMOVED_TITLE,
                "You removed ${reviewerName(userId)}'s ${rating.score}-star rating of ${campsiteName(campsite)} " +
                    "because it broke the app policy.",
                NotificationType.RATING_REMOVED
            )
        }
    }

    /**
     * Removes the written review of one rating that violates app policy (US 03.10.01). The
     * rating is saved again with an empty review and reviewRemoved set; its score and createdAt
     * stay, so the campsite's ratingAverage and ratingCount don't change and aren't rewritten.
     * The admin gets a copy.
     *
     * @param campsiteId id of the rated campsite.
     * @param userId device id of the reviewer whose review text is removed.
     * @return success, or a failure (with nothing changed) if the rating doesn't exist or has
     *   no review text, or a failure if the write fails.
     */
    suspend fun removeReview(campsiteId: String, userId: String): Result<Unit> = toTheEnd {
        val rating = ratingRepository.getRating(campsiteId, userId)
            ?: throw IllegalArgumentException("Rating not found")
        require(rating.review.isNotBlank()) { "Rating has no review text" }
        ratingRepository.save(rating.copy(review = "", reviewRemoved = true))
        bestEffort {
            val site = campsiteRepository.getById(campsiteId)?.let(::campsiteName) ?: "a campsite"
            tellAdmin(
                adminId(), REVIEW_REMOVED_TITLE,
                "You removed the text of ${reviewerName(userId)}'s review of $site " +
                    "because it broke the app policy. Their star rating stays.",
                NotificationType.REVIEW_REMOVED
            )
        }
    }

    /**
     * Removes an image that breaks app policy (US 03.03.01). The file is deleted from Storage first
     * (sample photos that aren't in Storage are skipped by the repository), so if that fails nothing
     * has changed and the admin can try again. Then every campsite using it is saved with no photo
     * (nothing else changed), every profile using it has its photo cleared, and each affected owner
     * or user gets one IMAGE_REMOVED notification, unless they opted out of notifications
     * (US 01.10.01). The admin gets a copy, unless they were just told as the owner. Last, OPEN
     * reports about the image are marked CONTENT_REMOVED (US 03.07.01).
     *
     * @param url the image's URL.
     * @return success (also if only closing the reports failed); a failure with nothing changed if
     *   [url] is blank or no campsite, profile or stored file has it; or a failure if a write fails (see the file's Outstanding issues).
     */
    suspend fun removeImage(url: String): Result<Unit> = toTheEnd {
        require(url.isNotBlank()) { "Image URL is blank" }
        val campsites = campsiteRepository.observeAll().first().filter { it.imageUrl == url }
        val users = userRepository.observeAll().first().filter { it.profileImageUrl == url }
        val stored = imageRepository.listAll().any { it.url == url }
        require(campsites.isNotEmpty() || users.isNotEmpty() || stored) { "Image not found" }

        imageRepository.delete(url)
        campsites.forEach { campsiteRepository.save(it.copy(imageUrl = null)) }
        users.forEach { userRepository.updateProfileImage(it.deviceId, null) }

        // One notification per person: a campsite owner hears about their campsites, and a user
        // whose profile photo it was (and who owns none of those campsites) about their profile.
        val campsitesByOwner = campsites.groupBy { it.ownerId }.filterKeys { it.isNotBlank() }
        for ((ownerId, owned) in campsitesByOwner) {
            val names = owned.joinToString(", ", transform = ::campsiteName)
            bestEffort {
                notifyImageRemoved(ownerId, "An admin removed the photo on $names because it broke the app policy.")
            }
        }
        val photoUsers = users.filter { it.deviceId !in campsitesByOwner }
        photoUsers.forEach {
            bestEffort {
                notifyImageRemoved(it.deviceId, "An admin removed your profile photo because it broke the app policy.")
            }
        }

        // An admin who removed their own photo was already told above.
        val admin = adminId()
        if (admin !in campsitesByOwner && photoUsers.none { it.deviceId == admin }) {
            val what = when {
                campsites.isNotEmpty() -> "the photo on ${campsites.joinToString(", ", transform = ::campsiteName)}"
                users.isNotEmpty() -> "${users.joinToString(", ", transform = ::adminProfileDisplayName)}'s profile photo"
                else -> "an uploaded image that wasn't in use"
            }
            tellAdmin(
                admin, IMAGE_REMOVED_TITLE, "You removed $what because it broke the app policy.",
                NotificationType.IMAGE_REMOVED
            )
        }
        bestEffort { resolveReports { it.targetType == ReportTarget.IMAGE && it.imageUrl == url } }
    }

    /**
     * Sends one IMAGE_REMOVED notification to [userId] unless their profile says they opted out.
     * The repository checks the opt-out too, as for every other sender.
     */
    private suspend fun notifyImageRemoved(userId: String, content: String) {
        if (userRepository.getById(userId)?.notificationsOptOut == true) return
        notificationRepository.sendNotif(userId, IMAGE_REMOVED_TITLE, content, NotificationType.IMAGE_REMOVED, null)
    }

    /**
     * Sends the admin a copy of something they removed. The repository skips admins who opted out.
     * A failure to send doesn't fail the removal.
     *
     * @param admin device id of the admin; nothing is sent if it's blank.
     * @param title the headline.
     * @param content what was removed.
     * @param type the kind of removal.
     */
    private suspend fun tellAdmin(admin: String, title: String, content: String, type: NotificationType) {
        if (admin.isBlank()) return
        bestEffort { notificationRepository.sendNotif(admin, title, content, type, null) }
    }

    /** A reviewer's display name, or "an unknown user" if their profile is gone or can't be read. */
    private suspend fun reviewerName(userId: String): String {
        var name = "an unknown user"
        bestEffort { userRepository.getById(userId)?.let { name = adminProfileDisplayName(it) } }
        return name
    }

    /** A campsite's name, or "an unnamed campsite" if it is blank. */
    private fun campsiteName(campsite: Campsite): String = campsite.name.ifBlank { "an unnamed campsite" }

    /**
     * Runs a removal to the end even if the admin leaves the page while it's running, so nothing is
     * left removed without its notifications and reports being updated.
     *
     * @param steps the removal's steps.
     * @return success, or the failure that stopped it.
     */
    private suspend fun toTheEnd(steps: suspend () -> Unit): Result<Unit> =
        withContext(NonCancellable) { runCatching { steps() } }

    /**
     * Marks OPEN reports as CONTENT_REMOVED.
     *
     * @param matches picks the reports about the content that was removed.
     */
    private suspend fun resolveReports(matches: (Report) -> Boolean) {
        reportRepository.observeAll().first()
            .filter { it.status == ReportStatus.OPEN && matches(it) }
            .forEach { bestEffort { reportRepository.setStatus(it.id, ReportStatus.CONTENT_REMOVED) } }
    }

    /**
     * Runs a follow-up step whose failure must not fail the removal. The repositories log it.
     *
     * @param step what to do.
     */
    private suspend fun bestEffort(step: suspend () -> Unit) {
        try {
            step()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    /** Every lottery whose campsiteIds include [campsiteId]. */
    private suspend fun lotteriesFor(campsiteId: String) =
        lotteryRepository.observeAll().first().filter { campsiteId in it.campsiteIds }
}
