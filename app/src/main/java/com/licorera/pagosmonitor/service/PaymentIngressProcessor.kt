package com.licorera.pagosmonitor.service

import android.content.Context
import com.licorera.pagosmonitor.data.AppDatabase
import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.data.PreferencesManager
import com.licorera.pagosmonitor.data.RawNotificationEntity
import com.licorera.pagosmonitor.parser.NotificationParser

object PaymentIngressProcessor {

    private const val DEDUP_WINDOW_MILLIS = 5_000L

    suspend fun process(
        context: Context,
        packageName: String,
        title: String,
        text: String,
        isSms: Boolean = false,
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

        // Guardar en registro crudo si es de paquete bancario/SMS para ayudar a calibrar parsers
        if (isSms || NotificationParser.isRelevantPackage(packageName)) {
            dao.insertRawNotification(
                RawNotificationEntity(
                    packageName = packageName,
                    title = title,
                    text = text,
                    timestampMillis = now,
                    parsedAsPayment = parsed != null
                )
            )
        }

        if (parsed == null) return

        // Evitar duplicados exactos generados por el SO en la misma ventana de 5 segundos
        val recentCount = dao.countRecentDuplicate(
            hash = parsed.dedupHash,
            sinceMillis = now - DEDUP_WINDOW_MILLIS
        )
        if (recentCount > 0) return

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
                dedupHash = parsed.dedupHash
            )
        )

        if (prefs.isTtsEnabled) {
            ttsHelper?.announcePayment(parsed.amount, parsed.channel.displayName)
        }
    }
}
