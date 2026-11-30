// Unit tests for who may join a lottery (US 01.01.06, 03.11.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the join rule tests.
package com.example.trails.ui.waitlist

import com.example.trails.data.device.deviceTag
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.model.hasGeneratedName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinAccessTest {

    private val campsite = Campsite(id = "c", ownerId = "owner")
    private val lottery = Lottery(id = "l", ownerId = "owner", participantOwnerIds = listOf("owner", "partner"))

    @Test
    fun owners_andCoOwners_neverJoinTheirOwn_inAnyMode() {
        Role.entries.forEach { mode ->
            assertEquals(JoinAccess.OWN, joinAccess("owner", mode, campsite, lottery))
            assertEquals(JoinAccess.OWN, joinAccess("partner", mode, campsite, lottery))
        }
    }

    @Test
    fun others_joinAsCampers_andAreAskedToSwitchOtherwise() {
        assertEquals(JoinAccess.ALLOWED, joinAccess("me", Role.ENTRANT, campsite, lottery))
        assertEquals(JoinAccess.NEEDS_CAMPER_MODE, joinAccess("me", Role.OWNER, campsite, lottery))
        assertEquals(JoinAccess.NEEDS_CAMPER_MODE, joinAccess("me", Role.ADMIN, campsite, lottery))
    }

    @Test
    fun nobody_isNotTheOwnerOfAnOwnerlessCampsite() {
        assertFalse(isOwnLottery("", Campsite(), Lottery()))
        assertEquals(JoinAccess.ALLOWED, joinAccess("me", Role.ENTRANT, null, null))
    }

    @Test
    fun generatedName_stopsCountingOnceRenamed() {
        val user = User(name = "Mossy Fox", generatedName = "Mossy Fox")
        assertTrue(user.hasGeneratedName())
        assertFalse(user.copy(name = "Priya Sharma").hasGeneratedName())
        assertFalse(User(name = "Priya Sharma").hasGeneratedName())
    }

    @Test
    fun deviceTag_isTheLastFourLettersOrDigits() {
        assertEquals("7A2F", deviceTag("firebase-uid-7a2f"))
        assertEquals("AB", deviceTag("ab"))
    }

    @Test
    fun bookingContact_needsAllThree() {
        assertTrue(BookingContact("Priya", "p@example.com", "780").isComplete)
        assertFalse(BookingContact("Priya", " ", "780").isComplete)
    }
}
