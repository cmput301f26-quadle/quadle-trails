// Unit tests validating Rolling Lottery enrollment toggle tag logic and constants.
// implements Bonus Rolling Lottery
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
package com.example.trails.ui.waitlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RollingLotteryEnrollmentToggleTest {

    @Test
    fun constants_areCorrect() {
        assertEquals("Rolling Lottery", RollingLotteryConstants.TAG)
        assertEquals("rolling_lottery_card", RollingLotteryConstants.CARD_TAG)
        assertEquals("rolling_lottery_switch", RollingLotteryConstants.SWITCH_TAG)
        assertEquals("rolling_lottery_badge", RollingLotteryConstants.BADGE_TAG)
    }

    @Test
    fun enrollmentCheck_detectsTagCorrectly() {
        val initialTags = listOf("Lakeside", "Fire pit")
        val isEnrolledBefore = initialTags.any { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
        assertFalse(isEnrolledBefore)

        val tagsWithRolling = initialTags + RollingLotteryConstants.TAG
        val isEnrolledAfter = tagsWithRolling.any { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
        assertTrue(isEnrolledAfter)
    }

    @Test
    fun enrollmentToggle_addsAndRemovesTag() {
        val baseTags = listOf("Lakeside", "Showers")

        // Turn ON: add tag
        val turnedOn = if (!baseTags.contains(RollingLotteryConstants.TAG)) {
            baseTags + RollingLotteryConstants.TAG
        } else baseTags
        assertEquals(listOf("Lakeside", "Showers", "Rolling Lottery"), turnedOn)

        // Turn OFF: remove tag
        val turnedOff = turnedOn.filterNot { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
        assertEquals(baseTags, turnedOff)
    }

    @Test
    fun enrollmentToggle_handlesCaseInsensitiveExistingTag() {
        val tagsWithLowercase = listOf("Lakeside", "rolling lottery")
        val isEnrolled = tagsWithLowercase.any { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
        assertTrue(isEnrolled)

        val removed = tagsWithLowercase.filterNot { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
        assertEquals(listOf("Lakeside"), removed)
    }
}
