// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for campmatch feature for wow factor
// AI assistance: used ai to understand and modify lines of codes to tailor to my requirements
// OWNER: Neaz (NeazMZ06) — Search & Discovery
// USER STORIES: 01.01.01, 01.01.02
// PURPOSE: Unit tests for browse keyword search and filters.
// Outstanding issues: none.
package com.example.trails.ui.discovery

import com.example.trails.data.fake.TestCampsites
import com.example.trails.data.model.Campsite
import com.example.trails.matcher.model.CamperPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * Checks that [buildBrowseList] keeps, drops, and sorts campsites for each filter,
 * including blank fields, a guest count of zero, and a campsite with no dates.
 */
class BrowseUiStateTest {

    private val all = TestCampsites.all

    @Test
    fun blankQuery_keepsEveryCampsiteSortedByName() {
        val shown = buildBrowseList(all, BrowseFilters())
        assertEquals(
            listOf("Tunnel Mountain Site 14", "Whistlers Riverside Site 7", "Wildhorse Lake Site 3"),
            shown.map { it.name }
        )
    }

    @Test
    fun query_matchesName() {
        val shown = buildBrowseList(all, BrowseFilters(query = "tunnel"))
        assertEquals(listOf(TestCampsites.BANFF_ID), shown.map { it.id })
    }

    @Test
    fun query_matchesTag() {
        val shown = buildBrowseList(all, BrowseFilters(query = "tennis"))
        assertEquals(listOf(TestCampsites.HINTON_ID), shown.map { it.id })
    }

    @Test
    fun query_withNoMatch_isEmpty() {
        assertEquals(emptyList<String>(), buildBrowseList(all, BrowseFilters(query = "zzzz")).map { it.id })
    }

    // bug fixed by chitkarsh rathi: verify location matching ignoring case and that descriptions or source links do not cause false positives
    @Test
    fun query_matchesLocationIgnoringCase() {
        val shown = buildBrowseList(all, BrowseFilters(query = "JASPER"))
        assertEquals(listOf(TestCampsites.JASPER_ID), shown.map { it.id })
    }

    @Test
    fun query_ignoresDescriptionAndSourceLinks() {
        val twoJack = Campsite(
            id = "site-two-jack",
            name = "Two Jack Lakeside",
            locationName = "Banff, AB",
            description = "Lakeside site."
        )
        val otherWithLink = Campsite(
            id = "site-other",
            name = "Bow Valley Site",
            locationName = "Kananaskis, AB",
            description = "Source link: https://example.com/photo/two-jack and Two Jack reflection."
        )
        val shown = buildBrowseList(listOf(twoJack, otherWithLink), BrowseFilters(query = "two jack"))
        assertEquals(listOf("site-two-jack"), shown.map { it.id })
    }

    @Test
    fun query_withOnlySpaces_keepsEveryCampsite() {
        assertEquals(3, buildBrowseList(all, BrowseFilters(query = "   ")).size)
    }

    @Test
    fun location_jasper_keepsWhistlers() {
        val shown = buildBrowseList(all, BrowseFilters(location = "jasper"))
        assertEquals(listOf(TestCampsites.JASPER_ID), shown.map { it.id })
    }

    @Test
    fun location_withNoMatch_isEmpty() {
        assertEquals(emptyList<String>(), buildBrowseList(all, BrowseFilters(location = "canmore")).map { it.id })
    }

    @Test
    fun guests7_keepsOnlyHinton() {
        val shown = buildBrowseList(all, BrowseFilters(guestsText = "7"))
        assertEquals(listOf(TestCampsites.HINTON_ID), shown.map { it.id })
    }

    @Test
    fun guestsAtBanffCapacity_keepsBanffAndHinton() {
        val shown = buildBrowseList(all, BrowseFilters(guestsText = "6"))
        assertEquals(listOf(TestCampsites.BANFF_ID, TestCampsites.HINTON_ID), shown.map { it.id })
    }

    @Test
    fun guestsAboveEveryCapacity_isEmpty() {
        assertEquals(emptyList<String>(), buildBrowseList(all, BrowseFilters(guestsText = "9")).map { it.id })
    }

    @Test
    fun guestsZeroOrNotANumber_keepsEveryCampsite() {
        assertEquals(3, buildBrowseList(all, BrowseFilters(guestsText = "0")).size)
        assertEquals(3, buildBrowseList(all, BrowseFilters(guestsText = "abc")).size)
    }

    @Test
    fun may82027_keepsOnlyHinton() {
        val day = utcMidnight(2027, 5, 8)
        val shown = buildBrowseList(all, BrowseFilters(arriveMillis = day, leaveMillis = day))
        assertEquals(listOf(TestCampsites.HINTON_ID), shown.map { it.id })
    }

    @Test
    fun oneDateAlone_isASingleDay() {
        val day = utcMidnight(2027, 5, 8)
        assertEquals(
            listOf(TestCampsites.HINTON_ID),
            buildBrowseList(all, BrowseFilters(arriveMillis = day)).map { it.id }
        )
        assertEquals(
            listOf(TestCampsites.HINTON_ID),
            buildBrowseList(all, BrowseFilters(leaveMillis = day)).map { it.id }
        )
    }

    @Test
    fun datesInReverseOrder_stillIncludeBothEnds() {
        val shown = buildBrowseList(
            all,
            BrowseFilters(arriveMillis = utcMidnight(2027, 5, 9), leaveMillis = utcMidnight(2027, 5, 8))
        )
        assertEquals(listOf(TestCampsites.HINTON_ID), shown.map { it.id })
    }

    @Test
    fun dateOutsideEveryRange_isEmpty() {
        val day = utcMidnight(2027, 5, 1)
        assertEquals(
            emptyList<String>(),
            buildBrowseList(all, BrowseFilters(arriveMillis = day, leaveMillis = day)).map { it.id }
        )
    }

    @Test
    fun campsiteWithNoAvailability_doesNotMatchADate() {
        val closed = all.first().copy(availability = emptyList())
        val day = utcMidnight(2027, 5, 8)
        assertEquals(
            emptyList<String>(),
            buildBrowseList(listOf(closed), BrowseFilters(arriveMillis = day)).map { it.id }
        )
    }

    @Test
    fun noCampsites_staysEmpty() {
        assertEquals(emptyList<String>(), buildBrowseList(emptyList(), BrowseFilters()).map { it.id })
    }

    @Test
    fun locationAndGuests_bothHaveToMatch() {
        val shown = buildBrowseList(all, BrowseFilters(location = "banff", guestsText = "7"))
        assertEquals(emptyList<String>(), shown.map { it.id })
    }

    private fun utcMidnight(year: Int, month: Int, day: Int): Long =
        GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day)
        }.timeInMillis

    // First tap is check-in, a later tap is check-out, an earlier tap or a third tap starts over.
    @Test
    fun nextBrowseRange_picksCheckInThenCheckOut() {
        val may8 = com.example.trails.ui.campsite.dayKey(2027, 5, 8)
        val may9 = com.example.trails.ui.campsite.dayKey(2027, 5, 9)
        val may3 = com.example.trails.ui.campsite.dayKey(2027, 5, 3)
        assertEquals(may8 to null, nextBrowseRange(null, null, may8))
        assertEquals(may8 to may9, nextBrowseRange(may8, null, may9))
        assertEquals(may8 to may8, nextBrowseRange(may8, null, may8))
        assertEquals(may3 to null, nextBrowseRange(may8, null, may3))
        assertEquals(may3 to null, nextBrowseRange(may8, may9, may3))
    }

    // A range that runs past the campsite's open days doesn't match: the whole stay has to fit.
    @Test
    fun rangeRunningPastAvailability_isExcluded() {
        val shown = buildBrowseList(
            all,
            BrowseFilters(arriveMillis = utcMidnight(2027, 5, 8), leaveMillis = utcMidnight(2027, 5, 12))
        )
        assertEquals(emptyList<String>(), shown.map { it.id })
    }

    // campmatch feature: verify home sorting and score computation against camper preferences
    @Test
    fun applyCampMatchOrdering_withoutPreferences_returnsNoScoresAndKeepsOrder() {
        val (ordered, scores) = applyCampMatchOrdering(all, CamperPreferences(), sortByCampMatch = true)
        assertEquals(all, ordered)
        assertTrue(scores.isEmpty())
    }

    @Test
    fun applyCampMatchOrdering_withPreferences_scoresAllSitesAndSortsWhenEnabled() {
        val siteA = Campsite(id = "a", name = "Alpha", tags = listOf("Showers"), pricePerNight = 80.0)
        val siteB = Campsite(id = "b", name = "Beta", tags = listOf("Fire pit", "Lakeside"), pricePerNight = 40.0)
        val prefs = CamperPreferences(preferredTags = setOf("Fire pit", "Lakeside"), maxPricePerNight = 50.0)

        val (unsorted, scores) = applyCampMatchOrdering(listOf(siteA, siteB), prefs, sortByCampMatch = false)
        assertEquals(listOf("a", "b"), unsorted.map { it.id })
        assertTrue((scores["b"] ?: 0) > (scores["a"] ?: 0))

        val (sorted, _) = applyCampMatchOrdering(listOf(siteA, siteB), prefs, sortByCampMatch = true)
        assertEquals(listOf("b", "a"), sorted.map { it.id })
    }
}
