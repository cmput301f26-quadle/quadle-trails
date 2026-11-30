// OWNER: Kasey (kcstarlight7)
// PURPOSE: For testing logic related tasks within ReservationList.kt
// OUTSTANDING ISSUES: None known.

package com.example.trails.ui.reservation

import com.google.firebase.Timestamp
import junit.framework.TestCase.assertEquals
import org.junit.Test

class ReservationListLogicsTest {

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
}