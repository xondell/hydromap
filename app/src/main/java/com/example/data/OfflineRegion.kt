package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_regions")
data class OfflineRegion(
    @PrimaryKey val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double,
    val isDownloaded: Boolean = false,
    val fountainCount: Int = 0,
    val downloadProgress: Float = 0f
)
