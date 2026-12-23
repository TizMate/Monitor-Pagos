package com.licorera.pagosmonitor.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.licorera.pagosmonitor.analytics.FinanceStats
import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.parser.PaymentChannel
import com.licorera.pagosmonitor.service.PaymentNotificationListenerService
import com.licorera.pagosmonitor.ui.PaymentFilter
import com.licorera.pagosmonitor.ui.PaymentUiItem
import com.licorera.pagosmonitor.ui.formatCop
import com.licorera.pagosmonitor.ui.formatDateTime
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
    deletedPayments: List<PaymentEntity>,
    stats: FinanceStats,
    searchQuery: String,
    selectedFilter: PaymentFilter,
    isListenerConnected: Boolean,
    onSearchChange: (String) -> Unit,
    onFilterChange: (PaymentFilter) -> Unit,
    onToggleDispatch: (PaymentEntity) -> Unit,
    onEditPayment: (id: Long, amount: Long, sender: String, channel: PaymentChannel, detail: String) -> Unit,
    onMoveToTrash: (PaymentEntity) -> Unit,
    onRestoreFromTrash: (PaymentEntity) -> Unit,
    onDeletePermanently: (PaymentEntity) -> Unit,
    onEmptyTrash: () -> Unit,
    onForceReconnectListener: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }

    var editingPayment by remember { mutableStateOf<PaymentEntity?>(null) }
    var confirmingTrashPayment by remember { mutableStateOf<PaymentEntity?>(null) }
    var showTrashDialog by remember { mutableStateOf(false) }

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

    // Diálogo para editar registro
    editingPayment?.let { target ->
        EditPaymentDialog(
            payment = target,
            onDismiss = { editingPayment = null },
            onSave = { amount, sender, channel, detail ->
                onEditPayment(target.id, amount, sender, channel, detail)
                editingPayment = null
            }
        )
    }

    // Diálogo de confirmación para enviar a papelera
    confirmingTrashPayment?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmingTrashPayment = null },
            containerColor = SurfaceDark,
            title = { Text("¿Enviar a la papelera?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Se moverá el registro de ${formatCop(target.amount)} (${target.sender}) a la papelera.\n\nDejará de contabilizarse en Finanzas y gráficas, pero podrás restaurarlo cuando quieras.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveToTrash(target)
                        confirmingTrashPayment = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Color.White)
                ) {
                    Text("Enviar a papelera", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingTrashPayment = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }

    // Modal de Papelera
    if (showTrashDialog) {
        TrashDialog(
            deletedPayments = deletedPayments,
            onDismiss = { showTrashDialog = false },
            onRestore = onRestoreFromTrash,
            onDeletePermanently = onDeletePermanently,
            onEmptyTrash = onEmptyTrash
        )
    }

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

        // Chips de filtro + acceso a Papelera
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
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

            FilterChip(
                selected = false,
                onClick = { showTrashDialog = true },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = if (deletedPayments.isNotEmpty()) AccentAmber else TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                },
                label = {
                    Text(
                        text = "Papelera (${deletedPayments.size})",
                        fontSize = 14.sp,
                        color = if (deletedPayments.isNotEmpty()) AccentAmber else TextSecondary
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = SurfaceDark,
                    labelColor = TextSecondary
                )
            )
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
                        onToggleDispatch = { onToggleDispatch(item.entity) },
                        onEdit = { editingPayment = item.entity },
                        onDelete = { confirmingTrashPayment = item.entity }
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentCard(
    item: PaymentUiItem,
    onToggleDispatch: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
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
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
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

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Editar registro",
                            tint = TextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Enviar a papelera",
                            tint = AccentRed.copy(alpha = 0.85f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditPaymentDialog(
    payment: PaymentEntity,
    onDismiss: () -> Unit,
    onSave: (amount: Long, sender: String, channel: PaymentChannel, detail: String) -> Unit
) {
    var amountText by remember { mutableStateOf(payment.amount.toString()) }
    var senderText by remember { mutableStateOf(payment.sender) }
    var selectedChannel by remember { mutableStateOf(PaymentChannel.fromName(payment.channel)) }
    var detailText by remember { mutableStateOf(payment.paymentMethodDetail) }
    var amountError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Editar registro", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it.filter { ch -> ch.isDigit() }
                        amountError = false
                    },
                    label = { Text("Monto en pesos ($)") },
                    singleLine = true,
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (amountError) {
                    Text("Ingresa un monto válido mayor a 0", color = AccentRed, fontSize = 12.sp)
                }

                OutlinedTextField(
                    value = senderText,
                    onValueChange = { senderText = it },
                    label = { Text("Pagador / Remitente") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Canal / Banco", color = TextSecondary, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = selectedChannel == ch,
                            onClick = { selectedChannel = ch },
                            label = { Text(ch.displayName, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ActionGreenBg,
                                selectedLabelColor = Color.White,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = detailText,
                    onValueChange = { detailText = it },
                    label = { Text("Detalle banco / método (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedAmount = amountText.toLongOrNull()
                    if (parsedAmount == null || parsedAmount <= 0L) {
                        amountError = true
                    } else {
                        onSave(parsedAmount, senderText, selectedChannel, detailText)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ActionGreenBg, contentColor = Color.White)
            ) {
                Text("Guardar cambios", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun TrashDialog(
    deletedPayments: List<PaymentEntity>,
    onDismiss: () -> Unit,
    onRestore: (PaymentEntity) -> Unit,
    onDeletePermanently: (PaymentEntity) -> Unit,
    onEmptyTrash: () -> Unit
) {
    var confirmingHardDelete by remember { mutableStateOf<PaymentEntity?>(null) }
    var confirmingEmptyAll by remember { mutableStateOf(false) }

    confirmingHardDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmingHardDelete = null },
            containerColor = SurfaceDark,
            title = { Text("¿Eliminar definitivamente?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "El registro de ${formatCop(target.amount)} (${target.sender}) se borrará de forma permanente y no podrá recuperarse.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePermanently(target)
                        confirmingHardDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Color.White)
                ) {
                    Text("Borrar definitivo", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingHardDelete = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }

    if (confirmingEmptyAll) {
        AlertDialog(
            onDismissRequest = { confirmingEmptyAll = false },
            containerColor = SurfaceDark,
            title = { Text("¿Vaciar toda la papelera?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Se eliminarán definitivamente ${deletedPayments.size} registro(s). Esta acción no se puede deshacer.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEmptyTrash()
                        confirmingEmptyAll = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Color.White)
                ) {
                    Text("Vaciar papelera", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingEmptyAll = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Papelera (${deletedPayments.size})", color = TextPrimary, fontWeight = FontWeight.Bold)
                if (deletedPayments.isNotEmpty()) {
                    TextButton(onClick = { confirmingEmptyAll = true }) {
                        Text("Vaciar", color = AccentRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        text = {
            if (deletedPayments.isEmpty()) {
                Text(
                    text = "La papelera está vacía. Los registros eliminados desde el Monitor aparecerán aquí para que puedas recuperarlos o borrarlos definitivamente.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(deletedPayments, key = { it.id }) { item ->
                        val ch = PaymentChannel.fromName(item.channel)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatCop(item.amount),
                                    color = TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = ch.displayName,
                                    color = channelColor(ch),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = item.sender,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Recibido: ${formatDateTime(item.timestampMillis)}",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onRestore(item) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ActionGreenBg,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.RestoreFromTrash,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restaurar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { confirmingHardDelete = item },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, AccentRed),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteForever,
                                        contentDescription = null,
                                        tint = AccentRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Eliminar", color = AccentRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = AccentGreen, fontWeight = FontWeight.Bold)
            }
        }
    )
}
