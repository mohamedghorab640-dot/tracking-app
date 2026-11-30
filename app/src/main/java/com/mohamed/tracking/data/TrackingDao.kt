package com.mohamed.tracking.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackingDao {
    // Circle people
    @Insert
    suspend fun insertPerson(person: CirclePerson)

    @Delete
    suspend fun deletePerson(person: CirclePerson)

    @Query("SELECT * FROM circle_people ORDER BY addedAt DESC")
    fun getAllPeople(): Flow<List<CirclePerson>>

    // Location history
    @Insert
    suspend fun insertPoint(point: LocationPoint)

    @Query("SELECT * FROM location_history ORDER BY timestamp DESC")
    fun getAllPoints(): Flow<List<LocationPoint>>

    @Query("DELETE FROM location_history")
    suspend fun clearHistory()
}
