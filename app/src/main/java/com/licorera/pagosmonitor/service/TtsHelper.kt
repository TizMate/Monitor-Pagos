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

    fun announcePayment(amount: Long, channelName: String) {
        if (!isReady) return
        val formatted = NumberFormat.getNumberInstance(Locale("es", "CO")).format(amount)
        val message = "Llegaron $formatted pesos por $channelName"
        tts?.speak(message, TextToSpeech.QUEUE_ADD, null, "pago_${System.currentTimeMillis()}")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
