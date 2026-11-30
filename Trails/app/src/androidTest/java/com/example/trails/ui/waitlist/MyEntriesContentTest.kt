// Intent tests for the camper's My lotteries tab and home tabs (US 01.02.01, 01.03.01, 01.03.02).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the screen tests.
package com.example.trails.ui.waitlist

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.ui.discovery.CamperHomeTags
import com.example.trails.ui.discovery.CamperTab
import com.example.trails.ui.discovery.CamperTabs
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MyEntriesContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val won = EntryItem(
        Lottery(id = "l1", name = "Summer weekends", campsiteIds = listOf("s1")),
        WaitlistEntry(userId = "u", lotteryId = "l1", partySize = 2),
        EntryStage.WON,
        listOf(Campsite(id = "s1", name = "Alpine Lake"))
    )
    private var opened: EntryTarget? = null
    private var explores = 0
    private var retries = 0

    private fun show(state: MyEntriesUiState) = composeRule.setContent {
        TrailsTheme {
            MyEntriesContent(state, onFilterChange = {}, onOpen = { opened = it }, onExplore = { explores++ }, onRetry = { retries++ })
        }
    }

    @Test
    fun win_saysWhatToDo_andOpensDates() {
        show(MyEntriesUiState.Loaded(listOf(won), EntryFilter.ALL, hasAny = true, winsToClaim = 1))
        composeRule.onNodeWithText("You won! Pick your dates.").assertIsDisplayed()
        composeRule.onNodeWithText("Alpine Lake").assertIsDisplayed()
        composeRule.onNodeWithTag(MyEntriesTags.card("l1")).performClick()
        assertEquals(EntryTarget.ReserveDates("l1", "s1"), opened)
    }

    @Test
    fun empty_offersExplore() {
        show(MyEntriesUiState.Loaded(emptyList(), EntryFilter.ALL, hasAny = false, winsToClaim = 0))
        composeRule.onNodeWithTag(MyEntriesTags.EMPTY).assertIsDisplayed()
        composeRule.onNodeWithTag(MyEntriesTags.ACTION).performClick()
        assertEquals(1, explores)
    }

    @Test
    fun noMatch_keepsTheChips() {
        show(MyEntriesUiState.Loaded(emptyList(), EntryFilter.PAST, hasAny = true, winsToClaim = 0))
        composeRule.onNodeWithTag(MyEntriesTags.NO_MATCH).assertIsDisplayed()
        composeRule.onNodeWithTag(MyEntriesTags.filter(EntryFilter.PAST)).assertIsSelected()
    }

    @Test
    fun error_offersRetry() {
        show(MyEntriesUiState.Error)
        composeRule.onNodeWithTag(MyEntriesTags.ACTION).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun camperTabs_showTheWinCount_andReportTaps() {
        var picked: CamperTab? = null
        composeRule.setContent { TrailsTheme { CamperTabs(CamperTab.EXPLORE, wins = 2, onSelect = { picked = it }) } }
        composeRule.onNodeWithTag(CamperHomeTags.tab(CamperTab.EXPLORE)).assertIsSelected()
        composeRule.onNodeWithText("2", substring = true).assertExists()
        composeRule.onNodeWithTag(CamperHomeTags.tab(CamperTab.MY_LOTTERIES)).performClick()
        assertEquals(CamperTab.MY_LOTTERIES, picked)
    }
}
