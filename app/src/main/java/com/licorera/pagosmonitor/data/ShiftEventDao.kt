package com.licorera.pagosmonitor.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftEventDao {

    @Query("SELECT * FROM shift_events ORDER BY businessDate DESC")
    fun observeAllShiftEvents(): Flow<List<ShiftEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShiftEvent(event: ShiftEventEntity)

    @Query("DELETE FROM shift_events WHERE businessDate = :businessDate")
    suspend fun deleteShiftEvent(businessDate: String)
}
