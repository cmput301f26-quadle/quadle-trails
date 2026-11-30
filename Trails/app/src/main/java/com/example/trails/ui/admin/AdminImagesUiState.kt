// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01
// PURPOSE: Plain-Kotlin state and list-building logic for the admin's Images screen and Image
//   page: works out what every uploaded image belongs to, filters and counts them, and words the
//   "Remove image?" dialog.
// Outstanding issues: there is no flag data yet, so there is no Flagged filter.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.model.Campsite
import com.example.trails.data.model.User
import com.example.trails.data.repository.StoredImage

/** What an image is used for. */
enum class ImageKind {
    /** The photo of at least one campsite. */
    CAMPSITE,

    /** The profile photo of at least one user (and no campsite). */
    PROFILE,

    /** An uploaded file that no campsite or profile uses. */
    UNUSED
}

/** The filter chips above the admin's Images grid. */
enum class ImageFilter {
    /** Every image, including unused files. */
    ALL,

    /** Only campsite photos. */
    CAMPSITES,

    /** Only profile photos. */
    PROFILES
}

/**
 * One image on the admin's Images grid and Image page.
 *
 * @property url the image's URL; also the id the Image page is opened with.
 * @property kind what the image is used for.
 * @property title first caption line: the campsite name, the user's name, or "Not in use".
 * @property subtitle second caption line: "by <owner name>", "Profile photo" or "Uploaded file".
 * @property campsiteId id of the campsite using the image, or null if no campsite does.
 * @property userId device id of the user whose profile photo it is, or null if none.
 * @property ownerId device id of the person told when the image is removed: the campsite's owner,
 *   or the profile's user; null for an unused file.
 * @property ownerName display name of [ownerId], or null for an unused file.
 */
data class AdminImageItem(
    val url: String,
    val kind: ImageKind,
    val title: String,
    val subtitle: String,
    val campsiteId: String? = null,
    val userId: String? = null,
    val ownerId: String? = null,
    val ownerName: String? = null
)

/** Every situation the admin's Images screen can be in. */
sealed interface AdminImagesUiState {
    /** Waiting for the images, campsites and users to load. */
    data object Loading : AdminImagesUiState

    /**
     * Everything is loaded.
     *
     * @property items the images matching [filter], in display order.
     * @property filter the selected filter chip.
     * @property countLine the muted line above the grid, e.g. "3 images".
     */
    data class Loaded(
        val items: List<AdminImageItem>,
        val filter: ImageFilter,
        val countLine: String
    ) : AdminImagesUiState
}

/** Every situation the admin's Image page can be in. */
sealed interface AdminImageUiState {
    /** Waiting for the image, campsites and users to load. */
    data object Loading : AdminImageUiState

    /** No campsite, profile or uploaded file has that URL (e.g. it was already removed). */
    data object NotFound : AdminImageUiState

    /**
     * The image is loaded.
     *
     * @property item the image and what it belongs to.
     * @property removal where the Remove image flow is.
     */
    data class Loaded(
        val item: AdminImageItem,
        val removal: ImageRemovalState = ImageRemovalState.Idle
    ) : AdminImageUiState
}

/** Where the Remove image flow is. */
sealed interface ImageRemovalState {
    /** No dialog open and nothing running. */
    data object Idle : ImageRemovalState

    /** The "Remove image?" dialog is open, waiting for Cancel or Remove. */
    data object Confirming : ImageRemovalState

    /** The admin tapped Remove; the dialog stays open with its buttons disabled. */
    data object Removing : ImageRemovalState

    /** The last removal failed; the dialog is closed and an error is shown. */
    data object Error : ImageRemovalState
}

/**
 * Builds the list of every image an admin can moderate: every file in Storage plus every image
 * URL a campsite or profile uses that isn't in Storage (such as the bundled sample photos), each
 * URL once. An image is a campsite photo if any campsite uses it, else a profile photo if any
 * profile uses it, else unused. Campsite photos come first, then profile photos, then unused
 * files; inside each group they are sorted by name, ignoring case.
 * Kept free of coroutines so it can be unit-tested directly.
 *
 * @param stored every file in Storage, from ImageRepository.listAll.
 * @param campsites every campsite.
 * @param users every user profile.
 * @return one item per distinct image URL, in display order.
 */
fun buildAdminImages(
    stored: List<StoredImage>,
    campsites: List<Campsite>,
    users: List<User>
): List<AdminImageItem> {
    val usersById = users.associateBy { it.deviceId }
    val campsiteByUrl = campsites
        .filter { !it.imageUrl.isNullOrBlank() }
        .sortedBy { it.name.lowercase() }
        .groupBy { it.imageUrl!! }
    val userByUrl = users
        .filter { !it.profileImageUrl.isNullOrBlank() }
        .sortedBy { it.name.lowercase() }
        .groupBy { it.profileImageUrl!! }
    val urls = (stored.map { it.url } + campsiteByUrl.keys + userByUrl.keys)
        .filter { it.isNotBlank() }
        .distinct()
    return urls
        .map { url ->
            val campsite = campsiteByUrl[url]?.first()
            val user = userByUrl[url]?.first()
            when {
                campsite != null -> {
                    val owner = usersById[campsite.ownerId]?.let(::adminProfileDisplayName) ?: "Unknown owner"
                    AdminImageItem(
                        url = url, kind = ImageKind.CAMPSITE, title = campsiteDisplayName(campsite),
                        subtitle = "by $owner", campsiteId = campsite.id, ownerId = campsite.ownerId,
                        ownerName = owner
                    )
                }
                user != null -> {
                    val name = adminProfileDisplayName(user)
                    AdminImageItem(
                        url = url, kind = ImageKind.PROFILE, title = name, subtitle = "Profile photo",
                        userId = user.deviceId, ownerId = user.deviceId, ownerName = name
                    )
                }
                else -> AdminImageItem(url = url, kind = ImageKind.UNUSED, title = "Not in use", subtitle = "Uploaded file")
            }
        }
        .sortedWith(compareBy({ it.kind.ordinal }, { it.title.lowercase() }, { it.url }))
}

/**
 * The images to show under a filter chip.
 *
 * @param items every image, from [buildAdminImages].
 * @param filter the selected chip.
 * @return all [items] for [ImageFilter.ALL], otherwise only campsite or only profile photos,
 *   keeping their order.
 */
fun filterImages(items: List<AdminImageItem>, filter: ImageFilter): List<AdminImageItem> = when (filter) {
    ImageFilter.ALL -> items
    ImageFilter.CAMPSITES -> items.filter { it.kind == ImageKind.CAMPSITE }
    ImageFilter.PROFILES -> items.filter { it.kind == ImageKind.PROFILE }
}

/**
 * The muted count line above the grid.
 *
 * @param count number of images shown.
 * @return "1 image" for one, otherwise "N images".
 */
fun imageCountLine(count: Int): String = if (count == 1) "1 image" else "$count images"

/**
 * Builds the Images screen state. Kept free of coroutines so it can be unit-tested directly.
 *
 * @param stored every file in Storage.
 * @param campsites every campsite.
 * @param users every user profile.
 * @param filter the selected chip.
 * @return [AdminImagesUiState.Loaded] with the filtered images and their count line.
 */
fun buildAdminImagesState(
    stored: List<StoredImage>,
    campsites: List<Campsite>,
    users: List<User>,
    filter: ImageFilter
): AdminImagesUiState.Loaded {
    val shown = filterImages(buildAdminImages(stored, campsites, users), filter)
    return AdminImagesUiState.Loaded(shown, filter, imageCountLine(shown.size))
}

/**
 * Builds the Image page state for one URL. Kept free of coroutines so it can be unit-tested directly.
 *
 * @param imageUrl the URL the page was opened with.
 * @param stored every file in Storage.
 * @param campsites every campsite.
 * @param users every user profile.
 * @param removal where the Remove image flow is.
 * @return [AdminImageUiState.Loaded] for the image, or [AdminImageUiState.NotFound] if nothing has
 *   that URL.
 */
fun buildAdminImageState(
    imageUrl: String,
    stored: List<StoredImage>,
    campsites: List<Campsite>,
    users: List<User>,
    removal: ImageRemovalState = ImageRemovalState.Idle
): AdminImageUiState {
    val item = buildAdminImages(stored, campsites, users).firstOrNull { it.url == imageUrl }
        ?: return AdminImageUiState.NotFound
    return AdminImageUiState.Loaded(item, removal)
}

/**
 * The line on the Image page saying what the image belongs to.
 *
 * @param item the image being shown.
 * @return e.g. "Campsite photo · Tunnel Mountain Site 14 · by Daniel Whitehorse",
 *   "Profile photo of Daniel Whitehorse", or "Not used by any campsite or profile".
 */
fun imageOwnerLine(item: AdminImageItem): String = when (item.kind) {
    ImageKind.CAMPSITE -> "Campsite photo · ${item.title} · ${item.subtitle}"
    ImageKind.PROFILE -> "Profile photo of ${item.ownerName ?: item.title}"
    ImageKind.UNUSED -> "Not used by any campsite or profile"
}

/**
 * The body of the "Remove image?" dialog.
 *
 * @param item the image the admin is about to remove; its kind picks the wording.
 * @param campsiteName the campsite using the photo, or null to say "this campsite".
 * @param ownerName the person who is notified, or null to say "the owner".
 * @return e.g. "It's removed from Tunnel Mountain Site 14 and Daniel Whitehorse is notified. This
 *   can't be undone.", "It's removed from Daniel Whitehorse's profile and they are notified. This
 *   can't be undone.", or "The file is deleted. This can't be undone." for an unused file.
 */
fun removeImageMessage(item: AdminImageItem, campsiteName: String?, ownerName: String?): String {
    val owner = ownerName?.takeIf { it.isNotBlank() } ?: "the owner"
    return when (item.kind) {
        ImageKind.CAMPSITE -> {
            val site = campsiteName?.takeIf { it.isNotBlank() } ?: "this campsite"
            "It's removed from $site and $owner is notified. This can't be undone."
        }
        ImageKind.PROFILE -> "It's removed from $owner's profile and they are notified. This can't be undone."
        ImageKind.UNUSED -> "The file is deleted. This can't be undone."
    }
}

/** A campsite's name, or "Unnamed campsite" if it is blank. */
private fun campsiteDisplayName(campsite: Campsite): String =
    campsite.name.takeIf { it.isNotBlank() } ?: "Unnamed campsite"
