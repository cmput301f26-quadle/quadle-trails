// OWNER: Kasey (kcstarlight7)
// PURPOSE: For testing logic related tasks within ReservationList.kt
// OUTSTANDING ISSUES: None known.

package com.example.trails.ui.reservation

import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.google.firebase.Timestamp
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

class ReservationListLogicsTest {

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Chicago"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(null)
    }

    @Test
    fun checkCSVTimeStampConvert() {
        //1795132800 -> 2026/11/19
        assertEquals("2026/11/19", ReservationList().csvTimestamp(Timestamp(1795132800, 0)))
    }

    @Test
    fun checkTimestampToString_CrossYear() {
        assertEquals("Dec 30, 2026 - Jan 02, 2027", ReservationList().
        timestampToString(Timestamp(1798610400, 0), Timestamp(1798869600, 0)))
    }

    @Test
    fun checkTimestampToString_NoCross() {
        assertEquals("Jul 11 - 14, 2026", ReservationList().
        timestampToString(Timestamp(1783749600, 0), Timestamp(1784008800, 0)))
    }

    @Test
    fun checkTimestampToString_CrossMonth() {
        assertEquals("Jul 30 - Aug 02, 2026", ReservationList().
        timestampToString(Timestamp(1785391200, 0), Timestamp(1785650400, 0)))
    }

    // Nov 29 2026, and stays ending before / after it.
    private val now = Timestamp(1796000000, 0)
    private fun stay(status: ReservationStatus, endSeconds: Long) =
        Reservation(id = "r", status = status, startDate = Timestamp(endSeconds - 86400, 0), endDate = Timestamp(endSeconds, 0))

    @Test
    fun activeTab_onlyUpcomingActiveStays() {
        assertTrue(isActiveReservation(stay(ReservationStatus.ACTIVE, 1797000000), now))
        assertFalse(isActiveReservation(stay(ReservationStatus.ACTIVE, 1795000000), now))
        // cancelled or rejected stays go to Past even if their dates haven't come yet
        assertFalse(isActiveReservation(stay(ReservationStatus.CANCELLED, 1797000000), now))
        assertFalse(isActiveReservation(stay(ReservationStatus.REJECTED, 1797000000), now))
    }

    @Test
    fun badge_showsStatus() {
        assertEquals("Confirmed", reservationBadge(stay(ReservationStatus.ACTIVE, 1797000000), now))
        assertEquals("Completed", reservationBadge(stay(ReservationStatus.ACTIVE, 1795000000), now))
        assertEquals("Cancelled", reservationBadge(stay(ReservationStatus.CANCELLED, 1797000000), now))
        assertEquals("Rejected", reservationBadge(stay(ReservationStatus.REJECTED, 1797000000), now))
    }
}
