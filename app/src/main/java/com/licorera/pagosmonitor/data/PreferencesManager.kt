package com.licorera.pagosmonitor.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("monitor_pagos_prefs", Context.MODE_PRIVATE)

    var isTtsEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply()

    var isSmsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SMS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SMS_ENABLED, value).apply()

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
        private const val KEY_SMS_ENABLED = "sms_enabled"
        private const val KEY_SHIFT_START_HOUR = "shift_start_hour"
        private const val KEY_SHIFT_END_HOUR = "shift_end_hour"

        const val DEFAULT_SHIFT_START_HOUR = 16
        const val DEFAULT_SHIFT_END_HOUR = 5
    }
}
