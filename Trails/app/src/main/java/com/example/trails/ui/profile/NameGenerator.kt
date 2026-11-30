// Makes up the friendly name a new camper starts with, e.g. "Mossy Otter" (US 01.09.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the name generator and its word lists.
package com.example.trails.ui.profile

import kotlin.random.Random

/**
 * Builds names from an adjective and an animal. Names are not unique; the device id is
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

    internal val animals = listOf(
        "Badger", "Beaver", "Bison", "Bluebird", "Bobcat", "Caribou", "Chickadee", "Chipmunk", "Cougar", "Coyote",
        "Crane", "Deer", "Dipper", "Dragonfly", "Duck", "Eagle", "Elk", "Ermine", "Falcon", "Finch",
        "Firefly", "Fox", "Goose", "Grouse", "Hare", "Hawk", "Heron", "Jay", "Kestrel", "Kingfisher",
        "Lark", "Loon", "Lynx", "Magpie", "Marmot", "Marten", "Mink", "Moose", "Moth", "Muskrat",
        "Nuthatch", "Osprey", "Otter", "Owl", "Pika", "Plover", "Porcupine", "Puffin", "Rabbit", "Raven",
        "Robin", "Salmon", "Sparrow", "Squirrel", "Swallow", "Swan", "Trout", "Warbler", "Wolf", "Wren"
    )

    /**
     * Picks a name.
     *
     * @param current the name to avoid, so asking again always changes it; null for the first.
     * @param random where the choice comes from; replaceable in tests.
     * @return two words, e.g. "Mossy Otter".
     */
    fun next(current: String? = null, random: Random = Random.Default): String {
        var name: String
        do {
            name = "${adjectives.random(random)} ${animals.random(random)}"
        } while (name == current)
        return name
    }
}
