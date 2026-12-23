package com.licorera.pagosmonitor.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("monitor_pagos_prefs", Context.MODE_PRIVATE)

    var isTtsEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply()

    /** Número de veces que se anuncia cada pago recibido por voz (1..3). */
    var ttsRepeatCount: Int
        get() = prefs.getInt(KEY_TTS_REPEAT_COUNT, 1).coerceIn(1, 3)
        set(value) = prefs.edit().putInt(KEY_TTS_REPEAT_COUNT, value.coerceIn(1, 3)).apply()

    /** Si debe leer también el nombre del remitente (cuando esté disponible). */
    var ttsAnnounceSender: Boolean
        get() = prefs.getBoolean(KEY_TTS_ANNOUNCE_SENDER, false)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ANNOUNCE_SENDER, value).apply()

    /** Monto mínimo en COP para reproducir anuncio TTS (0 = anunciar todos). */
    var ttsMinAmount: Long
        get() = prefs.getLong(KEY_TTS_MIN_AMOUNT, 0L).coerceAtLeast(0L)
        set(value) = prefs.edit().putLong(KEY_TTS_MIN_AMOUNT, value.coerceAtLeast(0L)).apply()

    /** Horario de No Molestar (silencia el TTS pero sigue registrando pagos en Monitor/Finanzas). */
    var isDndEnabled: Boolean
        get() = prefs.getBoolean(KEY_DND_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_DND_ENABLED, value).apply()

    var dndStartHour: Int
        get() = prefs.getInt(KEY_DND_START_HOUR, DEFAULT_DND_START_HOUR).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_DND_START_HOUR, value.coerceIn(0, 23)).apply()

    var dndEndHour: Int
        get() = prefs.getInt(KEY_DND_END_HOUR, DEFAULT_DND_END_HOUR).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_DND_END_HOUR, value.coerceIn(0, 23)).apply()

    /** Ventana en minutos para alertar "Monto repetido reciente" en el Monitor (1..15). */
    var duplicateAlertMinutes: Int
        get() = prefs.getInt(KEY_DUPLICATE_ALERT_MINUTES, DEFAULT_DUPLICATE_ALERT_MINUTES).coerceIn(1, 15)
        set(value) = prefs.edit().putInt(KEY_DUPLICATE_ALERT_MINUTES, value.coerceIn(1, 15)).apply()

    var isSmsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SMS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SMS_ENABLED, value).apply()

    var isGmailNotificationEnabled: Boolean
        get() = prefs.getBoolean(KEY_GMAIL_NOTIF_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_GMAIL_NOTIF_ENABLED, value).apply()

    /** Hora de inicio de jornada comercial (0..23), por defecto 16 (4:00 PM). */
    var shiftStartHour: Int
        get() = prefs.getInt(KEY_SHIFT_START_HOUR, DEFAULT_SHIFT_START_HOUR).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_SHIFT_START_HOUR, value.coerceIn(0, 23)).apply()

    /** Hora de fin de jornada comercial (0..23), por defecto 5 (5:00 AM del día siguiente). */
    var shiftEndHour: Int
        get() = prefs.getInt(KEY_SHIFT_END_HOUR, DEFAULT_SHIFT_END_HOUR).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_SHIFT_END_HOUR, value.coerceIn(0, 23)).apply()

    companion object {
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_TTS_REPEAT_COUNT = "tts_repeat_count"
        private const val KEY_TTS_ANNOUNCE_SENDER = "tts_announce_sender"
        private const val KEY_TTS_MIN_AMOUNT = "tts_min_amount"
        private const val KEY_DND_ENABLED = "dnd_enabled"
        private const val KEY_DND_START_HOUR = "dnd_start_hour"
        private const val KEY_DND_END_HOUR = "dnd_end_hour"
        private const val KEY_DUPLICATE_ALERT_MINUTES = "duplicate_alert_minutes"
        private const val KEY_SMS_ENABLED = "sms_enabled"
        private const val KEY_GMAIL_NOTIF_ENABLED = "gmail_notif_enabled"
        private const val KEY_SHIFT_START_HOUR = "shift_start_hour"
        private const val KEY_SHIFT_END_HOUR = "shift_end_hour"

        const val DEFAULT_SHIFT_START_HOUR = 16
        const val DEFAULT_SHIFT_END_HOUR = 5
        const val DEFAULT_DND_START_HOUR = 6
        const val DEFAULT_DND_END_HOUR = 15
        const val DEFAULT_DUPLICATE_ALERT_MINUTES = 2
    }
}
