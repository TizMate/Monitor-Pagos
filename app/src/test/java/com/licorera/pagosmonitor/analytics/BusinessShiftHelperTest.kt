package com.licorera.pagosmonitor.analytics

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BusinessShiftHelperTest {

    private val bogotaZone = ZoneId.of("America/Bogota")
    private val nightConfig = ShiftConfig(startHour = 16, endHour = 5)

    @Test
    fun `payment at 2_30 AM belongs to previous business date`() {
        val ts = ZonedDateTime.of(2026, 12, 10, 2, 30, 0, 0, bogotaZone).toInstant().toEpochMilli()
        val businessDate = BusinessShiftHelper.resolveBusinessDate(ts, nightConfig, bogotaZone)
        assertEquals(LocalDate.of(2026, 12, 9), businessDate)
    }

    @Test
    fun `payment at 6_00 PM belongs to same business date`() {
        val ts = ZonedDateTime.of(2026, 12, 9, 18, 0, 0, 0, bogotaZone).toInstant().toEpochMilli()
        val businessDate = BusinessShiftHelper.resolveBusinessDate(ts, nightConfig, bogotaZone)
        assertEquals(LocalDate.of(2026, 12, 9), businessDate)
    }

    @Test
    fun `ordered shift hours cross midnight properly`() {
        val hours = nightConfig.orderedShiftHours()
        assertEquals(listOf(16, 17, 18, 19, 20, 21, 22, 23, 0, 1, 2, 3, 4), hours)
    }
}
