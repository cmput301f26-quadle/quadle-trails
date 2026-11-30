// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for rolling lottery feature for wow factor
// ViewModel controller managing date selection, guest count, and lottery decline operations (MVVM pattern).
// implements US 01.04.01, US 01.04.02, US 01.04.03, and Bonus Rolling Lottery
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
package com.example.trails.ui.waitlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Collections
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.data.model.formatRollingDateTime
import com.example.trails.data.model.hasGeneratedName
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.data.repository.ReservationRepository
import com.example.trails.data.repository.UserRepository
import com.example.trails.data.repository.WaitlistRepository
import com.example.trails.ui.campsite.availabilityToDays
import com.example.trails.ui.campsite.bookedDayKeys
import com.example.trails.ui.campsite.openDayKeys
import com.example.trails.ui.campsite.toDayKey
import com.example.trails.ui.campsite.todayKey
import com.example.trails.ui.campsite.upcomingDays
import com.example.trails.ui.notification.lotteryResultKey
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * UI state for the date reservation screen.
 *
 * @property isLoading whether initial data is being fetched.
 * @property lottery the winning lottery metadata.
 * @property campsite the campsite being booked.
 * @property availableDays day keys offering open booking windows.
 * @property bookedDays day keys locked by active reservations.
 * @property userBookedDays day keys locked due to user's existing reservations across the park.
 * @property openDays day keys that are open and unreserved.
 * @property selectedDays day keys chosen by the entrant.
 * @property name entrant full name.
 * @property email entrant email address.
 * @property phone entrant contact phone number.
 * @property guests number of guests for the reservation.
 * @property errorMessage active error message, if any.
 * @property isDeclined true if the user confirmed declining the win.
 */
data class ReserveDatesUiState(
    val isLoading: Boolean = true,
    val lottery: Lottery? = null,
    val campsite: Campsite? = null,
    val availableDays: Set<Long> = emptySet(),
    val bookedDays: Set<Long> = emptySet(),
    val userBookedDays: Set<Long> = emptySet(),
    val openDays: Set<Long> = emptySet(),
    val selectedDays: Set<Long> = emptySet(),
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val guests: Int = 2,
    val errorMessage: String? = null,
    val isDeclined: Boolean = false,
    // bug fixed by chitkarsh rathi: tracks whether the booking invitation has expired
    val isExpired: Boolean = false,
    val inviteExpiresAtMillis: Long? = null
) {
    /**
     * Whether the entrant has fulfilled all conditions to continue to confirmation.
     */
    val canProceed: Boolean
        get() = !isExpired &&
                name.isNotBlank() &&
                email.isNotBlank() &&
                phone.isNotBlank() &&
                selectedDays.isNotEmpty() &&
                guests >= 1
}

/**
 * ViewModel orchestrating date availability checks, entrant details, and lottery declining.
 *
 * @param lotteryId identifier of the winning lottery.
 * @param campsiteId identifier of the campsite to reserve.
 * @param userId current user device identifier.
 * @param lotteryRepository repository for lottery lookup.
 * @param campsiteRepository repository for campsite lookup.
 * @param reservationRepository repository for existing reservation lookup.
 * @param waitlistRepository repository for updating entry statuses.
 * @param userRepository repository for retrieving entrant profile details.
 * @param today today's day key; past days are never offered for booking. Replaceable in tests.
 */
class ReserveDatesViewModel(
    private val lotteryId: String,
    private val campsiteId: String,
    private val userId: String = CurrentUser.id(),
    private val lotteryRepository: LotteryRepository = AppContainer.lotteryRepository,
    private val campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    private val reservationRepository: ReservationRepository = AppContainer.reservationRepository,
    private val waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository,
    private val userRepository: UserRepository = AppContainer.userRepository,
    private val today: () -> Long = ::todayKey
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReserveDatesUiState())
    val uiState: StateFlow<ReserveDatesUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
        observeReservations()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                val lottery = lotteryRepository.getById(lotteryId)
                val campsite = campsiteRepository.getById(campsiteId)
                // rolling lottery feature: reconcile overdue rolling invites and enforce current user's invite deadline
                if (isRollingLottery(campsite?.tags)) {
                    runCatching { waitlistRepository.expireOverdueInvites(lotteryId) }
                }
                val entry = runCatching { waitlistRepository.getEntry(lotteryId, userId) }.getOrNull()
                val user = userRepository.getById(userId)

                val expiryMillis = entry?.inviteExpiresAt?.toDate()?.time
                val entryExpired = entry != null && (
                    entry.status == WaitlistStatus.DECLINED ||
                        (expiryMillis != null && expiryMillis <= System.currentTimeMillis())
                    )

                // calculate available days
                val campsiteDays = campsite?.let { availabilityToDays(it.availability) }.orEmpty()
                val lotteryDays = if (lottery?.bookingStart != null && lottery.bookingEnd != null) {
                    val startKey = lottery.bookingStart.toDayKey()
                    val endKey = lottery.bookingEnd.toDayKey()
                    if (startKey <= endKey) (startKey..endKey).toSet() else emptySet()
                } else {
                    emptySet()
                }

                val effectiveAvailable = when {
                    campsiteDays.isNotEmpty() && lotteryDays.isNotEmpty() -> campsiteDays.intersect(lotteryDays)
                    campsiteDays.isNotEmpty() -> campsiteDays
                    lotteryDays.isNotEmpty() -> lotteryDays
                    else -> emptySet()
                }

                val maxGuests = (campsite?.maxOccupancy ?: 6).coerceAtLeast(1)
                val initialGuests = 2.coerceAtMost(maxGuests).coerceAtLeast(1)

                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        lottery = lottery,
                        campsite = campsite,
                        // past days can't be booked even if they were marked available
                        availableDays = upcomingDays(effectiveAvailable, today()),
                        // a made-up name is not who the owner should expect
                        name = current.name.ifBlank { user?.takeUnless { it.hasGeneratedName() }?.name.orEmpty() },
                        email = current.email.ifBlank { user?.email.orEmpty() },
                        phone = current.phone.ifBlank { user?.phone.orEmpty() },
                        guests = initialGuests,
                        inviteExpiresAtMillis = expiryMillis,
                        isExpired = current.isExpired || entryExpired,
                        errorMessage = if (entryExpired && current.errorMessage.isNullOrBlank()) {
                            expiryMillis?.let { "This invitation expired on ${formatRollingDateTime(it)}." }
                                ?: "This lottery invitation is no longer active."
                        } else {
                            current.errorMessage
                        }
                    )
                }
                recalculateOpenDays()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load booking info.") }
            }
        }
    }

    private fun observeReservations() {
        viewModelScope.launch {
            combine(
                reservationRepository.observeForCampsite(campsiteId),
                reservationRepository.observeForUser(userId)
            ) { campsiteReservations, userReservations ->
                // bug fixed by chitkarsh rathi: check if user already booked a reservation for this lottery
                val alreadyBooked = userReservations.any {
                    it.lotteryId == lotteryId && it.status == ReservationStatus.ACTIVE
                }
                val campsiteBooked = bookedDayKeys(campsiteReservations, campsiteId)
                val userBooked = bookedDayKeys(userReservations)
                Triple(campsiteBooked + userBooked, userBooked, alreadyBooked)
            }.catch { /* keep existing state on observe failure */ }
            .collect { (allBooked, userBooked, alreadyBooked) ->
                _uiState.update {
                    it.copy(
                        bookedDays = allBooked,
                        userBookedDays = userBooked,
                        isExpired = alreadyBooked || it.isExpired,
                        errorMessage = if (alreadyBooked) "This invitation has expired. You have already booked a reservation for this lottery." else it.errorMessage
                    )
                }
                recalculateOpenDays()
            }
        }
    }

    private fun recalculateOpenDays() {
        _uiState.update { current ->
            val open = openDayKeys(current.availableDays, current.bookedDays)
            // filter out selected days that might have become booked
            val validatedSelected = current.selectedDays.filter { it in open }.toSet()
            current.copy(openDays = open, selectedDays = validatedSelected)
        }
    }

    /**
     * Updates the entrant contact name.
     *
     * @param name full name.
     */
    fun onNameChange(name: String) {
        _uiState.update { it.copy(name = name) }
    }

    /**
     * Updates the entrant contact email.
     *
     * @param email email address.
     */
    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email) }
    }

    /**
     * Updates the entrant contact phone number.
     *
     * @param phone phone number.
     */
    fun onPhoneChange(phone: String) {
        _uiState.update { it.copy(phone = phone) }
    }

    /**
     * Increments the guest count up to the campsite maximum occupancy.
     */
    fun incrementGuests() {
        val maxGuests = _uiState.value.campsite?.maxOccupancy ?: 8
        _uiState.update { current ->
            if (current.guests < maxGuests) current.copy(guests = current.guests + 1) else current
        }
    }

    /**
     * Decrements the guest count down to a minimum of 1.
     */
    fun decrementGuests() {
        _uiState.update { current ->
            if (current.guests > 1) current.copy(guests = current.guests - 1) else current
        }
    }

    /**
     * Toggles or selects a date in the open availability calendar.
     *
     * @param dayKey the day key clicked.
     */
    fun onDayTapped(dayKey: Long) {
        val open = _uiState.value.openDays
        if (dayKey !in open) return

        _uiState.update { current ->
            val selected = current.selectedDays
            val nextSelected = when {
                selected.isEmpty() -> setOf(dayKey)
                selected.size == 1 -> {
                    val start = selected.first()
                    if (dayKey > start) {
                        val range = (start..dayKey).toSet()
                        // only form range if all intervening days are open
                        if (range.all { it in open }) range else setOf(dayKey)
                    } else if (dayKey == start) {
                        emptySet()
                    } else {
                        setOf(dayKey)
                    }
                }
                else -> setOf(dayKey)
            }
            current.copy(selectedDays = nextSelected)
        }
    }

    /**
     * Declines the won lottery invitation, setting entry status to DECLINED. If the campsite is
     * enrolled in the Rolling Lottery, the winning ticket also rolls to the next waiting entrant.
     *
     * @param onSuccess optional callback invoked upon successful decline.
     */
    fun declineLottery(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                // only Rolling Lottery campsites auto-refill the declined spot
                val campsite = _uiState.value.campsite ?: campsiteRepository.getById(campsiteId)
                if (isRollingLottery(campsite?.tags)) {
                    waitlistRepository.autoRollOnDecline(lotteryId, userId)
                } else {
                    waitlistRepository.updateStatus(lotteryId, userId, WaitlistStatus.DECLINED)
                }
                // bug fixed by chitkarsh rathi: remove duplicate update status call after rolling lottery decline
                _uiState.update { it.copy(isDeclined = true, isExpired = true) }
                // bug fixed by chitkarsh rathi: automatically expire the lottery booking invitation after decline
                try {
                    val expiredUpdate = mapOf(
                        "expired" to true,
                        "title" to "Lottery Won (Invitation Expired)",
                        "content" to "Invitation expired: invitation was declined."
                    )
                    val notifCollection = FirebaseFirestore.getInstance().collection(Collections.NOTIFICATIONS)
                    notifCollection.document(lotteryResultKey(lotteryId, userId)).update(expiredUpdate).await()
                    notifCollection.document("lottery-roll-$lotteryId-$userId").update(expiredUpdate).await()
                } catch (_: Exception) {}
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Failed to decline lottery.") }
            }
        }
    }
}
