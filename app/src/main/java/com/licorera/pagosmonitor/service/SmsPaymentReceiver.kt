package com.licorera.pagosmonitor.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.licorera.pagosmonitor.data.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsPaymentReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!PreferencesManager(context).isSmsEnabled) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val senderAddress = messages.firstOrNull()?.displayOriginatingAddress ?: "SMS"
        val fullBody = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        if (fullBody.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PaymentIngressProcessor.process(
                    context = context.applicationContext,
                    packageName = "sms:$senderAddress",
                    title = "SMS de $senderAddress",
                    text = fullBody,
                    isSms = true,
                    ttsHelper = null
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
