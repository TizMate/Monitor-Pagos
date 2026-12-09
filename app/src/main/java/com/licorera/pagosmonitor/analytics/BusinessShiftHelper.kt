package com.licorera.pagosmonitor.analytics

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ShiftConfig(
    val startHour: Int = 16,
    val endHour: Int = 5
) {
    val crossesMidnight: Boolean get() = startHour > endHour

    fun orderedShiftHours(): List<Int> {
        return if (crossesMidnight) {
            (startHour..23).toList() + (0 until endHour).toList()
        } else if (startHour < endHour) {
            (startHour..endHour).toList()
        } else {
            (0..23).toList()
        }
    }
}

object BusinessShiftHelper {

    val ISO_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val DISPLAY_SHORT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", Locale.US)
    private val DISPLAY_FULL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE dd MMM", Locale("es", "CO"))

    /**
     * Asigna un timestamp a su fecha comercial (businessDate) respetando jornadas nocturnas.
     * Si la jornada cruza medianoche (ej. 16:00 a 05:00), cualquier pago entre 00:00 y 04:59
     * pertenece a la jornada que inició el día anterior.
     */
    fun resolveBusinessDate(
        timestampMillis: Long,
        config: ShiftConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalDate {
        val zdt = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
        val localDate = zdt.toLocalDate()
        val hour = zdt.hour

        return if (config.crossesMidnight && hour < config.endHour) {
            localDate.minusDays(1)
        } else {
            localDate
        }
    }

    fun formatIso(date: LocalDate): String = date.format(ISO_DATE_FMT)

    fun formatShort(date: LocalDate): String = date.format(DISPLAY_SHORT_FMT)

    fun formatFull(date: LocalDate): String = date.format(DISPLAY_FULL_FMT)

    fun formatHourLabel(hour: Int): String {
        return when {
            hour == 0 -> "12a"
            hour < 12 -> "${hour}a"
            hour == 12 -> "12p"
            else -> "${hour - 12}p"
        }
    }

    fun formatHourRange(hour: Int): String {
        val next = (hour + 1) % 24
        return "${formatHourLabel(hour)} - ${formatHourLabel(next)}"
    }
}
