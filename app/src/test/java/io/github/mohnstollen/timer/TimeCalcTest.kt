package io.github.mohnstollen.timer

import io.github.mohnstollen.timer.logic.TimeCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TimeCalcTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    @Test
    fun untilLaterToday() {
        // U1: jetzt 8:42, Ziel 9:00 → 18 min
        val now = ZonedDateTime.of(2026, 12, 4, 8, 42, 0, 0, berlin)
        val r = TimeCalc.until(now, 9, 0)
        assertFalse(r.tomorrow)
        assertEquals(18 * 60_000L, r.remainingMs)
        assertEquals("18 min", TimeCalc.roughDuration(r.remainingMs))
    }

    @Test
    fun untilInPastMeansTomorrow() {
        // U3: jetzt 9:05, Ziel 9:00 → morgen, 23 h 55 min
        val now = ZonedDateTime.of(2026, 12, 4, 9, 5, 0, 0, berlin)
        val r = TimeCalc.until(now, 9, 0)
        assertTrue(r.tomorrow)
        assertEquals((23 * 60 + 55) * 60_000L, r.remainingMs)
    }

    @Test
    fun untilSameMinuteMeansTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 4, 9, 0, 30, 0, berlin)
        assertTrue(TimeCalc.until(now, 9, 0).tomorrow)
    }

    @Test
    fun untilAcrossDstChange() {
        // Umstellung auf Sommerzeit am 29.03.2026: Nacht hat nur 23 h
        val now = ZonedDateTime.of(2026, 3, 28, 23, 0, 0, 0, berlin)
        val r = TimeCalc.until(now, 7, 0)
        assertTrue(r.tomorrow)
        assertEquals(7 * 3_600_000L, r.remainingMs) // 23→7 Uhr sind wegen der Umstellung nur 7 h
    }

    @Test
    fun clockFormat() {
        assertEquals("03:00", TimeCalc.clock(180_000))
        assertEquals("00:01", TimeCalc.clock(1))
        assertEquals("1:05:00", TimeCalc.clock(65 * 60_000L))
        assertEquals("00:00", TimeCalc.clock(-5))
    }

    @Test
    fun minutesLabel() {
        assertEquals("3 min", TimeCalc.minutesLabel(3))
        assertEquals("1 h", TimeCalc.minutesLabel(60))
        assertEquals("1 h 30 min", TimeCalc.minutesLabel(90))
        assertEquals("2 h 05 min", TimeCalc.roughDuration(125 * 60_000L))
    }
}
