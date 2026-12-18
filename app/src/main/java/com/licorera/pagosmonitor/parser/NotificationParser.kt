package com.licorera.pagosmonitor.parser

import java.security.MessageDigest

data class ParsedPayment(
    val amount: Long,
    val sender: String,
    val channel: PaymentChannel,
    val dedupHash: String,
    val paymentMethodDetail: String = ""
)

object NotificationParser {

    private val KNOWN_BANK_PACKAGES = setOf(
        "com.nequi.MobileApp",
        "com.nequi.negocios",
        "com.todo1.mobile",
        "com.bancolombia.personas",
        "com.bancolombia.alacarta",
        "com.davivienda.daviplataapp",
        "com.google.android.gm",
        "com.google.android.gm.lite",
        "com.android.email",
        "com.microsoft.office.outlook",
        "com.yahoo.mobile.client.android.mail",
        "com.licorera.pagosmonitor" // Para pruebas simuladas
    )

    private val OUTGOING_OR_AUTH_KEYWORDS = listOf(
        "enviaste", "pagaste", "retiraste", "compraste", "transferiste",
        "realizaste un pago", "realizaste una transferencia", "desde su cuenta", "desde tu cuenta",
        "código", "codigo", "clave dinámica", "clave dinamica", "otp",
        "iniciaste sesión", "iniciaste sesion", "verificación", "verificacion",
        "rechazada", "rechazado", "fallida", "fallido", "declinada", "declinado",
        "anulada", "anulado", "reversada", "reversado", "intento de"
    )

    private val INCOMING_KEYWORDS = listOf(
        "recibiste", "te llegaron", "llegaron", "te enviaron",
        "te envió", "te envio", "te envuó",
        "venta exitosa", "pago aprobado", "transacción aprobada", "transaccion aprobada",
        "te transfirieron", "recepción", "recepcion",
        "transferencia recibida", "pago recibido", "abono", "consignación",
        "consignacion", "te pagaron", "ingreso", "acreditado", "acreditó", "acredito"
    )

    private val EMAIL_RELEVANCE_KEYWORDS = listOf(
        "nequi", "bancolombia", "daviplata", "davivienda", "bbva", "bre-b", "breb", "llave",
        "banco", "transferencia", "recepción", "recepcion", "abono", "consignación",
        "consignacion", "recibiste", "te llegaron", "te enviaron", "te envió",
        "venta exitosa", "pago aprobado", "pagador"
    )

    private val REJECTED_STATUS_KEYWORDS = listOf(
        "pendiente", "rechazad", "declinad", "fallid", "anulad", "reversad", "cancelad", "error"
    )

    private val AMOUNT_REGEX = Regex("""\$\s*([\d.,]+)|([\d]{1,3}(?:[.,]\d{3})+)(?:[.,]\d{2})?""")
    private val AMOUNT_AFTER_KEYWORD_REGEX = Regex(
        """(?:te envi[oó]|te envu[oó]|te llegaron|recibiste|te enviaron|venta exitosa(?:\s+por)?|por)\s+\$?\s*([\d.,]+)""",
        RegexOption.IGNORE_CASE
    )
    private val LABELED_AMOUNT_REGEX = Regex(
        """(?:monto|valor(?:\s+total)?)\s*[:\-]\s*\$?\s*([\d.,]+)""",
        RegexOption.IGNORE_CASE
    )
    private val LABELED_STATUS_REGEX = Regex(
        """estado\s*[:\-]\s*([^\n\r|]+)""",
        RegexOption.IGNORE_CASE
    )
    private val LABELED_PAYER_REGEX = Regex(
        """(?:pagador|cliente|nombre\s+del\s+pagador|remitente)\s*[:\-]\s*([^\n\r|]+)""",
        RegexOption.IGNORE_CASE
    )
    private val LABELED_BANK_REGEX = Regex(
        """(?:banco(?:\s+origen)?|entidad)\s*[:\-]\s*([^\n\r|]+)""",
        RegexOption.IGNORE_CASE
    )
    private val LABELED_METHOD_REGEX = Regex(
        """(?:m[eé]todo\s+de\s+pago|medio\s+de\s+pago)\s*[:\-]\s*([^\n\r|]+)""",
        RegexOption.IGNORE_CASE
    )
    private val FROM_BANK_PHRASE_REGEX = Regex(
        """desde\s+el\s+banco\s+([A-Za-zÁÉÍÓÚÑáéíóúñ0-9\s]{2,30}?)(?=[.,\n\r]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val NON_SENDER_TOKENS = setOf(
        "bre-b", "breb", "nequi", "bancolombia", "daviplata", "llave", "qr", "pse"
    )

    private val SENDER_PATTERNS = listOf(
        Regex(
            """(?:recibiste|te llegaron|llegaron)\s+\$?\s*[\d.,]+\s+de\s+([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,60}?)(?=\s+(?:el|a tu|por|en|desde|,|\.)|$)""",
            RegexOption.IGNORE_CASE
        ),
        Regex("""([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,60})\s+te\s+envi[oó]""", RegexOption.IGNORE_CASE),
        Regex("""([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,60})\s+te\s+envu[oó]""", RegexOption.IGNORE_CASE),
        Regex("""(?:de|por|enviado por|remitente[:\s]+)\s+([A-ZÁÉÍÓÚÑ][A-Za-záéíóúñÁÉÍÓÚÑ\s]{2,60})""")
    )

    fun isRelevantPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return packageName in KNOWN_BANK_PACKAGES ||
            lower.contains("nequi") ||
            lower.contains("bancolombia") ||
            lower.contains("daviplata") ||
            lower.contains("breb")
    }

    fun isRelevantEmail(from: String, subject: String, body: String): Boolean {
        val lower = "$from $subject $body".lowercase()
        return EMAIL_RELEVANCE_KEYWORDS.any { lower.contains(it) }
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        isSms: Boolean = false
    ): ParsedPayment? {
        val combined = "$title\n$text".trim()
        if (combined.isBlank()) return null

        val lower = combined.lowercase()

        // Descartar egresos o mensajes de seguridad/OTP/rechazos
        if (OUTGOING_OR_AUTH_KEYWORDS.any { lower.contains(it) }) {
            return null
        }

        // Si viene campo Estado explícito, verificar que no sea pendiente/rechazado
        val statusValue = LABELED_STATUS_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()?.lowercase()
        if (statusValue != null && REJECTED_STATUS_KEYWORDS.any { statusValue.contains(it) }) {
            return null
        }
        if (statusValue == null && lower.contains("estado pendiente")) {
            return null
        }

        // Debe contener alguna palabra clave de ingreso
        val hasIncomingKeyword = INCOMING_KEYWORDS.any { lower.contains(it) }
        if (!hasIncomingKeyword) {
            return null
        }

        val amount = extractAmount(combined) ?: return null
        if (amount < 1L) return null

        val labeledBank = cleanFieldValue(LABELED_BANK_REGEX.find(combined)?.groupValues?.getOrNull(1))
            ?: cleanFieldValue(FROM_BANK_PHRASE_REGEX.find(combined)?.groupValues?.getOrNull(1))
        val labeledMethod = cleanFieldValue(LABELED_METHOD_REGEX.find(combined)?.groupValues?.getOrNull(1))
        val channel = detectChannel(packageName, lower, labeledBank, labeledMethod, isSms)

        val labeledPayer = cleanFieldValue(LABELED_PAYER_REGEX.find(combined)?.groupValues?.getOrNull(1))
        val sender = labeledPayer
            ?: extractSender(text)
            ?: extractSender(combined)
            ?: "Sin nombre"

        val detail = listOfNotNull(labeledBank, labeledMethod)
            .distinctBy { it.lowercase() }
            .joinToString(" · ")
            .take(50)

        val hash = sha256("${channel.name}|$amount|$combined")

        return ParsedPayment(
            amount = amount,
            sender = sender,
            channel = channel,
            dedupHash = hash,
            paymentMethodDetail = detail
        )
    }

    private fun extractAmount(text: String): Long? {
        // 1. Campo etiquetado explícito (Monto: $200 / Valor: $45.000)
        LABELED_AMOUNT_REGEX.find(text)?.groupValues?.getOrNull(1)?.let { labeled ->
            parseColombianAmount(labeled)?.let { return it }
        }
        // 2. Monto con símbolo $ o formato de miles
        val match = AMOUNT_REGEX.find(text)
        if (match != null) {
            val rawNumber = match.groups[1]?.value ?: match.groups[2]?.value
            if (rawNumber != null) {
                parseColombianAmount(rawNumber)?.let { return it }
            }
        }
        // 3. Monto inmediato después de palabra clave (ej. "te envió 100")
        val keywordMatch = AMOUNT_AFTER_KEYWORD_REGEX.find(text) ?: return null
        val rawKeywordNumber = keywordMatch.groups[1]?.value ?: return null
        return parseColombianAmount(rawKeywordNumber)
    }

    /**
     * Convierte formatos colombianos como "45.000", "45,000", "45.000,00" o "1.250.000.00" a pesos enteros.
     */
    fun parseColombianAmount(raw: String): Long? {
        var cleaned = raw.trim().replace(" ", "")
        if (cleaned.endsWith(",00") || cleaned.endsWith(".00")) {
            cleaned = cleaned.dropLast(3)
        }
        val digitsOnly = cleaned.replace(".", "").replace(",", "")
        return digitsOnly.toLongOrNull()
    }

    private fun detectChannel(
        packageName: String,
        lowerText: String,
        labeledBank: String?,
        labeledMethod: String?,
        isSms: Boolean
    ): PaymentChannel {
        val bankAndMethod = listOfNotNull(labeledBank, labeledMethod).joinToString(" ").lowercase()
        val pkg = packageName.lowercase()

        // Prioridad 1: si la frase o asunto menciona Bre-B / Llave, es canal BRE_B (conservando el banco en paymentMethodDetail)
        if (lowerText.contains("bre-b") || lowerText.contains("breb") || lowerText.contains("llave")) {
            return PaymentChannel.BRE_B
        }

        // Prioridad 2: si hay campo Banco / Método de pago explícito
        if (bankAndMethod.isNotBlank()) {
            return when {
                bankAndMethod.contains("bancolombia") -> PaymentChannel.BANCOLOMBIA
                bankAndMethod.contains("daviplata") -> PaymentChannel.DAVIPLATA
                bankAndMethod.contains("nequi") -> PaymentChannel.NEQUI
                else -> PaymentChannel.OTRO
            }
        }

        // Prioridad 3: inferencia general del paquete o texto
        return when {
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
                val cleaned = candidate
                    .replace(Regex("""\s+(a tu|por|en|el|la|desde).*$""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                    .take(50)
                if (cleaned.lowercase() !in NON_SENDER_TOKENS && cleaned.length >= 2) {
                    return cleaned
                }
            }
        }
        return null
    }

    private fun cleanFieldValue(raw: String?): String? {
        val cleaned = raw
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?.take(40)
        return if (cleaned.isNullOrBlank()) null else cleaned
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
