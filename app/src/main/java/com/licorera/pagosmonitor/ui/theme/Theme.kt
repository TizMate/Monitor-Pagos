package com.licorera.pagosmonitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.licorera.pagosmonitor.parser.PaymentChannel

val BgDark = Color(0xFF0D0F14)
val SurfaceDark = Color(0xFF171A23)
val SurfaceElevated = Color(0xFF212736)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFFB4BED0)

val AccentGreen = Color(0xFF22C55E)
val ActionGreenBg = Color(0xFF15803D) // Alto contraste para texto blanco en botones
val AccentAmber = Color(0xFFFBBF24)
val AccentPurple = Color(0xFFE879F9)
val AccentBlue = Color(0xFF38BDF8)
val AccentRed = Color(0xFFF87171)
val AccentSlate = Color(0xFFCBD5E1) // Categoría Otros legible en fondo oscuro

private val AppDarkColorScheme = darkColorScheme(
    primary = AccentGreen,
    onPrimary = Color.White,
    secondary = AccentPurple,
    background = BgDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceElevated,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

fun channelColor(channel: PaymentChannel): Color {
    return when (channel) {
        PaymentChannel.NEQUI -> AccentPurple
        PaymentChannel.BANCOLOMBIA -> AccentAmber
        PaymentChannel.BRE_B -> AccentBlue
        PaymentChannel.DAVIPLATA -> AccentRed
        PaymentChannel.SMS -> AccentGreen
        PaymentChannel.OTRO -> AccentSlate
    }
}

@Composable
fun MonitorPagosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppDarkColorScheme,
        content = content
    )
}
