package com.licorera.pagosmonitor.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.licorera.pagosmonitor.analytics.FinanceStats
import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.parser.PaymentChannel
import com.licorera.pagosmonitor.service.PaymentNotificationListenerService
import com.licorera.pagosmonitor.ui.PaymentFilter
import com.licorera.pagosmonitor.ui.PaymentUiItem
import com.licorera.pagosmonitor.ui.formatCop
import com.licorera.pagosmonitor.ui.formatRelativeTime
import com.licorera.pagosmonitor.ui.formatTimeOnly
import com.licorera.pagosmonitor.ui.theme.AccentAmber
import com.licorera.pagosmonitor.ui.theme.AccentGreen
import com.licorera.pagosmonitor.ui.theme.AccentRed
import com.licorera.pagosmonitor.ui.theme.ActionGreenBg
import com.licorera.pagosmonitor.ui.theme.BgDark
import com.licorera.pagosmonitor.ui.theme.SurfaceDark
import com.licorera.pagosmonitor.ui.theme.SurfaceElevated
import com.licorera.pagosmonitor.ui.theme.TextPrimary
import com.licorera.pagosmonitor.ui.theme.TextSecondary
import com.licorera.pagosmonitor.ui.theme.channelColor

@Composable
fun LiveMonitorScreen(
    payments: List<PaymentUiItem>,
    stats: FinanceStats,
    searchQuery: String,
    selectedFilter: PaymentFilter,
    isListenerConnected: Boolean,
    onSearchChange: (String) -> Unit,
    onFilterChange: (PaymentFilter) -> Unit,
    onToggleDispatch: (PaymentEntity) -> Unit,
    onForceReconnectListener: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isPermGranted = remember(resumeTick, isListenerConnected) {
        PaymentNotificationListenerService.isPermissionGranted(context)
    }
    val pendingVisibleCount = payments.count { !it.entity.isDispatched }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (!isPermGranted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentRed.copy(alpha = 0.18f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Falta permiso de Lectura de Notificaciones",
                    color = AccentRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Activar", color = TextPrimary, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        } else if (!isListenerConnected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentAmber.copy(alpha = 0.18f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lector desconectado tras actualizar o ahorrar batería",
                    color = AccentAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onForceReconnectListener,
                    colors = ButtonDefaults.buttonColors(containerColor = ActionGreenBg, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Reconectar", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Cabecera enfocada en privacidad: NO muestra acumulado en pesos ($)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceDark)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Transferencias (últimas 24h)", color = TextSecondary, fontSize = 13.sp)
                Text(
                    text = "${stats.count24h} pagos recibidos",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Sin despachar", color = TextSecondary, fontSize = 13.sp)
                Text(
                    text = "$pendingVisibleCount pendientes",
                    color = if (pendingVisibleCount > 0) AccentAmber else AccentGreen,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Buscador de texto y números
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "Buscar monto, nombre, banco...",
                    color = TextSecondary,
                    fontSize = 16.sp
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Limpiar búsqueda", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceDark,
                unfocusedContainerColor = SurfaceDark,
                focusedBorderColor = AccentGreen,
                unfocusedBorderColor = SurfaceElevated,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Chips de filtro grandes y legibles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            fontSize = 15.sp,
                            fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ActionGreenBg,
                        selectedLabelColor = Color.White,
                        containerColor = SurfaceDark,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (payments.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aún no hay transferencias para mostrar.\nCuando llegue una notificación aparecerá aquí.",
                    color = TextSecondary,
                    fontSize = 16.sp
                )
            }
        } else {
            val listState = rememberLazyListState()
            val topPaymentId = payments.firstOrNull()?.entity?.id
            var lastSeenTopId by remember { mutableStateOf<Long?>(null) }

            LaunchedEffect(topPaymentId) {
                if (topPaymentId != null && lastSeenTopId != null && topPaymentId != lastSeenTopId) {
                    if (listState.firstVisibleItemIndex <= 2 && searchQuery.isBlank()) {
                        listState.animateScrollToItem(0)
                    }
                }
                if (topPaymentId != null) {
                    lastSeenTopId = topPaymentId
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(payments, key = { it.entity.id }) { item ->
                    PaymentCard(
                        item = item,
                        onToggleDispatch = { onToggleDispatch(item.entity) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentCard(
    item: PaymentUiItem,
    onToggleDispatch: () -> Unit
) {
    val payment = item.entity
    val channel = PaymentChannel.fromName(payment.channel)
    val badgeColor = channelColor(channel)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (payment.isDispatched) SurfaceDark else SurfaceElevated
        ),
        border = if (payment.isDispatched) BorderStroke(1.dp, AccentGreen.copy(alpha = 0.45f)) else null,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatCop(payment.amount),
                    color = if (payment.isDispatched) AccentGreen else TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.22f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = channel.displayName,
                        color = badgeColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = payment.sender,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (payment.paymentMethodDetail.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = payment.paymentMethodDetail,
                    color = TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Llegó: ${formatTimeOnly(payment.timestampMillis)} (${formatRelativeTime(payment.timestampMillis)})",
                color = TextSecondary,
                fontSize = 14.sp
            )

            if (item.isRecentDuplicateAmount && !payment.isDispatched) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AccentAmber.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = AccentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Monto repetido reciente: confirmar cliente",
                        color = AccentAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (payment.isDispatched) {
                OutlinedButton(
                    onClick = onToggleDispatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    border = BorderStroke(1.5.dp, AccentGreen),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val timeLabel = payment.dispatchedAtMillis?.let { formatTimeOnly(it) } ?: ""
                    Text(
                        text = "DESPACHADO $timeLabel · Tocar para deshacer",
                        color = AccentGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onToggleDispatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ActionGreenBg,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DESPACHAR PEDIDO",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}
