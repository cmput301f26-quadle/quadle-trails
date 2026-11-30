// Unit tests for when the crew's advice shows.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the guide tests.
package com.example.trails.ui.mascot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotGuideTest {

    private class MemoryStore : TipStore {
        val seen = mutableSetOf<MascotTip>()
        override var enabled = true
        override var lessAnimation = false
        override fun isSeen(tip: MascotTip) = tip in seen
        override fun markSeen(tip: MascotTip) { seen += tip }
        override fun reset() = seen.clear()
    }

    private val store = MemoryStore()
    private var now = 0L
    private val guide = MascotGuide(store) { now }

    @Test
    fun dismissedTip_neverShowsAgain() {
        guide.request(MascotTip.BROWSE)
        assertEquals(MascotTip.BROWSE, guide.current)
        guide.dismiss()
        guide.withdraw(MascotTip.BROWSE)
        guide.request(MascotTip.BROWSE)
        assertNull(guide.current)
    }

    @Test
    fun oneAtATime_andNoSecondTipAfterClosingTheFirst() {
        guide.request(MascotTip.WON)
        guide.request(MascotTip.MY_LOTTERIES)
        assertEquals(MascotTip.WON, guide.current)
        guide.dismiss()
        assertNull(guide.current)
    }

    // The next screen asks before the last one has finished leaving.
    @Test
    fun nextScreensTip_showsOnceTheLastScreenLeaves() {
        guide.request(MascotTip.BROWSE)
        guide.request(MascotTip.CAMPSITE_LOTTERY)
        guide.withdraw(MascotTip.BROWSE)
        assertEquals(MascotTip.CAMPSITE_LOTTERY, guide.current)
    }

    @Test
    fun leavingQuickly_keepsTheTipForNextTime_butReadingItCounts() {
        guide.request(MascotTip.BROWSE)
        now += TIP_SEEN_AFTER_MS - 1
        guide.withdraw(MascotTip.BROWSE)
        assertFalse(MascotTip.BROWSE in store.seen)

        guide.request(MascotTip.BROWSE)
        now += TIP_SEEN_AFTER_MS
        guide.withdraw(MascotTip.BROWSE)
        assertTrue(MascotTip.BROWSE in store.seen)
    }

    @Test
    fun campsiteAdvice_returnsOnTheNextVisit_butStaysClosedOnThisOne() {
        guide.request(MascotTip.CAMPSITE_LOTTERY)
        guide.dismiss()
        assertNull(guide.current)
        guide.withdraw(MascotTip.CAMPSITE_LOTTERY)
        guide.request(MascotTip.CAMPSITE_LOTTERY)
        assertEquals(MascotTip.CAMPSITE_LOTTERY, guide.current)
    }

    // A campsite's preview and its page share a tip; the page asks before the preview leaves.
    @Test
    fun sharedTip_survivesMovingBetweenTheScreensThatAskForIt() {
        guide.request(MascotTip.CAMPSITE_LOTTERY)
        guide.request(MascotTip.CAMPSITE_LOTTERY)
        guide.withdraw(MascotTip.CAMPSITE_LOTTERY)
        assertEquals(MascotTip.CAMPSITE_LOTTERY, guide.current)
        guide.withdraw(MascotTip.CAMPSITE_LOTTERY)
        assertNull(guide.current)
    }

    @Test
    fun campsitePreviewAndPage_showOnePopup_thatStaysClosed() {
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY) // preview
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY) // page
        assertEquals(MascotTip.CAMPSITE_LOTTERY, guide.current)
        guide.dismiss()
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY)
        assertNull(guide.current)
    }

    @Test
    fun campsiteAdvice_returnsAfterTheList_andForAnotherCampsite() {
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY)
        guide.dismiss()
        guide.endCampsiteVisit()
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY)
        assertEquals(MascotTip.CAMPSITE_LOTTERY, guide.current)
        guide.adviseCampsite("c2", MascotTip.CAMPSITE_CLOSED)
        assertEquals(MascotTip.CAMPSITE_CLOSED, guide.current)
    }

    @Test
    fun campsiteAdvice_hidesOnOtherScreens_andDoesNotRepeatOnTheWayBack() {
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY)
        guide.hideCampsiteAdvice()
        assertNull(guide.current)
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_JOINED)
        assertNull(guide.current)
    }

    @Test
    fun campsiteAdvice_changesInPlaceWhenBetterInformationArrives() {
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_NO_LOTTERY)
        guide.adviseCampsite("c1", MascotTip.CAMPSITE_LOTTERY)
        assertEquals(MascotTip.CAMPSITE_LOTTERY, guide.current)
    }

    @Test
    fun announcement_showsEveryTime_andGivesWayToAWaitingTip() {
        guide.announce(MascotTip.NOW_OWNER)
        guide.request(MascotTip.HOSTING)
        assertEquals(MascotTip.NOW_OWNER, guide.current)
        guide.endAnnouncement()
        assertEquals(MascotTip.HOSTING, guide.current)
        assertFalse(MascotTip.NOW_OWNER in store.seen)
    }

    @Test
    fun turnedOff_showsNothing_andHidesTheCurrentTip() {
        guide.request(MascotTip.BROWSE)
        guide.enabled = false
        assertNull(guide.current)
        guide.announce(MascotTip.NOW_OWNER)
        guide.request(MascotTip.WON)
        assertNull(guide.current)
        assertFalse(store.enabled)
    }

    @Test
    fun reset_letsTipsShowAgain() {
        guide.request(MascotTip.BROWSE)
        guide.dismiss()
        guide.reset()
        guide.request(MascotTip.BROWSE)
        assertEquals(MascotTip.BROWSE, guide.current)
    }
}
