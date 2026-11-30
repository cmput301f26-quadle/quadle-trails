// OWNER: Zainab (zsaghir) — App shell
// USER STORIES: App shell; supports 01.11.01 and 03.11.01 (Aarav's story)
// PURPOSE: Which bottom-nav tab is selected and where each tab goes. Every
//   screen opened from Settings (profile, device profile, choose a mode,
//   app policy, camping guidelines) keeps the Settings tab highlighted.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file header (owner, user stories, purpose and outstanding issues).
// bugs were fixed by chitkarsh rathi
package com.example.trails.ui.navigation

import com.example.trails.data.model.Role
import com.example.trails.ui.admin.AdminRoutes
import com.example.trails.ui.campsite.CampsiteRoutes
import com.example.trails.ui.discovery.DiscoveryRoutes
import com.example.trails.ui.messaging.MessagingRoutes
import com.example.trails.ui.notification.NotificationRoutes
import com.example.trails.ui.profile.ProfileRoutes

/** The four tabs on the bottom bar; the same for every role. */
enum class BottomNavTab {
    /** The home screen for the user's current mode. */
    HOME,
    /** The user's notifications. */
    NOTIFICATIONS,
    /** The user's messages. */
    MESSAGES,
    /** Settings, including profile and app policy. */
    SETTINGS
}

/**
 * The home screen for a mode.
 *
 * @param mode the role the UI is currently acting as ([com.example.trails.data.model.User.activeMode]).
 * @return Browse for entrants, Hosting for owners, Admin home for admins.
 */
fun homeRouteFor(mode: Role): String = when (mode) {
    Role.ENTRANT -> DiscoveryRoutes.BROWSE
    Role.OWNER -> CampsiteRoutes.HOSTING
    Role.ADMIN -> AdminRoutes.ADMIN_HOME
}

/**
 * Where tapping a tab goes. Only [BottomNavTab.HOME] depends on the mode.
 *
 * @param tab the tab tapped.
 * @param mode the role the UI is currently acting as.
 * @return the route to navigate to.
 */
fun routeFor(tab: BottomNavTab, mode: Role): String = when (tab) {
    BottomNavTab.HOME -> homeRouteFor(mode)
    BottomNavTab.NOTIFICATIONS -> ShellRoutes.NOTIFICATIONS
    BottomNavTab.MESSAGES -> ShellRoutes.MESSAGES
    BottomNavTab.SETTINGS -> ShellRoutes.SETTINGS
}

/**
 * Which tab to highlight for the screen being shown. Profile, edit profile,
 * device profile, choose a mode, app policy and camping guidelines are all
 * opened from Settings, so they count as Settings; a chat is opened from
 * Messages, so it counts as Messages; every other screen counts as Home.
 *
 * @param route the current route pattern (e.g. `NavDestination.route`), or null if none.
 * @return the selected tab, or null when there is no route.
 */
fun selectedTab(route: String?): BottomNavTab? = when (route) {
    null -> null
    // bug fixed by chitkarsh rathi: treat reservation list entered from notifications as notifications tab
    ShellRoutes.NOTIFICATIONS,
    NotificationRoutes.RESERVATION_LIST -> BottomNavTab.NOTIFICATIONS
    ShellRoutes.MESSAGES,
    MessagingRoutes.CHAT -> BottomNavTab.MESSAGES
    ShellRoutes.SETTINGS,
    ProfileRoutes.PROFILE,
    ProfileRoutes.EDIT_PROFILE,
    ProfileRoutes.DEVICE_PROFILE,
    ProfileRoutes.CHOOSE_MODE,
    AdminRoutes.POLICY,
    AdminRoutes.GUIDELINES -> BottomNavTab.SETTINGS
    else -> BottomNavTab.HOME
}
