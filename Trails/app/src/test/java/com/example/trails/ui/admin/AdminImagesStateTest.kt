// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01
// PURPOSE: Unit tests for the admin Images logic: what each image belongs to, filtering,
//   ordering, the count line and the "Remove image?" message.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.ImageFolder
import com.example.trails.data.repository.StoredImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminImagesStateTest {

    private fun storage(folder: ImageFolder, name: String) = StoredImage(
        url = "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/${folder.path}%2F$name?alt=media",
        folder = folder,
        path = "${folder.path}/$name"
    )

    private val banffPhoto = storage(ImageFolder.CAMPSITES, "banff.jpg")
    private val jasperPhoto = storage(ImageFolder.CAMPSITES, "jasper.jpg")
    private val danielPhoto = storage(ImageFolder.PROFILES, "daniel.jpg")
    private val leftoverPhoto = storage(ImageFolder.CAMPSITES, "old-listing.jpg")

    /** A bundled sample photo, which is never in Storage. */
    private val hintonSample = "android.resource://com.example.quadletrails/2131230900"

    private val daniel = User(
        deviceId = "device-owner-001", name = "Daniel Whitehorse", profileImageUrl = danielPhoto.url,
        roles = listOf(Role.ENTRANT, Role.OWNER)
    )
    private val priya = User(
        deviceId = "device-entrant-001", name = "Priya Sharma",
        profileImageUrl = "https://api.dicebear.com/9.x/notionists/png?seed=Priya"
    )
    private val morgan = User(deviceId = "device-admin-001", name = "Morgan Lee")
    private val users = listOf(daniel, priya, morgan)

    private val tunnel = Campsite(
        id = "campsite-banff-tunnel", ownerId = daniel.deviceId, name = "Tunnel Mountain Site 14",
        locationName = "Banff, AB", imageUrl = banffPhoto.url
    )
    private val whistlers = Campsite(
        id = "campsite-jasper-whistlers", ownerId = daniel.deviceId, name = "Whistlers Loop Site 22",
        locationName = "Jasper, AB", imageUrl = jasperPhoto.url
    )
    private val wildhorse = Campsite(
        id = "campsite-hinton-wildhorse", ownerId = daniel.deviceId, name = "Wildhorse Lake Site 3",
        locationName = "Hinton, AB", imageUrl = hintonSample
    )
    private val campsites = listOf(tunnel, whistlers, wildhorse)

    private val stored = listOf(leftoverPhoto, danielPhoto, jasperPhoto, banffPhoto)

    // This checks that a campsite photo is captioned with the campsite and "by" its owner, and a
    // profile photo with the user's name and "Profile photo".
    @Test
    fun campsiteAndProfileImages_labelledWithOwner() {
        val items = buildAdminImages(stored, campsites, users)
        val banff = items.single { it.url == banffPhoto.url }
        assertEquals(ImageKind.CAMPSITE, banff.kind)
        assertEquals("Tunnel Mountain Site 14", banff.title)
        assertEquals("by Daniel Whitehorse", banff.subtitle)
        assertEquals("campsite-banff-tunnel", banff.campsiteId)
        assertEquals("device-owner-001", banff.ownerId)

        val profile = items.single { it.url == danielPhoto.url }
        assertEquals(ImageKind.PROFILE, profile.kind)
        assertEquals("Daniel Whitehorse", profile.title)
        assertEquals("Profile photo", profile.subtitle)
        assertEquals("device-owner-001", profile.userId)
    }

    // This checks that a file in Storage that no campsite or profile uses is listed as unused.
    @Test
    fun storageImageNobodyUses_isUnused() {
        val leftover = buildAdminImages(stored, campsites, users).single { it.url == leftoverPhoto.url }
        assertEquals(ImageKind.UNUSED, leftover.kind)
        assertEquals("Not in use", leftover.title)
        assertEquals("Uploaded file", leftover.subtitle)
        assertEquals(null, leftover.ownerId)
    }

    // This checks that photos used by a campsite or profile but not in Storage (the sample photos)
    // are still listed, so an admin can remove them.
    @Test
    fun samplePhotoNotInStorage_isIncluded() {
        val items = buildAdminImages(stored, campsites, users)
        assertEquals(ImageKind.CAMPSITE, items.single { it.url == hintonSample }.kind)
        assertEquals(ImageKind.PROFILE, items.single { it.url == priya.profileImageUrl }.kind)
    }

    // This checks that an image in Storage and also used by two campsites appears once.
    @Test
    fun duplicateUrls_listedOnce() {
        val sharedCampsites = campsites + whistlers.copy(id = "campsite-jasper-copy", name = "Whistlers Loop Site 23")
        val items = buildAdminImages(stored + jasperPhoto, sharedCampsites, users)
        assertEquals(1, items.count { it.url == jasperPhoto.url })
        assertEquals(items.size, items.map { it.url }.distinct().size)
    }

    // This checks that the Campsites chip keeps only campsite photos.
    @Test
    fun filter_campsitesOnly() {
        val shown = filterImages(buildAdminImages(stored, campsites, users), ImageFilter.CAMPSITES)
        assertEquals(3, shown.size)
        assertTrue(shown.all { it.kind == ImageKind.CAMPSITE })
    }

    // This checks that the Profiles chip keeps only profile photos.
    @Test
    fun filter_profilesOnly() {
        val shown = filterImages(buildAdminImages(stored, campsites, users), ImageFilter.PROFILES)
        assertEquals(listOf("Daniel Whitehorse", "Priya Sharma"), shown.map { it.title })
    }

    // This checks that campsite photos come first, then profile photos, then unused files, each
    // group sorted by name.
    @Test
    fun ordering_campsitesThenProfilesThenUnused() {
        val titles = buildAdminImages(stored, campsites, users).map { it.title }
        assertEquals(
            listOf(
                "Tunnel Mountain Site 14", "Whistlers Loop Site 22", "Wildhorse Lake Site 3",
                "Daniel Whitehorse", "Priya Sharma",
                "Not in use"
            ),
            titles
        )
    }

    // This checks that the count line says "image" for one and "images" otherwise, and that the
    // screen state's count line matches the filtered list.
    @Test
    fun countLine_singularAndPlural() {
        assertEquals("1 image", imageCountLine(1))
        assertEquals("0 images", imageCountLine(0))
        assertEquals("3 images", imageCountLine(3))
        assertEquals("2 images", buildAdminImagesState(stored, campsites, users, ImageFilter.PROFILES).countLine)
    }

    // This checks the dialog's wording for a campsite photo, a profile photo and an unused file.
    @Test
    fun removeImageMessage_campsite_profile_unused() {
        val items = buildAdminImages(stored, campsites, users)
        val campsitePhoto = items.single { it.url == banffPhoto.url }
        val profilePhoto = items.single { it.url == danielPhoto.url }
        val unused = items.single { it.url == leftoverPhoto.url }
        assertEquals(
            "It's removed from Tunnel Mountain Site 14 and Daniel Whitehorse is notified. This can't be undone.",
            removeImageMessage(campsitePhoto, "Tunnel Mountain Site 14", "Daniel Whitehorse")
        )
        assertEquals(
            "It's removed from Daniel Whitehorse's profile and they are notified. This can't be undone.",
            removeImageMessage(profilePhoto, null, "Daniel Whitehorse")
        )
        assertEquals("The file is deleted. This can't be undone.", removeImageMessage(unused, null, null))
    }
}
