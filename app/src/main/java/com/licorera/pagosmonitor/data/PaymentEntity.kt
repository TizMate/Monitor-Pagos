package com.licorera.pagosmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val sender: String,
    val channel: String,
    val rawTitle: String,
    val rawText: String,
    val packageName: String,
    val timestampMillis: Long,
    val isDispatched: Boolean = false,
    val dispatchedAtMillis: Long? = null,
    val dedupHash: String,
    val paymentMethodDetail: String = "",
    val isDeleted: Boolean = false,
    val deletedAtMillis: Long? = null
)
