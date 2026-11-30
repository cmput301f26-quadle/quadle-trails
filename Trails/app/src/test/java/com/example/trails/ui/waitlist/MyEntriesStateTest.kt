// Unit tests for the camper's My lotteries list (US 01.02.01, 01.03.01, 01.03.02).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the list tests.
package com.example.trails.ui.waitlist

import com.example.trails.data.fake.FakeCampsiteRepository
import com.example.trails.data.fake.FakeLotteryRepository
import com.example.trails.data.fake.FakeWaitlistRepository
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.ui.lottery.timestampOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MyEntriesStateTest {

    private val dispatcher = StandardTestDispatcher()
    private val now = 1_000_000L
    private val me = "uid-me"

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun lottery(id: String, end: Long = now + 1_000, sites: List<String> = listOf("site-$id"), drawStatus: String = "PENDING") =
        Lottery(
            id = id, name = id, campsiteIds = sites,
            registrationStart = timestampOf(0), registrationEnd = timestampOf(end),
            drawStatus = drawStatus, drawEntrantCount = 3
        )

    private fun entry(lotteryId: String, status: WaitlistStatus = WaitlistStatus.WAITING, user: String = me) =
        WaitlistEntry(userId = user, lotteryId = lotteryId, status = status, rulesAccepted = true)

    private fun build(
        entries: List<Pair<Lottery, WaitlistEntry>>,
        filter: EntryFilter = EntryFilter.ALL,
        campsites: List<Campsite> = emptyList()
    ) = buildMyEntriesState(entries, campsites, filter, now)

    @Test
    fun stage_followsTheEntryAndTheLottery() {
        val open = lottery("a")
        val closed = lottery("a", end = now)
        val drawn = lottery("a", end = now - 1, drawStatus = "COMPLETED")
        assertEquals(EntryStage.WAITING, entryStage(open, entry("a"), now))
        assertEquals(EntryStage.DRAWING, entryStage(closed, entry("a"), now))
        assertEquals(EntryStage.NOT_SELECTED, entryStage(drawn, entry("a"), now))
        assertEquals(EntryStage.WON, entryStage(drawn, entry("a", WaitlistStatus.WON), now))
        assertEquals(EntryStage.BOOKED, entryStage(drawn, entry("a", WaitlistStatus.RESERVED), now))
        assertEquals(EntryStage.DECLINED, entryStage(drawn, entry("a", WaitlistStatus.DECLINED), now))
        assertEquals(EntryStage.NOT_SELECTED, entryStage(drawn, entry("a", WaitlistStatus.LOST), now))
    }

    @Test
    fun wins_comeFirst_thenTheSoonestDraw() {
        val state = build(
            listOf(
                lottery("lost", end = now - 5) to entry("lost", WaitlistStatus.LOST),
                lottery("later", end = now + 900) to entry("later"),
                lottery("sooner", end = now + 100) to entry("sooner"),
                lottery("won", end = now - 5) to entry("won", WaitlistStatus.WON)
            )
        )
        assertEquals(listOf("won", "sooner", "later", "lost"), state.items.map { it.lottery.id })
        assertEquals(1, state.winsToClaim)
    }

    @Test
    fun filters_groupTheStages_andKeepTheWinCount() {
        val entries = listOf(
            lottery("waiting") to entry("waiting"),
            lottery("won") to entry("won", WaitlistStatus.WON),
            lottery("booked") to entry("booked", WaitlistStatus.RESERVED),
            lottery("lost") to entry("lost", WaitlistStatus.LOST)
        )
        assertEquals(listOf("waiting"), build(entries, EntryFilter.WAITING).items.map { it.lottery.id })
        assertEquals(listOf("won", "booked"), build(entries, EntryFilter.WON).items.map { it.lottery.id })
        val past = build(entries, EntryFilter.PAST)
        assertEquals(listOf("lost"), past.items.map { it.lottery.id })
        assertEquals(1, past.winsToClaim)
        assertTrue(past.hasAny)
    }

    @Test
    fun nothingEntered_hasNone() {
        assertFalse(build(emptyList()).hasAny)
    }

    private fun item(stage: EntryStage, lottery: Lottery, campsites: List<Campsite>) =
        EntryItem(lottery, entry(lottery.id), stage, campsites)

    @Test
    fun wonTarget_dependsOnHowManyCampsites() {
        val site = Campsite(id = "s1")
        assertEquals(
            EntryTarget.ReserveDates("a", "s1"),
            entryTarget(item(EntryStage.WON, lottery("a", sites = listOf("s1")), listOf(site)))
        )
        assertEquals(
            EntryTarget.SelectCampsite("a"),
            entryTarget(item(EntryStage.WON, lottery("a", sites = listOf("s1", "s2")), listOf(site)))
        )
        assertNull(entryTarget(item(EntryStage.WON, lottery("a", sites = listOf("gone")), emptyList())))
    }

    // The waitlist screen opens the campsite's current lottery, which may be a newer one.
    @Test
    fun waitingTarget_opensTheWaitlistOnlyForThisLottery() {
        val current = Campsite(id = "s1", activeLotteryId = "a")
        val moved = Campsite(id = "s1", activeLotteryId = "newer")
        assertEquals(EntryTarget.Waitlist("s1"), entryTarget(item(EntryStage.WAITING, lottery("a"), listOf(current))))
        assertEquals(EntryTarget.Campsite("s1"), entryTarget(item(EntryStage.WAITING, lottery("a"), listOf(moved))))
    }

    @Test
    fun finishedTargets_openBookingsOrTheCampsite() {
        val site = Campsite(id = "s1", activeLotteryId = "newer")
        assertEquals(EntryTarget.Bookings, entryTarget(item(EntryStage.BOOKED, lottery("a"), listOf(site))))
        assertEquals(EntryTarget.Campsite("s1"), entryTarget(item(EntryStage.NOT_SELECTED, lottery("a"), listOf(site))))
        assertEquals(EntryTarget.Campsite("s1"), entryTarget(item(EntryStage.DECLINED, lottery("a"), listOf(site))))
    }

    private fun viewModel(waitlist: FakeWaitlistRepository) = MyEntriesViewModel(
        lotteryRepository = FakeLotteryRepository(listOf(lottery("mine"), lottery("other"))),
        waitlistRepository = waitlist,
        campsiteRepository = FakeCampsiteRepository(listOf(Campsite(id = "site-mine", name = "Alpine Lake"))),
        userId = me,
        clock = { now }
    )

    @Test
    fun viewModel_listsOnlyMyEntries_withTheirCampsites() = runTest(dispatcher) {
        val viewModel = viewModel(FakeWaitlistRepository(listOf(entry("mine"), entry("other", user = "uid-else"))))
        val state = viewModel.uiState.filterIsInstance<MyEntriesUiState.Loaded>().first()
        assertEquals(listOf("mine"), state.items.map { it.lottery.id })
        assertEquals(listOf("Alpine Lake"), state.items.single().campsites.map { it.name })
    }

    @Test
    fun viewModel_updatesWhenTheUserLeaves() = runTest(dispatcher) {
        val waitlist = FakeWaitlistRepository(listOf(entry("mine")))
        val viewModel = viewModel(waitlist)
        assertTrue(viewModel.uiState.filterIsInstance<MyEntriesUiState.Loaded>().first().hasAny)
        waitlist.leaveWaitlist("mine", me)
        viewModel.uiState.first { it is MyEntriesUiState.Loaded && !it.hasAny }
    }

    @Test
    fun viewModel_failure_showsError_thenRetryRecovers() = runTest(dispatcher) {
        val waitlist = FakeWaitlistRepository(listOf(entry("mine")))
        waitlist.failure = IOException("offline")
        val viewModel = viewModel(waitlist)
        viewModel.uiState.first { it is MyEntriesUiState.Error }
        waitlist.failure = null
        viewModel.retry()
        viewModel.uiState.first { it is MyEntriesUiState.Loaded }
    }
}
