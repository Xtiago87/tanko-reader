package dev.tiago.tankoreader.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LastScanLabelTest {

    private val zone = ZoneId.of("America/Fortaleza")
    private val now = ZonedDateTime.of(2026, 12, 14, 21, 41, 0, 0, zone).toInstant()

    private fun at(day: Int, hour: Int, minute: Int) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `no scan yet`() {
        assertEquals(LastScanLabel.Never, LastScanLabel.from(null, now, zone))
    }

    @Test
    fun `scan today shows only the time`() {
        assertEquals(LastScanLabel.Today("21:38"), LastScanLabel.from(at(14, 21, 38), now, zone))
    }

    @Test
    fun `scan yesterday`() {
        assertEquals(LastScanLabel.Yesterday("08:05"), LastScanLabel.from(at(13, 8, 5), now, zone))
    }

    @Test
    fun `older scan shows the date`() {
        assertEquals(LastScanLabel.OnDate("01/12/2026", "23:59"), LastScanLabel.from(at(1, 23, 59), now, zone))
    }
}
