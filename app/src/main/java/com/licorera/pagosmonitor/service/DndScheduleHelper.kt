package com.licorera.pagosmonitor.service

import java.time.Instant
import java.time.ZoneId

object DndScheduleHelper {

    /**
     * Determina si un instante cae dentro del horario de No Molestar [startHour, endHour).
     * Soporta rangos en el mismo día (ej. 6:00 a 15:00) y rangos que cruzan medianoche (ej. 23:00 a 7:00).
     */
    fun isWithinDnd(
        timestampMillis: Long,
        isDndEnabled: Boolean,
        startHour: Int,
        endHour: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!isDndEnabled) return false
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        if (s == e) return true // 24h activo si inicio y fin son iguales

        val hour = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).hour
        return if (s < e) {
            hour in s until e
        } else {
            hour >= s || hour < e
        }
    }
}
