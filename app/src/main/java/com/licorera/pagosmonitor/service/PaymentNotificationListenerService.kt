package com.licorera.pagosmonitor.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.licorera.pagosmonitor.parser.NotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PaymentNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ttsHelper: TtsHelper? = null

    override fun onCreate() {
        super.onCreate()
        ttsHelper = TtsHelper(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (!NotificationParser.isRelevantPackage(pkg)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val text = (bigText ?: normalText).orEmpty()

        if (title.isBlank() && text.isBlank()) return

        serviceScope.launch {
            PaymentIngressProcessor.process(
                context = applicationContext,
                packageName = pkg,
                title = title,
                text = text,
                isSms = false,
                ttsHelper = ttsHelper
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ttsHelper?.shutdown()
        ttsHelper = null
        serviceScope.cancel()
    }
}
