package com.licorera.pagosmonitor.service

import android.content.Context
import com.licorera.pagosmonitor.data.AppDatabase
import com.licorera.pagosmonitor.data.PaymentEntity
import com.licorera.pagosmonitor.data.PreferencesManager
import com.licorera.pagosmonitor.data.RawNotificationEntity
import com.licorera.pagosmonitor.parser.NotificationClassification
import com.licorera.pagosmonitor.parser.NotificationParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer

object PaymentIngressProcessor {

    private const val EXACT_DEDUP_WINDOW_MILLIS = 15_000L
    private const val SAME_SOURCE_BURST_WINDOW_MILLIS = 12_000L
    private const val CROSS_SOURCE_DEDUP_WINDOW_MILLIS = 90_000L
    private const val RAW_EVENT_CACHE_WINDOW_MILLIS = 5_000L

    private val ingressMutex = Mutex()
    private val recentRawFingerprints = LinkedHashMap<String, Long>()

    suspend fun recordSystemWarning(
        context: Context,
        packageName: String,
        title: String,
        warning: String
    ) = ingressMutex.withLock {
        val dao = AppDatabase.getInstance(context).paymentDao()
        dao.insertRawNotification(
            RawNotificationEntity(
                packageName = "ALERTA:$packageName",
                title = title,
                text = warning,
                timestampMillis = System.currentTimeMillis(),
                parsedAsPayment = false,
                classification = NotificationClassification.SYSTEM_ALERT.name,
                discardReason = warning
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
        notificationKey: String? = null,
        ttsHelper: TtsHelper? = null
    ) = ingressMutex.withLock {
        val now = System.currentTimeMillis()

        val rawFingerprint = "${notificationKey.orEmpty()}|$packageName|$title|$text"
        if (isDuplicateRawBurst(rawFingerprint, now)) {
            return@withLock
        }

        val db = AppDatabase.getInstance(context)
        val dao = db.paymentDao()
        val prefs = PreferencesManager(context)

        val result = NotificationParser.classify(
            packageName = packageName,
            title = title,
            text = text,
            isSms = isSms
        )
        val parsed = result.parsedPayment

        if (isSms || isEmail || NotificationParser.isRelevantPackage(packageName)) {
            dao.insertRawNotification(
                RawNotificationEntity(
                    packageName = packageName,
                    title = title,
                    text = text.take(600),
                    timestampMillis = now,
                    parsedAsPayment = parsed != null,
                    classification = result.classification.name,
                    discardReason = result.discardReason
                )
            )
            dao.pruneOldRawNotifications()
        }

        if (parsed == null) return@withLock

        val recentCount = dao.countRecentDuplicate(
            hash = parsed.dedupHash,
            sinceMillis = now - EXACT_DEDUP_WINDOW_MILLIS
        )
        if (recentCount > 0) return@withLock

        val recentSameAmount = dao.findRecentByAmount(
            amount = parsed.amount,
            sinceMillis = now - CROSS_SOURCE_DEDUP_WINDOW_MILLIS
        )

        val sameSourceBurst = recentSameAmount.firstOrNull { existing ->
            existing.packageName == packageName &&
                (now - existing.timestampMillis) <= SAME_SOURCE_BURST_WINDOW_MILLIS &&
                sendersAreCompatible(existing.sender, parsed.sender)
        }
        if (sameSourceBurst != null) {
            enrichIfNeeded(dao, sameSourceBurst, parsed.sender, parsed.paymentMethodDetail)
            return@withLock
        }

        val matchingCrossSource = recentSameAmount.firstOrNull { existing ->
            existing.packageName != packageName &&
                sendersAreCompatible(existing.sender, parsed.sender)
        }
        if (matchingCrossSource != null) {
            enrichIfNeeded(dao, matchingCrossSource, parsed.sender, parsed.paymentMethodDetail)
            return@withLock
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

        val inDnd = DndScheduleHelper.isWithinDnd(
            timestampMillis = now,
            isDndEnabled = prefs.isDndEnabled,
            startHour = prefs.dndStartHour,
            endHour = prefs.dndEndHour
        )
        if (prefs.isTtsEnabled && !inDnd && parsed.amount >= prefs.ttsMinAmount) {
            ttsHelper?.announcePayment(
                amount = parsed.amount,
                channelName = parsed.channel.displayName,
                sender = parsed.sender,
                repeatCount = prefs.ttsRepeatCount,
                includeSender = prefs.ttsAnnounceSender
            )
        }
    }

    private fun isDuplicateRawBurst(fingerprint: String, now: Long): Boolean {
        val iterator = recentRawFingerprints.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value > RAW_EVENT_CACHE_WINDOW_MILLIS) {
                iterator.remove()
            }
        }
        val prev = recentRawFingerprints[fingerprint]
        if (prev != null && (now - prev) <= RAW_EVENT_CACHE_WINDOW_MILLIS) {
            return true
        }
        recentRawFingerprints[fingerprint] = now
        return false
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
        val normA = stripAccents(first).lowercase()
        val normB = stripAccents(second).lowercase()
        if (normA == normB) return true
        if (maskedInitialsMatch(normA, normB)) return true

        val wordsA = normA.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
        val wordsB = normB.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
        if (wordsA.isEmpty() || wordsB.isEmpty()) return false
        return wordsA.intersect(wordsB).isNotEmpty()
    }

    private fun stripAccents(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{M}+"), "")
    }

    private fun maskedInitialsMatch(a: String, b: String): Boolean {
        if (!a.contains('*') && !b.contains('*')) return false
        val initialsA = a.split(Regex("\\s+")).mapNotNull { it.firstOrNull()?.takeIf(Char::isLetter) }
        val initialsB = b.split(Regex("\\s+")).mapNotNull { it.firstOrNull()?.takeIf(Char::isLetter) }
        if (initialsA.size < 2 || initialsB.size < 2) return false
        return initialsA.take(2) == initialsB.take(2)
    }
}
