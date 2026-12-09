package com.licorera.pagosmonitor.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    @Test
    fun `parses real Nequi small transfer without dollar sign`() {
        val parsed = NotificationParser.parse(
            packageName = "com.nequi.MobileApp",
            title = "Nequi",
            text = "AURI CRUZATE te envió 100, lo mejor!"
        )
        assertNotNull(parsed)
        assertEquals(100L, parsed!!.amount)
        assertEquals("AURI CRUZATE", parsed.sender)
        assertEquals(PaymentChannel.NEQUI, parsed.channel)
    }

    @Test
    fun `parses formatted Colombian amount with dollar sign`() {
        val parsed = NotificationParser.parse(
            packageName = "com.todo1.mobile",
            title = "Bancolombia",
            text = "Recibiste una transferencia por $ 45.000 de Laura Gomez"
        )
        assertNotNull(parsed)
        assertEquals(45_000L, parsed!!.amount)
        assertEquals("Laura Gomez", parsed.sender)
        assertEquals(PaymentChannel.BANCOLOMBIA, parsed.channel)
    }

    @Test
    fun `ignores outgoing transfers and OTP messages`() {
        val outgoing = NotificationParser.parse(
            packageName = "com.nequi.MobileApp",
            title = "Nequi",
            text = "Enviaste $ 20.000 a Pedro"
        )
        val otp = NotificationParser.parse(
            packageName = "com.nequi.MobileApp",
            title = "Nequi",
            text = "Tu código dinámico es 458912"
        )
        assertNull(outgoing)
        assertNull(otp)
    }
}
