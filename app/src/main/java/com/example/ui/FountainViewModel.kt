package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FountainRepository
import com.example.data.WaterFountain
import com.example.data.User
import com.example.data.Review
import com.example.data.OfflineRegion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.cos

class FountainViewModel(private val repository: FountainRepository) : ViewModel() {

    // --- Authentication State ---
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    // --- Offline State ---
    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    // --- User coordinate tracking state (latitude, longitude) ---
    private val _userLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLocation: StateFlow<Pair<Double, Double>?> = _userLocation.asStateFlow()

    // Map viewport coordinates (defaults to user location or updated on pan)
    private val _mapCenter = MutableStateFlow<Pair<Double, Double>?>(null)
    val mapCenter: StateFlow<Pair<Double, Double>?> = _mapCenter.asStateFlow()

    // Interactive panning / offset offsets for drawing HUD
    val mapScale = MutableStateFlow(1.0f)

    // Cached Overpass OSM fountains
    private val _osmFountains = MutableStateFlow<List<WaterFountain>>(emptyList())

    // Selected fountain for bottom sheet modal
    private val _selectedFountain = MutableStateFlow<WaterFountain?>(null)
    val selectedFountain: StateFlow<WaterFountain?> = _selectedFountain.asStateFlow()

    // Reactive flow of reviews for the currently selected fountain
    private val _selectedFountainReviews = MutableStateFlow<List<Review>>(emptyList())
    val selectedFountainReviews: StateFlow<List<Review>> = _selectedFountainReviews.asStateFlow()
    private var reviewsJob: Job? = null

    // Network / API loading state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Reactive flow of merged fountains (local + network) based on Offline mode
    val fountainsState: StateFlow<List<WaterFountain>> = combine(
        repository.localFountains,
        _osmFountains,
        _isOfflineMode
    ) { local, osm, offline ->
        if (offline) {
            // Strictly local sources in Offline Mode
            local
        } else {
            val localMap = local.associateBy { "${it.latitude}_${it.longitude}" }
            val mergedList = local.toMutableList()
            
            osm.forEach { osmFountain ->
                val key = "${osmFountain.latitude}_${osmFountain.longitude}"
                if (!localMap.containsKey(key)) {
                    mergedList.add(osmFountain)
                }
            }
            mergedList
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Reactive flow of Offline regions
    val offlineRegions: StateFlow<List<OfflineRegion>> = repository.offlineRegionDao.getAllRegionsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // Pre-populate some standard test configurations
        viewModelScope.launch {
            try {
                // Insert standard mock user
                if (repository.userDao.getUserByEmail("demo@fountain.io") == null) {
                    repository.userDao.insertUser(
                        User(
                            id = "user_demo",
                            email = "demo@fountain.io",
                            passwordHash = "password123", // secure simulated hash
                            displayName = "Warden Aqua",
                            socialProvider = "email"
                        )
                    )
                }

                // Insert standard predefined offline regions for user choosing
                val existing = repository.offlineRegionDao.getAllRegions()
                if (existing.isEmpty()) {
                    repository.offlineRegionDao.insertRegion(
                        OfflineRegion(
                            id = "reg_paris",
                            name = "PARIS SECTOR OUEST",
                            latitude = 48.8566,
                            longitude = 2.3522,
                            radiusKm = 2.0
                        )
                    )
                    repository.offlineRegionDao.insertRegion(
                        OfflineRegion(
                            id = "reg_berlin",
                            name = "BERLIN MITTE FLUIDS ID",
                            latitude = 52.5200,
                            longitude = 13.4050,
                            radiusKm = 3.0
                        )
                    )
                    repository.offlineRegionDao.insertRegion(
                        OfflineRegion(
                            id = "reg_ny",
                            name = "NEW YORK TACTICAL GRID",
                            latitude = 40.7128,
                            longitude = -74.0060,
                            radiusKm = 4.0
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // --- State Methods ---

    fun updateUserLocation(lat: Double, lon: Double) {
        _userLocation.value = Pair(lat, lon)
        if (_mapCenter.value == null) {
            _mapCenter.value = Pair(lat, lon)
            refreshFountains(lat, lon)
        }
    }

    fun updateMapCenter(lat: Double, lon: Double) {
        _mapCenter.value = Pair(lat, lon)
    }

    fun selectFountain(fountain: WaterFountain?) {
        _selectedFountain.value = fountain
        reviewsJob?.cancel()
        if (fountain != null) {
            reviewsJob = viewModelScope.launch {
                repository.reviewDao.getReviewsForFountain(fountain.id).collect {
                    _selectedFountainReviews.value = it
                }
            }
        } else {
            _selectedFountainReviews.value = emptyList()
        }
    }

    fun refreshFountains(lat: Double, lon: Double) {
        if (_isOfflineMode.value) return // offline mode doesn't execute network sweeps
        
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val osmList = repository.fetchOsmFountains(lat, lon)
                _osmFountains.value = osmList
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun addCustomFountain(name: String, latitude: Double, longitude: Double, description: String, imageUrl: String? = null) {
        viewModelScope.launch {
            val user = _currentUser.value
            val timestamp = System.currentTimeMillis()
            val newFountain = WaterFountain(
                id = "local_$timestamp",
                name = name,
                latitude = latitude,
                longitude = longitude,
                description = description,
                isUserCreated = true,
                imageUrl = imageUrl,
                timestamp = timestamp
            )
            repository.insertLocalFountain(newFountain)
            selectFountain(newFountain)
            
            // Award gamification XP
            user?.let { u ->
                val updatedUser = u.copy(xp = u.xp + 50)
                repository.userDao.insertUser(updatedUser)
                _currentUser.value = updatedUser
            }
        }
    }

    fun deleteLocalFountain(id: String) {
        viewModelScope.launch {
            repository.deleteLocalFountainById(id)
            if (_selectedFountain.value?.id == id) {
                _selectedFountain.value = null
            }
        }
    }

    // --- Authentication Actions ---

    fun login(email: String, password: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _authError.value = null
            val user = repository.userDao.getUserByEmail(email)
            if (user != null && user.passwordHash == password) {
                _currentUser.value = user
                onSuccess()
            } else {
                _authError.value = "Access Denied. Check credentials."
            }
        }
    }

    fun signUp(email: String, password: String, displayName: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _authError.value = null
            if (email.isBlank() || password.isBlank() || displayName.isBlank()) {
                _authError.value = "All parameters are required."
                return@launch
            }
            val existing = repository.userDao.getUserByEmail(email)
            if (existing != null) {
                _authError.value = "Identity code already registered."
                return@launch
            }
            val newUser = User(
                id = "user_${System.currentTimeMillis()}",
                email = email,
                passwordHash = password,
                displayName = displayName,
                socialProvider = "email"
            )
            repository.userDao.insertUser(newUser)
            _currentUser.value = newUser
            onSuccess()
        }
    }

    fun loginWithSocial(provider: String) {
        viewModelScope.launch {
            _authError.value = null
            val email = "${provider.lowercase()}.explorer@fountain.net"
            val existing = repository.userDao.getUserByEmail(email)
            if (existing != null) {
                _currentUser.value = existing
            } else {
                val displayName = if (provider.lowercase() == "google") "Google Agent" else "Apple Specialist"
                val newUser = User(
                    id = "${provider.lowercase()}_${System.currentTimeMillis()}",
                    email = email,
                    passwordHash = "",
                    displayName = displayName,
                    socialProvider = provider.lowercase()
                )
                repository.userDao.insertUser(newUser)
                _currentUser.value = newUser
            }
        }
    }

    fun logout() {
        _currentUser.value = null
    }

    fun clearAuthError() {
        _authError.value = null
    }

    // --- Ratings & Reviews Actions ---

    fun addReview(fountainId: String, rating: Int, comment: String) {
        viewModelScope.launch {
            val user = _currentUser.value
            val userName = user?.displayName ?: "Guest Explorer"
            val userId = user?.id ?: "guest_user"
            
            val newReview = Review(
                id = "rev_${System.currentTimeMillis()}",
                fountainId = fountainId,
                userId = userId,
                userName = userName,
                rating = rating.coerceIn(1, 5),
                comment = comment
            )
            repository.reviewDao.insertReview(newReview)
            
            // Reload reviews
            selectFountain(_selectedFountain.value)
            
            // Award gamification XP
            user?.let { u ->
                val updatedUser = u.copy(xp = u.xp + 10)
                repository.userDao.insertUser(updatedUser)
                _currentUser.value = updatedUser
            }
        }
    }

    // --- Offline Mode and Map Downloader Engine ---

    fun toggleOfflineMode(enabled: Boolean) {
        _isOfflineMode.value = enabled
        // Resets current state if offline mode activated to avoid cached mismatch
        if (enabled) {
            _osmFountains.value = emptyList()
        } else {
            // refresh OSM based on map center coordinates
            _mapCenter.value?.let { refreshFountains(it.first, it.second) }
        }
    }

    fun downloadRegion(region: OfflineRegion) {
        viewModelScope.launch {
            // 1. Visually track progress
            var progress = 0.0f
            while (progress <= 1.0f) {
                val updatedRegion = region.copy(isDownloaded = false, downloadProgress = progress)
                repository.offlineRegionDao.insertRegion(updatedRegion)
                delay(150)
                progress += 0.20f
            }

            // 2. Scan and cache OpenStreetMap water fountains inside this region's spatial reach
            _isLoading.value = true
            try {
                // Perform a wider radius sweep (e.g. 4000 meters) to capture ample fountains
                val fountainsFromApi = repository.fetchOsmFountains(region.latitude, region.longitude, region.radiusKm * 1000.0)
                
                // Save downloaded fountains directly into standard Local Room persistence
                fountainsFromApi.forEach { fountain ->
                    val offlineFountain = fountain.copy(isUserCreated = false)
                    repository.insertLocalFountain(offlineFountain)
                }

                // 3. Mark custom cache downloading region complete
                val completedRegion = region.copy(
                    isDownloaded = true,
                    downloadProgress = 1.0f,
                    fountainCount = fountainsFromApi.size
                )
                repository.offlineRegionDao.insertRegion(completedRegion)
                
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteRegion(regionId: String) {
        viewModelScope.launch {
            repository.offlineRegionDao.deleteRegionById(regionId)
        }
    }

    // Harvesine distance calculations
    fun getDistanceFromUser(fountain: WaterFountain): Double? {
        val userLoc = _userLocation.value ?: return null
        return calculateDistanceInMeters(
            userLoc.first, userLoc.second,
            fountain.latitude, fountain.longitude
        )
    }

    private fun calculateDistanceInMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0 // Earth's dynamic radius in meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return r * c
    }
}

class FountainViewModelFactory(private val repository: FountainRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FountainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FountainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
