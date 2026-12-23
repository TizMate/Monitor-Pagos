package com.licorera.pagosmonitor.analytics

import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.data.ShiftEventEntity
import com.licorera.pagosmonitor.parser.PaymentChannel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

enum class ChartRange(val label: String) {
    SHIFT_HOURS("Jornada"),
    DAYS_7("7 Jornadas"),
    DAYS_30("30 Jornadas")
}

data class ChartBarData(
    val label: String,
    val fullLabel: String,
    val totalAmount: Long,
    val count: Int,
    val eventName: String? = null
)

data class ChannelBreakdown(
    val channel: PaymentChannel,
    val totalAmount: Long,
    val count: Int,
    val percentage: Float
)

data class ShiftComparison(
    val currentTotal: Long,
    val currentCount: Int,
    val previousTotal: Long,
    val previousCount: Int,
    val deltaAmount: Long,
    val deltaPercent: Int?,
    val hasPreviousData: Boolean
)

data class PeakHourStat(
    val hour: Int,
    val label: String,
    val rangeLabel: String,
    val averageAmount: Long,
    val totalAmount: Long,
    val totalCount: Int
)

data class EventRankingItem(
    val eventName: String,
    val businessDatesCount: Int,
    val totalAmount: Long,
    val paymentCount: Int,
    val averageTicket: Long
)

data class TopSenderItem(
    val senderName: String,
    val transferCount: Int,
    val totalAmount: Long
)

data class FinanceStats(
    val total24h: Long = 0L,
    val count24h: Int = 0,
    val average24h: Long = 0L,
    val max24h: Long = 0L,
    val totalAllTime: Long = 0L,
    val countAllTime: Int = 0,
    val currentShiftDateIso: String = "",
    val currentShiftLabel: String = "",
    val currentShiftEventName: String? = null,
    val shiftComparison: ShiftComparison = ShiftComparison(0, 0, 0, 0, 0, null, false),
    val chartBars: List<ChartBarData> = emptyList(),
    val peakHours: List<PeakHourStat> = emptyList(),
    val activeShiftsCountForPeak: Int = 0,
    val channelBreakdown: List<ChannelBreakdown> = emptyList(),
    val eventRanking: List<EventRankingItem> = emptyList(),
    val topSendersMonth: List<TopSenderItem> = emptyList()
)

object FinanceAnalytics {

    fun compute(
        payments: List<PaymentEntity>,
        shiftEvents: List<ShiftEventEntity>,
        shiftConfig: ShiftConfig,
        chartRange: ChartRange,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): FinanceStats {
        val activePayments = payments.filter { !it.isDeleted }
        val last24h = activePayments.filter { it.timestampMillis >= nowMillis - 86_400_000L }
        val total24h = last24h.sumOf { it.amount }
        val count24h = last24h.size
        val average24h = if (count24h > 0) total24h / count24h else 0L
        val max24h = last24h.maxOfOrNull { it.amount } ?: 0L

        val paymentsByShift: Map<LocalDate, List<PaymentEntity>> = activePayments.groupBy {
            BusinessShiftHelper.resolveBusinessDate(it.timestampMillis, shiftConfig, zoneId)
        }
        val eventsByDate: Map<String, String> = shiftEvents.associate { it.businessDate to it.eventName }

        val currentShiftDate = BusinessShiftHelper.resolveBusinessDate(nowMillis, shiftConfig, zoneId)
        val currentShiftIso = BusinessShiftHelper.formatIso(currentShiftDate)
        val currentShiftPayments = paymentsByShift[currentShiftDate].orEmpty()

        val previousWeekShiftDate = currentShiftDate.minusDays(7)
        val previousWeekPayments = paymentsByShift[previousWeekShiftDate].orEmpty()
        val shiftComparison = buildComparison(currentShiftPayments, previousWeekPayments)

        val chartBars = buildChartBars(
            paymentsByShift = paymentsByShift,
            eventsByDate = eventsByDate,
            currentShiftDate = currentShiftDate,
            shiftConfig = shiftConfig,
            range = chartRange,
            zoneId = zoneId
        )

        val (peakHours, activeShiftsCount) = buildPeakHours(paymentsByShift, shiftConfig, zoneId)

        val breakdownSource = if (last24h.isNotEmpty()) last24h else activePayments
        val breakdownTotal = breakdownSource.sumOf { it.amount }.coerceAtLeast(1L)
        val channelBreakdown = breakdownSource
            .groupBy { PaymentChannel.fromName(it.channel) }
            .map { (ch, items) ->
                val sum = items.sumOf { it.amount }
                ChannelBreakdown(
                    channel = ch,
                    totalAmount = sum,
                    count = items.size,
                    percentage = sum.toFloat() / breakdownTotal.toFloat()
                )
            }
            .sortedByDescending { it.totalAmount }

        val eventRanking = buildEventRanking(paymentsByShift, shiftEvents)
        val topSendersMonth = buildTopSendersMonth(activePayments, nowMillis, zoneId)

        return FinanceStats(
            total24h = total24h,
            count24h = count24h,
            average24h = average24h,
            max24h = max24h,
            totalAllTime = activePayments.sumOf { it.amount },
            countAllTime = activePayments.size,
            currentShiftDateIso = currentShiftIso,
            currentShiftLabel = BusinessShiftHelper.formatFull(currentShiftDate),
            currentShiftEventName = eventsByDate[currentShiftIso],
            shiftComparison = shiftComparison,
            chartBars = chartBars,
            peakHours = peakHours,
            activeShiftsCountForPeak = activeShiftsCount,
            channelBreakdown = channelBreakdown,
            eventRanking = eventRanking,
            topSendersMonth = topSendersMonth
        )
    }

    private fun buildComparison(
        current: List<PaymentEntity>,
        previous: List<PaymentEntity>
    ): ShiftComparison {
        val curTotal = current.sumOf { it.amount }
        val prevTotal = previous.sumOf { it.amount }
        val hasPrev = previous.isNotEmpty()
        val deltaAmount = curTotal - prevTotal
        val deltaPercent = if (hasPrev && prevTotal > 0L) {
            ((deltaAmount.toDouble() / prevTotal.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }
        return ShiftComparison(
            currentTotal = curTotal,
            currentCount = current.size,
            previousTotal = prevTotal,
            previousCount = previous.size,
            deltaAmount = deltaAmount,
            deltaPercent = deltaPercent,
            hasPreviousData = hasPrev
        )
    }

    private fun buildChartBars(
        paymentsByShift: Map<LocalDate, List<PaymentEntity>>,
        eventsByDate: Map<String, String>,
        currentShiftDate: LocalDate,
        shiftConfig: ShiftConfig,
        range: ChartRange,
        zoneId: ZoneId
    ): List<ChartBarData> {
        return when (range) {
            ChartRange.SHIFT_HOURS -> {
                val shiftPayments = paymentsByShift[currentShiftDate].orEmpty()
                val byHour = shiftPayments.groupBy {
                    Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).hour
                }
                shiftConfig.orderedShiftHours().map { hour ->
                    val items = byHour[hour].orEmpty()
                    ChartBarData(
                        label = BusinessShiftHelper.formatHourLabel(hour),
                        fullLabel = BusinessShiftHelper.formatHourRange(hour),
                        totalAmount = items.sumOf { it.amount },
                        count = items.size
                    )
                }
            }
            ChartRange.DAYS_7, ChartRange.DAYS_30 -> {
                val daysCount = if (range == ChartRange.DAYS_7) 7 else 30
                ((daysCount - 1) downTo 0).map { offset ->
                    val date = currentShiftDate.minusDays(offset.toLong())
                    val iso = BusinessShiftHelper.formatIso(date)
                    val items = paymentsByShift[date].orEmpty()
                    val eventName = eventsByDate[iso]
                    val shortLabel = if (daysCount == 7) {
                        BusinessShiftHelper.formatShort(date)
                    } else {
                        date.dayOfMonth.toString()
                    }
                    ChartBarData(
                        label = shortLabel,
                        fullLabel = BusinessShiftHelper.formatFull(date),
                        totalAmount = items.sumOf { it.amount },
                        count = items.size,
                        eventName = eventName
                    )
                }
            }
        }
    }

    private fun buildPeakHours(
        paymentsByShift: Map<LocalDate, List<PaymentEntity>>,
        shiftConfig: ShiftConfig,
        zoneId: ZoneId
    ): Pair<List<PeakHourStat>, Int> {
        val activeShiftsCount = paymentsByShift.count { it.value.isNotEmpty() }
        if (activeShiftsCount == 0) {
            return shiftConfig.orderedShiftHours().map { h ->
                PeakHourStat(
                    hour = h,
                    label = BusinessShiftHelper.formatHourLabel(h),
                    rangeLabel = BusinessShiftHelper.formatHourRange(h),
                    averageAmount = 0L,
                    totalAmount = 0L,
                    totalCount = 0
                )
            } to 0
        }

        val allPayments = paymentsByShift.values.flatten()
        val byHour = allPayments.groupBy {
            Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).hour
        }

        val stats = shiftConfig.orderedShiftHours().map { hour ->
            val items = byHour[hour].orEmpty()
            val total = items.sumOf { it.amount }
            PeakHourStat(
                hour = hour,
                label = BusinessShiftHelper.formatHourLabel(hour),
                rangeLabel = BusinessShiftHelper.formatHourRange(hour),
                averageAmount = total / activeShiftsCount,
                totalAmount = total,
                totalCount = items.size
            )
        }
        return stats to activeShiftsCount
    }

    private fun buildEventRanking(
        paymentsByShift: Map<LocalDate, List<PaymentEntity>>,
        shiftEvents: List<ShiftEventEntity>
    ): List<EventRankingItem> {
        if (shiftEvents.isEmpty()) return emptyList()

        // Agrupa por nombre de evento normalizado (por si el mismo nombre se usa en varias fechas)
        return shiftEvents
            .groupBy { it.eventName.trim() }
            .filter { it.key.isNotBlank() }
            .map { (eventName, eventsForName) ->
                val matchingPayments = eventsForName.flatMap { ev ->
                    val parsedDate = runCatching {
                        LocalDate.parse(ev.businessDate, BusinessShiftHelper.ISO_DATE_FMT)
                    }.getOrNull()
                    if (parsedDate != null) paymentsByShift[parsedDate].orEmpty() else emptyList()
                }
                val total = matchingPayments.sumOf { it.amount }
                val count = matchingPayments.size
                EventRankingItem(
                    eventName = eventName,
                    businessDatesCount = eventsForName.size,
                    totalAmount = total,
                    paymentCount = count,
                    averageTicket = if (count > 0) total / count else 0L
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    private fun buildTopSendersMonth(
        payments: List<PaymentEntity>,
        nowMillis: Long,
        zoneId: ZoneId
    ): List<TopSenderItem> {
        val currentMonth = YearMonth.from(Instant.ofEpochMilli(nowMillis).atZone(zoneId))
        return payments
            .filter { p ->
                val ym = YearMonth.from(Instant.ofEpochMilli(p.timestampMillis).atZone(zoneId))
                ym == currentMonth
            }
            .mapNotNull { p ->
                val normalizedKey = p.sender.trim().replace(Regex("\\s+"), " ")
                if (normalizedKey.isBlank() || normalizedKey.equals("Sin nombre", ignoreCase = true)) {
                    null
                } else {
                    normalizedKey.uppercase() to (normalizedKey to p.amount)
                }
            }
            .groupBy({ it.first }, { it.second })
            .map { (_, entries) ->
                val displayName = entries.first().first
                val total = entries.sumOf { it.second }
                TopSenderItem(
                    senderName = displayName,
                    transferCount = entries.size,
                    totalAmount = total
                )
            }
            .sortedWith(compareByDescending<TopSenderItem> { it.totalAmount }.thenByDescending { it.transferCount })
            .take(10)
    }
}
