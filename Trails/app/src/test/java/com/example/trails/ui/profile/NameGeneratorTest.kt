// Unit tests for the made-up sign up names and mascots (US 01.09.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the name generator tests.
package com.example.trails.ui.profile

import com.example.trails.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NameGeneratorTest {

    @Test
    fun next_endsWithTheMascotsSpecies() {
        val random = Random(1)
        repeat(200) {
            val identity = NameGenerator.next(random = random)
            val (adjective, species) = identity.name.split(" ")
            assertTrue(adjective in NameGenerator.adjectives)
            assertEquals(identity.mascot.species, species)
        }
    }

    @Test
    fun next_alwaysChangesTheMascot() {
        val random = Random(2)
        var identity = NameGenerator.next(random = random)
        repeat(1_000) {
            val following = NameGenerator.next(identity, random)
            assertNotEquals(identity.mascot, following.mascot)
            identity = following
        }
    }

    @Test
    fun next_reachesEveryMascot() {
        val random = Random(3)
        assertEquals(Mascot.entries.toSet(), List(500) { NameGenerator.next(random = random).mascot }.toSet())
    }

    @Test
    fun adjectives_areUniqueSingleWords() {
        assertEquals(NameGenerator.adjectives.size, NameGenerator.adjectives.toSet().size)
        assertTrue(NameGenerator.adjectives.all { word -> word.all(Char::isLetter) })
    }

    @Test
    fun mascot_isTheStoredOne() {
        assertEquals(Mascot.GOAT, Mascot.of(User(deviceId = "uid", mascot = "goat")))
    }

    @Test
    fun mascot_ofAnOlderProfile_staysTheSame() {
        val older = User(deviceId = "uid-7a2f")
        assertEquals(Mascot.of(older), Mascot.of(older.copy(name = "Renamed")))
        // Unknown ids and ids whose hash is negative still get one.
        assertNotNull(Mascot.of(older.copy(mascot = "dragon")))
        repeat(1_000) { assertNotNull(Mascot.of(User(deviceId = "device-$it"))) }
    }

    @Test
    fun mascotIds_areUnique() {
        assertEquals(Mascot.entries.size, Mascot.entries.map { it.id }.toSet().size)
    }
}
