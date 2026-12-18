package com.licorera.pagosmonitor.ui.screens

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.licorera.pagosmonitor.service.PaymentNotificationListenerService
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

@Composable
fun SettingsScreen(
    ttsEnabled: Boolean,
    smsEnabled: Boolean,
    gmailNotifEnabled: Boolean,
    isListenerConnected: Boolean,
    shiftConfig: ShiftConfig,
    rawNotifications: List<RawNotificationEntity>,
    onToggleTts: (Boolean) -> Unit,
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

        // Permisos críticos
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

        // Configuración de Jornada Nocturna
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

        // Preferencias de operación
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alertas y Captura", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Aviso por voz (TTS)", color = TextPrimary, fontSize = 15.sp)
                        Text("Lee en voz alta el monto cuando entra un pago", color = TextSecondary, fontSize = 13.sp)
                    }
                    Switch(checked = ttsEnabled, onCheckedChange = onToggleTts)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Capturar notificaciones de Gmail", color = TextPrimary, fontSize = 15.sp)
                        Text("Lee avisos bancarios que llegan a la app de Gmail", color = TextSecondary, fontSize = 13.sp)
                    }
                    Switch(checked = gmailNotifEnabled, onCheckedChange = onToggleGmailNotif)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Capturar SMS bancarios", color = TextPrimary, fontSize = 15.sp)
                        Text("Útil para alertas SMS de Nequi Negocios o bancos", color = TextSecondary, fontSize = 13.sp)
                    }
                    Switch(checked = smsEnabled, onCheckedChange = onToggleSms)
                }
            }
        }

        // Herramienta de prueba (sin exportar CSV)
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

        // Registro crudo para calibrar formatos reales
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
                        text = "Registro Crudo (${rawNotifications.size})",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (rawNotifications.isNotEmpty()) {
                        TextButton(onClick = onClearRawLogs) {
                            Text("Limpiar", color = AccentAmber)
                        }
                    }
                }
                Text(
                    text = "Muestra las últimas notificaciones bancarias recibidas para verificar o ajustar los parsers.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (rawNotifications.isEmpty()) {
                    Text("Aún no se han capturado notificaciones.", color = TextSecondary, fontSize = 12.sp)
                } else {
                    rawNotifications.take(20).forEach { raw ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(SurfaceElevated, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(raw.packageName, color = TextSecondary, fontSize = 10.sp)
                                val isBlocked = raw.packageName.startsWith("BLOQUEADO:") ||
                                    raw.packageName.startsWith("ALERTA:")
                                Text(
                                    text = "${formatTimeOnly(raw.timestampMillis)} · ${
                                        when {
                                            raw.packageName.startsWith("ALERTA:") -> "OCULTA SO"
                                            isBlocked -> "BLOQUEADO"
                                            raw.parsedAsPayment -> "OK"
                                            else -> "Ignorada"
                                        }
                                    }",
                                    color = when {
                                        isBlocked -> AccentRed
                                        raw.parsedAsPayment -> AccentGreen
                                        else -> AccentAmber
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (raw.title.isNotBlank()) {
                                Text(raw.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(raw.text, color = TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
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
