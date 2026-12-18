package com.licorera.pagosmonitor.service

data class EmailSecurityResult(
    val isTrusted: Boolean,
    val reason: String
)

/**
 * Verifica que el correo provenga de un dominio bancario oficial y haya pasado
 * la autenticación criptográfica SPF / DKIM / DMARC reportada por Google en
 * el encabezado Authentication-Results (protección anti-phishing / anti-spoofing).
 */
object EmailSecurityVerifier {

    private val OFFICIAL_DOMAINS = setOf(
        "nequi.com.co",
        "nequi.co",
        "notificacionesbancolombia.com",
        "bancolombia.com.co",
        "davivienda.com",
        "daviplata.com",
        "bbva.com.co",
        "wompi.co"
    )

    private val FAILURE_TOKENS = listOf(
        "spf=fail",
        "spf=softfail",
        "spf=permerror",
        "dkim=fail",
        "dmarc=fail"
    )

    private val DKIM_DOMAIN_REGEX = Regex("""header\.(?:d|i)=([^\s;]+)""", RegexOption.IGNORE_CASE)
    private val SPF_MAILFROM_REGEX = Regex("""smtp\.mailfrom=([^\s;]+)""", RegexOption.IGNORE_CASE)

    fun verify(
        fromAddress: String,
        authenticationResultsHeaders: List<String>
    ): EmailSecurityResult {
        val cleanEmail = fromAddress.trim().lowercase()
        val domain = cleanEmail.substringAfter('@', "")
        if (domain.isBlank() || !isOfficialDomain(domain)) {
            return EmailSecurityResult(
                isTrusted = false,
                reason = "Remitente no pertenece a dominio bancario oficial ($domain)"
            )
        }

        if (authenticationResultsHeaders.isEmpty()) {
            return EmailSecurityResult(
                isTrusted = false,
                reason = "Falta encabezado Authentication-Results de verificación"
            )
        }

        val combinedHeaders = authenticationResultsHeaders.joinToString(" ").lowercase()

        val failedToken = FAILURE_TOKENS.firstOrNull { combinedHeaders.contains(it) }
        if (failedToken != null) {
            return EmailSecurityResult(
                isTrusted = false,
                reason = "Fallo de autenticación de correo ($failedToken)"
            )
        }

        val dmarcPass = combinedHeaders.contains("dmarc=pass")
        val dkimPass = combinedHeaders.contains("dkim=pass") && hasAlignedDkimDomain(combinedHeaders)
        val spfPass = combinedHeaders.contains("spf=pass") && hasAlignedSpfDomain(combinedHeaders)

        return if (dmarcPass || dkimPass || spfPass) {
            EmailSecurityResult(isTrusted = true, reason = "Autenticado (SPF/DKIM/DMARC)")
        } else {
            EmailSecurityResult(
                isTrusted = false,
                reason = "No se confirmó DKIM/SPF/DMARC válido para dominio oficial"
            )
        }
    }

    fun isOfficialDomain(domainOrEmail: String): Boolean {
        val clean = domainOrEmail.trim().lowercase().substringAfter('@')
        if (clean.isBlank()) return false
        return OFFICIAL_DOMAINS.any { allowed ->
            clean == allowed || clean.endsWith(".$allowed")
        }
    }

    private fun hasAlignedDkimDomain(headersLower: String): Boolean {
        val matches = DKIM_DOMAIN_REGEX.findAll(headersLower).toList()
        if (matches.isEmpty()) return false
        return matches.any { match ->
            val raw = match.groupValues[1].trim().trim('"', '\'').trimStart('@')
            isOfficialDomain(raw)
        }
    }

    private fun hasAlignedSpfDomain(headersLower: String): Boolean {
        val matches = SPF_MAILFROM_REGEX.findAll(headersLower).toList()
        if (matches.isEmpty()) return false
        return matches.any { match ->
            val raw = match.groupValues[1].trim().trim('"', '\'')
            isOfficialDomain(raw)
        }
    }
}
