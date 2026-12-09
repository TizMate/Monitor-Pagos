package com.licorera.pagosmonitor.parser

import java.security.MessageDigest

data class ParsedPayment(
    val amount: Long,
    val sender: String,
    val channel: PaymentChannel,
    val dedupHash: String
)

object NotificationParser {

    private val KNOWN_BANK_PACKAGES = setOf(
        "com.nequi.MobileApp",
        "com.nequi.negocios",
        "com.todo1.mobile",
        "com.bancolombia.personas",
        "com.bancolombia.alacarta",
        "com.davivienda.daviplataapp",
        "com.licorera.pagosmonitor" // Para pruebas simuladas
    )

    private val OUTGOING_OR_AUTH_KEYWORDS = listOf(
        "enviaste", "pagaste", "retiraste", "compraste", "transferiste",
        "código", "codigo", "clave dinámica", "clave dinamica", "otp",
        "iniciaste sesión", "iniciaste sesion", "verificación", "verificacion",
        "rechazada", "fallida", "pendiente", "intento de"
    )

    private val INCOMING_KEYWORDS = listOf(
        "recibiste", "te llegaron", "llegaron", "te enviaron",
        "te envió", "te envio", "te envuó",
        "transferencia recibida", "pago recibido", "abono", "consignación",
        "consignacion", "te pagaron", "ingreso", "acreditado"
    )

    private val AMOUNT_REGEX = Regex("""\$\s*([\d.,]+)|([\d]{1,3}(?:[.,]\d{3})+)(?:[.,]\d{2})?""")
    private val AMOUNT_AFTER_KEYWORD_REGEX = Regex(
        """(?:te envi[oó]|te envu[oó]|te llegaron|recibiste|te enviaron|por)\s+\$?\s*([\d.,]+)""",
        RegexOption.IGNORE_CASE
    )

    private val SENDER_PATTERNS = listOf(
        Regex("""([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,35})\s+te\s+envi[oó]""", RegexOption.IGNORE_CASE),
        Regex("""([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,35})\s+te\s+envu[oó]""", RegexOption.IGNORE_CASE),
        Regex("""(?:de|por|enviado por|remitente[:\s]+)\s+([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,35})""")
    )

    fun isRelevantPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return packageName in KNOWN_BANK_PACKAGES ||
            lower.contains("nequi") ||
            lower.contains("bancolombia") ||
            lower.contains("daviplata") ||
            lower.contains("breb")
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        isSms: Boolean = false
    ): ParsedPayment? {
        val combined = "$title $text".trim()
        if (combined.isBlank()) return null

        val lower = combined.lowercase()

        // Descartar egresos o mensajes de seguridad/OTP
        if (OUTGOING_OR_AUTH_KEYWORDS.any { lower.contains(it) }) {
            return null
        }

        // Debe contener alguna palabra clave de ingreso
        val hasIncomingKeyword = INCOMING_KEYWORDS.any { lower.contains(it) }
        if (!hasIncomingKeyword) {
            return null
        }

        val amount = extractAmount(combined) ?: return null
        if (amount < 1L) return null

        val channel = detectChannel(packageName, lower, isSms)
        val sender = extractSender(text) ?: extractSender(combined) ?: "Sin nombre"
        val hash = sha256("${channel.name}|$amount|$combined")

        return ParsedPayment(
            amount = amount,
            sender = sender,
            channel = channel,
            dedupHash = hash
        )
    }

    private fun extractAmount(text: String): Long? {
        val match = AMOUNT_REGEX.find(text)
        if (match != null) {
            val rawNumber = match.groups[1]?.value ?: match.groups[2]?.value
            if (rawNumber != null) {
                parseColombianAmount(rawNumber)?.let { return it }
            }
        }
        val keywordMatch = AMOUNT_AFTER_KEYWORD_REGEX.find(text) ?: return null
        val rawKeywordNumber = keywordMatch.groups[1]?.value ?: return null
        return parseColombianAmount(rawKeywordNumber)
    }

    /**
     * Convierte formatos colombianos como "45.000", "45,000", "45.000,00" o "1.250.000.00" a pesos enteros.
     */
    fun parseColombianAmount(raw: String): Long? {
        var cleaned = raw.trim().replace(" ", "")
        // Si termina en ,00 o .00 (centavos), los removemos
        if (cleaned.endsWith(",00") || cleaned.endsWith(".00")) {
            cleaned = cleaned.dropLast(3)
        }
        val digitsOnly = cleaned.replace(".", "").replace(",", "")
        return digitsOnly.toLongOrNull()
    }

    private fun detectChannel(packageName: String, lowerText: String, isSms: Boolean): PaymentChannel {
        val pkg = packageName.lowercase()
        return when {
            lowerText.contains("bre-b") || lowerText.contains("breb") || lowerText.contains("llave") -> PaymentChannel.BRE_B
            pkg.contains("nequi") || lowerText.contains("nequi") -> PaymentChannel.NEQUI
            pkg.contains("bancolombia") || pkg.contains("todo1") || lowerText.contains("bancolombia") -> PaymentChannel.BANCOLOMBIA
            pkg.contains("daviplata") || lowerText.contains("daviplata") -> PaymentChannel.DAVIPLATA
            isSms -> PaymentChannel.SMS
            else -> PaymentChannel.OTRO
        }
    }

    private fun extractSender(text: String): String? {
        for (pattern in SENDER_PATTERNS) {
            val match = pattern.find(text)
            val candidate = match?.groupValues?.getOrNull(1)?.trim()
            if (!candidate.isNullOrBlank()) {
                return candidate
                    .replace(Regex("""\s+(a tu|por|en|el|la|desde).*$""", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .take(40)
            }
        }
        return null
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
