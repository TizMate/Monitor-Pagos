package com.licorera.pagosmonitor.service

import android.content.Context
import android.speech.tts.TextToSpeech
import java.text.NumberFormat
import java.util.Locale

class TtsHelper(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    @Volatile
    private var isReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val localeCO = Locale("es", "CO")
            val result = tts?.setLanguage(localeCO)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale("es", "ES"))
            }
            tts?.setSpeechRate(1.05f)
            isReady = true
        }
    }

    fun announcePayment(
        amount: Long,
        channelName: String,
        sender: String = "Sin nombre",
        repeatCount: Int = 1,
        includeSender: Boolean = false
    ) {
        if (!isReady) return
        val formatted = NumberFormat.getNumberInstance(Locale("es", "CO")).format(amount)
        val senderSuffix = if (includeSender && !sender.equals("Sin nombre", ignoreCase = true) && sender.isNotBlank()) {
            ", de $sender"
        } else {
            ""
        }
        val message = "Llegaron $formatted pesos por $channelName$senderSuffix"
        val times = repeatCount.coerceIn(1, 3)
        val baseId = System.currentTimeMillis()

        for (i in 0 until times) {
            if (i > 0) {
                tts?.playSilentUtterance(650L, TextToSpeech.QUEUE_ADD, "pausa_${baseId}_$i")
            }
            tts?.speak(message, TextToSpeech.QUEUE_ADD, null, "pago_${baseId}_$i")
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
