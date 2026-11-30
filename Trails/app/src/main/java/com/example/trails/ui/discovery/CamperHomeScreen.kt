// The camper's home: Explore, My lotteries and Bookings tabs, like the owner's Hosting home.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the camper tabs.
package com.example.trails.ui.discovery

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.trails.R
import com.example.trails.ui.common.TrailsTab
import com.example.trails.ui.common.TrailsTabs
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.mascot.LocalMascotGuide
import com.example.trails.ui.mascot.MascotTip
import com.example.trails.ui.mascot.ShowTip
import com.example.trails.ui.profile.ModePill
import com.example.trails.ui.reservation.ReservationList
import com.example.trails.ui.waitlist.EntryStage
import com.example.trails.ui.waitlist.EntryTarget
import com.example.trails.ui.waitlist.MyEntriesContent
import com.example.trails.ui.waitlist.MyEntriesUiState
import com.example.trails.ui.waitlist.MyEntriesViewModel
import com.example.trails.ui.waitlist.WaitlistRoutes

/**
 * The camper home's sections.
 *
 * @property label the text on the tab.
 * @property title the header while the tab is showing; Explore uses Browse's own.
 * @property subtitle the line under [title].
 */
enum class CamperTab(@StringRes val label: Int, @StringRes val title: Int, @StringRes val subtitle: Int) {
    EXPLORE(R.string.camper_tab_explore, R.string.discovery_browse_title, R.string.discovery_search_hint),
    MY_LOTTERIES(R.string.camper_tab_lotteries, R.string.camper_lotteries_title, R.string.camper_lotteries_subtitle),
    BOOKINGS(R.string.camper_tab_bookings, R.string.camper_bookings_title, R.string.camper_bookings_subtitle)
}

/**
 * Connects the camper home's tabs to their screens. Back returns to Explore first.
 *
 * @param navController used to open campsites, waitlists and booking.
 * @param modifier modifier for the screen.
 * @param entries the controller for My lotteries; also feeds the badge on its tab.
 */
@Composable
fun CamperHomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    entries: MyEntriesViewModel = viewModel { MyEntriesViewModel() }
) {
    var tab by rememberSaveable { mutableStateOf(CamperTab.EXPLORE) }
    val entriesState by entries.uiState.collectAsState()
    val wins = (entriesState as? MyEntriesUiState.Loaded)?.winsToClaim ?: 0
    // Kept here, so switching tabs does not start another reservation listener.
    val reservations = remember { ReservationList() }
    // Remembers each tab's search text, scroll position and so on while another is showing.
    val saved = rememberSaveableStateHolder()
    val tabs: @Composable () -> Unit = { CamperTabs(tab, wins, onSelect = { tab = it }) }

    BackHandler(enabled = tab != CamperTab.EXPLORE) { tab = CamperTab.EXPLORE }

    val loaded = entriesState as? MyEntriesUiState.Loaded
    val guide = LocalMascotGuide.current
    LaunchedEffect(guide, tab) {
        if (tab != CamperTab.EXPLORE) guide?.endCampsiteVisit()
    }
    ShowTip(MascotTip.BROWSE, visible = tab == CamperTab.EXPLORE)
    ShowTip(MascotTip.WON, visible = tab == CamperTab.MY_LOTTERIES && wins > 0)
    ShowTip(
        MascotTip.NOT_SELECTED,
        visible = tab == CamperTab.MY_LOTTERIES && loaded?.items?.any { it.stage == EntryStage.NOT_SELECTED } == true
    )
    ShowTip(MascotTip.MY_LOTTERIES, visible = tab == CamperTab.MY_LOTTERIES && loaded?.hasAny == true)

    saved.SaveableStateProvider(tab) {
        when (tab) {
            CamperTab.EXPLORE -> BrowseScreen(navController, modifier, tabs = tabs)
            CamperTab.MY_LOTTERIES -> CamperPage(tab, navController, tabs, modifier) {
                MyEntriesContent(
                    state = entriesState,
                    onFilterChange = entries::onFilterChange,
                    onOpen = { target ->
                        when (target) {
                            is EntryTarget.SelectCampsite -> navController.navigate(WaitlistRoutes.selectCampsite(target.lotteryId))
                            is EntryTarget.ReserveDates ->
                                navController.navigate(WaitlistRoutes.reserveDates(target.lotteryId, target.campsiteId))
                            is EntryTarget.Waitlist -> navController.navigate(WaitlistRoutes.waitlistScreen(target.campsiteId))
                            is EntryTarget.Campsite -> navController.navigate(DiscoveryRoutes.campsiteDetails(target.campsiteId))
                            EntryTarget.Bookings -> tab = CamperTab.BOOKINGS
                        }
                    },
                    onExplore = { tab = CamperTab.EXPLORE },
                    onRetry = entries::retry
                )
            }
            CamperTab.BOOKINGS -> CamperPage(tab, navController, tabs, modifier) {
                reservations.ShowList(showTitle = false)
            }
        }
    }
}

/** The tabs, with a count of wins still to claim on My lotteries. */
@Composable
internal fun CamperTabs(selected: CamperTab, wins: Int, onSelect: (CamperTab) -> Unit) {
    TrailsTabs(
        tabs = CamperTab.entries.map { tab ->
            TrailsTab(
                label = stringResource(tab.label),
                testTag = CamperHomeTags.tab(tab),
                badge = if (tab == CamperTab.MY_LOTTERIES) wins else 0,
                badgeDescription = pluralStringResource(R.plurals.camper_wins_to_claim, wins, wins)
            )
        },
        selected = selected.ordinal,
        onSelect = { onSelect(CamperTab.entries[it]) },
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)
    )
}

/** Header and tabs around a tab that has no header of its own. */
@Composable
private fun CamperPage(
    tab: CamperTab,
    navController: NavController,
    tabs: @Composable () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TrailsTopBar(
                    title = stringResource(tab.title),
                    subtitle = stringResource(tab.subtitle),
                    actions = {
                        Box(Modifier.padding(end = 12.dp).testTag(BrowseTags.MODE_PILL)) { ModePill(navController) }
                    }
                )
                tabs()
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) { content() }
    }
}

/** Test tags for the camper home. */
object CamperHomeTags {

    /** Tag of a tab. */
    fun tab(tab: CamperTab) = "camper_tab_${tab.name.lowercase()}"
}
