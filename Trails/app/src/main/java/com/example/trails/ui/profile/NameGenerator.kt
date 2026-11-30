// Makes up the name and mascot a new camper starts with, e.g. "Mossy Fox" (US 01.09.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the name generator and its word lists.
package com.example.trails.ui.profile

import kotlin.random.Random

/**
 * Builds names from an adjective and the mascot's species. Names are not unique; the device id is
 * what identifies a profile.
 */
object NameGenerator {

    internal val adjectives = listOf(
        "Amber", "Autumn", "Birch", "Brave", "Breezy", "Bright", "Calm", "Cedar", "Cheery", "Clever",
        "Cloudy", "Coastal", "Copper", "Cozy", "Curious", "Daring", "Dawn", "Dusky", "Eager", "Early",
        "Fern", "Forest", "Frosty", "Gentle", "Golden", "Happy", "Hazel", "Humble", "Jolly", "Juniper",
        "Keen", "Kind", "Lively", "Lucky", "Lunar", "Maple", "Meadow", "Mellow", "Merry", "Misty",
        "Mossy", "Nimble", "Northern", "Patient", "Pebble", "Pine", "Plucky", "Quiet", "Rainy", "River",
        "Roaming", "Rustic", "Sage", "Silver", "Snowy", "Starry", "Sunny", "Swift", "Valley", "Willow"
    )

    /**
     * Picks a mascot and a name that ends with its species.
     *
     * @param current the identity on screen; the next one always has a different mascot, so
     *  asking again visibly changes it. Null for the first.
     * @param random where the choice comes from; replaceable in tests.
     * @return e.g. the fox, "Mossy Fox".
     */
    fun next(current: GeneratedIdentity? = null, random: Random = Random.Default): GeneratedIdentity {
        val mascot = Mascot.entries.filter { it != current?.mascot }.random(random)
        return GeneratedIdentity("${adjectives.random(random)} ${mascot.species}", mascot)
    }
}

/**
 * What a new camper starts with.
 *
 * @property name the made-up name.
 * @property mascot the profile photo.
 */
data class GeneratedIdentity(val name: String, val mascot: Mascot)
