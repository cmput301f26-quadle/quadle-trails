// Unit tests for the made-up sign up names (US 01.09.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the name generator tests.
package com.example.trails.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NameGeneratorTest {

    @Test
    fun next_isAnAdjectiveThenAnAnimal() {
        val (adjective, animal) = NameGenerator.next(random = Random(1)).split(" ")
        assertTrue(adjective in NameGenerator.adjectives)
        assertTrue(animal in NameGenerator.animals)
    }

    @Test
    fun next_neverRepeatsTheCurrentName() {
        val random = Random(2)
        var name = NameGenerator.next(random = random)
        repeat(5_000) {
            val following = NameGenerator.next(name, random)
            assertNotEquals(name, following)
            name = following
        }
    }

    @Test
    fun words_areUniqueAndSingle() {
        listOf(NameGenerator.adjectives, NameGenerator.animals).forEach { words ->
            assertEquals(words.size, words.toSet().size)
            assertTrue(words.all { word -> word.all(Char::isLetter) })
        }
    }
}
