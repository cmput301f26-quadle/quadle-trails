// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 01.11.01, 01.13.01, 03.01.01, 03.04.01, 03.05.01, 03.07.01, 03.08.01, 03.06.01, 03.03.01
// PURPOSE: Routes and nav graph for the admin screens.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import android.net.Uri
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.trails.ui.navigation.requireArg
import com.example.trails.ui.navigation.requiredId

/**
 * Route strings for the admin, policy and guidelines screens.
 *
 * @property POLICY the app policy screen.
 * @property GUIDELINES the camping guidelines screen.
 * @property ADMIN_CAMPSITES the admin's list of every campsite.
 * @property ADMIN_PROFILES the admin's list of every user profile.
 * @property ADMIN_HOME the admin home with the Campsites and Profiles tiles.
 * @property ADMIN_PROFILE pattern for one user's admin page; build it with [adminProfile].
 * @property ADMIN_CAMPSITE pattern for one campsite's admin page; build it with [adminCampsite].
 * @property ADMIN_REPORTS the admin's list of owners with open policy reports.
 * @property ADMIN_POLICY_REVIEW pattern for one owner's Policy review page; build it with
 *   [adminPolicyReview].
 * @property ADMIN_NOTIFICATION_LOG the admin's read-only log of every notification sent.
 * @property ADMIN_IMAGES the admin's grid of every uploaded image.
 * @property ADMIN_IMAGE pattern for one image's admin page; build it with [adminImage].
 * @property IMAGE_REMOVED_RESULT saved-state key the Image page sets on the Images grid's entry
 *   after a removal, so the grid lists Storage again.
 */
object AdminRoutes {
    const val POLICY = "policy"
    const val GUIDELINES = "guidelines"
    const val ADMIN_CAMPSITES = "admin_campsites"
    const val ADMIN_PROFILES = "admin_profiles"
    const val ADMIN_HOME = "admin_home"
    const val ADMIN_PROFILE = "admin_profile/{userId}"

    /**
     * Route to one user's admin page.
     *
     * @param userId device id of the user to show.
     * @return the route to navigate to.
     */
    fun adminProfile(userId: String) = "admin_profile/$userId"

    const val ADMIN_CAMPSITE = "admin_campsite/{campsiteId}"

    /**
     * Route to one campsite's admin page.
     *
     * @param campsiteId id of the campsite to show.
     * @return the route to navigate to.
     */
    fun adminCampsite(campsiteId: String) = "admin_campsite/$campsiteId"

    const val ADMIN_REPORTS = "admin_reports"
    const val ADMIN_POLICY_REVIEW = "admin_policy_review/{userId}"

    /**
     * Route to one reported owner's Policy review page.
     *
     * @param userId device id of the reported owner.
     * @return the route to navigate to.
     */
    fun adminPolicyReview(userId: String) = "admin_policy_review/$userId"

    const val ADMIN_NOTIFICATION_LOG = "admin_notification_log"
    const val ADMIN_IMAGES = "admin_images"
    const val ADMIN_IMAGE = "admin_image/{imageUrl}"
    const val IMAGE_REMOVED_RESULT = "admin_image_removed"

    /**
     * Route to one image's admin page. The URL is encoded so its slashes and "?" fit in one path
     * segment; Navigation decodes it again before the destination reads it.
     *
     * @param url the image's URL.
     * @return the route to navigate to.
     */
    fun adminImage(url: String) = "admin_image/${Uri.encode(url)}"
}

/**
 * Adds the admin, policy and guidelines screens to the app's nav graph.
 *
 * @param navController used by each screen to navigate onward and back.
 */
fun NavGraphBuilder.adminGraph(navController: NavController) {
    composable(AdminRoutes.POLICY) { PolicyScreen(navController) }
    composable(AdminRoutes.GUIDELINES) { GuidelinesScreen(navController) }
    composable(AdminRoutes.ADMIN_CAMPSITES) { AdminCampsitesScreen(navController) }
    composable(AdminRoutes.ADMIN_PROFILES) { AdminProfilesScreen(navController) }
    composable(AdminRoutes.ADMIN_HOME) { AdminHomeScreen(navController) }
    composable(AdminRoutes.ADMIN_PROFILE, arguments = listOf(requiredId("userId"))) { entry ->
        AdminProfileScreen(navController, userId = entry.requireArg("userId"))
    }
    composable(AdminRoutes.ADMIN_CAMPSITE, arguments = listOf(requiredId("campsiteId"))) { entry ->
        AdminCampsiteScreen(navController, campsiteId = entry.requireArg("campsiteId"))
    }
    composable(AdminRoutes.ADMIN_REPORTS) { ReportsScreen(navController) }
    composable(AdminRoutes.ADMIN_POLICY_REVIEW, arguments = listOf(requiredId("userId"))) { entry ->
        PolicyReviewScreen(navController, userId = entry.requireArg("userId"))
    }
    composable(AdminRoutes.ADMIN_NOTIFICATION_LOG) { NotificationLogScreen(navController) }
    composable(AdminRoutes.ADMIN_IMAGES) { entry ->
        AdminImagesScreen(navController, resultHandle = entry.savedStateHandle)
    }
    composable(AdminRoutes.ADMIN_IMAGE, arguments = listOf(requiredId("imageUrl"))) { entry ->
        // Navigation already decoded the argument; decoding again would turn "%2F" in a
        // Firebase Storage URL into "/".
        AdminImageScreen(navController, imageUrl = entry.requireArg("imageUrl"))
    }
}
