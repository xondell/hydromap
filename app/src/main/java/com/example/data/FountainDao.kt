package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FountainDao {
    @Query("SELECT * FROM fountains ORDER BY timestamp DESC")
    fun getAllFountains(): Flow<List<WaterFountain>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFountain(fountain: WaterFountain)

    @Query("DELETE FROM fountains WHERE id = :id")
    suspend fun deleteFountainById(id: String)
}
