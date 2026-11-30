// OWNER: Zainab (zsaghir) — App shell
// PURPOSE: Root of the UI: picks the start screen from the user's mode, hosts the
//  nav graph and shows the bottom bar on every screen.
// Outstanding issues: the mode switcher (US 03.11.01) is Aarav's; it should call
//  goToHomeFor(newMode) after saving the new activeMode.
// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for campmatch feature for wow factor
package com.example.trails.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Role
import com.example.trails.ui.discovery.DiscoveryRoutes
import com.example.trails.ui.mascot.LocalMascotGuide
import com.example.trails.ui.mascot.MascotGuide
import com.example.trails.ui.mascot.MascotPopup
import com.example.trails.ui.mascot.MascotTip
import com.example.trails.ui.mascot.PrefsTipStore
import com.example.trails.ui.notification.NotificationRoutes
import com.example.trails.ui.profile.ModeStrip
import com.example.trails.ui.profile.effectiveMode
import kotlinx.coroutines.flow.map

/**
 * The whole app UI. Waits for the current user's mode, then shows the nav graph
 * starting at that mode's home with the bottom bar underneath.
 */
@Composable
fun TrailsApp() {
    val sessionFlow = remember {
        AppContainer.userRepository.observe(CurrentUser.id()).map { user ->
            ShellSession(user?.let(::effectiveMode) ?: Role.ENTRANT, user?.notificationsOptOut == true)
        }
    }
    val session by sessionFlow.collectAsState(initial = null)
    val current = session
    if (current == null) {
        // Don't build the NavHost yet: its start destination depends on the mode.
        Box(Modifier.fillMaxSize())
    } else {
        TrailsShell(current.mode, current.muted)
    }
}

/** What the shell needs to know about the user: their mode, and whether notifications are off. */
private data class ShellSession(val mode: Role, val muted: Boolean)

/**
 * Scaffold with the mode strip above and the bottom bar below the nav graph, and the
 * mascot's advice in the bottom corner.
 *
 * @param mode the user's current mode; decides where the Home tab goes.
 * @param muted true if the user turned notifications off.
 */
@Composable
private fun TrailsShell(mode: Role, muted: Boolean) {
    // Fixed after the first mode arrives, so later mode changes don't rebuild the graph.
    val startDestination = rememberSaveable { homeRouteFor(mode) }
    val navController = rememberNavController()
    val route = navController.currentBackStackEntryAsState().value?.destination?.route

    val context = LocalContext.current
    val guide = remember { MascotGuide(PrefsTipStore(context, CurrentUser.id())) }
    LaunchedEffect(route) {
        if (route != DiscoveryRoutes.BROWSE && route != DiscoveryRoutes.CAMPSITE_DETAILS) guide.hideCampsiteAdvice()
    }
    var lastMode by remember { mutableStateOf(mode) }
    LaunchedEffect(mode) {
        if (mode == lastMode) return@LaunchedEffect
        lastMode = mode
        when (mode) {
            Role.ENTRANT -> guide.announce(MascotTip.NOW_CAMPER)
            Role.OWNER -> guide.announce(MascotTip.NOW_OWNER)
            Role.ADMIN -> Unit // the strip says it; a mascot would be out of place
        }
    }

    Scaffold(
        topBar = { ModeStrip(mode, navController) },
        bottomBar = {
            BottomBarContent(
                mode = mode,
                selected = selectedTab(route),
                onTabClick = { tab ->
                    // bug fixed by chitkarsh rathi: if on my reservations from notification, clicking notification icon pops back to notifications list
                    if (tab == BottomNavTab.NOTIFICATIONS && route == NotificationRoutes.RESERVATION_LIST) {
                        if (!navController.popBackStack(ShellRoutes.NOTIFICATIONS, inclusive = false)) {
                            navController.navigate(ShellRoutes.NOTIFICATIONS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    } else if (tab == BottomNavTab.HOME) {
                        // bug fixed by chitkarsh rathi: tapping Home from My Reservations (or Home sub-screens) pops cleanly back without saving/restoring them onto Home
                        navController.navigate(routeFor(tab, mode)) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = selectedTab(route) != BottomNavTab.HOME && route != NotificationRoutes.RESERVATION_LIST
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    } else {
                        navController.navigate(routeFor(tab, mode)) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        }
    ) { padding ->
        // consumeWindowInsets stops screens with their own Scaffold from adding
        // the status-bar / bottom-bar space a second time.
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            CompositionLocalProvider(LocalMascotGuide provides guide) {
                AppNavGraph(navController = navController, startDestination = startDestination)
            }
            // Above the button that many screens keep at the bottom.
            MascotPopup(guide, muted, Modifier.align(Alignment.BottomEnd).padding(start = 12.dp, end = 12.dp, bottom = 84.dp))
        }
    }
}

/**
 * Goes to the home screen for [mode] and clears the back stack, so Back from there
 * leaves the app. For the mode pill (US 03.11.01): call it after switching modes.
 *
 * It also makes that home the graph's start destination, so the bottom bar's
 * `popUpTo(findStartDestination())` keeps working after the switch.
 *
 * @param mode the mode the user just switched to.
 */
fun NavController.goToHomeFor(mode: Role) {
    val home = homeRouteFor(mode)
    graph.setStartDestination(home)
    navigate(home) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
