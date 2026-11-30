// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for campmatch feature for wow factor
// ViewModel controller loading lottery and multi-campsite options for winner selection (MVVM pattern).
// implements US 01.04.02, US 02.04.02
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
package com.example.trails.ui.waitlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.ReservationStatus
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.data.repository.ReservationRepository
import com.example.trails.matcher.data.InMemoryPreferencesRepository
import com.example.trails.matcher.data.PreferencesRepository
import com.example.trails.matcher.engine.CampsiteMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * UI states rendered by the campsite selector screen.
 */
sealed interface SelectCampsiteUiState {
    /**
     * Initial loading state while retrieving lottery and campsite data.
     */
    data object Loading : SelectCampsiteUiState

    /**
     * Successfully loaded lottery and associated campsites.
     *
     * @property lottery the winning lottery metadata.
     * @property campsites list of campsites included in this lottery.
     * @property matchScores computed CampMatch scores when the camper has configured preferences.
     */
    data class Success(
        val lottery: Lottery,
        val campsites: List<Campsite>,
        val matchScores: Map<String, Int> = emptyMap()
    ) : SelectCampsiteUiState

    /**
     * Error state when loading lottery or campsites fails.
     *
     * @property message description of the failure.
     */
    data class Error(val message: String) : SelectCampsiteUiState
}

/**
 * ViewModel coordinating data fetching for winner multi-campsite selection.
 *
 * @param lotteryId the identifier of the lottery won.
 * @param userId device identifier of current user.
 * @param lotteryRepository repository for lottery lookup.
 * @param campsiteRepository repository for campsite lookup.
 * @param reservationRepository repository for active reservations.
 */
class SelectCampsiteViewModel(
    private val lotteryId: String,
    private val userId: String = CurrentUser.id(),
    private val lotteryRepository: LotteryRepository = AppContainer.lotteryRepository,
    private val campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    private val reservationRepository: ReservationRepository = AppContainer.reservationRepository,
    private val preferencesRepository: PreferencesRepository = InMemoryPreferencesRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<SelectCampsiteUiState>(SelectCampsiteUiState.Loading)
    val uiState: StateFlow<SelectCampsiteUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        loadCampsites()
    }

    // campmatch feature: keep match scores synchronized with stored camper preferences for multi-site choice
    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.observePreferences().collect { prefs ->
                val current = _uiState.value
                if (current is SelectCampsiteUiState.Success) {
                    val scores = computeScores(current.campsites, prefs)
                    _uiState.value = current.copy(matchScores = scores)
                }
            }
        }
    }

    private fun computeScores(
        sites: List<Campsite>,
        prefs: com.example.trails.matcher.model.CamperPreferences = preferencesRepository.getPreferences()
    ): Map<String, Int> {
        if (!prefs.isConfigured) return emptyMap()
        return sites.associate { it.id to CampsiteMatcher.calculateMatch(it, prefs).matchPercentage }
    }

    /**
     * Loads the lottery document and resolves all campsite documents in [Lottery.campsiteIds].
     */
    fun loadCampsites() {
        viewModelScope.launch {
            _uiState.value = SelectCampsiteUiState.Loading
            try {
                if (lotteryId.isBlank()) {
                    _uiState.value = SelectCampsiteUiState.Error("Lottery identifier cannot be blank.")
                    return@launch
                }
                // bug fixed by chitkarsh rathi: check if user already confirmed reservation for this lottery to expire link
                val alreadyBooked = try {
                    runCatching {
                        reservationRepository.observeForUser(userId).first()
                    }.getOrNull()?.any { it.lotteryId == lotteryId && it.status == ReservationStatus.ACTIVE } == true
                } catch (_: Throwable) {
                    false
                }
                if (alreadyBooked) {
                    _uiState.value = SelectCampsiteUiState.Error("This invitation has expired. You have already booked a reservation for this lottery.")
                    return@launch
                }

                val lottery = lotteryRepository.getById(lotteryId)
                if (lottery == null) {
                    _uiState.value = SelectCampsiteUiState.Error("Lottery not found.")
                    return@launch
                }
                val sites = lottery.campsiteIds.mapNotNull { id ->
                    campsiteRepository.getById(id)
                }
                if (sites.isEmpty()) {
                    _uiState.value = SelectCampsiteUiState.Error("No campsites found for this lottery.")
                } else {
                    _uiState.value = SelectCampsiteUiState.Success(
                        lottery = lottery,
                        campsites = sites,
                        matchScores = computeScores(sites)
                    )
                }
            } catch (e: Exception) {
                _uiState.value = SelectCampsiteUiState.Error(e.message ?: "Failed to load campsites.")
            }
        }
    }
}
