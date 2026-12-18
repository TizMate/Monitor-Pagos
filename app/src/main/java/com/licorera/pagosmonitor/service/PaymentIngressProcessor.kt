package com.licorera.pagosmonitor.service

import android.content.Context
import com.licorera.pagosmonitor.data.AppDatabase
import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.data.PreferencesManager
import com.licorera.pagosmonitor.data.RawNotificationEntity
import com.licorera.pagosmonitor.parser.NotificationParser

object PaymentIngressProcessor {

    private const val EXACT_DEDUP_WINDOW_MILLIS = 5_000L
    private const val EMAIL_BURST_DEDUP_WINDOW_MILLIS = 12_000L
    private const val CROSS_SOURCE_DEDUP_WINDOW_MILLIS = 90_000L

    suspend fun recordSystemWarning(
        context: Context,
        packageName: String,
        title: String,
        warning: String
    ) {
        val dao = AppDatabase.getInstance(context).paymentDao()
        dao.insertRawNotification(
            RawNotificationEntity(
                packageName = "ALERTA:$packageName",
                title = title,
                text = warning,
                timestampMillis = System.currentTimeMillis(),
                parsedAsPayment = false
            )
        )
        dao.pruneOldRawNotifications()
    }

    suspend fun process(
        context: Context,
        packageName: String,
        title: String,
        text: String,
        isSms: Boolean = false,
        isEmail: Boolean = false,
        ttsHelper: TtsHelper? = null
    ) {
        val now = System.currentTimeMillis()
        val db = AppDatabase.getInstance(context)
        val dao = db.paymentDao()
        val prefs = PreferencesManager(context)

        val parsed = NotificationParser.parse(
            packageName = packageName,
            title = title,
            text = text,
            isSms = isSms
        )

        // Guardar siempre en Registro Crudo (con poda automática) para visibilidad total en diagnóstico
        if (isSms || isEmail || NotificationParser.isRelevantPackage(packageName)) {
            dao.insertRawNotification(
                RawNotificationEntity(
                    packageName = packageName,
                    title = title,
                    text = text.take(600),
                    timestampMillis = now,
                    parsedAsPayment = parsed != null
                )
            )
            dao.pruneOldRawNotifications()
        }

        if (parsed == null) return

        // 1. Evitar duplicados exactos generados por el SO en ventana de 5 segundos
        val recentCount = dao.countRecentDuplicate(
            hash = parsed.dedupHash,
            sinceMillis = now - EXACT_DEDUP_WINDOW_MILLIS
        )
        if (recentCount > 0) return

        val recentSameAmount = dao.findRecentByAmount(
            amount = parsed.amount,
            sinceMillis = now - CROSS_SOURCE_DEDUP_WINDOW_MILLIS
        )
        val currentIsEmail = isEmail || NotificationPayloadExtractor.isEmailAppPackage(packageName)

        // 2. Evitar doble tarjeta cuando Gmail dispara notificación hija + resumen de grupo en ráfaga (<12s)
        if (currentIsEmail) {
            val sameEmailBurst = recentSameAmount.firstOrNull { existing ->
                val existingIsEmail = existing.packageName.startsWith("gmail:") ||
                    NotificationPayloadExtractor.isEmailAppPackage(existing.packageName)
                existingIsEmail &&
                    (now - existing.timestampMillis) <= EMAIL_BURST_DEDUP_WINDOW_MILLIS &&
                    sendersAreCompatible(existing.sender, parsed.sender)
            }
            if (sameEmailBurst != null) {
                enrichIfNeeded(dao, sameEmailBurst, parsed.sender, parsed.paymentMethodDetail)
                return
            }
        }

        // 3. Deduplicación cruzada inteligente (Email/Gmail vs Push/SMS dentro de 90s)
        val matchingCrossSource = recentSameAmount.firstOrNull { existing ->
            val existingIsEmail = existing.packageName.startsWith("gmail:") ||
                NotificationPayloadExtractor.isEmailAppPackage(existing.packageName)
            val differentSource = existingIsEmail != currentIsEmail
            differentSource && sendersAreCompatible(existing.sender, parsed.sender)
        }

        if (matchingCrossSource != null) {
            enrichIfNeeded(dao, matchingCrossSource, parsed.sender, parsed.paymentMethodDetail)
            return
        }

        dao.insertPayment(
            PaymentEntity(
                amount = parsed.amount,
                sender = parsed.sender,
                channel = parsed.channel.name,
                rawTitle = title,
                rawText = text,
                packageName = packageName,
                timestampMillis = now,
                isDispatched = false,
                dispatchedAtMillis = null,
                dedupHash = parsed.dedupHash,
                paymentMethodDetail = parsed.paymentMethodDetail
            )
        )

        if (prefs.isTtsEnabled) {
            ttsHelper?.announcePayment(parsed.amount, parsed.channel.displayName)
        }
    }

    private suspend fun enrichIfNeeded(
        dao: com.licorera.pagosmonitor.data.PaymentDao,
        existing: PaymentEntity,
        newSender: String,
        newDetail: String
    ) {
        val betterSender = if (existing.sender == "Sin nombre" && newSender != "Sin nombre") {
            newSender
        } else {
            existing.sender
        }
        val betterDetail = if (existing.paymentMethodDetail.isBlank() && newDetail.isNotBlank()) {
            newDetail
        } else {
            existing.paymentMethodDetail
        }
        if (betterSender != existing.sender || betterDetail != existing.paymentMethodDetail) {
            dao.enrichPaymentMetadata(existing.id, betterSender, betterDetail)
        }
    }

    internal fun sendersAreCompatible(first: String, second: String): Boolean {
        if (first.equals("Sin nombre", ignoreCase = true) || second.equals("Sin nombre", ignoreCase = true)) {
            return true
        }
        val wordsA = first.lowercase().split(Regex("\\s+")).filter { it.length >= 3 }.toSet()
        val wordsB = second.lowercase().split(Regex("\\s+")).filter { it.length >= 3 }.toSet()
        if (wordsA.isEmpty() || wordsB.isEmpty()) return false
        return wordsA.intersect(wordsB).isNotEmpty()
    }
}
