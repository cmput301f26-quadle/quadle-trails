package com.example.trails.ui.waitlist

import com.example.trails.data.model.Lottery
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

/** Registration period checks for joining a waitlist. Written in assistance with Claude AI by Anthropic. */
class RegistrationWindowTest {

    private fun at(millis: Long) = Timestamp(Date(millis))
    private val lottery = Lottery(id = "l1", registrationStart = at(1_000), registrationEnd = at(2_000))

    @Test
    fun beforeStart_notOpen() {
        assertEquals(RegistrationWindow.NOT_OPEN, registrationWindow(lottery, at(999)))
    }

    @Test
    fun duringPeriod_open() {
        assertEquals(RegistrationWindow.OPEN, registrationWindow(lottery, at(1_000)))
        assertEquals(RegistrationWindow.OPEN, registrationWindow(lottery, at(1_999)))
        assertNull(registrationClosedLabel(lottery, at(1_500)))
    }

    @Test
    fun atOrAfterEnd_closed() {
        assertEquals(RegistrationWindow.CLOSED, registrationWindow(lottery, at(2_000)))
        assertEquals("Registration closed", registrationClosedLabel(lottery, at(3_000)))
    }

    @Test
    fun drawnLottery_closed_evenBeforeEnd() {
        assertEquals(RegistrationWindow.CLOSED, registrationWindow(lottery.copy(drawStatus = "COMPLETED"), at(1_500)))
    }

    @Test
    fun noDates_open() {
        assertEquals(RegistrationWindow.OPEN, registrationWindow(Lottery(id = "l2"), at(5_000)))
        assertEquals(RegistrationWindow.OPEN, registrationWindow(null, at(5_000)))
    }
}
