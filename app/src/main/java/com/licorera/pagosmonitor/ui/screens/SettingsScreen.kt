package com.licorera.pagosmonitor.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.licorera.pagosmonitor.analytics.BusinessShiftHelper
import com.licorera.pagosmonitor.analytics.ShiftConfig
import com.licorera.pagosmonitor.data.RawNotificationEntity
import com.licorera.pagosmonitor.parser.NotificationClassification
import com.licorera.pagosmonitor.parser.NotificationParser
import com.licorera.pagosmonitor.service.PaymentNotificationListenerService
import com.licorera.pagosmonitor.ui.NotificationSettingsState
import com.licorera.pagosmonitor.ui.formatTimeOnly
import com.licorera.pagosmonitor.ui.theme.AccentAmber
import com.licorera.pagosmonitor.ui.theme.AccentBlue
import com.licorera.pagosmonitor.ui.theme.AccentGreen
import com.licorera.pagosmonitor.ui.theme.AccentRed
import com.licorera.pagosmonitor.ui.theme.ActionGreenBg
import com.licorera.pagosmonitor.ui.theme.BgDark
import com.licorera.pagosmonitor.ui.theme.SurfaceDark
import com.licorera.pagosmonitor.ui.theme.SurfaceElevated
import com.licorera.pagosmonitor.ui.theme.TextPrimary
import com.licorera.pagosmonitor.ui.theme.TextSecondary

private enum class RawLogFilter(val label: String) {
    DISCARDED_EMAILS("Correos descartados"),
    OUTGOING_INVOICES("Egresos / Facturas"),
    NON_TRANSACTIONS("No transacción"),
    ALL("Todos"),
    INCOME_OK("Ingresos OK")
}

@Composable
fun SettingsScreen(
    notifSettings: NotificationSettingsState,
    isListenerConnected: Boolean,
    shiftConfig: ShiftConfig,
    rawNotifications: List<RawNotificationEntity>,
    onToggleTts: (Boolean) -> Unit,
    onSetTtsRepeatCount: (Int) -> Unit,
    onToggleTtsAnnounceSender: (Boolean) -> Unit,
    onSetTtsMinAmount: (Long) -> Unit,
    onToggleDnd: (Boolean) -> Unit,
    onUpdateDndHours: (startHour: Int, endHour: Int) -> Unit,
    onSetDuplicateAlertMinutes: (Int) -> Unit,
    onToggleSms: (Boolean) -> Unit,
    onToggleGmailNotif: (Boolean) -> Unit,
    onForceReconnectListener: () -> Unit,
    onUpdateShiftHours: (startHour: Int, endHour: Int) -> Unit,
    onSimulatePayment: () -> Unit,
    onClearRawLogs: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var rawFilter by remember { mutableStateOf(RawLogFilter.DISCARDED_EMAILS) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
    }

    val notifAccessGranted = remember(refreshTick, isListenerConnected) {
        PaymentNotificationListenerService.isPermissionGranted(context)
    }
    val batteryIgnored = remember(refreshTick) { isIgnoringBatteryOptimizations(context) }
    val smsGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
    }

    val filteredRawNotifications = remember(rawNotifications, rawFilter) {
        rawNotifications.filter { raw ->
            when (rawFilter) {
                RawLogFilter.DISCARDED_EMAILS ->
                    NotificationParser.isEmailSource(raw.packageName) && !raw.parsedAsPayment
                RawLogFilter.OUTGOING_INVOICES ->
                    raw.classification == NotificationClassification.OUTGOING_OR_INVOICE.name
                RawLogFilter.NON_TRANSACTIONS ->
                    !raw.parsedAsPayment && raw.classification == NotificationClassification.NON_TRANSACTION.name
                RawLogFilter.INCOME_OK ->
                    raw.parsedAsPayment
                RawLogFilter.ALL ->
                    true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ajustes y Diagnóstico",
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        // 1. Permisos del Sistema
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Permisos del Sistema", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lectura de Notificaciones", color = TextPrimary, fontSize = 15.sp)
                        val (statusLabel, statusColor) = when {
                            !notifAccessGranted -> "Pendiente" to AccentRed
                            isListenerConnected -> "Activo y conectado en vivo" to AccentGreen
                            else -> "Permiso activo · Servicio dormido" to AccentAmber
                        }
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (notifAccessGranted && !isListenerConnected) {
                        Button(
                            onClick = onForceReconnectListener,
                            colors = ButtonDefaults.buttonColors(containerColor = ActionGreenBg, contentColor = Color.White),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Reconectar", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                refreshTick++
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Configurar", color = TextPrimary, fontSize = 13.sp)
                        }
                    }
                }

                PermissionRow(
                    title = "Batería sin restricciones",
                    granted = batteryIgnored,
                    actionLabel = "Permitir",
                    onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                        refreshTick++
                    }
                )

                PermissionRow(
                    title = "Lectura de SMS (opcional)",
                    granted = smsGranted,
                    actionLabel = "Activar",
                    onClick = {
                        smsPermissionLauncher.launch(
                            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                        )
                    }
                )
            }
        }

        // 2. Personalización de Voz (TTS), No Molestar y Alertas
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Notificaciones y Aviso por Voz", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)

                SettingSwitchRow(
                    title = "Aviso por voz (TTS)",
                    subtitle = "Anuncia en voz alta cuando entra un pago recibido",
                    checked = notifSettings.ttsEnabled,
                    onCheckedChange = onToggleTts
                )

                if (notifSettings.ttsEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Repeticiones del anuncio por pago", color = TextPrimary, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1 to "1 vez", 2 to "2 veces", 3 to "3 veces").forEach { (count, label) ->
                                FilterChip(
                                    selected = notifSettings.ttsRepeatCount == count,
                                    onClick = { onSetTtsRepeatCount(count) },
                                    label = { Text(label, fontSize = 13.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ActionGreenBg,
                                        selectedLabelColor = Color.White,
                                        containerColor = SurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    SettingSwitchRow(
                        title = "Mencionar nombre del pagador",
                        subtitle = "Lee también quién envió el pago si aparece en la notificación",
                        checked = notifSettings.ttsAnnounceSender,
                        onCheckedChange = onToggleTtsAnnounceSender
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Monto mínimo para anunciar por voz", color = TextPrimary, fontSize = 14.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                0L to "Todos",
                                5_000L to "$5.000+",
                                10_000L to "$10.000+",
                                50_000L to "$50.000+"
                            ).forEach { (minAmt, label) ->
                                FilterChip(
                                    selected = notifSettings.ttsMinAmount == minAmt,
                                    onClick = { onSetTtsMinAmount(minAmt) },
                                    label = { Text(label, fontSize = 13.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ActionGreenBg,
                                        selectedLabelColor = Color.White,
                                        containerColor = SurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = SurfaceElevated)

                // Horario de No Molestar
                SettingSwitchRow(
                    title = "Horario de No Molestar",
                    subtitle = "Silencia la voz durante el descanso (sigue guardando los pagos)",
                    checked = notifSettings.dndEnabled,
                    onCheckedChange = onToggleDnd
                )

                if (notifSettings.dndEnabled) {
                    HourSelectorRow(
                        label = "Inicio No Molestar",
                        hour = notifSettings.dndStartHour,
                        onDecrement = {
                            onUpdateDndHours((notifSettings.dndStartHour + 23) % 24, notifSettings.dndEndHour)
                        },
                        onIncrement = {
                            onUpdateDndHours((notifSettings.dndStartHour + 1) % 24, notifSettings.dndEndHour)
                        }
                    )
                    HourSelectorRow(
                        label = "Fin No Molestar",
                        hour = notifSettings.dndEndHour,
                        onDecrement = {
                            onUpdateDndHours(notifSettings.dndStartHour, (notifSettings.dndEndHour + 23) % 24)
                        },
                        onIncrement = {
                            onUpdateDndHours(notifSettings.dndStartHour, (notifSettings.dndEndHour + 1) % 24)
                        }
                    )
                }

                HorizontalDivider(color = SurfaceElevated)

                // Ventana configurable de alerta de monto repetido
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Alerta de \"Monto repetido reciente\"", color = TextPrimary, fontSize = 14.sp)
                    Text(
                        text = "Tiempo para avisar en el Monitor si llegan dos pagos del mismo valor",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 5, 10).forEach { mins ->
                            FilterChip(
                                selected = notifSettings.duplicateAlertMinutes == mins,
                                onClick = { onSetDuplicateAlertMinutes(mins) },
                                label = { Text("$mins min", fontSize = 13.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ActionGreenBg,
                                    selectedLabelColor = Color.White,
                                    containerColor = SurfaceElevated,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                HorizontalDivider(color = SurfaceElevated)

                SettingSwitchRow(
                    title = "Capturar notificaciones de Gmail",
                    subtitle = "Filtra ingresos bancarios y descarta facturas o compras del negocio",
                    checked = notifSettings.gmailNotifEnabled,
                    onCheckedChange = onToggleGmailNotif
                )

                SettingSwitchRow(
                    title = "Capturar SMS bancarios",
                    subtitle = "Útil para alertas SMS de Nequi Negocios o bancos",
                    checked = notifSettings.smsEnabled,
                    onCheckedChange = onToggleSms
                )
            }
        }

        // 3. Configuración de Jornada Nocturna
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Horario de Jornada Comercial", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Si el fin es menor que el inicio (ej. 4p a 5a), los pagos de madrugada se suman a la jornada de la noche anterior.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                HourSelectorRow(
                    label = "Inicio de jornada",
                    hour = shiftConfig.startHour,
                    onDecrement = {
                        val next = (shiftConfig.startHour + 23) % 24
                        onUpdateShiftHours(next, shiftConfig.endHour)
                    },
                    onIncrement = {
                        val next = (shiftConfig.startHour + 1) % 24
                        onUpdateShiftHours(next, shiftConfig.endHour)
                    }
                )

                HourSelectorRow(
                    label = "Fin de jornada",
                    hour = shiftConfig.endHour,
                    onDecrement = {
                        val next = (shiftConfig.endHour + 23) % 24
                        onUpdateShiftHours(shiftConfig.startHour, next)
                    },
                    onIncrement = {
                        val next = (shiftConfig.endHour + 1) % 24
                        onUpdateShiftHours(shiftConfig.startHour, next)
                    }
                )
            }
        }

        // Herramienta de prueba
        Button(
            onClick = onSimulatePayment,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ActionGreenBg, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Simular pago de prueba", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
        }

        // 4. Filtro dedicado de Correos Descartados / Egresos / Registro Crudo
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Correos Descartados y Registro (${filteredRawNotifications.size})",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (rawNotifications.isNotEmpty()) {
                        TextButton(onClick = onClearRawLogs) {
                            Text("Limpiar", color = AccentAmber)
                        }
                    }
                }
                Text(
                    text = "Consulta facturas, pagos enviados o correos no transaccionales descartados sin que afecten el Monitor ni Finanzas.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RawLogFilter.entries.forEach { filterOption ->
                        FilterChip(
                            selected = rawFilter == filterOption,
                            onClick = { rawFilter = filterOption },
                            label = { Text(filterOption.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ActionGreenBg,
                                selectedLabelColor = Color.White,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredRawNotifications.isEmpty()) {
                    Text(
                        text = "No hay elementos para el filtro \"${rawFilter.label}\".",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    filteredRawNotifications.take(35).forEach { raw ->
                        val (badgeText, badgeColor) = when {
                            raw.packageName.startsWith("ALERTA:") ||
                                raw.classification == NotificationClassification.SYSTEM_ALERT.name ->
                                "OCULTA SO" to AccentRed
                            raw.packageName.startsWith("BLOQUEADO:") ->
                                "BLOQUEADO" to AccentRed
                            raw.parsedAsPayment ||
                                raw.classification == NotificationClassification.INCOME.name ->
                                "INGRESO OK" to AccentGreen
                            raw.classification == NotificationClassification.OUTGOING_OR_INVOICE.name ->
                                "EGRESO / FACTURA" to AccentRed
                            else ->
                                "NO TRANSACCIÓN" to AccentAmber
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(SurfaceElevated, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (NotificationParser.isEmailSource(raw.packageName)) {
                                        "Correo (${raw.packageName})"
                                    } else {
                                        raw.packageName
                                    },
                                    color = AccentBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${formatTimeOnly(raw.timestampMillis)} · $badgeText",
                                    color = badgeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (raw.discardReason.isNotBlank() && !raw.parsedAsPayment) {
                                Text(
                                    text = "Motivo: ${raw.discardReason}",
                                    color = badgeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (raw.title.isNotBlank()) {
                                Text(raw.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(raw.text, color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HourSelectorRow(
    label: String,
    hour: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextPrimary, fontSize = 15.sp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onDecrement, shape = RoundedCornerShape(8.dp)) {
                Text("-", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = BusinessShiftHelper.formatHourLabel(hour),
                color = AccentGreen,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
            OutlinedButton(onClick = onIncrement, shape = RoundedCornerShape(8.dp)) {
                Text("+", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp)
            Text(
                text = if (granted) "Activo" else "Pendiente",
                color = if (granted) AccentGreen else AccentRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        OutlinedButton(onClick = onClick, shape = RoundedCornerShape(8.dp)) {
            Text(actionLabel, color = TextPrimary, fontSize = 13.sp)
        }
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
