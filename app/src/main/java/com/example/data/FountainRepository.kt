package com.example.data

import com.example.network.OverpassService
import kotlinx.coroutines.flow.Flow
import java.util.Locale

class FountainRepository(
    private val fountainDao: FountainDao,
    val userDao: UserDao,
    val reviewDao: ReviewDao,
    val offlineRegionDao: OfflineRegionDao,
    private val overpassService: OverpassService
) {
    // Reactive flow of local saved fountains (which includes user custom-created ones)
    val localFountains: Flow<List<WaterFountain>> = fountainDao.getAllFountains()

    // Fetch live OSM fountains within a custom radius from the Overpass API
    suspend fun fetchOsmFountains(latitude: Double, longitude: Double, radiusMeters: Double = 3000.0): List<WaterFountain> {
        return try {
            val query = String.format(
                Locale.US,
                "[out:json];node(around:%.1f,%.6f,%.6f)[amenity=drinking_water];out;",
                radiusMeters,
                latitude,
                longitude
            )
            val response = overpassService.getFountains(query)
            response.elements.map { element ->
                val tags = element.tags
                val name = tags?.get("name") ?: tags?.get("operator") ?: "Drinking Fountain"
                val description = tags?.get("description") ?: tags?.get("amenity") ?: "OSM Water Source"
                val isWheelchair = tags?.get("wheelchair") == "yes"
                val isPotable = tags?.get("drinking_water:legal") != "no" && tags?.get("drinking_water") != "no"
                val hasFee = tags?.get("fee") == "yes"
                val hasBottleRefill = tags?.get("bottle") == "yes" || tags?.get("fountain:bottle_filler") == "yes" || tags?.get("amenity") != "water_point"
                WaterFountain(
                    id = "osm_${element.id}",
                    name = name,
                    latitude = element.lat,
                    longitude = element.lon,
                    description = description,
                    isUserCreated = false,
                    isPotable = isPotable,
                    isWheelchairAccessible = isWheelchair,
                    hasFee = hasFee,
                    hasBottleRefill = hasBottleRefill
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun insertLocalFountain(fountain: WaterFountain) {
        fountainDao.insertFountain(fountain)
    }

    suspend fun deleteLocalFountainById(id: String) {
        fountainDao.deleteFountainById(id)
    }
}
