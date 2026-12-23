package com.licorera.pagosmonitor.parser

import com.licorera.pagosmonitor.service.PaymentIngressProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `parses incoming Bancolombia alert email and ignores outgoing purchase email`() {
        val incomingEmail = NotificationParser.parse(
            packageName = "gmail:alertas@notificacionesbancolombia.com",
            title = "Alertas y Notificaciones",
            text = "Bancolombia le informa Recepcion transferencia por $ 120.000 de Maria Lopez en su cuenta"
        )
        assertNotNull(incomingEmail)
        assertEquals(120_000L, incomingEmail!!.amount)
        assertEquals("Maria Lopez", incomingEmail.sender)
        assertEquals(PaymentChannel.BANCOLOMBIA, incomingEmail.channel)

        val outgoingEmail = NotificationParser.parse(
            packageName = "gmail:alertas@notificacionesbancolombia.com",
            title = "Alertas y Notificaciones",
            text = "Bancolombia le informa Compra por $ 25.000 en Exito"
        )
        assertNull(outgoingEmail)
    }

    @Test
    fun `filters relevant bank emails from unrelated promos`() {
        val bank = NotificationParser.isRelevantEmail(
            from = "alertas@notificacionesbancolombia.com",
            subject = "Alerta Bancolombia",
            body = "Recepcion transferencia"
        )
        val promo = NotificationParser.isRelevantEmail(
            from = "no-reply@uber.com",
            subject = "Tu viaje de hoy",
            body = "Gracias por viajar"
        )
        assertEquals(true, bank)
        assertEquals(false, promo)
    }

    @Test
    fun `parses structured nequi negocios venta exitosa email with bank and method`() {
        val parsed = NotificationParser.parse(
            packageName = "gmail:notificaciones@nequi.com.co",
            title = "Venta exitosa por $200",
            text = """
                Monto: $200
                Estado: Aprobada
                Fecha: 14/12/2026 02:00 AM
                Pagador: Juan Carlos Perez
                Banco: Bancolombia
                Método de pago: Bre-B
            """.trimIndent()
        )
        assertNotNull(parsed)
        assertEquals(200L, parsed!!.amount)
        assertEquals("Juan Carlos Perez", parsed.sender)
        assertEquals(PaymentChannel.BRE_B, parsed.channel)
        assertEquals("Bancolombia · Bre-B", parsed.paymentMethodDetail)
    }

    @Test
    fun `rejects structured email with pending or rejected status`() {
        val pending = NotificationParser.parse(
            packageName = "gmail:notificaciones@nequi.com.co",
            title = "Venta exitosa por $200",
            text = "Monto: $200\nEstado: Pendiente\nPagador: Juan Perez"
        )
        val rejected = NotificationParser.parse(
            packageName = "gmail:notificaciones@nequi.com.co",
            title = "Notificación de pago",
            text = "Monto: $50.000\nEstado: Rechazada\nPagador: Juan Perez"
        )
        assertNull(pending)
        assertNull(rejected)
    }

    @Test
    fun `cross source sender compatibility matches partial names and rejects distinct payers`() {
        assertTrue(PaymentIngressProcessor.sendersAreCompatible("JUAN CARLOS PEREZ", "Juan Perez"))
        assertTrue(PaymentIngressProcessor.sendersAreCompatible("MARIA GOMEZ", "María Gómez"))
        assertTrue(PaymentIngressProcessor.sendersAreCompatible("M*** G***", "María Gómez"))
        assertTrue(PaymentIngressProcessor.sendersAreCompatible("Mar*** Gom***", "María Gómez"))
        assertTrue(PaymentIngressProcessor.sendersAreCompatible("Sin nombre", "Maria Lopez"))
        assertFalse(PaymentIngressProcessor.sendersAreCompatible("Carlos Mendoza", "Laura Gomez"))
    }

    @Test
    fun `parses real nequi bre b email with desde el banco Nubank`() {
        val parsed = NotificationParser.parse(
            packageName = "gmail:notificaciones@nequi.com.co",
            title = "¡Recibiste plata por Bre-B!",
            text = """
                ¡Hola, Mateo Gerónimo Ortiz Cruzate!
                Recibiste 430.000 de Mateo Gerónimo Ortiz Cruzate el 2 de diciembre de 2026 a la 1:51 p.m, desde el banco Nubank. Revisa el detalle en los movimientos de tu app o descarga el comprobante si lo necesitas.
                Si no fuiste tú, fue un error o tienes dudas, escríbenos al chat de nuestra página web: www.nequi.com.co
            """.trimIndent()
        )
        assertNotNull(parsed)
        assertEquals(430_000L, parsed!!.amount)
        assertEquals("Mateo Gerónimo Ortiz Cruzate", parsed.sender)
        assertEquals(PaymentChannel.BRE_B, parsed.channel)
        assertEquals("Nubank", parsed.paymentMethodDetail)
    }

    @Test
    fun `parses gmail app push notification for nequi bre b`() {
        assertTrue(NotificationParser.isRelevantPackage("com.google.android.gm"))
        val parsed = NotificationParser.parse(
            packageName = "com.google.android.gm",
            title = "Nequi",
            text = "¡Recibiste plata por Bre-B!\n¡Hola, Mateo! Recibiste 50.000 de Carlos Andres Perez el 14 de diciembre de 2026, desde el banco Bancolombia."
        )
        assertNotNull(parsed)
        assertEquals(50_000L, parsed!!.amount)
        assertEquals("Carlos Andres Perez", parsed.sender)
        assertEquals(PaymentChannel.BRE_B, parsed.channel)
        assertEquals("Bancolombia", parsed.paymentMethodDetail)
    }

    @Test
    fun `rejects supplier invoices and outgoing business bill payments as OUTGOING_OR_INVOICE`() {
        val electronicInvoice = NotificationParser.classify(
            packageName = "com.google.android.gm",
            title = "Bavaria S.A. - Facturación Electrónica",
            text = "Recibiste una factura electrónica por valor de $ 1.500.000. Adjuntamos documento electrónico."
        )
        assertEquals(NotificationClassification.OUTGOING_OR_INVOICE, electronicInvoice.classification)
        assertNull(electronicInvoice.parsedPayment)

        val supplierPaymentReceipt = NotificationParser.classify(
            packageName = "com.google.android.gm",
            title = "Confirmación de pago",
            text = "¡Gracias! Hemos recibido tu pago por $ 1.500.000 correspondiente al pedido de licores."
        )
        assertEquals(NotificationClassification.OUTGOING_OR_INVOICE, supplierPaymentReceipt.classification)
        assertNull(supplierPaymentReceipt.parsedPayment)

        val psePurchase = NotificationParser.classify(
            packageName = "com.google.android.gm",
            title = "PSE - Transacción aprobada",
            text = "Realizaste un pago por $ 1.500.000 desde tu cuenta Bancolombia a Distribuidora Costa."
        )
        assertEquals(NotificationClassification.OUTGOING_OR_INVOICE, psePurchase.classification)
        assertNull(psePurchase.parsedPayment)
    }

    @Test
    fun `classifies unrelated or informational emails as NON_TRANSACTION`() {
        val newsletter = NotificationParser.classify(
            packageName = "com.google.android.gm",
            title = "Nequi Novedades",
            text = "Conoce los nuevos beneficios de tu tarjeta Nequi para este mes."
        )
        assertEquals(NotificationClassification.NON_TRANSACTION, newsletter.classification)
        assertNull(newsletter.parsedPayment)
    }
}
