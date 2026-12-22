package com.licorera.pagosmonitor.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.licorera.pagosmonitor.data.PreferencesManager
import com.licorera.pagosmonitor.parser.NotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PaymentNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ttsHelper: TtsHelper? = null

    override fun onCreate() {
        super.onCreate()
        ttsHelper = TtsHelper(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isListenerConnected.value = true
        // Revisar notificaciones recientes ya presentes en la barra (últimos 5 min) por si llegaron mientras reconectaba
        serviceScope.launch {
            val cutoff = System.currentTimeMillis() - 5 * 60 * 1000L
            val active = runCatching { activeNotifications }.getOrNull().orEmpty()
            for (sbn in active) {
                if (sbn.postTime >= cutoff) {
                    handleStatusBarNotification(sbn, announceTts = false)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isListenerConnected.value = false
        runCatching {
            requestRebind(ComponentName(applicationContext, PaymentNotificationListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        serviceScope.launch {
            handleStatusBarNotification(sbn, announceTts = true)
        }
    }

    private suspend fun handleStatusBarNotification(
        sbn: StatusBarNotification,
        announceTts: Boolean
    ) {
        val pkg = sbn.packageName ?: return
        if (!NotificationParser.isRelevantPackage(pkg)) return

        val isEmailPkg = NotificationPayloadExtractor.isEmailAppPackage(pkg)
        if (isEmailPkg && !PreferencesManager(applicationContext).isGmailNotificationEnabled) {
            return
        }

        val notification = sbn.notification ?: return
        val payload = NotificationPayloadExtractor.extract(notification) ?: return

        if (payload.isRedactedBySystem) {
            PaymentIngressProcessor.recordSystemWarning(
                context = applicationContext,
                packageName = pkg,
                title = payload.title.ifBlank { "Notificación oculta por Android" },
                warning = "Android ocultó el contenido sensible. Desactiva 'Notificaciones mejoradas' o permite mostrar contenido sensible en notificaciones."
            )
            return
        }

        PaymentIngressProcessor.process(
            context = applicationContext,
            packageName = pkg,
            title = payload.title,
            text = payload.body,
            isSms = false,
            isEmail = isEmailPkg,
            notificationKey = "${sbn.key}|${sbn.postTime}",
            ttsHelper = if (announceTts) ttsHelper else null
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        _isListenerConnected.value = false
        ttsHelper?.shutdown()
        ttsHelper = null
        serviceScope.cancel()
    }

    companion object {
        const val GMAIL_PACKAGE = "com.google.android.gm"

        private val _isListenerConnected = MutableStateFlow(false)
        val isListenerConnected: StateFlow<Boolean> = _isListenerConnected

        fun isPermissionGranted(context: Context): Boolean {
            val cn = ComponentName(context, PaymentNotificationListenerService::class.java)
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            return flat?.contains(cn.flattenToString()) == true
        }

        fun ensureServiceBound(context: Context, forceToggleComponent: Boolean = false) {
            if (!isPermissionGranted(context)) return
            val cn = ComponentName(context, PaymentNotificationListenerService::class.java)
            if (forceToggleComponent) {
                runCatching {
                    val pm = context.packageManager
                    pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            runCatching { requestRebind(cn) }
        }
    }
}
