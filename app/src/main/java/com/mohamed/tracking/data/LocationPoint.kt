package com.mohamed.tracking.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One recorded location, saved locally while sharing is ON. */
@Entity(tableName = "location_history")
data class LocationPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val address: String? = null
)
