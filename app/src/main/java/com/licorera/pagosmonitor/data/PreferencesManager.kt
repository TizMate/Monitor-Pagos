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

    var gmailEmail: String
        get() = prefs.getString(KEY_GMAIL_EMAIL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_GMAIL_EMAIL, value.trim()).apply()

    var gmailAppPassword: String
        get() = prefs.getString(KEY_GMAIL_APP_PASSWORD, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_GMAIL_APP_PASSWORD, value.replace(" ", "")).apply()

    var isGmailSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_GMAIL_SYNC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_GMAIL_SYNC_ENABLED, value).apply()

    var lastSeenGmailUid: Long
        get() = prefs.getLong(KEY_GMAIL_LAST_UID, -1L)
        set(value) = prefs.edit().putLong(KEY_GMAIL_LAST_UID, value).apply()

    var gmailUidValidity: Long
        get() = prefs.getLong(KEY_GMAIL_UID_VALIDITY, -1L)
        set(value) = prefs.edit().putLong(KEY_GMAIL_UID_VALIDITY, value).apply()

    companion object {
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_SMS_ENABLED = "sms_enabled"
        private const val KEY_GMAIL_NOTIF_ENABLED = "gmail_notif_enabled"
        private const val KEY_SHIFT_START_HOUR = "shift_start_hour"
        private const val KEY_SHIFT_END_HOUR = "shift_end_hour"
        private const val KEY_GMAIL_EMAIL = "gmail_email"
        private const val KEY_GMAIL_APP_PASSWORD = "gmail_app_password"
        private const val KEY_GMAIL_SYNC_ENABLED = "gmail_sync_enabled"
        private const val KEY_GMAIL_LAST_UID = "gmail_last_uid"
        private const val KEY_GMAIL_UID_VALIDITY = "gmail_uid_validity"

        const val DEFAULT_SHIFT_START_HOUR = 16
        const val DEFAULT_SHIFT_END_HOUR = 5
    }
}
