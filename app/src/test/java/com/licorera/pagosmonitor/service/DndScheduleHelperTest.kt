package com.licorera.pagosmonitor.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DndScheduleHelperTest {

    private val zone = ZoneId.of("America/Bogota")

    private fun tsAtHour(hour: Int): Long {
        return ZonedDateTime.of(2026, 12, 22, hour, 30, 0, 0, zone).toInstant().toEpochMilli()
    }

    @Test
    fun `daytime DND window silences inside range and allows outside`() {
        assertTrue(DndScheduleHelper.isWithinDnd(tsAtHour(10), isDndEnabled = true, startHour = 6, endHour = 15, zoneId = zone))
        assertFalse(DndScheduleHelper.isWithinDnd(tsAtHour(20), isDndEnabled = true, startHour = 6, endHour = 15, zoneId = zone))
    }

    @Test
    fun `overnight DND window crosses midnight properly`() {
        assertTrue(DndScheduleHelper.isWithinDnd(tsAtHour(23), isDndEnabled = true, startHour = 23, endHour = 7, zoneId = zone))
        assertTrue(DndScheduleHelper.isWithinDnd(tsAtHour(3), isDndEnabled = true, startHour = 23, endHour = 7, zoneId = zone))
        assertFalse(DndScheduleHelper.isWithinDnd(tsAtHour(14), isDndEnabled = true, startHour = 23, endHour = 7, zoneId = zone))
    }

    @Test
    fun `disabled DND never blocks announcements`() {
        assertFalse(DndScheduleHelper.isWithinDnd(tsAtHour(10), isDndEnabled = false, startHour = 6, endHour = 15, zoneId = zone))
    }
}
