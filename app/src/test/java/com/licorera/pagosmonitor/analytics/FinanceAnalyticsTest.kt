package com.licorera.pagosmonitor.analytics

import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.data.ShiftEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FinanceAnalyticsTest {

    private val zone = ZoneId.of("America/Bogota")
    private val config = ShiftConfig(startHour = 16, endHour = 5)

    private fun payment(
        id: Long,
        amount: Long,
        sender: String,
        channel: String,
        year: Int,
        month: Int,
        day: Int,
        hour: Int
    ): PaymentEntity {
        val ts = ZonedDateTime.of(year, month, day, hour, 15, 0, 0, zone).toInstant().toEpochMilli()
        return PaymentEntity(
            id = id,
            amount = amount,
            sender = sender,
            channel = channel,
            rawTitle = "",
            rawText = "",
            packageName = "com.nequi.MobileApp",
            timestampMillis = ts,
            dedupHash = "h$id"
        )
    }

    @Test
    fun `weekly comparison computes exact delta and percentage across night shifts`() {
        val now = ZonedDateTime.of(2026, 12, 9, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val payments = listOf(
            // Jornada actual (2026-12-09): 150.000
            payment(1, 100_000, "Ana", "NEQUI", 2026, 12, 9, 20),
            payment(2, 50_000, "Luis", "BANCOLOMBIA", 2026, 12, 10, 1), // madrugada -> jornada 09
            // Jornada hace 7 días (2026-12-02): 100.000
            payment(3, 100_000, "Ana", "NEQUI", 2026, 12, 2, 21)
        )

        val stats = FinanceAnalytics.compute(
            payments = payments,
            shiftEvents = emptyList(),
            shiftConfig = config,
            chartRange = ChartRange.DAYS_7,
            nowMillis = now,
            zoneId = zone
        )

        assertTrue(stats.shiftComparison.hasPreviousData)
        assertEquals(150_000L, stats.shiftComparison.currentTotal)
        assertEquals(100_000L, stats.shiftComparison.previousTotal)
        assertEquals(50_000L, stats.shiftComparison.deltaAmount)
        assertEquals(50, stats.shiftComparison.deltaPercent)
    }

    @Test
    fun `weekly comparison marks hasPreviousData false when no prior week payments exist`() {
        val now = ZonedDateTime.of(2026, 12, 9, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val payments = listOf(payment(1, 45_000, "Carlos", "NEQUI", 2026, 12, 9, 20))

        val stats = FinanceAnalytics.compute(
            payments = payments,
            shiftEvents = emptyList(),
            shiftConfig = config,
            chartRange = ChartRange.DAYS_7,
            nowMillis = now,
            zoneId = zone
        )

        assertFalse(stats.shiftComparison.hasPreviousData)
        assertEquals(null, stats.shiftComparison.deltaPercent)
    }

    @Test
    fun `top senders excludes Sin nombre and keeps distinct names separate`() {
        val now = ZonedDateTime.of(2026, 12, 9, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val payments = listOf(
            payment(1, 30_000, "Sin nombre", "NEQUI", 2026, 12, 9, 19),
            payment(2, 40_000, "Carlos Perez", "NEQUI", 2026, 12, 9, 20),
            payment(3, 20_000, "carlos perez", "NEQUI", 2026, 12, 9, 21),
            payment(4, 50_000, "Carlos A Perez", "NEQUI", 2026, 12, 9, 22)
        )

        val stats = FinanceAnalytics.compute(
            payments = payments,
            shiftEvents = emptyList(),
            shiftConfig = config,
            chartRange = ChartRange.DAYS_7,
            nowMillis = now,
            zoneId = zone
        )

        assertEquals(2, stats.topSendersMonth.size)
        assertEquals("Carlos Perez", stats.topSendersMonth[0].senderName)
        assertEquals(60_000L, stats.topSendersMonth[0].totalAmount)
        assertEquals(2, stats.topSendersMonth[0].transferCount)
        assertEquals("Carlos A Perez", stats.topSendersMonth[1].senderName)
    }

    @Test
    fun `event ranking aggregates payments for tagged shift`() {
        val now = ZonedDateTime.of(2026, 12, 9, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val payments = listOf(
            payment(1, 80_000, "Juan", "NEQUI", 2026, 12, 9, 20),
            payment(2, 40_000, "Maria", "BRE_B", 2026, 12, 10, 2)
        )
        val events = listOf(
            ShiftEventEntity("2026-12-09", "Junior vs. Nacional", now)
        )

        val stats = FinanceAnalytics.compute(
            payments = payments,
            shiftEvents = events,
            shiftConfig = config,
            chartRange = ChartRange.DAYS_7,
            nowMillis = now,
            zoneId = zone
        )

        assertEquals(1, stats.eventRanking.size)
        assertEquals("Junior vs. Nacional", stats.eventRanking[0].eventName)
        assertEquals(120_000L, stats.eventRanking[0].totalAmount)
        assertEquals(2, stats.eventRanking[0].paymentCount)
    }

    @Test
    fun `trash soft-delete excludes record from all stats and restore re-includes it`() {
        val now = ZonedDateTime.of(2026, 12, 9, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val realPayment = payment(1, 50_000, "Cliente Real", "NEQUI", 2026, 12, 9, 20)
        val falseInvoice = payment(2, 1_500_000, "Proveedor", "OTRO", 2026, 12, 9, 21)
            .copy(isDeleted = true, deletedAtMillis = now)

        val statsAfterDelete = FinanceAnalytics.compute(
            payments = listOf(realPayment, falseInvoice),
            shiftEvents = listOf(ShiftEventEntity("2026-12-09", "Partido", now)),
            shiftConfig = config,
            chartRange = ChartRange.DAYS_7,
            nowMillis = now,
            zoneId = zone
        )

        assertEquals(50_000L, statsAfterDelete.total24h)
        assertEquals(1, statsAfterDelete.count24h)
        assertEquals(50_000L, statsAfterDelete.totalAllTime)
        assertEquals(50_000L, statsAfterDelete.eventRanking[0].totalAmount)
        assertEquals(1, statsAfterDelete.topSendersMonth.size)

        // Restaurar registro o editar su monto actualiza métricas de inmediato
        val restoredEdited = falseInvoice.copy(isDeleted = false, deletedAtMillis = null, amount = 70_000L)
        val statsAfterRestore = FinanceAnalytics.compute(
            payments = listOf(realPayment, restoredEdited),
            shiftEvents = listOf(ShiftEventEntity("2026-12-09", "Partido", now)),
            shiftConfig = config,
            chartRange = ChartRange.DAYS_7,
            nowMillis = now,
            zoneId = zone
        )

        assertEquals(120_000L, statsAfterRestore.total24h)
        assertEquals(2, statsAfterRestore.count24h)
        assertEquals(120_000L, statsAfterRestore.totalAllTime)
        assertEquals(120_000L, statsAfterRestore.eventRanking[0].totalAmount)
    }
}
