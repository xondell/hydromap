package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): User?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): User?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews WHERE fountainId = :fountainId ORDER BY timestamp DESC")
    fun getReviewsForFountain(fountainId: String): Flow<List<Review>>

    @Query("SELECT * FROM reviews WHERE fountainId = :fountainId ORDER BY timestamp DESC")
    suspend fun getReviewsForFountainSync(fountainId: String): List<Review>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: Review)

    @Query("DELETE FROM reviews WHERE id = :id")
    suspend fun deleteReviewById(id: String)
}

@Dao
interface OfflineRegionDao {
    @Query("SELECT * FROM offline_regions")
    fun getAllRegionsFlow(): Flow<List<OfflineRegion>>

    @Query("SELECT * FROM offline_regions")
    suspend fun getAllRegions(): List<OfflineRegion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegion(region: OfflineRegion)

    @Query("DELETE FROM offline_regions WHERE id = :id")
    suspend fun deleteRegionById(id: String)
}
