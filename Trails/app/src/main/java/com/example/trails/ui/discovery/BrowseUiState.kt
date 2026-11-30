// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for campmatch feature for wow factor
// OWNER: Neaz (NeazMZ06) — Search & Discovery
// USER STORIES: 01.01.01, 01.01.02
// PURPOSE: Filter rules for the entrant browse list. Plain Kotlin so it can be unit-tested.
// Outstanding issues: none.
package com.example.trails.ui.discovery

import com.example.trails.data.model.Campsite
import com.example.trails.matcher.engine.CampsiteMatcher
import com.example.trails.matcher.model.CamperPreferences
import com.example.trails.ui.campsite.availabilityToDays
import com.example.trails.ui.campsite.dayKey
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * The keyword and filters for the browse list.
 *
 * The same shape is used for the filters on the list and for the draft on the filters page.
 * A blank field means that filter is not applied.
 *
 * @property query keyword matched against the name, location, and tags.
 * @property location text matched against the campsite's location name.
 * @property guestsText minimum number of guests, as typed. Non-numeric text is ignored.
 * @property arriveMillis start of the date filter, or null when unset. UTC midnight from the date picker.
 * @property leaveMillis end of the date filter, or null when unset. UTC midnight from the date picker.
 */
data class BrowseFilters(
    val query: String = "",
    val location: String = "",
    val guestsText: String = "",
    val arriveMillis: Long? = null,
    val leaveMillis: Long? = null
)

/**
 * Everything the browse screen needs to draw.
 *
 * @property shown campsites that match [filters], sorted alphabetically or by CampMatch score.
 * @property filters the keyword and filters currently applied to the list.
 * @property totalCount how many campsites exist before any keyword or filter is applied.
 * @property places location names of [shown], with duplicates removed, sorted.
 * @property hasPreferences true when the camper has set at least one CampMatch preference.
 * @property sortByCampMatch true when campsites are sorted descending by CampMatch score.
 * @property matchScores computed CampMatch score per campsite ID when [hasPreferences] is true.
 * @property preferences active camper preferences used to prefill the preference selector.
 * @property registrations campsite id to its registration, for [shown].
 */
data class BrowseUiState(
    val shown: List<Campsite> = emptyList(),
    val filters: BrowseFilters = BrowseFilters(),
    val totalCount: Int = 0,
    val places: List<String> = emptyList(),
    // campmatch feature: track configured preference state, active sort toggle, and calculated card scores
    val hasPreferences: Boolean = false,
    val sortByCampMatch: Boolean = false,
    val matchScores: Map<String, Int> = emptyMap(),
    val preferences: CamperPreferences = CamperPreferences(),
    val registrations: Map<String, CampRegistration> = emptyMap()
)

// campmatch feature: compute match scores and optionally sort campsites descending by compatibility score
/**
 * Computes CampMatch compatibility scores when [preferences] are configured and optionally sorts
 * [campsites] descending by score (breaking ties alphabetically by campsite name).
 */
fun applyCampMatchOrdering(
    campsites: List<Campsite>,
    preferences: CamperPreferences,
    sortByCampMatch: Boolean
): Pair<List<Campsite>, Map<String, Int>> {
    if (!preferences.isConfigured) return campsites to emptyMap()
    val scores = campsites.associate { campsite ->
        campsite.id to CampsiteMatcher.calculateMatch(campsite, preferences).matchPercentage
    }
    val ordered = if (sortByCampMatch) {
        campsites.sortedWith(
            compareByDescending<Campsite> { scores[it.id] ?: 0 }
                .thenBy { it.name.lowercase() }
        )
    } else {
        campsites
    }
    return ordered to scores
}

/**
 * Builds the campsite list shown on Browse.
 *
 * Keeps campsites that pass the keyword and every active filter, then sorts them by name.
 * A blank filter does not remove any campsite.
 *
 * @param campsites every campsite loaded from the repository.
 * @param filters the search text and filters currently entered.
 * @return the campsites to display, sorted by name.
 */
fun buildBrowseList(campsites: List<Campsite>, filters: BrowseFilters): List<Campsite> {
    val query = filters.query.trim()
    val location = filters.location.trim()
    val guests = filters.guestsText.trim().toIntOrNull()
    return campsites
        .filter { campsite ->
            matchesQuery(campsite, query) &&
                matchesLocation(campsite, location) &&
                matchesGuests(campsite, guests) &&
                matchesDates(campsite, filters.arriveMillis, filters.leaveMillis)
        }
        .sortedBy { it.name.lowercase() }
}

/**
 * Checks whether a campsite matches a keyword.
 *
 * The keyword is compared, ignoring case, with the name, location, and tags.
 *
 * @param campsite the campsite to test.
 * @param query the keyword, already trimmed. A blank keyword matches every campsite.
 * @return true when the campsite should stay in the list.
 */
fun matchesQuery(campsite: Campsite, query: String): Boolean {
    if (query.isEmpty()) return true
    // bug fixed by chitkarsh rathi: match only name, location, and tags to prevent noisy false positives from descriptions or source links
    return campsite.name.contains(query, ignoreCase = true) ||
        campsite.locationName.contains(query, ignoreCase = true) ||
        campsite.tags.any { it.contains(query, ignoreCase = true) }
}

/**
 * Checks whether a campsite is in the location the entrant typed.
 *
 * The comparison ignores case and matches any part of the location name.
 *
 * @param campsite the campsite to test.
 * @param location the location text, already trimmed. Blank text matches every campsite.
 * @return true when the campsite should stay in the list.
 */
fun matchesLocation(campsite: Campsite, location: String): Boolean {
    if (location.isEmpty()) return true
    return campsite.locationName.contains(location, ignoreCase = true)
}

/**
 * Checks whether a campsite can sleep the requested number of guests.
 *
 * The campsite stays when its maximum occupancy is at least [guests].
 *
 * @param campsite the campsite to test.
 * @param guests the minimum number of guests, or null when the field is blank or not a number.
 * @return true when the campsite should stay in the list. Null and numbers below 1 match every campsite.
 */
fun matchesGuests(campsite: Campsite, guests: Int?): Boolean {
    if (guests == null || guests < 1) return true
    return campsite.maxOccupancy >= guests
}

/**
 * Checks whether a campsite is available on every day in the picked range, so the whole
 * stay fits (a campsite open Dec 1–31 doesn't match Dec 1 – Jan 17).
 *
 * Both ends are included. If only one end is set, that single day is the whole range.
 * A campsite with no availability dates does not match a date filter.
 *
 * @param campsite the campsite to test.
 * @param arriveMillis start of the range, or null when unset. UTC midnight from the date picker.
 * @param leaveMillis end of the range, or null when unset. UTC midnight from the date picker.
 * @return true when the campsite should stay in the list. Both null values match every campsite.
 */
fun matchesDates(campsite: Campsite, arriveMillis: Long?, leaveMillis: Long?): Boolean {
    if (arriveMillis == null && leaveMillis == null) return true
    val open = availabilityToDays(campsite.availability)
    if (open.isEmpty()) return false
    val arrive = arriveMillis?.let(::datePickerDayKey)
    val leave = leaveMillis?.let(::datePickerDayKey)
    val from = minOf(arrive ?: leave!!, leave ?: arrive!!)
    val to = maxOf(arrive ?: leave!!, leave ?: arrive!!)
    return (from..to).all { it in open }
}

/**
 * Converts a date-picker value into the day key used for campsite availability.
 *
 * The picker stores UTC midnight. The year, month, and day are read in UTC so the
 * chosen calendar day does not shift with the phone's time zone.
 *
 * @param millis UTC midnight of the picked day, in milliseconds.
 * @return the day key for that calendar day.
 */
fun datePickerDayKey(millis: Long): Long {
    val utc = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
    return dayKey(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH) + 1, utc.get(Calendar.DAY_OF_MONTH))
}

/**
 * The check-in and check-out after the entrant taps [tapped] in the filters calendar.
 * The first tap sets check-in; a tap on or after check-in sets check-out (same day means a
 * one-day range); a tap before check-in, or once both are set, starts a new range.
 * Written in assistance with Claude AI by Anthropic.
 *
 * @param start current check-in day key, or null.
 * @param end current check-out day key, or null.
 * @param tapped the day key tapped.
 * @return the new check-in and check-out (check-out null while picking).
 */
fun nextBrowseRange(start: Long?, end: Long?, tapped: Long): Pair<Long?, Long?> =
    if (start == null || end != null || tapped < start) tapped to null else start to tapped
