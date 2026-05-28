package com.example

import android.Manifest
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.FountainRepository
import com.example.network.OverpassService
import com.example.ui.FountainViewModel
import com.example.ui.FountainViewModelFactory
import com.example.ui.screens.CenterLocationPlaceholder
import com.example.ui.screens.MapScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.android.gms.location.*

class MainActivity : ComponentActivity() {

    private var fusedLocationClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null
    private lateinit var viewModel: FountainViewModel

    @OptIn(ExperimentalPermissionsApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize core dependencies
        val database = AppDatabase.getDatabase(this)
        val overpassService = OverpassService.create()
        val repository = FountainRepository(
            fountainDao = database.fountainDao(),
            userDao = database.userDao(),
            reviewDao = database.reviewDao(),
            offlineRegionDao = database.offlineRegionDao(),
            overpassService = overpassService
        )

        // Instantiate core ViewModel
        viewModel = ViewModelProvider(
            this,
            FountainViewModelFactory(repository)
        )[FountainViewModel::class.java]

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Accompanist reactive permission framework state
                    val permissionState = rememberMultiplePermissionsState(
                        permissions = listOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )

                    // On grant of system positioning services, start GPS polling loop
                    LaunchedEffect(permissionState.allPermissionsGranted) {
                        if (permissionState.allPermissionsGranted) {
                            startTrackingLocation { lat, lon ->
                                viewModel.updateUserLocation(lat, lon)
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (permissionState.allPermissionsGranted) {
                            MapScreen(viewModel = viewModel)
                        } else {
                            CenterLocationPlaceholder(
                                onGrantSimulate = {
                                    // Trigger systemic permission prompt sequence
                                    permissionState.launchMultiplePermissionRequest()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startTrackingLocation(onLocationChanged: (Double, Double) -> Unit) {
        val client = fusedLocationClient ?: return
        
        // Remove legacy updates to avoid leaks & duplicates
        locationCallback?.let { client.removeLocationUpdates(it) }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val lastLoc = result.lastLocation ?: return
                onLocationChanged(lastLoc.latitude, lastLoc.longitude)
            }
        }
        locationCallback = callback

        try {
            val locationRequest = try {
                LocationRequest.Builder(
                    Priority.PRIORITY_HIGH_ACCURACY, 
                    5000L
                ).apply {
                    setMinUpdateIntervalMillis(2000L)
                    setWaitForAccurateLocation(false)
                }.build()
            } catch (t: Throwable) {
                @Suppress("DEPRECATION")
                LocationRequest.create().apply {
                    priority = Priority.PRIORITY_HIGH_ACCURACY
                    interval = 5000L
                    fastestInterval = 2000L
                }
            }

            client.requestLocationUpdates(
                locationRequest,
                callback,
                Looper.getMainLooper()
            )
        } catch (t: Throwable) {
            t.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Stop location updates when activity is compiled/destroyed to prevent task leaks
        locationCallback?.let {
            fusedLocationClient?.removeLocationUpdates(it)
        }
    }
}
