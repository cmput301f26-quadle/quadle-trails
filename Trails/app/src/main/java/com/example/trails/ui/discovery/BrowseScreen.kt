// OWNER: Neaz (NeazMZ06) — Search & Discovery
// edited by chitkarsh rathi for campmatch feature for wow factor
// USER STORIES: 01.01.01, 01.01.02, 01.01.03, 01.01.04, 01.12.01, 03.11.01
// PURPOSE: Search, a filters page, the filtered list, and a summary preview, with the mode pill
//   at the top right of the Browse header (US 03.11.01, Aarav's ModePill) and a button that
//   scans a campsite QR code (US 01.12.01).
// Outstanding issues: the search title must stay "Browse" because TrailsAppTest looks for it.
package com.example.trails.ui.discovery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.ui.campsite.dayOfMonth
import com.example.trails.ui.campsite.monthCells
import com.example.trails.ui.campsite.monthLabel
import com.example.trails.ui.campsite.monthOf
import com.example.trails.ui.campsite.weekdayInitials
import com.example.trails.ui.campsite.todayKey
import com.example.trails.R
import com.example.trails.data.AppContainer
import com.example.trails.data.model.Campsite
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.matcher.data.InMemoryPreferencesRepository
import com.example.trails.matcher.data.PreferencesRepository
import com.example.trails.matcher.model.CamperPreferences
import com.example.trails.matcher.model.CamperTagRegistry
import com.example.trails.ui.common.TrailsEmpty
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.mascot.LocalMascotGuide
import com.example.trails.ui.notification.NotificationRoutes
import com.example.trails.ui.profile.ModePill
import com.example.trails.ui.qr.rememberCampsiteQrScanner
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.Moss
import com.example.trails.ui.theme.Night
import com.example.trails.ui.theme.NightSurface
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.waitlist.CampsiteAdvice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** How far to scroll one way before the Browse header hides or returns. */
private const val HEADER_SCROLL_PX = 40f

private enum class BrowsePane { Search, Filters, Results, Preview }

/**
 * Entrant home: keyword search, then a filters page, then the filtered list.
 *
 * The search title is "Browse" so the app-shell test can find this screen.
 * Location, guests, and dates change the list only after Apply filters.
 * Tapping a campsite opens a summary, and View details opens the campsite.
 * The scan button reads a campsite QR code and opens that campsite's details.
 *
 * @param navController used to open a campsite's details.
 * @param modifier applied to the screen.
 * @param viewModel supplies the list and records what the user types.
 * @param modePill the mode pill shown at the top right of the Browse header (US 03.11.01);
 *   tests can pass a plain chip so they don't need the profile ViewModel.
 * @param tabs the camper home's tabs, shown under the Browse header but not on the filters,
 *   results or preview pages.
 */
@Composable
fun BrowseScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: BrowseViewModel? = null,
    modePill: @Composable () -> Unit = { ModePill(navController) },
    tabs: @Composable () -> Unit = {}
) {
    val appContext = LocalContext.current.applicationContext
    val resolvedViewModel: BrowseViewModel = viewModel ?: viewModel {
        BrowseViewModel(preferencesRepository = AppContainer.preferencesRepository(appContext))
    }
    val state by resolvedViewModel.uiState.collectAsState()
    val draft by resolvedViewModel.draftFilters.collectAsState()
    var pane by rememberSaveable { mutableStateOf(BrowsePane.Search) }
    var showPreferencesDialog by rememberSaveable { mutableStateOf(false) }
    var forceSearch by rememberSaveable { mutableStateOf(false) }
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    var previewFrom by rememberSaveable { mutableStateOf(BrowsePane.Search) }
    var calendarKey by rememberSaveable { mutableIntStateOf(0) }
    var calendarStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var calendarEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    val hasDetails = state.filters.hasDetailFilters()

    LaunchedEffect(hasDetails, forceSearch, pane) {
        if (hasDetails && !forceSearch && pane == BrowsePane.Search) {
            pane = BrowsePane.Results
        } else if (!hasDetails && pane == BrowsePane.Results) {
            pane = BrowsePane.Search
        }
    }

    val preview = state.shown.firstOrNull { it.id == previewId }
    LaunchedEffect(pane, preview) {
        if (pane == BrowsePane.Preview && preview == null) pane = previewFrom
    }

    val guide = LocalMascotGuide.current
    LaunchedEffect(guide, pane) {
        if (pane != BrowsePane.Preview) guide?.endCampsiteVisit()
    }

    fun openFilters() {
        resolvedViewModel.beginFilters()
        calendarStart = state.filters.arriveMillis
        calendarEnd = state.filters.leaveMillis
        calendarKey++
        pane = BrowsePane.Filters
    }

    fun leaveFilters() {
        pane = if (hasDetails && !forceSearch) BrowsePane.Results else BrowsePane.Search
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notTrails = stringResource(R.string.qr_scan_not_trails)
    val scanQr = rememberCampsiteQrScanner(
        onCampsite = { id -> navController.navigate(DiscoveryRoutes.campsiteDetails(id)) },
        onNotTrails = { scope.launch { snackbar.showSnackbar(notTrails) } }
    )

    // The title, search and filters make way for the list while scrolling down, and come back on
    // the way up. The tabs stay.
    var headerVisible by rememberSaveable(pane) { mutableStateOf(true) }
    val hideHeaderOnScroll = remember(pane) {
        object : NestedScrollConnection {
            private var travelled = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Counts one direction at a time, so small wobbles do nothing.
                if (available.y * travelled < 0f) travelled = 0f
                travelled += available.y
                if (travelled < -HEADER_SCROLL_PX) headerVisible = false
                if (travelled > HEADER_SCROLL_PX) headerVisible = true
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) headerVisible = true // pulled past the top
                return Offset.Zero
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            when (pane) {
                BrowsePane.Search -> Column {
                    AnimatedVisibility(headerVisible) {
                        TrailsTopBar(
                            title = stringResource(R.string.discovery_browse_title),
                            subtitle = stringResource(R.string.discovery_search_hint),
                            actions = {
                                Box(Modifier.padding(end = 12.dp).testTag(BrowseTags.MODE_PILL)) {
                                    modePill()
                                }
                            }
                        )
                    }
                    if (!headerVisible) Spacer(Modifier.height(8.dp))
                    tabs()
                }
                BrowsePane.Filters -> TrailsTopBar(
                    title = stringResource(R.string.discovery_filters_title),
                    onBack = ::leaveFilters,
                    useChevron = true
                )
                BrowsePane.Results -> TrailsTopBar(
                    title = stringResource(R.string.discovery_search_results),
                    onBack = {
                        forceSearch = true
                        pane = BrowsePane.Search
                    },
                    useChevron = true
                )
                BrowsePane.Preview -> TrailsTopBar(
                    title = preview?.name ?: stringResource(R.string.discovery_search_results),
                    onBack = { pane = previewFrom },
                    useChevron = true
                )
            }
        },
        bottomBar = {
            if (pane == BrowsePane.Preview && preview != null) {
                Button(
                    onClick = { navController.navigate(DiscoveryRoutes.campsiteDetails(preview.id)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(stringResource(R.string.discovery_view_details))
                }
            }
        }
    ) { padding ->
        when (pane) {
            BrowsePane.Search -> SearchPane(
                state = state,
                onQueryChange = resolvedViewModel::onQueryChange,
                onClearSearch = resolvedViewModel::onClearSearch,
                onOpenFilters = ::openFilters,
                onScanQr = scanQr,
                onCampMatchClick = {
                    if (state.hasPreferences) {
                        resolvedViewModel.toggleCampMatchSort()
                    } else {
                        showPreferencesDialog = true
                    }
                },
                onEditPreferences = { showPreferencesDialog = true },
                onMyReservationsClick = { navController.navigate(NotificationRoutes.RESERVATION_LIST) },
                onOpenCampsite = {
                    previewFrom = BrowsePane.Search
                    previewId = it.id
                    pane = BrowsePane.Preview
                },
                onSelectPlace = {
                    forceSearch = false
                    resolvedViewModel.onSelectPlace(it)
                    pane = BrowsePane.Results
                },
                modifier = Modifier.padding(padding).nestedScroll(hideHeaderOnScroll),
                controlsVisible = headerVisible
            )
            BrowsePane.Filters -> FiltersPane(
                draft = draft,
                calendarKey = calendarKey,
                calendarStart = calendarStart,
                calendarEnd = calendarEnd,
                onLocation = resolvedViewModel::onDraftLocation,
                onGuests = resolvedViewModel::onDraftGuests,
                onArrive = resolvedViewModel::onDraftArrive,
                onLeave = resolvedViewModel::onDraftLeave,
                onApply = {
                    resolvedViewModel.onApplyFilters()
                    forceSearch = false
                    pane = BrowsePane.Results
                },
                onReset = {
                    resolvedViewModel.onResetDraft()
                    calendarStart = null
                    calendarEnd = null
                    calendarKey++
                },
                modifier = Modifier.padding(padding)
            )
            BrowsePane.Results -> ResultsPane(
                state = state,
                onEditFilters = ::openFilters,
                onResetAll = {
                    resolvedViewModel.onResetAll()
                    forceSearch = false
                    pane = BrowsePane.Search
                },
                onOpenCampsite = {
                    previewFrom = BrowsePane.Results
                    previewId = it.id
                    pane = BrowsePane.Preview
                },
                modifier = Modifier.padding(padding)
            )
            BrowsePane.Preview -> {
                if (preview != null) {
                    Column(
                        Modifier
                            .padding(padding)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        CampsiteAdvice(preview)
                        CampsiteSummaryCard(
                            campsite = preview,
                            onClick = {},
                            matchScore = state.matchScores[preview.id],
                            registration = state.registrations[preview.id]
                        )
                    }
                }
            }
        }
    }

    // campmatch feature: wire home CampMatch toggle, preferences modal, and My Reservations navigation
    if (showPreferencesDialog) {
        CampMatchPreferencesDialog(
            initial = state.preferences,
            onDismiss = { showPreferencesDialog = false },
            onSave = { updated ->
                resolvedViewModel.saveCampMatchPreferences(updated)
                showPreferencesDialog = false
            }
        )
    }
}

/**
 * Keyword search and the campsites that match it.
 *
 * @param state the applied list.
 * @param onQueryChange called with the search text.
 * @param onClearSearch called by the clear control.
 * @param onOpenFilters called by the Filters button.
 * @param onScanQr called by the scan button; opens the camera (US 01.12.01).
 * @param onOpenCampsite called when a card is tapped.
 * @param onSelectPlace called when a suggested place is tapped.
 * @param modifier applied to the pane.
 * @param controlsVisible false while scrolling down, to give the list the space.
 */
@Composable
private fun SearchPane(
    state: BrowseUiState,
    onQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenFilters: () -> Unit,
    onScanQr: () -> Unit,
    onCampMatchClick: () -> Unit,
    onEditPreferences: () -> Unit,
    onMyReservationsClick: () -> Unit,
    onOpenCampsite: (Campsite) -> Unit,
    onSelectPlace: (String) -> Unit,
    modifier: Modifier = Modifier,
    controlsVisible: Boolean = true
) {
    Column(modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        AnimatedVisibility(controlsVisible) {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.filters.query,
                        onValueChange = onQueryChange,
                        placeholder = { Text(stringResource(R.string.discovery_search_hint)) },
                        trailingIcon = {
                            if (state.filters.query.isNotEmpty()) {
                                IconButton(onClick = onClearSearch) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.discovery_clear_search))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(BrowseTags.SEARCH)
                    )
                    OutlinedIconButton(
                        onClick = onScanQr,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag(BrowseTags.SCAN_QR)
                    ) {
                        Icon(
                            Icons.Filled.QrCodeScanner,
                            contentDescription = stringResource(R.string.qr_scan_button),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onOpenFilters) {
                        Text(stringResource(R.string.discovery_open_filters))
                    }
                    TextButton(onClick = onClearSearch) {
                        Text(stringResource(R.string.discovery_clear_search))
                    }
                }
                // campmatch feature: home action pills for sorting by CampMatch score and jumping to My Reservations
                HomeActionRow(
                    hasPreferences = state.hasPreferences,
                    sortByCampMatch = state.sortByCampMatch,
                    onCampMatchClick = onCampMatchClick,
                    onEditPreferences = onEditPreferences,
                    onMyReservationsClick = onMyReservationsClick
                )
            }
        }
        CampsiteResults(
            state = state,
            onOpenCampsite = onOpenCampsite,
            modifier = Modifier.weight(1f),
            header = {
                if (state.filters.query.isNotBlank()) {
                    Text(
                        pluralStringResource(
                            R.plurals.discovery_search_count,
                            state.shown.size,
                            state.shown.size,
                            state.filters.query.trim()
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            },
            footer = {
                if (state.filters.query.isNotBlank() && state.places.isNotEmpty()) {
                    Text(
                        stringResource(R.string.discovery_search_place),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )
                    state.places.forEach { place ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Text(place, style = MaterialTheme.typography.bodyLarge)
                            TextButton(onClick = { onSelectPlace(place) }) {
                                Text(stringResource(R.string.discovery_see_area))
                            }
                        }
                    }
                }
            },
            empty = { TrailsEmpty(R.drawable.crew_fox, stringResource(R.string.discovery_no_match), body = stringResource(R.string.discovery_no_match_help)) }
        )
    }
}

/**
 * Location, date, and guest filters. Nothing here changes the list until Apply.
 *
 * @param draft the filters being edited.
 * @param calendarKey recreates the calendar after reset.
 * @param calendarStart check-in to show when the calendar is recreated.
 * @param calendarEnd check-out to show when the calendar is recreated.
 * @param onLocation called with the location text.
 * @param onGuests called with the guest text.
 * @param onArrive called with the check-in day, or null.
 * @param onLeave called with the check-out day, or null.
 * @param onApply copies [draft] onto the list.
 * @param onReset clears [draft].
 * @param modifier applied to the pane.
 */
@Composable
private fun FiltersPane(
    draft: BrowseFilters,
    calendarKey: Int,
    calendarStart: Long?,
    calendarEnd: Long?,
    onLocation: (String) -> Unit,
    onGuests: (String) -> Unit,
    onArrive: (Long?) -> Unit,
    onLeave: (Long?) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        OutlinedTextField(
            value = draft.location,
            onValueChange = onLocation,
            label = { Text(stringResource(R.string.discovery_filter_location)) },
            placeholder = { Text(stringResource(R.string.discovery_filter_location_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(BrowseTags.LOCATION)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DateReadout(
                stringResource(R.string.discovery_filter_arrive),
                draft.arriveMillis,
                Modifier
                    .weight(1f)
                    .testTag(BrowseTags.ARRIVE)
            )
            DateReadout(
                stringResource(R.string.discovery_filter_leave),
                draft.leaveMillis,
                Modifier
                    .weight(1f)
                    .testTag(BrowseTags.LEAVE)
            )
        }
        key(calendarKey) {
            RangeCalendar(
                start = calendarStart,
                end = calendarEnd,
                onStart = onArrive,
                onEnd = onLeave,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        }
        Text(
            stringResource(R.string.discovery_filter_guests),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                val next = (draft.guestsText.toIntOrNull() ?: 0) - 1
                onGuests(if (next < 1) "" else next.toString())
            }) { Text("−") }
            OutlinedTextField(
                value = draft.guestsText,
                onValueChange = onGuests,
                placeholder = { Text(stringResource(R.string.discovery_filter_guests_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag(BrowseTags.GUESTS)
            )
            TextButton(onClick = {
                onGuests(((draft.guestsText.toIntOrNull() ?: 0) + 1).toString())
            }) { Text("+") }
        }
        Text(
            stringResource(R.string.discovery_date_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        Button(
            onClick = onApply,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text(stringResource(R.string.discovery_apply_filters))
        }
        OutlinedButton(
            onClick = onReset,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 16.dp)
        ) {
            Text(stringResource(R.string.discovery_reset_filters))
        }
    }
}

/**
 * Campsites that match the applied filters, with chips for each active filter.
 *
 * @param state the applied list.
 * @param onEditFilters called by Edit filters.
 * @param onResetAll clears the keyword and every filter.
 * @param onOpenCampsite called when a card is tapped.
 * @param modifier applied to the pane.
 */
@Composable
private fun ResultsPane(
    state: BrowseUiState,
    onEditFilters: () -> Unit,
    onResetAll: () -> Unit,
    onOpenCampsite: (Campsite) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        CampsiteResults(
            state = state,
            onOpenCampsite = onOpenCampsite,
            modifier = Modifier.weight(1f),
            header = {
                FilterChips(state.filters)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        pluralStringResource(
                            R.plurals.discovery_matching_count,
                            state.shown.size,
                            state.shown.size
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                    TextButton(onClick = onEditFilters) {
                        Text(stringResource(R.string.discovery_edit_filters))
                    }
                }
            },
            empty = {
                TrailsEmpty(
                    image = R.drawable.crew_fox,
                    title = stringResource(R.string.discovery_no_match),
                    body = stringResource(R.string.discovery_no_match_help),
                    action = stringResource(R.string.discovery_reset_all),
                    onAction = onResetAll
                )
            }
        )
    }
}

/**
 * The campsite list, or the empty message when nothing matches.
 *
 * @param state the applied list.
 * @param onOpenCampsite called when a card is tapped.
 * @param modifier applied to the list.
 * @param header drawn above the cards.
 * @param footer drawn below the cards.
 * @param empty drawn when campsites exist but none match.
 */
@Composable
private fun CampsiteResults(
    state: BrowseUiState,
    onOpenCampsite: (Campsite) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
    empty: @Composable () -> Unit
) {
    if (state.totalCount == 0) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.discovery_no_campsites))
        }
        return
    }
    if (state.shown.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            header()
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) { empty() }
        }
        return
    }
    LazyColumn(
        modifier = modifier.testTag(BrowseTags.LIST),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item { header() }
        val (closed, joinable) = state.shown.partition { state.registrations[it.id]?.isClosed == true }
        items(joinable, key = { it.id }) { campsite ->
            CampsiteSummaryCard(
                campsite = campsite,
                onClick = { onOpenCampsite(campsite) },
                matchScore = state.matchScores[campsite.id],
                registration = state.registrations[campsite.id]
            )
        }
        if (closed.isNotEmpty()) {
            item(key = "closed-header") {
                Column(Modifier.padding(top = 12.dp).testTag(BrowseTags.CLOSED_SECTION)) {
                    Text(stringResource(R.string.discovery_closed_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.discovery_closed_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(closed, key = { it.id }) { campsite ->
                CampsiteSummaryCard(
                    campsite = campsite,
                    onClick = { onOpenCampsite(campsite) },
                    matchScore = state.matchScores[campsite.id],
                    registration = state.registrations[campsite.id]
                )
            }
        }
        item { footer() }
    }
}

/**
 * One chip for each applied location, date range, and guest count.
 *
 * @param filters the filters currently applied to the list.
 */
@Composable
private fun FilterChips(filters: BrowseFilters) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (filters.location.isNotBlank()) FilterChip(filters.location.trim())
        dateChipLabel(filters)?.let { FilterChip(it) }
        if (filters.guestsText.isNotBlank()) {
            FilterChip(stringResource(R.string.discovery_chip_guests, filters.guestsText))
        }
    }
}

/**
 * The date chip text for the applied check-in and check-out.
 *
 * @param filters the filters currently applied to the list.
 * @return the formatted range, a single day, or null when neither date is set.
 */
private fun dateChipLabel(filters: BrowseFilters): String? {
    val arrive = filters.arriveMillis?.let(::formatBrowseDate)
    val leave = filters.leaveMillis?.let(::formatBrowseDate)
    return when {
        arrive != null && leave != null -> "$arrive – $leave"
        arrive != null -> arrive
        leave != null -> leave
        else -> null
    }
}

/**
 * A short label for one applied filter.
 *
 * @param text the filter value.
 */
@Composable
private fun FilterChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

/**
 * Check-in or check-out as text. The calendar below is what changes it.
 *
 * @param label Check-in or Check-out.
 * @param millis the picked day, or null when empty. UTC midnight.
 * @param modifier applied to the field.
 */
@Composable
private fun DateReadout(label: String, millis: Long?, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = millis?.let(::formatBrowseDate).orEmpty(),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    )
}

/**
 * The on-screen calendar for a check-in and check-out range: one month at a time with
 * ‹ › arrows. The first tap picks check-in, the next tap on or after it picks check-out,
 * and a tap before check-in (or after a full range) starts over. Days before today are greyed.
 * Written in assistance with Claude AI by Anthropic.
 *
 * @param start check-in when this calendar is first shown (UTC midnight millis).
 * @param end check-out when this calendar is first shown (UTC midnight millis).
 * @param onStart called when check-in changes.
 * @param onEnd called when check-out changes.
 * @param modifier applied to the calendar.
 */
@Composable
private fun RangeCalendar(
    start: Long?,
    end: Long?,
    onStart: (Long?) -> Unit,
    onEnd: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { todayKey() }
    var from by remember { mutableStateOf(start?.let(::datePickerDayKey)) }
    var to by remember { mutableStateOf(end?.let(::datePickerDayKey)) }
    var shown by remember { mutableStateOf(monthOf(from ?: today)) }
    val green = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(12.dp)
            .testTag(BrowseTags.CALENDAR)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val canGoBack = shown.year * 12 + shown.month > monthOf(today).let { it.year * 12 + it.month }
            TextButton(onClick = { shown = shown.plus(-1) }, enabled = canGoBack, modifier = Modifier.testTag(BrowseTags.CALENDAR_PREV)) {
                Text("‹", color = if (canGoBack) green else MaterialTheme.colorScheme.outline)
            }
            Text(
                monthLabel(shown),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .testTag(BrowseTags.CALENDAR_MONTH)
            )
            TextButton(onClick = { shown = shown.plus(1) }, modifier = Modifier.testTag(BrowseTags.CALENDAR_NEXT)) {
                Text("›", color = green)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            weekdayInitials().forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        monthCells(shown).chunked(7).forEach { cells ->
            val week = cells + List(7 - cells.size) { null } // pad the last week so cells stay day-sized
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) {
                            val enabled = day >= today
                            val edge = day == from || day == to
                            val inside = from != null && to != null && day > from!! && day < to!!
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            edge -> green
                                            inside -> green.copy(alpha = 0.25f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable(enabled = enabled) {
                                        val (newFrom, newTo) = nextBrowseRange(from, to, day)
                                        from = newFrom
                                        to = newTo
                                        onStart(newFrom?.let { it * DAY_MILLIS })
                                        onEnd(newTo?.let { it * DAY_MILLIS })
                                    }
                                    .semantics { selected = edge || inside }
                                    .testTag(BrowseTags.calendarDay(day)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    dayOfMonth(day).toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (edge) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        edge -> MaterialTheme.colorScheme.onPrimary
                                        enabled -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Milliseconds in a day; a day key times this is that day's UTC midnight, as the filters store it. */
private const val DAY_MILLIS = 86_400_000L

/**
 * Formats a date-picker value for the check-in and check-out fields.
 *
 * The picker stores UTC midnight, so the calendar day is formatted in UTC.
 *
 * @param millis UTC midnight of the picked day, in milliseconds.
 * @return the date as text, for example "May 8, 2027".
 */
fun formatBrowseDate(millis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(millis))

/**
 * Whether a location, guest count, or date is applied.
 *
 * The keyword alone does not count. The results page is used when this is true.
 *
 * @return true when one of those filters is set.
 */
private fun BrowseFilters.hasDetailFilters(): Boolean =
    location.isNotBlank() || guestsText.isNotBlank() || arriveMillis != null || leaveMillis != null

/**
 * Holds the applied filters, the draft on the filters page, and the matching campsites.
 *
 * The keyword updates the list immediately. Location, guests, and dates update it
 * when [onApplyFilters] copies the draft onto the applied filters.
 *
 * @param campsiteRepository where the campsites are loaded from.
 */
class BrowseViewModel(
    campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    private val preferencesRepository: PreferencesRepository = InMemoryPreferencesRepository(),
    lotteryRepository: LotteryRepository = AppContainer.lotteryRepository
) : ViewModel() {
    private val applied = MutableStateFlow(BrowseFilters())
    private val draft = MutableStateFlow(BrowseFilters())
    private val sortByCampMatch = MutableStateFlow(false)

    /** The list, the applied filters, CampMatch scores/sorting, and the total campsite count. */
    val uiState: StateFlow<BrowseUiState> = combine(
        campsiteRepository.observeAll(),
        applied,
        preferencesRepository.observePreferences(),
        sortByCampMatch,
        // Campsites still list when lotteries can't be read; they just show no registration.
        flow { emitAll(lotteryRepository.observeAll()) }.onStart { emit(emptyList()) }.catch { emit(emptyList()) }
    ) { campsites, current, preferences, sortEnabled, lotteries ->
        val lotteryById = lotteries.associateBy { it.id }
        val filtered = buildBrowseList(campsites, current)
        val hasPrefs = preferences.isConfigured
        val activeSort = hasPrefs && sortEnabled
        val (shown, scores) = applyCampMatchOrdering(filtered, preferences, activeSort)
        BrowseUiState(
            shown = shown,
            filters = current,
            totalCount = campsites.size,
            places = shown.map { it.locationName }.filter { it.isNotBlank() }.distinct().sorted(),
            hasPreferences = hasPrefs,
            sortByCampMatch = activeSort,
            matchScores = scores,
            preferences = preferences,
            registrations = shown.associate { it.id to campRegistration(it, lotteryById[it.activeLotteryId]) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowseUiState())

    /** Toggles CampMatch score sorting on the Home screen when preferences are configured. */
    // campmatch feature: toggle home sorting order by computed match score
    fun toggleCampMatchSort() {
        sortByCampMatch.update { !it }
    }

    /** Saves the camper's CampMatch preferences and enables score sorting when configured. */
    fun saveCampMatchPreferences(preferences: CamperPreferences) {
        viewModelScope.launch {
            preferencesRepository.savePreferences(preferences)
            sortByCampMatch.value = preferences.isConfigured
        }
    }

    /** Location, guests, and dates being edited on the filters page. */
    val draftFilters: StateFlow<BrowseFilters> = draft.asStateFlow()

    /**
     * Sets the keyword search. The list updates immediately.
     *
     * @param value the text in the search field.
     */
    fun onQueryChange(value: String) = applied.update { it.copy(query = value) }

    /** Clears the keyword and leaves the other applied filters as they are. */
    fun onClearSearch() = applied.update { it.copy(query = "") }

    /** Copies the applied filters into the draft so the filters page starts from them. */
    fun beginFilters() {
        draft.value = applied.value
    }

    /**
     * Sets the draft location.
     *
     * @param value the text in the location field.
     */
    fun onDraftLocation(value: String) = draft.update { it.copy(location = value) }

    /**
     * Sets the draft guest count, keeping digits only.
     *
     * @param value the text in the guests field.
     */
    fun onDraftGuests(value: String) = draft.update { it.copy(guestsText = value.filter { ch -> ch.isDigit() }) }

    /**
     * Sets the draft check-in.
     *
     * @param millis the picked day, or null to clear it. UTC midnight.
     */
    fun onDraftArrive(millis: Long?) = draft.update { it.copy(arriveMillis = millis) }

    /**
     * Sets the draft check-out.
     *
     * @param millis the picked day, or null to clear it. UTC midnight.
     */
    fun onDraftLeave(millis: Long?) = draft.update { it.copy(leaveMillis = millis) }

    /** Copies the draft location, guests, and dates onto the list. The keyword stays. */
    fun onApplyFilters() {
        val editing = draft.value
        applied.update {
            it.copy(
                location = editing.location,
                guestsText = editing.guestsText,
                arriveMillis = editing.arriveMillis,
                leaveMillis = editing.leaveMillis
            )
        }
    }

    /** Clears the draft location, guests, and dates. */
    fun onResetDraft() = draft.update {
        it.copy(location = "", guestsText = "", arriveMillis = null, leaveMillis = null)
    }

    /** Clears the keyword and every filter, both applied and draft. */
    fun onResetAll() {
        applied.value = BrowseFilters()
        draft.value = BrowseFilters()
    }

    /**
     * Applies a suggested place as the location filter.
     *
     * @param place the location name to apply.
     */
    fun onSelectPlace(place: String) = applied.update { it.copy(location = place) }

    /**
     * Sets the applied check-in directly.
     *
     * @param millis the picked day, or null to clear it. UTC midnight.
     */
    fun onArriveChange(millis: Long?) = applied.update { it.copy(arriveMillis = millis) }

    /**
     * Sets the applied check-out directly.
     *
     * @param millis the picked day, or null to clear it. UTC midnight.
     */
    fun onLeaveChange(millis: Long?) = applied.update { it.copy(leaveMillis = millis) }
}

/**
 * Test tags for the browse screen.
 *
 * @property LIST the scrollable campsite list.
 * @property SEARCH the keyword field.
 * @property LOCATION the location filter.
 * @property GUESTS the guest filter.
 * @property ARRIVE the check-in field.
 * @property LEAVE the check-out field.
 * @property MODE_PILL the mode pill slot in the Browse header.
 * @property SCAN_QR the button that scans a campsite QR code.
 */
object BrowseTags {
    const val LIST = "discovery_list"
    const val CLOSED_SECTION = "discovery_closed_section"
    const val SEARCH = "discovery_search"
    const val LOCATION = "discovery_location"
    const val GUESTS = "discovery_guests"
    const val ARRIVE = "discovery_arrive"
    const val LEAVE = "discovery_leave"
    const val MODE_PILL = "discovery_mode_pill"
    const val SCAN_QR = "discovery_scan_qr"
    const val CALENDAR = "discovery_calendar"
    const val CALENDAR_MONTH = "discovery_calendar_month"
    const val CALENDAR_PREV = "discovery_calendar_prev"
    const val CALENDAR_NEXT = "discovery_calendar_next"
    const val CAMP_MATCH = "discovery_camp_match"
    const val CAMP_MATCH_PREFS = "discovery_camp_match_prefs"
    const val MY_RESERVATIONS = "discovery_my_reservations"
    const val CAMP_MATCH_DIALOG = "discovery_camp_match_dialog"

    /** Tag of the day cell for [dayKey] in the filters calendar. */
    fun calendarDay(dayKey: Long) = "discovery_calendar_day_$dayKey"
}

// campmatch feature: home dual action bar pairing CampMatch sorting with My Reservations shortcut
/**
 * Dual Home action pills pairing CampMatch score sorting with direct access to My Reservations.
 */
@Composable
private fun HomeActionRow(
    hasPreferences: Boolean,
    sortByCampMatch: Boolean,
    onCampMatchClick: () -> Unit,
    onEditPreferences: () -> Unit,
    onMyReservationsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onCampMatchClick,
            shape = RoundedCornerShape(12.dp),
            color = if (sortByCampMatch) Forest else NightSurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (sortByCampMatch) TrailGreen else Moss
            ),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag(BrowseTags.CAMP_MATCH)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (sortByCampMatch) TrailGreen else Mist,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "CampMatch",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (sortByCampMatch) TrailGreen else Color.White,
                    maxLines = 1
                )
                if (hasPreferences) {
                    Spacer(Modifier.size(4.dp))
                    IconButton(
                        onClick = onEditPreferences,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag(BrowseTags.CAMP_MATCH_PREFS)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Edit CampMatch preferences",
                            tint = if (sortByCampMatch) TrailGreen else Mist,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onMyReservationsClick,
            shape = RoundedCornerShape(12.dp),
            color = NightSurface,
            border = BorderStroke(1.dp, Moss),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag(BrowseTags.MY_RESERVATIONS)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = TrailGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "My Reservations",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * In-place CampMatch preferences modal shown when configuring amenities/budget for the first time
 * or when tuning saved preferences from Home.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CampMatchPreferencesDialog(
    initial: CamperPreferences,
    onDismiss: () -> Unit,
    onSave: (CamperPreferences) -> Unit
) {
    var selectedTags by remember(initial) { mutableStateOf(initial.preferredTags) }
    var maxPrice by remember(initial) { mutableStateOf(initial.maxPricePerNight) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightSurface,
        titleContentColor = Color.White,
        textContentColor = Mist,
        modifier = Modifier.testTag(BrowseTags.CAMP_MATCH_DIALOG),
        title = {
            Text(
                text = "CampMatch Preferences",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Select amenities and an optional budget so every campsite shows your CampMatch score.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Mist
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CamperTagRegistry.options.forEach { option ->
                        val picked = option.tag in selectedTags
                        Surface(
                            onClick = {
                                selectedTags = if (picked) selectedTags - option.tag else selectedTags + option.tag
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (picked) Forest else Night,
                            border = BorderStroke(1.dp, if (picked) TrailGreen else Moss)
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (picked) TrailGreen else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Max Nightly Budget",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf<Pair<String, Double?>>(
                        "Any" to null,
                        "Under \$50" to 50.0,
                        "Under \$75" to 75.0,
                        "Under \$100" to 100.0
                    ).forEach { (label, price) ->
                        val picked = maxPrice == price
                        Surface(
                            onClick = { maxPrice = price },
                            shape = RoundedCornerShape(16.dp),
                            color = if (picked) Forest else Night,
                            border = BorderStroke(1.dp, if (picked) TrailGreen else Moss)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (picked) TrailGreen else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initial.isConfigured) {
                    TextButton(onClick = { onSave(CamperPreferences()) }) {
                        Text("Clear", color = Mist)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Mist)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            preferredTags = selectedTags,
                            maxPricePerNight = maxPrice
                        )
                    )
                },
                enabled = selectedTags.isNotEmpty() || maxPrice != null,
                colors = ButtonDefaults.buttonColors(containerColor = TrailGreen)
            ) {
                Text("Save & Sort", color = Night, fontWeight = FontWeight.Bold)
            }
        }
    )
}
