package com.licorera.pagosmonitor.service

import android.app.Notification
import android.os.Bundle
import androidx.core.app.NotificationCompat

data class ExtractedNotificationPayload(
    val title: String,
    val body: String,
    val isGroupSummary: Boolean,
    val isOngoing: Boolean,
    val isRedactedBySystem: Boolean
)

object NotificationPayloadExtractor {

    private val EMAIL_PACKAGES = setOf(
        "com.google.android.gm",
        "com.google.android.gm.lite",
        "com.android.email",
        "com.microsoft.office.outlook",
        "com.yahoo.mobile.client.android.mail"
    )

    private val REDACTED_PHRASES = listOf(
        "sensitive notification content hidden",
        "contenido sensible de la notificación oculto",
        "contenido de notificación oculto",
        "contents hidden",
        "contenido oculto"
    )

    private val PURE_SUMMARY_COUNT_REGEX = Regex(
        """^\d+\s+(?:mensajes?\s+nuevos?|correos?\s+nuevos?|new\s+messages?|new\s+emails?)$""",
        RegexOption.IGNORE_CASE
    )

    fun isEmailAppPackage(packageName: String): Boolean {
        return packageName in EMAIL_PACKAGES
    }

    fun extract(notification: Notification): ExtractedNotificationPayload? {
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (isOngoing) return null

        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val extras: Bundle = notification.extras ?: Bundle.EMPTY

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val ticker = notification.tickerText?.toString().orEmpty()

        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString() }
            .orEmpty()

        val messagingLines = extractMessagingStyleLines(notification)

        return combineFields(
            isGroupSummary = isGroupSummary,
            rawTitle = rawTitle,
            convTitle = convTitle,
            subText = subText,
            normalText = normalText,
            bigText = bigText,
            summaryText = summaryText,
            ticker = ticker,
            textLines = textLines,
            messagingLines = messagingLines
        )
    }

    internal fun combineFields(
        isGroupSummary: Boolean,
        rawTitle: String = "",
        convTitle: String = "",
        subText: String = "",
        normalText: String = "",
        bigText: String = "",
        summaryText: String = "",
        ticker: String = "",
        textLines: List<String> = emptyList(),
        messagingLines: List<String> = emptyList()
    ): ExtractedNotificationPayload? {
        val tRaw = rawTitle.trim()
        val tConv = convTitle.trim()
        val tSub = subText.trim()

        val effectiveTitle = when {
            tConv.isNotBlank() && tRaw.isNotBlank() && !tConv.equals(tRaw, ignoreCase = true) ->
                "$tConv · $tRaw"
            tRaw.isNotBlank() -> tRaw
            tConv.isNotBlank() -> tConv
            tSub.isNotBlank() -> tSub
            else -> ""
        }

        val bodyParts = mutableListOf<String>()
        fun appendUnique(candidate: String) {
            val clean = candidate.trim()
            if (clean.isBlank()) return
            if (PURE_SUMMARY_COUNT_REGEX.matches(clean)) return
            if (bodyParts.none { it.contains(clean, ignoreCase = true) }) {
                val shorterIdx = bodyParts.indexOfFirst { clean.contains(it, ignoreCase = true) }
                if (shorterIdx >= 0) {
                    bodyParts[shorterIdx] = clean
                } else {
                    bodyParts.add(clean)
                }
            }
        }

        appendUnique(bigText)
        appendUnique(normalText)
        messagingLines.forEach(::appendUnique)
        textLines.forEach(::appendUnique)
        if (bodyParts.isEmpty()) {
            appendUnique(ticker)
            appendUnique(summaryText)
        }

        val combinedBody = bodyParts.joinToString("\n").trim()

        if (isGroupSummary && combinedBody.isBlank()) {
            return null
        }
        if (effectiveTitle.isBlank() && combinedBody.isBlank()) {
            return null
        }

        val fullLower = "$effectiveTitle $combinedBody".lowercase()
        val isRedacted = REDACTED_PHRASES.any { fullLower.contains(it) }

        return ExtractedNotificationPayload(
            title = effectiveTitle,
            body = combinedBody,
            isGroupSummary = isGroupSummary,
            isOngoing = false,
            isRedactedBySystem = isRedacted
        )
    }

    private fun extractMessagingStyleLines(notification: Notification): List<String> {
        val style = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        }.getOrNull() ?: return emptyList()

        return style.messages.mapNotNull { msg ->
            val sender = msg.person?.name?.toString()?.trim().orEmpty()
            val txt = msg.text?.toString()?.trim().orEmpty()
            when {
                txt.isBlank() -> null
                sender.isNotBlank() && !txt.startsWith(sender, ignoreCase = true) -> "$sender: $txt"
                else -> txt
            }
        }
    }
}
