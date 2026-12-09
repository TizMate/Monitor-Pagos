package com.licorera.pagosmonitor.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.licorera.pagosmonitor.analytics.BusinessShiftHelper
import com.licorera.pagosmonitor.analytics.ChartBarData
import com.licorera.pagosmonitor.analytics.ChartRange
import com.licorera.pagosmonitor.analytics.FinanceStats
import com.licorera.pagosmonitor.analytics.PeakHourStat
import com.licorera.pagosmonitor.analytics.ShiftConfig
import com.licorera.pagosmonitor.ui.formatCompactCop
import com.licorera.pagosmonitor.ui.formatCop
import com.licorera.pagosmonitor.ui.theme.AccentAmber
import com.licorera.pagosmonitor.ui.theme.AccentBlue
import com.licorera.pagosmonitor.ui.theme.AccentGreen
import com.licorera.pagosmonitor.ui.theme.AccentPurple
import com.licorera.pagosmonitor.ui.theme.AccentRed
import com.licorera.pagosmonitor.ui.theme.ActionGreenBg
import com.licorera.pagosmonitor.ui.theme.BgDark
import com.licorera.pagosmonitor.ui.theme.SurfaceDark
import com.licorera.pagosmonitor.ui.theme.SurfaceElevated
import com.licorera.pagosmonitor.ui.theme.TextPrimary
import com.licorera.pagosmonitor.ui.theme.TextSecondary
import com.licorera.pagosmonitor.ui.theme.channelColor

@Composable
fun FinanceScreen(
    stats: FinanceStats,
    shiftConfig: ShiftConfig,
    selectedRange: ChartRange,
    onRangeChange: (ChartRange) -> Unit,
    onSaveShiftEvent: (businessDateIso: String, eventName: String) -> Unit
) {
    val scrollState = rememberScrollState()
    var showEventDialog by remember { mutableStateOf(false) }

    if (showEventDialog) {
        EventTagDialog(
            shiftLabel = stats.currentShiftLabel,
            initialName = stats.currentShiftEventName.orEmpty(),
            onDismiss = { showEventDialog = false },
            onSave = { name ->
                onSaveShiftEvent(stats.currentShiftDateIso, name)
                showEventDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Finanzas y Analítica",
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        // Jornada actual + Etiqueta de Evento + Comparativa semanal
        ShiftSummaryAndComparisonCard(
            stats = stats,
            shiftConfig = shiftConfig,
            onEditEvent = { showEventDialog = true }
        )

        // Grid de KPIs 2x2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                title = "Últimas 24 horas",
                value = formatCop(stats.total24h),
                subtitle = "${stats.count24h} transferencias",
                modifier = Modifier.weight(1f),
                highlight = true
            )
            KpiCard(
                title = "Promedio por envío",
                value = formatCop(stats.average24h),
                subtitle = "Ticket 24h",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                title = "Envío más alto (24h)",
                value = formatCop(stats.max24h),
                subtitle = "Pico máximo",
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                title = "Histórico acumulado",
                value = formatCop(stats.totalAllTime),
                subtitle = "${stats.countAllTime} pagos totales",
                modifier = Modifier.weight(1f)
            )
        }

        // Gráfica histórica por jornada
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Ingresos por Jornada",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChartRange.entries.forEach { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = { onRangeChange(range) },
                            label = { Text(range.label, fontSize = 13.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ActionGreenBg,
                                selectedLabelColor = Color.White,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                InteractiveBarChart(bars = stats.chartBars)
            }
        }

        // Análisis de Horas Pico
        PeakHoursCard(
            peakHours = stats.peakHours,
            activeShiftsCount = stats.activeShiftsCountForPeak
        )

        // Ranking de Eventos y Partidos
        EventRankingCard(stats = stats)

        // Top Remitentes del Mes
        TopSendersCard(stats = stats)

        // Desglose por Canal (incluyendo "Otros")
        ChannelBreakdownCard(stats = stats)
    }
}

@Composable
private fun ShiftSummaryAndComparisonCard(
    stats: FinanceStats,
    shiftConfig: ShiftConfig,
    onEditEvent: () -> Unit
) {
    val comp = stats.shiftComparison
    val startStr = BusinessShiftHelper.formatHourLabel(shiftConfig.startHour)
    val endStr = BusinessShiftHelper.formatHourLabel(shiftConfig.endHour)

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jornada: ${stats.currentShiftLabel} ($startStr - $endStr)",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatCop(comp.currentTotal),
                        color = AccentGreen,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${comp.currentCount} pagos en esta jornada",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }

                OutlinedButton(
                    onClick = onEditEvent,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = AccentPurple)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (stats.currentShiftEventName.isNullOrBlank()) "Etiquetar evento" else "Editar evento",
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                }
            }

            if (!stats.currentShiftEventName.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AccentPurple.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Evento: ${stats.currentShiftEventName}",
                        color = AccentPurple,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Comparativa vs hace 7 días
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated)
                    .padding(12.dp)
            ) {
                if (!comp.hasPreviousData) {
                    Text(
                        text = "Comparativa semanal: aún no hay registros de la jornada de hace 7 días.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    val isPositive = comp.deltaAmount >= 0
                    val trendColor = if (isPositive) AccentGreen else AccentRed
                    val sign = if (isPositive) "+" else "-"
                    val pctText = comp.deltaPercent?.let {
                        val pctSign = if (it >= 0) "+" else ""
                        " ($pctSign$it%)"
                    } ?: ""

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vs. mismo día semana pasada",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Anterior: ${formatCop(comp.previousTotal)} (${comp.previousCount} pagos)",
                                color = TextPrimary,
                                fontSize = 13.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isPositive) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = trendColor
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$sign${formatCop(kotlin.math.abs(comp.deltaAmount))}$pctText",
                                color = trendColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeakHoursCard(
    peakHours: List<PeakHourStat>,
    activeShiftsCount: Int
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Análisis de Horas Pico",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (activeShiftsCount > 0) {
                    "Promedio histórico por hora sobre $activeShiftsCount jornada(s) con actividad"
                } else {
                    "Aún no hay datos suficientes para calcular horas pico."
                },
                color = TextSecondary,
                fontSize = 12.sp
            )

            if (activeShiftsCount > 0 && peakHours.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val topHour = peakHours.maxByOrNull { it.averageAmount }
                if (topHour != null && topHour.averageAmount > 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AccentAmber.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Hora más fuerte: ${topHour.rangeLabel} · Promedio ${formatCop(topHour.averageAmount)}/jornada",
                            color = AccentAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                val peakBars = peakHours.map {
                    ChartBarData(
                        label = it.label,
                        fullLabel = "Franja ${it.rangeLabel}",
                        totalAmount = it.averageAmount,
                        count = it.totalCount
                    )
                }
                InteractiveBarChart(bars = peakBars, countSuffix = "pagos hist.")
            }
        }
    }
}

@Composable
private fun EventRankingCard(stats: FinanceStats) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Ranking de Eventos y Partidos",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (stats.eventRanking.isEmpty()) {
                Text(
                    text = "Etiqueta una jornada (ej. \"Junior vs. Nacional\") arriba para comparar ingresos por evento.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                stats.eventRanking.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceElevated)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${index + 1} ${item.eventName}",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${item.paymentCount} pagos · Prom. ${formatCop(item.averageTicket)} · ${item.businessDatesCount} jornada(s)",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = formatCop(item.totalAmount),
                            color = AccentGreen,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSendersCard(stats: FinanceStats) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Top Remitentes del Mes",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Agrupado por nombre exacto recibido en notificaciones (excluye \"Sin nombre\").",
                color = TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (stats.topSendersMonth.isEmpty()) {
                Text(
                    text = "Aún no hay remitentes identificados este mes.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                stats.topSendersMonth.forEachIndexed { idx, sender ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${sender.senderName}",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${sender.transferCount} transferencia(s)",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = formatCop(sender.totalAmount),
                            color = AccentBlue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelBreakdownCard(stats: FinanceStats) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Ingresos por Canal",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (stats.channelBreakdown.isEmpty()) {
                Text("Sin datos todavía.", color = TextSecondary, fontSize = 13.sp)
            } else {
                stats.channelBreakdown.forEach { item ->
                    val color = channelColor(item.channel)
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.channel.displayName} (${item.count})",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${formatCop(item.totalAmount)} · ${(item.percentage * 100).toInt()}%",
                                color = color,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { item.percentage },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = color,
                            trackColor = SurfaceElevated
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, color = TextSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = if (highlight) AccentGreen else TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun InteractiveBarChart(
    bars: List<ChartBarData>,
    countSuffix: String = "pagos"
) {
    if (bars.isEmpty()) {
        Text("No hay datos para este rango.", color = TextSecondary, fontSize = 13.sp)
        return
    }

    var selectedIndex by remember(bars) { mutableIntStateOf(bars.lastIndex) }
    val selectedBar = bars.getOrNull(selectedIndex)
    val maxVal = (bars.maxOfOrNull { it.totalAmount } ?: 0L).coerceAtLeast(1L)

    if (selectedBar != null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceElevated)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(selectedBar.fullLabel, color = TextSecondary, fontSize = 13.sp)
                Text(
                    text = "${formatCop(selectedBar.totalAmount)} (${selectedBar.count} $countSuffix)",
                    color = AccentGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!selectedBar.eventName.isNullOrBlank()) {
                Text(
                    text = "Evento: ${selectedBar.eventName}",
                    color = AccentPurple,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Máx: ${formatCompactCop(maxVal)}", color = TextSecondary, fontSize = 11.sp)
        Text("Toca una barra para ver detalle", color = TextSecondary, fontSize = 11.sp)
    }

    Spacer(modifier = Modifier.height(6.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(165.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                bars.forEachIndexed { idx, bar ->
                    val ratio = bar.totalAmount.toFloat() / maxVal.toFloat()
                    val isSelected = idx == selectedIndex
                    val barColor = when {
                        isSelected -> AccentGreen
                        !bar.eventName.isNullOrBlank() -> AccentPurple.copy(alpha = 0.8f)
                        else -> AccentBlue.copy(alpha = 0.65f)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { selectedIndex = idx },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barHeight = (size.height * ratio).coerceAtLeast(if (bar.totalAmount > 0) 6f else 2f)
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(0f, size.height - barHeight),
                                size = Size(size.width, barHeight),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val showEvery = when {
                    bars.size > 16 -> 4
                    bars.size > 10 -> 2
                    else -> 1
                }
                bars.forEachIndexed { idx, bar ->
                    val showLabel = idx % showEvery == 0 || idx == bars.lastIndex
                    Text(
                        text = if (showLabel) bar.label else "",
                        color = if (idx == selectedIndex) AccentGreen else TextSecondary,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun EventTagDialog(
    shiftLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Evento de la jornada ($shiftLabel)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ejemplo: \"Junior vs. Nacional\", \"Concierto Karol G\" o \"Viernes quincena\". Déjalo vacío para quitar la etiqueta.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    placeholder = { Text("Nombre del evento o partido") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text("Guardar", color = AccentGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}
