package com.licorera.pagosmonitor.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shift_events")
data class ShiftEventEntity(
    @PrimaryKey val businessDate: String,
    val eventName: String,
    val updatedAtMillis: Long
)
