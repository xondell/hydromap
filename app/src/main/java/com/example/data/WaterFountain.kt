package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fountains")
data class WaterFountain(
    @PrimaryKey val id: String, // e.g. "osm_NODEID" or "local_TIMESTAMP"
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val description: String = "Drinking Water",
    val isUserCreated: Boolean = false,
    val isPotable: Boolean = true,
    val isWheelchairAccessible: Boolean = false,
    val hasFee: Boolean = false,
    val hasBottleRefill: Boolean = true, // Usually yes unless specified otherwise
    val imageUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)
