// UI state and list logic for the camper's My lotteries tab (US 01.02.01, 01.03.01, 01.03.02).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the entry stages and ordering.
package com.example.trails.ui.waitlist

import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.ui.lottery.lotteryStatus
import com.example.trails.ui.lottery.LotteryStatus
import com.example.trails.ui.lottery.millis

/** Where the camper stands in one lottery, in the order the cards are listed. */
enum class EntryStage {
    /** Won and still has to pick dates. */
    WON,

    /** Entered; registration is still open. */
    WAITING,

    /** Entered; registration closed and the draw has not finished. */
    DRAWING,

    /** Won and booked. */
    BOOKED,

    /** Not drawn. */
    NOT_SELECTED,

    /** Won but turned it down. */
    DECLINED
}

/** The chips above the list. */
enum class EntryFilter(private val stages: Set<EntryStage>) {
    ALL(EntryStage.entries.toSet()),
    WAITING(setOf(EntryStage.WAITING, EntryStage.DRAWING)),
    WON(setOf(EntryStage.WON, EntryStage.BOOKED)),
    PAST(setOf(EntryStage.NOT_SELECTED, EntryStage.DECLINED));

    /** True if a card at [stage] belongs under this chip. */
    fun matches(stage: EntryStage): Boolean = stage in stages
}

/**
 * One card on the My lotteries tab.
 *
 * @property lottery the lottery entered.
 * @property entry the camper's entry.
 * @property stage where they stand.
 * @property campsites the lottery's campsites that still exist.
 */
data class EntryItem(
    val lottery: Lottery,
    val entry: WaitlistEntry,
    val stage: EntryStage,
    val campsites: List<Campsite>
)

/** Every situation the My lotteries tab can be in. */
sealed interface MyEntriesUiState {

    /** Waiting for the camper's entries. */
    data object Loading : MyEntriesUiState

    /** The entries could not be loaded. */
    data object Error : MyEntriesUiState

    /**
     * Entries are loaded.
     *
     * @property items cards that match [filter], the ones needing action first.
     * @property filter the selected chip.
     * @property hasAny false when the camper has entered nothing at all.
     * @property winsToClaim wins still waiting for dates, whatever the chip.
     */
    data class Loaded(
        val items: List<EntryItem>,
        val filter: EntryFilter,
        val hasAny: Boolean,
        val winsToClaim: Int
    ) : MyEntriesUiState
}

/**
 * Where an entry stands at [now].
 *
 * @param lottery the lottery entered.
 * @param entry the camper's entry.
 * @param now current time in milliseconds.
 */
fun entryStage(lottery: Lottery, entry: WaitlistEntry, now: Long): EntryStage = when (entry.status) {
    WaitlistStatus.WON -> EntryStage.WON
    WaitlistStatus.RESERVED -> EntryStage.BOOKED
    WaitlistStatus.DECLINED -> EntryStage.DECLINED
    WaitlistStatus.LOST -> EntryStage.NOT_SELECTED
    WaitlistStatus.WAITING -> when (lotteryStatus(lottery, entrantCount = 1, now = now)) {
        LotteryStatus.SCHEDULED, LotteryStatus.OPEN -> EntryStage.WAITING
        LotteryStatus.AWAITING_DRAW -> EntryStage.DRAWING
        LotteryStatus.DRAWN, LotteryStatus.NO_ENTRANTS -> EntryStage.NOT_SELECTED
    }
}

/**
 * Builds the tab: works out each entry's stage, puts wins first and the soonest draw
 * next, and applies the chip.
 *
 * @param entries lotteries the camper entered, with their entry.
 * @param campsites every campsite, to name the ones in each lottery.
 * @param filter the selected chip.
 * @param now current time in milliseconds.
 */
fun buildMyEntriesState(
    entries: List<Pair<Lottery, WaitlistEntry>>,
    campsites: List<Campsite>,
    filter: EntryFilter,
    now: Long
): MyEntriesUiState.Loaded {
    val byId = campsites.associateBy { it.id }
    val all = entries
        .map { (lottery, entry) ->
            EntryItem(lottery, entry, entryStage(lottery, entry, now), lottery.campsiteIds.mapNotNull(byId::get))
        }
        .sortedWith(compareBy<EntryItem>({ it.stage }, { sortTime(it) }))
    return MyEntriesUiState.Loaded(
        items = all.filter { filter.matches(it.stage) },
        filter = filter,
        hasAny = all.isNotEmpty(),
        winsToClaim = all.count { it.stage == EntryStage.WON }
    )
}

/** Soonest draw first while it is ahead; most recent first once it is over. */
private fun sortTime(item: EntryItem): Long {
    val end = item.lottery.registrationEnd.millis()
    return when (item.stage) {
        EntryStage.WAITING, EntryStage.DRAWING -> end ?: Long.MAX_VALUE
        else -> -(end ?: 0L)
    }
}

/** Where tapping a card goes. */
sealed interface EntryTarget {
    /** Choose between the lottery's campsites. */
    data class SelectCampsite(val lotteryId: String) : EntryTarget

    /** Pick dates at the only campsite. */
    data class ReserveDates(val lotteryId: String, val campsiteId: String) : EntryTarget

    /** Waitlist status, where the camper can leave. */
    data class Waitlist(val campsiteId: String) : EntryTarget

    /** The camper's bookings. */
    data object Bookings : EntryTarget

    /** The campsite's page. */
    data class Campsite(val campsiteId: String) : EntryTarget
}

/**
 * Where tapping [item] goes. The waitlist screen finds its lottery from the campsite, so
 * it is only used while the campsite still points at this lottery.
 *
 * @return the target, or null if nothing is left to open.
 */
fun entryTarget(item: EntryItem): EntryTarget? {
    val campsite = item.campsites.firstOrNull()?.let { EntryTarget.Campsite(it.id) }
    return when (item.stage) {
        EntryStage.WON -> when {
            item.lottery.campsiteIds.size > 1 -> EntryTarget.SelectCampsite(item.lottery.id)
            item.campsites.isNotEmpty() -> EntryTarget.ReserveDates(item.lottery.id, item.campsites.first().id)
            else -> null
        }
        EntryStage.WAITING, EntryStage.DRAWING ->
            item.campsites.find { it.activeLotteryId == item.lottery.id }
                ?.let { EntryTarget.Waitlist(it.id) } ?: campsite
        EntryStage.BOOKED -> EntryTarget.Bookings
        EntryStage.NOT_SELECTED, EntryStage.DECLINED -> campsite
    }
}
