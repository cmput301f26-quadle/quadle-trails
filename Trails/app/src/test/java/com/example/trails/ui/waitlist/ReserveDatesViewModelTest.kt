// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for rolling lottery feature for wow factor
// Unit test suite verifying ReserveDatesViewModel date availability, guest counts, and decline operations (MVVM pattern).
// implements US 01.04.01, US 01.04.02, US 01.04.03
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
package com.example.trails.ui.waitlist

import com.example.trails.data.fake.FakeCampsiteRepository
import com.example.trails.data.fake.FakeLotteryRepository
import com.example.trails.data.fake.FakeReservationRepository
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.fake.FakeWaitlistRepository
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.DateRange
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.example.trails.data.model.User
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.ui.campsite.dayKey
import com.example.trails.ui.campsite.dayKeyToTimestamp
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit test suite verifying [ReserveDatesViewModel] behavior.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReserveDatesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val lotteryId = "lottery-draw-1"
    private val campsiteId = "campsite-1"
    private val userId = "user-123"

    private val day1 = dayKey(2027, 5, 1)
    private val day2 = dayKey(2027, 5, 2)
    private val day3 = dayKey(2027, 5, 3)
    private val day4 = dayKey(2027, 5, 4)

    private val sampleCampsite = Campsite(
        id = campsiteId,
        name = "Two Jack Lakeside Campground",
        locationName = "Banff, AB",
        maxOccupancy = 4,
        pricePerNight = 40.0,
        availability = listOf(DateRange(dayKeyToTimestamp(day1), dayKeyToTimestamp(day4)))
    )

    private val sampleLottery = Lottery(
        id = lotteryId,
        name = "May Long Weekend",
        campsiteIds = listOf(campsiteId),
        bookingStart = dayKeyToTimestamp(day1),
        bookingEnd = dayKeyToTimestamp(day4)
    )

    private val sampleUser = User(
        deviceId = userId,
        name = "Alex Morgan",
        email = "alex.morgan@email.com",
        phone = "780-555-0142"
    )

    private lateinit var lotteryRepo: FakeLotteryRepository
    private lateinit var campsiteRepo: FakeCampsiteRepository
    private lateinit var reservationRepo: FakeReservationRepository
    private lateinit var waitlistRepo: FakeWaitlistRepository
    private lateinit var userRepo: FakeUserRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        lotteryRepo = FakeLotteryRepository(initial = listOf(sampleLottery))
        campsiteRepo = FakeCampsiteRepository(initial = listOf(sampleCampsite))
        reservationRepo = FakeReservationRepository(initial = emptyList())
        waitlistRepo = FakeWaitlistRepository(
            initial = listOf(
                WaitlistEntry(
                    userId = userId,
                    lotteryId = lotteryId,
                    status = WaitlistStatus.WON,
                    rulesAcceptedAt = Timestamp.now()
                )
            )
        )
        userRepo = FakeUserRepository(initial = listOf(sampleUser))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ReserveDatesViewModel = ReserveDatesViewModel(
        lotteryId = lotteryId,
        campsiteId = campsiteId,
        userId = userId,
        lotteryRepository = lotteryRepo,
        campsiteRepository = campsiteRepo,
        reservationRepository = reservationRepo,
        waitlistRepository = waitlistRepo,
        userRepository = userRepo
    )

    @Test
    fun init_prefillsUserDetailsAndCalculatesAvailableDays() {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Alex Morgan", state.name)
        assertEquals("alex.morgan@email.com", state.email)
        assertEquals("780-555-0142", state.phone)
        assertEquals(2, state.guests)
        assertEquals(setOf(day1, day2, day3, day4), state.availableDays)
        assertEquals(setOf(day1, day2, day3, day4), state.openDays)
        assertTrue(state.bookedDays.isEmpty())
    }

    @Test
    fun observeReservations_updatesBookedDaysAndExcludesFromOpen() {
        val existingBooking = Reservation(
            id = "res-1",
            campsiteId = campsiteId,
            userId = "other-user",
            startDate = dayKeyToTimestamp(day2),
            endDate = dayKeyToTimestamp(day2),
            status = ReservationStatus.ACTIVE
        )
        reservationRepo = FakeReservationRepository(initial = listOf(existingBooking))

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(day2 in state.bookedDays)
        assertFalse(day2 in state.openDays)
        assertEquals(setOf(day1, day3, day4), state.openDays)
    }

    @Test
    fun observeReservations_locksUserExistingReservationsAtDifferentCampsite() {
        val userBookingAtOtherSite = Reservation(
            id = "res-user-other",
            campsiteId = "different-campsite-999",
            userId = userId,
            startDate = dayKeyToTimestamp(day3),
            endDate = dayKeyToTimestamp(day3),
            status = ReservationStatus.ACTIVE
        )
        reservationRepo = FakeReservationRepository(initial = listOf(userBookingAtOtherSite))

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("Day 3 should be locked because user already has a trip then", day3 in state.bookedDays)
        assertTrue("Day 3 should be tracked in userBookedDays", day3 in state.userBookedDays)
        assertFalse("Day 3 should be excluded from open days", day3 in state.openDays)
        assertEquals(setOf(day1, day2, day4), state.openDays)
    }

    @Test
    fun onDayTapped_selectsDayAndFormsRange() {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Tap day 1
        viewModel.onDayTapped(day1)
        assertEquals(setOf(day1), viewModel.uiState.value.selectedDays)

        // Tap day 3 (range 1..3)
        viewModel.onDayTapped(day3)
        assertEquals(setOf(day1, day2, day3), viewModel.uiState.value.selectedDays)
        assertTrue(viewModel.uiState.value.canProceed)
    }

    @Test
    fun onDayTapped_bookedDayIgnored() {
        val existingBooking = Reservation(
            id = "res-1",
            campsiteId = campsiteId,
            startDate = dayKeyToTimestamp(day2),
            endDate = dayKeyToTimestamp(day2),
            status = ReservationStatus.ACTIVE
        )
        reservationRepo = FakeReservationRepository(initial = listOf(existingBooking))
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onDayTapped(day2) // booked day
        assertTrue(viewModel.uiState.value.selectedDays.isEmpty())
    }

    @Test
    fun guestCounter_incrementsAndDecrementsWithinBounds() {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.guests)
        viewModel.incrementGuests()
        assertEquals(3, viewModel.uiState.value.guests)
        viewModel.incrementGuests()
        assertEquals(4, viewModel.uiState.value.guests)
        viewModel.incrementGuests() // should clamp at maxOccupancy 4
        assertEquals(4, viewModel.uiState.value.guests)

        viewModel.decrementGuests()
        viewModel.decrementGuests()
        viewModel.decrementGuests()
        assertEquals(1, viewModel.uiState.value.guests)
        viewModel.decrementGuests() // should clamp at min 1
        assertEquals(1, viewModel.uiState.value.guests)
    }

    @Test
    fun declineLottery_updatesStatusToDeclined() {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        var declinedCallbackCalled = false
        viewModel.declineLottery { declinedCallbackCalled = true }
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(declinedCallbackCalled)
        assertTrue(viewModel.uiState.value.isDeclined)

        val entry = kotlinx.coroutines.runBlocking { waitlistRepo.getEntry(lotteryId, userId) }
        assertEquals(WaitlistStatus.DECLINED, entry?.status)
    }

    @Test
    fun declineLottery_triggersAutoRoll_promotingNextWaitingEntrant() = kotlinx.coroutines.runBlocking {
        val nextWaiting = WaitlistEntry(
            userId = "next-in-line-entrant",
            lotteryId = lotteryId,
            status = WaitlistStatus.WAITING,
            joinedAt = Timestamp.now(),
            rulesAccepted = true
        )
        waitlistRepo.save(nextWaiting)
        campsiteRepo = FakeCampsiteRepository(
            initial = listOf(sampleCampsite.copy(tags = listOf(RollingLotteryConstants.TAG)))
        )

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.declineLottery()
        testDispatcher.scheduler.advanceUntilIdle()

        // user is declined
        assertEquals(WaitlistStatus.DECLINED, waitlistRepo.getEntry(lotteryId, userId)?.status)
        // next waiting entrant is rolled into WON
        assertEquals(WaitlistStatus.WON, waitlistRepo.getEntry(lotteryId, "next-in-line-entrant")?.status)
    }

    @Test
    fun declineLottery_withoutRollingTag_onlyDeclines() = kotlinx.coroutines.runBlocking {
        val nextWaiting = WaitlistEntry(
            userId = "next-in-line-entrant",
            lotteryId = lotteryId,
            status = WaitlistStatus.WAITING,
            joinedAt = Timestamp.now(),
            rulesAccepted = true
        )
        waitlistRepo.save(nextWaiting)

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.declineLottery()
        testDispatcher.scheduler.advanceUntilIdle()

        // user is declined
        assertEquals(WaitlistStatus.DECLINED, waitlistRepo.getEntry(lotteryId, userId)?.status)
        // campsite isn't tagged Rolling Lottery, so nobody is promoted
        assertEquals(WaitlistStatus.WAITING, waitlistRepo.getEntry(lotteryId, "next-in-line-entrant")?.status)
    }

    // bug fixed by chitkarsh rathi: restore missing closing brace from merge conflict resolution
    @Test
    fun init_pastDaysAreNotOffered() {
        val viewModel = ReserveDatesViewModel(
            lotteryId = lotteryId,
            campsiteId = campsiteId,
            userId = userId,
            lotteryRepository = lotteryRepo,
            campsiteRepository = campsiteRepo,
            reservationRepository = reservationRepo,
            waitlistRepository = waitlistRepo,
            userRepository = userRepo,
            today = { day3 }
        )
        testDispatcher.scheduler.advanceUntilIdle()

        // day1 and day2 are already past, so only day3 and day4 can be booked
        assertEquals(setOf(day3, day4), viewModel.uiState.value.availableDays)
        assertEquals(setOf(day3, day4), viewModel.uiState.value.openDays)
    }

    // bug fixed by chitkarsh rathi: verify that an existing active reservation marks invitation expired and blocks canproceed
    @Test
    fun init_alreadyBooked_marksExpiredAndBlocksProceed() {
        val existingRes = Reservation(
            id = "res-existing-1",
            userId = userId,
            campsiteId = campsiteId,
            lotteryId = lotteryId,
            status = ReservationStatus.ACTIVE
        )
        val bookedRepo = FakeReservationRepository(initial = listOf(existingRes))

        val viewModel = ReserveDatesViewModel(
            lotteryId = lotteryId,
            campsiteId = campsiteId,
            userId = userId,
            lotteryRepository = lotteryRepo,
            campsiteRepository = campsiteRepo,
            reservationRepository = bookedRepo,
            waitlistRepository = waitlistRepo,
            userRepository = userRepo,
            today = { day1 }
        )
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onNameChange("Priya")
        viewModel.onEmailChange("priya@example.com")
        viewModel.onPhoneChange("555-1234")
        viewModel.onDayTapped(day2)

        assertTrue(viewModel.uiState.value.isExpired)
        assertFalse(viewModel.uiState.value.canProceed)
        assertEquals("This invitation has expired. You have already booked a reservation for this lottery.", viewModel.uiState.value.errorMessage)
    }

    // rolling lottery feature: verify passed inviteExpiresAt marks invite expired and blocks reservation confirmation
    @Test
    fun init_overdueInviteDeadline_marksExpiredAndBlocksProceed() {
        val expiredRepo = FakeWaitlistRepository(
            listOf(
                com.example.trails.data.model.WaitlistEntry(
                    userId = userId,
                    lotteryId = lotteryId,
                    status = com.example.trails.data.model.WaitlistStatus.WON,
                    rulesAccepted = true,
                    inviteExpiresAt = com.google.firebase.Timestamp(java.util.Date(System.currentTimeMillis() - 60_000L))
                )
            )
        )
        val viewModel = ReserveDatesViewModel(
            lotteryId = lotteryId,
            campsiteId = campsiteId,
            userId = userId,
            lotteryRepository = lotteryRepo,
            campsiteRepository = campsiteRepo,
            reservationRepository = reservationRepo,
            waitlistRepository = expiredRepo,
            userRepository = userRepo,
            today = { day1 }
        )
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onNameChange("Priya")
        viewModel.onEmailChange("priya@example.com")
        viewModel.onPhoneChange("555-1234")
        viewModel.onDayTapped(day2)

        assertTrue(viewModel.uiState.value.isExpired)
        assertFalse(viewModel.uiState.value.canProceed)
    }
}
