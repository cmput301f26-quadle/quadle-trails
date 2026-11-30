// bugs were fixed by chitkarsh rathi
// OWNER: Kasey (kcstarlight7)
// PURPOSE: For testing logic related tasks within ReservationList.kt
// OUTSTANDING ISSUES: None known.

package com.example.trails.ui.reservation

import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.example.trails.ui.campsite.dayKey
import com.example.trails.ui.campsite.dayKeyToTimestamp
import com.google.firebase.Timestamp
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.Test
import java.util.TimeZone

class ReservationListLogicsTest {

    // bug fixed by chitkarsh rathi: pass explicit offset used when generating hardcoded test epochs so tests are timezone-independent
    private val fixedTestZone = TimeZone.getTimeZone("GMT-6")

    @Test
    fun checkCSVTimeStampConvert() {
        //1795132800 -> 2026/11/19
        assertEquals("2026/11/19", ReservationList().csvTimestamp(Timestamp(1795132800, 0), fixedTestZone))
    }

    @Test
    fun checkTimestampToString_CrossYear() {
        assertEquals("Dec 30, 2026 - Jan 02, 2027", ReservationList().
        timestampToString(Timestamp(1798610400, 0), Timestamp(1798869600, 0), fixedTestZone))
    }

    @Test
    fun checkTimestampToString_NoCross() {
        assertEquals("Jul 11 - 14, 2026", ReservationList().
        timestampToString(Timestamp(1783749600, 0), Timestamp(1784008800, 0), fixedTestZone))
    }

    @Test
    fun checkTimestampToString_CrossMonth() {
        assertEquals("Jul 30 - Aug 02, 2026", ReservationList().
        timestampToString(Timestamp(1785391200, 0), Timestamp(1785650400, 0), fixedTestZone))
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

    // bug fixed by chitkarsh rathi: verify reservation dates saved at device-local midnight format consistently on utc devices
    @Test
    fun timestampFormatting_matchesDeviceLocalMidnightOnUtc() {
        val previous = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val start = dayKeyToTimestamp(dayKey(2026, 7, 11))
            val end = dayKeyToTimestamp(dayKey(2026, 7, 14))
            val list = ReservationList()
            assertEquals("Jul 11 - 14, 2026", list.timestampToString(start, end))
            assertEquals("2026/07/11", list.csvTimestamp(start))
        } finally {
            TimeZone.setDefault(previous)
        }
    }

    // bug fixed by chitkarsh rathi: verify winter dates saved at device-local midnight format consistently in edmonton timezone
    @Test
    fun timestampFormatting_matchesDeviceLocalMidnightOnEdmontonWinter() {
        val previous = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
            val start = dayKeyToTimestamp(dayKey(2026, 12, 30))
            val end = dayKeyToTimestamp(dayKey(2027, 1, 2))
            val list = ReservationList()
            assertEquals("Dec 30, 2026 - Jan 02, 2027", list.timestampToString(start, end))
            assertEquals("2026/12/30", list.csvTimestamp(start))
        } finally {
            TimeZone.setDefault(previous)
        }
    }
}
