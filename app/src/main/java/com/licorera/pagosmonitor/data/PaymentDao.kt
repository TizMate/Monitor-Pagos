package com.licorera.pagosmonitor.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Query("SELECT * FROM payments WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    fun observeActivePayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE isDeleted = 1 ORDER BY deletedAtMillis DESC, timestampMillis DESC")
    fun observeDeletedPayments(): Flow<List<PaymentEntity>>

    @Insert
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Query("SELECT COUNT(*) FROM payments WHERE isDeleted = 0 AND dedupHash = :hash AND timestampMillis >= :sinceMillis")
    suspend fun countRecentDuplicate(hash: String, sinceMillis: Long): Int

    @Query("SELECT * FROM payments WHERE isDeleted = 0 AND amount = :amount AND timestampMillis >= :sinceMillis ORDER BY timestampMillis DESC")
    suspend fun findRecentByAmount(amount: Long, sinceMillis: Long): List<PaymentEntity>

    @Query("UPDATE payments SET sender = :sender, paymentMethodDetail = :detail WHERE id = :id")
    suspend fun enrichPaymentMetadata(id: Long, sender: String, detail: String)

    @Query("UPDATE payments SET isDispatched = :dispatched, dispatchedAtMillis = :dispatchedAt WHERE id = :id")
    suspend fun updateDispatched(id: Long, dispatched: Boolean, dispatchedAt: Long?)

    @Query(
        """
        UPDATE payments
        SET amount = :amount,
            sender = :sender,
            channel = :channel,
            paymentMethodDetail = :detail
        WHERE id = :id
        """
    )
    suspend fun updatePaymentDetails(
        id: Long,
        amount: Long,
        sender: String,
        channel: String,
        detail: String
    )

    @Query("UPDATE payments SET isDeleted = 1, deletedAtMillis = :deletedAtMillis WHERE id = :id")
    suspend fun softDeletePayment(id: Long, deletedAtMillis: Long)

    @Query("UPDATE payments SET isDeleted = 0, deletedAtMillis = NULL WHERE id = :id")
    suspend fun restorePayment(id: Long)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun hardDeletePayment(id: Long)

    @Query("DELETE FROM payments WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("SELECT * FROM payments WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Insert
    suspend fun insertRawNotification(raw: RawNotificationEntity)

    @Query("SELECT * FROM raw_notifications ORDER BY timestampMillis DESC LIMIT 150")
    fun observeRecentRawNotifications(): Flow<List<RawNotificationEntity>>

    @Query("DELETE FROM raw_notifications")
    suspend fun clearRawNotifications()

    @Query("DELETE FROM raw_notifications WHERE id NOT IN (SELECT id FROM raw_notifications ORDER BY timestampMillis DESC LIMIT 150)")
    suspend fun pruneOldRawNotifications()
}
