package com.licorera.pagosmonitor.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailSecurityVerifierTest {

    @Test
    fun `accepts official nequi email with valid dkim and dmarc pass`() {
        val result = EmailSecurityVerifier.verify(
            fromAddress = "notificaciones@nequi.com.co",
            authenticationResultsHeaders = listOf(
                "mx.google.com; dkim=pass header.i=@notificaciones.nequi.com.co header.s=smtp1 header.b=pYBrzO4M; spf=pass (google.com: domain of ib_bounces-mateortizdj1234=gmail.com@notificaciones.nequi.com.co designates 83.166.78.64 as permitted sender) smtp.mailfrom=\"ib_bounces-mateortizdj1234=gmail.com@notificaciones.nequi.com.co\"; dmarc=pass (p=REJECT sp=REJECT dis=NONE) header.from=nequi.com.co"
            )
        )
        assertTrue(result.isTrusted)
    }

    @Test
    fun `rejects spoofed nequi email when spf or dkim fails`() {
        val result = EmailSecurityVerifier.verify(
            fromAddress = "notificaciones@nequi.com.co",
            authenticationResultsHeaders = listOf(
                "mx.google.com; dkim=fail header.i=@nequi.com.co; spf=softfail smtp.mailfrom=attacker@spam.xyz; dmarc=fail"
            )
        )
        assertFalse(result.isTrusted)
    }

    @Test
    fun `rejects lookalike phishing domain even if dkim passes`() {
        val result = EmailSecurityVerifier.verify(
            fromAddress = "notificaciones@alerta-nequi.com.co",
            authenticationResultsHeaders = listOf(
                "mx.google.com; dkim=pass header.i=@alerta-nequi.com.co; dmarc=pass"
            )
        )
        assertFalse(result.isTrusted)
    }

    @Test
    fun `rejects email missing authentication results headers`() {
        val result = EmailSecurityVerifier.verify(
            fromAddress = "notificaciones@nequi.com.co",
            authenticationResultsHeaders = emptyList()
        )
        assertFalse(result.isTrusted)
    }
}
