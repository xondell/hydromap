package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey val id: String,
    val email: String,
    val passwordHash: String,
    val displayName: String,
    val socialProvider: String, // "email", "google", "apple"
    val xp: Int = 0
) {
    val rank: String
        get() = when {
            xp < 50 -> "Novice Scout"
            xp < 200 -> "Pathfinder"
            xp < 500 -> "Aqua Agent"
            else -> "Hydro Master"
        }
}
