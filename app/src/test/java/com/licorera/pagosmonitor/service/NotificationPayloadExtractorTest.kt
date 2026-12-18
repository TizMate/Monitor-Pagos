package com.licorera.pagosmonitor.service

import com.licorera.pagosmonitor.parser.NotificationParser
import com.licorera.pagosmonitor.parser.PaymentChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPayloadExtractorTest {

    @Test
    fun `discards empty group summary that only has generic count`() {
        val result = NotificationPayloadExtractor.combineFields(
            isGroupSummary = true,
            rawTitle = "mateo@gmail.com",
            normalText = "3 mensajes nuevos"
        )
        assertNull(result)
    }

    @Test
    fun `preserves group summary when inbox textLines carry payment details`() {
        val payload = NotificationPayloadExtractor.combineFields(
            isGroupSummary = true,
            rawTitle = "mateo@gmail.com",
            normalText = "2 mensajes nuevos",
            textLines = listOf(
                "Nequi ¡Recibiste plata por Bre-B! Recibiste 65.000 de Maria Fernanda Lopez el 15 de diciembre, desde el banco Bancolombia."
            )
        )
        assertNotNull(payload)
        assertFalse(payload!!.isRedactedBySystem)

        val parsed = NotificationParser.parse(
            packageName = "com.google.android.gm",
            title = payload.title,
            text = payload.body
        )
        assertNotNull(parsed)
        assertEquals(65_000L, parsed!!.amount)
        assertEquals("Maria Fernanda Lopez", parsed.sender)
        assertEquals(PaymentChannel.BRE_B, parsed.channel)
        assertEquals("Bancolombia", parsed.paymentMethodDetail)
    }

    @Test
    fun `extracts MessagingStyle lines when standard bigText is absent`() {
        val payload = NotificationPayloadExtractor.combineFields(
            isGroupSummary = false,
            convTitle = "notificaciones@nequi.com.co",
            messagingLines = listOf(
                "Nequi: Venta exitosa por $120.000\nPagador: Jorge Eliecer Diaz\nBanco: Davivienda"
            )
        )
        assertNotNull(payload)
        val parsed = NotificationParser.parse(
            packageName = "com.google.android.gm",
            title = payload!!.title,
            text = payload.body
        )
        assertNotNull(parsed)
        assertEquals(120_000L, parsed!!.amount)
        assertEquals("Jorge Eliecer Diaz", parsed.sender)
    }

    @Test
    fun `detects Android 15 redacted sensitive notification text`() {
        val payload = NotificationPayloadExtractor.combineFields(
            isGroupSummary = false,
            rawTitle = "Gmail",
            normalText = "Sensitive notification content hidden"
        )
        assertNotNull(payload)
        assertTrue(payload!!.isRedactedBySystem)
    }
}
