package com.licorera.pagosmonitor.parser

import java.security.MessageDigest

enum class NotificationClassification(val label: String) {
    INCOME("Ingreso"),
    OUTGOING_OR_INVOICE("Egreso / Factura"),
    NON_TRANSACTION("No transacción"),
    SYSTEM_ALERT("Alerta SO")
}

data class ParsedPayment(
    val amount: Long,
    val sender: String,
    val channel: PaymentChannel,
    val dedupHash: String,
    val paymentMethodDetail: String = ""
)

data class ClassificationResult(
    val classification: NotificationClassification,
    val parsedPayment: ParsedPayment?,
    val discardReason: String = ""
)

object NotificationParser {

    private val EMAIL_APP_PACKAGES = setOf(
        "com.google.android.gm",
        "com.google.android.gm.lite",
        "com.android.email",
        "com.microsoft.office.outlook",
        "com.yahoo.mobile.client.android.mail"
    )

    private val KNOWN_BANK_PACKAGES = setOf(
        "com.nequi.MobileApp",
        "com.nequi.negocios",
        "com.todo1.mobile",
        "com.bancolombia.personas",
        "com.bancolombia.alacarta",
        "com.davivienda.daviplataapp",
        "com.licorera.pagosmonitor" // Para pruebas simuladas
    ) + EMAIL_APP_PACKAGES

    // Egresos: envíos, compras, retiros y pagos hechos por el negocio
    private val OUTGOING_PAYMENT_KEYWORDS = listOf(
        "enviaste", "pagaste", "retiraste", "compraste", "transferiste",
        "realizaste un pago", "realizaste una transferencia", "realizaste una compra",
        "hiciste un pago", "hiciste una transferencia", "hiciste una compra",
        "desde su cuenta", "desde tu cuenta",
        "compra aprobada", "compra realizada", "compra por", "retiro por",
        "débito automático", "debito automatico", "cargo a tu cuenta", "cargo a su cuenta",
        "hemos recibido tu pago", "hemos recibido su pago",
        "recibimos tu pago", "recibimos su pago",
        "tu pago fue recibido", "su pago fue recibido",
        "tu pago ha sido recibido", "su pago ha sido recibido",
        "tu pago fue exitoso", "su pago fue exitoso",
        "tu pago ha sido aprobado", "su pago ha sido aprobado",
        "gracias por tu pago", "gracias por su pago",
        "gracias por tu compra", "gracias por su compra",
        "comprobante de tu pago", "resumen de tu compra"
    )

    // Facturación electrónica de proveedores, servicios públicos, órdenes de compra
    private val INVOICE_OR_BILL_KEYWORDS = listOf(
        "factura electrónica", "factura electronica",
        "factura de venta", "facturación electrónica", "facturacion electronica",
        "documento electrónico", "documento electronico",
        "cufe", "acuse de recibo",
        "recibiste una factura", "recibiste tu factura",
        "recibiste un documento", "recibiste un recibo",
        "adjuntamos tu factura", "adjuntamos la factura", "adjunto factura",
        "pago de factura", "pago de tu factura", "pago de su factura",
        "pago de servicio", "cuenta de cobro", "orden de compra",
        "estado de cuenta", "extracto bancario", "tu factura está lista", "tu factura esta lista"
    )

    // Mensajes de seguridad, inicio de sesión, OTP o intentos fallidos (No son ingresos ni egresos efectivos)
    private val AUTH_OR_NON_TX_KEYWORDS = listOf(
        "código", "codigo", "clave dinámica", "clave dinamica", "otp",
        "iniciaste sesión", "iniciaste sesion", "inicio de sesión", "inicio de sesion",
        "verificación", "verificacion",
        "rechazada", "rechazado", "fallida", "fallido", "declinada", "declinado",
        "anulada", "anulado", "reversada", "reversado", "intento de"
    )

    private val INCOMING_KEYWORDS = listOf(
        "recibiste", "te llegaron", "llegaron", "te enviaron",
        "te envió", "te envio", "te envuó",
        "venta exitosa", "te transfirieron",
        "recepción transferencia", "recepcion transferencia",
        "recepción de transferencia", "recepcion de transferencia",
        "transferencia recibida", "abono en tu cuenta", "abono a tu cuenta", "abono por",
        "consignación", "consignacion", "te pagaron",
        "acreditado", "acreditó", "acredito"
    )

    // En notificaciones de apps bancarias directas (no correo abierto), estos avisos cortos también son válidos
    private val DIRECT_BANK_APP_EXTRA_INCOMING = listOf(
        "pago recibido", "pago aprobado", "transacción aprobada", "transaccion aprobada", "abono"
    )

    private val RECOGNIZED_FINANCIAL_ENTITIES_IN_EMAIL = listOf(
        "nequi", "bancolombia", "daviplata", "davivienda", "bbva",
        "bre-b", "breb", "llave", "nubank", "banco", "wompi", "bold", "redeban"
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

    fun isEmailSource(packageName: String): Boolean {
        return packageName in EMAIL_APP_PACKAGES || packageName.startsWith("gmail:", ignoreCase = true)
    }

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
        return RECOGNIZED_FINANCIAL_ENTITIES_IN_EMAIL.any { lower.contains(it) } ||
            INVOICE_OR_BILL_KEYWORDS.any { lower.contains(it) } ||
            OUTGOING_PAYMENT_KEYWORDS.any { lower.contains(it) } ||
            INCOMING_KEYWORDS.any { lower.contains(it) }
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        isSms: Boolean = false
    ): ParsedPayment? {
        return classify(packageName, title, text, isSms).parsedPayment
    }

    fun classify(
        packageName: String,
        title: String,
        text: String,
        isSms: Boolean = false
    ): ClassificationResult {
        val combined = "$title\n$text".trim()
        if (combined.isBlank()) {
            return ClassificationResult(
                classification = NotificationClassification.NON_TRANSACTION,
                parsedPayment = null,
                discardReason = "Notificación vacía"
            )
        }

        val lower = combined.lowercase()
        val fromEmail = isEmailSource(packageName)

        // 1. Detectar facturas electrónicas o cuentas de cobro de proveedores
        val matchedInvoice = INVOICE_OR_BILL_KEYWORDS.firstOrNull { lower.contains(it) }
        if (matchedInvoice != null) {
            return ClassificationResult(
                classification = NotificationClassification.OUTGOING_OR_INVOICE,
                parsedPayment = null,
                discardReason = "Factura o cobro ($matchedInvoice)"
            )
        }

        // 2. Detectar pagos realizados/enviados o compras del negocio
        val matchedOutgoing = OUTGOING_PAYMENT_KEYWORDS.firstOrNull { lower.contains(it) }
        if (matchedOutgoing != null) {
            return ClassificationResult(
                classification = NotificationClassification.OUTGOING_OR_INVOICE,
                parsedPayment = null,
                discardReason = "Pago enviado o compra ($matchedOutgoing)"
            )
        }

        // 3. Detectar OTP, seguridad o transacciones fallidas/rechazadas
        val matchedAuth = AUTH_OR_NON_TX_KEYWORDS.firstOrNull { lower.contains(it) }
        if (matchedAuth != null) {
            return ClassificationResult(
                classification = NotificationClassification.NON_TRANSACTION,
                parsedPayment = null,
                discardReason = "Seguridad o transacción no exitosa ($matchedAuth)"
            )
        }

        // 4. Si viene campo Estado explícito, verificar que no sea pendiente/rechazado
        val statusValue = LABELED_STATUS_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()?.lowercase()
        if (statusValue != null && REJECTED_STATUS_KEYWORDS.any { statusValue.contains(it) }) {
            return ClassificationResult(
                classification = NotificationClassification.NON_TRANSACTION,
                parsedPayment = null,
                discardReason = "Estado no aprobado ($statusValue)"
            )
        }
        if (statusValue == null && lower.contains("estado pendiente")) {
            return ClassificationResult(
                classification = NotificationClassification.NON_TRANSACTION,
                parsedPayment = null,
                discardReason = "Estado pendiente"
            )
        }

        // 5. En correos de Gmail exigir mención de entidad financiera o billetera reconocida
        if (fromEmail && RECOGNIZED_FINANCIAL_ENTITIES_IN_EMAIL.none { lower.contains(it) }) {
            // Si habla de pago/compra sin entidad bancaria receptora reconocida, es recibo externo o no transacción
            val looksLikeExternalPayment = lower.contains("pago") || lower.contains("compra") || lower.contains("total")
            return ClassificationResult(
                classification = if (looksLikeExternalPayment) {
                    NotificationClassification.OUTGOING_OR_INVOICE
                } else {
                    NotificationClassification.NON_TRANSACTION
                },
                parsedPayment = null,
                discardReason = if (looksLikeExternalPayment) {
                    "Comprobante externo sin banco receptor"
                } else {
                    "Correo no relacionado con pagos recibidos"
                }
            )
        }

        // 6. Confirmar palabra clave de ingreso real
        val hasIncomingKeyword = INCOMING_KEYWORDS.any { lower.contains(it) } ||
            (!fromEmail && DIRECT_BANK_APP_EXTRA_INCOMING.any { lower.contains(it) }) ||
            (fromEmail && statusValue != null && (statusValue.contains("aprobad") || statusValue.contains("exitos")) &&
                (lower.contains("venta exitosa") || lower.contains("pagador")))

        if (!hasIncomingKeyword) {
            return ClassificationResult(
                classification = NotificationClassification.NON_TRANSACTION,
                parsedPayment = null,
                discardReason = "Sin patrón de ingreso recibido"
            )
        }

        val amount = extractAmount(combined)
        if (amount == null || amount < 1L) {
            return ClassificationResult(
                classification = NotificationClassification.NON_TRANSACTION,
                parsedPayment = null,
                discardReason = "No se encontró monto válido"
            )
        }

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

        return ClassificationResult(
            classification = NotificationClassification.INCOME,
            parsedPayment = ParsedPayment(
                amount = amount,
                sender = sender,
                channel = channel,
                dedupHash = hash,
                paymentMethodDetail = detail
            ),
            discardReason = ""
        )
    }

    private fun extractAmount(text: String): Long? {
        LABELED_AMOUNT_REGEX.find(text)?.groupValues?.getOrNull(1)?.let { labeled ->
            parseColombianAmount(labeled)?.let { return it }
        }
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

        if (lowerText.contains("bre-b") || lowerText.contains("breb") || lowerText.contains("llave")) {
            return PaymentChannel.BRE_B
        }

        if (bankAndMethod.isNotBlank()) {
            return when {
                bankAndMethod.contains("bancolombia") -> PaymentChannel.BANCOLOMBIA
                bankAndMethod.contains("daviplata") -> PaymentChannel.DAVIPLATA
                bankAndMethod.contains("nequi") -> PaymentChannel.NEQUI
                else -> PaymentChannel.OTRO
            }
        }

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
