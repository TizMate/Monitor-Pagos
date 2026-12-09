package com.licorera.pagosmonitor.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val coLocale = Locale("es", "CO")

fun formatCop(amount: Long): String {
    val nf = NumberFormat.getNumberInstance(coLocale)
    return "$ ${nf.format(amount)}"
}

fun formatCompactCop(amount: Long): String {
    return when {
        amount >= 1_000_000 -> String.format(coLocale, "$%.1fM", amount / 1_000_000.0)
        amount >= 1_000 -> String.format(coLocale, "$%.0fk", amount / 1_000.0)
        else -> "$$amount"
    }
}

fun formatTimeOnly(millis: Long): String {
    return SimpleDateFormat("HH:mm:ss", coLocale).format(Date(millis))
}

fun formatDateTime(millis: Long): String {
    return SimpleDateFormat("dd/MM HH:mm", coLocale).format(Date(millis))
}

fun formatRelativeTime(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diffSec = ((nowMillis - millis) / 1000).coerceAtLeast(0)
    return when {
        diffSec < 60 -> "hace ${diffSec}s"
        diffSec < 3600 -> "hace ${diffSec / 60}m"
        diffSec < 86_400 -> "hace ${diffSec / 3600}h"
        else -> "hace ${diffSec / 86_400}d"
    }
}
