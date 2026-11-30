// The camper's My lotteries tab: every lottery they entered and where they stand (US 01.02.01, 01.03.01, 01.03.02).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the screen, matching the owner's Lotteries tab.
package com.example.trails.ui.waitlist

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.ui.common.TrailsLoading
import com.example.trails.ui.lottery.LotteryButton
import com.example.trails.ui.lottery.LotteryCard
import com.example.trails.ui.lottery.LotteryColors
import com.example.trails.ui.lottery.LotteryType
import com.example.trails.ui.lottery.formatDateTime
import com.example.trails.ui.lottery.millis
import com.example.trails.ui.theme.TrailsTheme

/**
 * Stateless My lotteries tab. The camper home adds the header and tabs above it.
 *
 * @param state what to show.
 * @param onFilterChange called when a chip is tapped.
 * @param onOpen called with where a tapped card goes.
 * @param onExplore called from "Explore campsites" when nothing has been entered.
 * @param onRetry called from "Try again" after a loading error.
 * @param modifier modifier for the tab.
 */
@Composable
fun MyEntriesContent(
    state: MyEntriesUiState,
    onFilterChange: (EntryFilter) -> Unit,
    onOpen: (EntryTarget) -> Unit,
    onExplore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .testTag(MyEntriesTags.SCREEN),
        contentAlignment = Alignment.Center
    ) {
        when (state) {
            MyEntriesUiState.Loading -> TrailsLoading(Modifier.testTag(MyEntriesTags.LOADING))
            MyEntriesUiState.Error -> Message(
                title = stringResource(R.string.my_entries_error),
                body = stringResource(R.string.my_entries_error_body),
                action = stringResource(R.string.my_entries_retry),
                onAction = onRetry,
                tag = MyEntriesTags.ERROR
            )
            is MyEntriesUiState.Loaded -> if (!state.hasAny) {
                Message(
                    title = stringResource(R.string.my_entries_empty),
                    body = stringResource(R.string.my_entries_empty_body),
                    action = stringResource(R.string.my_entries_explore),
                    onAction = onExplore,
                    tag = MyEntriesTags.EMPTY,
                    showMascot = true
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    FilterChips(state.filter, onFilterChange)
                    Spacer(Modifier.height(14.dp))
                    if (state.items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.my_entries_no_match),
                                style = LotteryType.Hint,
                                color = LotteryColors.Muted,
                                modifier = Modifier.testTag(MyEntriesTags.NO_MATCH)
                            )
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize().testTag(MyEntriesTags.LIST),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(state.items, key = { it.lottery.id }) { EntryCard(it, onOpen) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChips(selected: EntryFilter, onSelect: (EntryFilter) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EntryFilter.entries.forEach { chip ->
            val isSelected = chip == selected
            val shape = RoundedCornerShape(8.dp)
            val green = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .heightIn(min = 40.dp)
                    .clip(shape)
                    .background(if (isSelected) green else MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, if (isSelected) green else LotteryColors.Line, shape)
                    .selectable(isSelected, role = Role.Tab, onClick = { onSelect(chip) })
                    .padding(horizontal = 14.dp)
                    .testTag(MyEntriesTags.filter(chip)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(chip.label()),
                    style = LotteryType.SmallStrong,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else LotteryColors.ChipText
                )
            }
        }
    }
}

@StringRes
private fun EntryFilter.label(): Int = when (this) {
    EntryFilter.ALL -> R.string.my_entries_filter_all
    EntryFilter.WAITING -> R.string.my_entries_filter_waiting
    EntryFilter.WON -> R.string.my_entries_filter_won
    EntryFilter.PAST -> R.string.my_entries_filter_past
}

/** Lottery, campsites, where the camper stands, and what happens next. */
@Composable
private fun EntryCard(item: EntryItem, onOpen: (EntryTarget) -> Unit) {
    val target = entryTarget(item)
    val campsites = item.campsites.joinToString(stringResource(R.string.my_entries_list_separator)) { it.name }
    LotteryCard(
        highlighted = item.stage == EntryStage.WON,
        onClick = target?.let { { onOpen(it) } },
        modifier = Modifier.testTag(MyEntriesTags.card(item.lottery.id))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.lottery.name, style = LotteryType.CardTitle, modifier = Modifier.weight(1f))
                    StageBadge(item.stage)
                }
                Text(headline(item), style = LotteryType.CardLine)
                if (campsites.isNotEmpty()) Text(campsites, style = LotteryType.Small, color = LotteryColors.Muted)
                Text(
                    pluralStringResource(R.plurals.my_entries_guests, item.entry.partySize, item.entry.partySize),
                    style = LotteryType.Small,
                    color = LotteryColors.Muted
                )
            }
            if (target != null) {
                Icon(
                    painterResource(R.drawable.lottery_ic_chevron_right),
                    contentDescription = null,
                    tint = LotteryColors.Muted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun headline(item: EntryItem): String = when (item.stage) {
    EntryStage.WON -> stringResource(R.string.my_entries_won)
    EntryStage.WAITING -> item.lottery.registrationEnd.millis()
        ?.let { stringResource(R.string.my_entries_waiting, formatDateTime(it)) }
        ?: stringResource(R.string.my_entries_waiting_no_date)
    EntryStage.DRAWING -> stringResource(R.string.my_entries_drawing)
    EntryStage.BOOKED -> stringResource(R.string.my_entries_booked)
    EntryStage.NOT_SELECTED -> stringResource(R.string.my_entries_not_selected)
    EntryStage.DECLINED -> stringResource(R.string.my_entries_declined)
}

@Composable
private fun StageBadge(stage: EntryStage) {
    val green = MaterialTheme.colorScheme.primary
    val (label, colour) = when (stage) {
        EntryStage.WON -> R.string.my_entries_badge_won to green
        EntryStage.WAITING -> R.string.my_entries_badge_waiting to LotteryColors.Amber
        EntryStage.DRAWING -> R.string.my_entries_badge_drawing to LotteryColors.Amber
        EntryStage.BOOKED -> R.string.my_entries_badge_booked to green
        EntryStage.NOT_SELECTED -> R.string.my_entries_badge_not_selected to LotteryColors.Muted
        EntryStage.DECLINED -> R.string.my_entries_badge_declined to LotteryColors.Muted
    }
    val shape = RoundedCornerShape(6.dp)
    Text(
        stringResource(label),
        style = LotteryType.TinyStrong,
        color = colour,
        modifier = Modifier
            .clip(shape)
            .background(colour.copy(alpha = 0.12f))
            .border(1.dp, colour.copy(alpha = 0.8f), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun Message(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    tag: String,
    showMascot: Boolean = false
) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showMascot) {
            // The raccoon hosts the waitlist in the brand kit.
            Image(
                painterResource(R.drawable.crew_raccoon),
                contentDescription = null,
                modifier = Modifier.size(width = 96.dp, height = 112.dp)
            )
        }
        Text(title, style = LotteryType.CardTitle, color = Color.White, textAlign = TextAlign.Center)
        Text(body, style = LotteryType.Hint, color = LotteryColors.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        LotteryButton(action, onClick = onAction, modifier = Modifier.testTag(MyEntriesTags.ACTION))
    }
}

/** Test tags for the My lotteries tab. */
object MyEntriesTags {
    const val SCREEN = "my_entries"
    const val LOADING = "my_entries_loading"
    const val ERROR = "my_entries_error"
    const val EMPTY = "my_entries_empty"
    const val NO_MATCH = "my_entries_no_match"
    const val LIST = "my_entries_list"
    const val ACTION = "my_entries_action"

    /** Tag of a filter chip. */
    fun filter(chip: EntryFilter) = "my_entries_filter_${chip.name.lowercase()}"

    /** Tag of the card for [lotteryId]. */
    fun card(lotteryId: String) = "my_entries_card_$lotteryId"
}

/** Preview: a win and a wait. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C, heightDp = 560)
@Composable
private fun MyEntriesPreview() {
    val alpine = Campsite(id = "a", name = "Alpine Lake")
    val items = listOf(EntryStage.WON, EntryStage.WAITING, EntryStage.NOT_SELECTED).map { stage ->
        EntryItem(Lottery(id = stage.name, name = "Summer weekends", campsiteIds = listOf("a")), WaitlistEntry(partySize = 2), stage, listOf(alpine))
    }
    TrailsTheme {
        MyEntriesContent(MyEntriesUiState.Loaded(items, EntryFilter.ALL, true, 1), {}, {}, {}, {})
    }
}
