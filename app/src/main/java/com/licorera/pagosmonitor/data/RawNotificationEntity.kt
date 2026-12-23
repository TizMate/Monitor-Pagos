package com.licorera.pagosmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "raw_notifications")
data class RawNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val parsedAsPayment: Boolean,
    val classification: String = "NON_TRANSACTION",
    val discardReason: String = ""
)
