// Controller for the camper's My lotteries tab (US 01.02.01, 01.03.01, 01.03.02).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: Watches this user's entry in every lottery, because entries do not store the
//  user id as a field that could be queried. Fine for a course-sized number of lotteries.
// AI assistance: Used AI to help write the ViewModel.
package com.example.trails.ui.waitlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.data.repository.WaitlistRepository
import com.example.trails.ui.lottery.lotteryClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Lists the lotteries this camper entered, live.
 *
 * @param lotteryRepository where lotteries are stored.
 * @param waitlistRepository where entries are stored.
 * @param campsiteRepository names the campsites in each lottery.
 * @param userId whose entries to list.
 * @param clock current time; tests pass a fixed one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MyEntriesViewModel(
    private val lotteryRepository: LotteryRepository = AppContainer.lotteryRepository,
    private val waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository,
    private val campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    private val userId: String = CurrentUser.id(),
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val filter = MutableStateFlow(EntryFilter.ALL)
    private val reloads = MutableStateFlow(0)

    /** What the tab should show. */
    val uiState: StateFlow<MyEntriesUiState> = reloads
        .flatMapLatest { states() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyEntriesUiState.Loading)

    /** Selects a filter chip. */
    fun onFilterChange(chip: EntryFilter) {
        filter.value = chip
    }

    /** Loads again after [MyEntriesUiState.Error]. */
    fun retry() {
        reloads.value += 1
    }

    private fun states(): Flow<MyEntriesUiState> = flow<MyEntriesUiState> {
        emit(MyEntriesUiState.Loading)
        emitAll(
            combine(entries(), campsiteRepository.observeAll(), filter, lotteryClock(clock)) { mine, campsites, chip, now ->
                buildMyEntriesState(mine, campsites, chip, now)
            }
        )
    }.catch { emit(MyEntriesUiState.Error) }

    private fun entries(): Flow<List<Pair<Lottery, WaitlistEntry>>> =
        lotteryRepository.observeAll().flatMapLatest { lotteries ->
            if (lotteries.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(
                    lotteries.map { lottery ->
                        waitlistRepository.observeEntry(lottery.id, userId).map { entry -> entry?.let { lottery to it } }
                    }
                ) { found -> found.filterNotNull() }
            }
        }
}
