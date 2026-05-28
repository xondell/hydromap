package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.WaterFountain
import com.example.data.User
import com.example.ui.FountainViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: FountainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State bindings from ViewModel
    val fountains by viewModel.fountainsState.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val mapCenter by viewModel.mapCenter.collectAsState()
    val selectedFountain by viewModel.selectedFountain.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val selectedFountainReviews by viewModel.selectedFountainReviews.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    // Map scaling (Zoom)
    var zoomScale by remember { mutableStateOf(2.5f) } // Pixels per meter scale Factor

    // Dialogue State for Adding Fountain
    var showAddDialog by remember { mutableStateOf(false) }
    var addFountainName by remember { mutableStateOf("") }
    var addFountainLatitude by remember { mutableStateOf("") }
    var addFountainLongitude by remember { mutableStateOf("") }
    var addFountainDescription by remember { mutableStateOf("") }
    var addFountainImageUrl by remember { mutableStateOf<String?>(null) }

    // Pulsing animations for Radar Grid pulses
    val infiniteTransition = rememberInfiniteTransition(label = "RadarHubPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "AlphaPulse"
    )
    val pulseRadiusFactor by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "RadiusPulse"
    )

    var scanningRadius by remember { mutableStateOf(3.0f) }
    var selectedTab by remember { mutableStateOf("explore") }
    var filterPotableOnly by remember { mutableStateOf(false) }
    var filterWheelchair by remember { mutableStateOf(false) }

    val BorderSlate800 = Color(0xFF1E293B)
    val SurfaceSheetBg = Color(0xFF161B22)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        if (selectedTab == "explore") {
            // Render Interactive Map Canvas
            if (mapCenter != null) {
                    val center = mapCenter!!
                    val currentCenter by rememberUpdatedState(center)
                    val currentZoomScale by rememberUpdatedState(zoomScale)
                    val displayFountains = fountains.filter { f ->
                        (!filterPotableOnly || f.isPotable) && (!filterWheelchair || f.isWheelchairAccessible)
                    }
                    val currentFountains by rememberUpdatedState(displayFountains)

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("interactive_canvas")
                            .pointerInput(Unit) {
                                // Capture standard tap / selection actions
                                detectTapGestures(
                                    onTap = { tapOffset ->
                                        val screenCenterX = size.width / 2f
                                        val screenCenterY = size.height / 2f

                                        var clicked: WaterFountain? = null
                                        var minTapDistance = 35.dp.toPx()

                                        val activeCenter = currentCenter
                                        val activeZoomScale = currentZoomScale
                                        val activeFountains = currentFountains

                                        activeFountains.forEach { tFountain ->
                                            val dLatMeters = (tFountain.latitude - activeCenter.first) * 111320.0
                                            val dLonMeters = (tFountain.longitude - activeCenter.second) *
                                                    (111320.0 * cos(Math.toRadians(activeCenter.first)))

                                            val fx = screenCenterX + (dLonMeters * activeZoomScale).toFloat()
                                            val fy = screenCenterY - (dLatMeters * activeZoomScale).toFloat()

                                            val tapDistance = Offset(fx, fy).minus(tapOffset).getDistance()
                                            if (tapDistance < minTapDistance) {
                                                minTapDistance = tapDistance
                                                clicked = tFountain
                                            }
                                        }
                                        viewModel.selectFountain(clicked)
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                // Handle continuous coordinate panning with high precision drags
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val activeCenter = currentCenter
                                    val activeZoomScale = currentZoomScale

                                    val scaleMeters = activeZoomScale * 111320.0
                                    val deltaLon = -dragAmount.x / (scaleMeters * cos(Math.toRadians(activeCenter.first)))
                                    val deltaLat = dragAmount.y / scaleMeters

                                    val newLat = (activeCenter.first + deltaLat).coerceIn(-85.0, 85.0)
                                    val newLon = (activeCenter.second + deltaLon).coerceIn(-180.0, 180.0)

                                    viewModel.updateMapCenter(newLat, newLon)
                                }
                            }
                    ) {
                val screenCenterX = size.width / 2f
                val screenCenterY = size.height / 2f

                // 1. Draw Tech Tactical Grid crosses and circles
                val verticalLineSpacing = 200f
                var xScrollOffset = 0f
                var yScrollOffset = 0f

                // Draw Radar Echo rings from center
                for (radius in listOf(150f, 350f, 600f, 900f)) {
                    drawCircle(
                        color = AccentCyan.copy(alpha = 0.08f),
                        radius = radius,
                        center = Offset(screenCenterX, screenCenterY),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Grid background drawing
                val cols = (size.width / verticalLineSpacing).toInt() + 2
                val rows = (size.height / verticalLineSpacing).toInt() + 2
                for (i in -cols/2..cols/2) {
                    val lineX = screenCenterX + (i * verticalLineSpacing)
                    drawLine(
                        color = AccentCyan.copy(alpha = 0.03f),
                        start = Offset(lineX, 0f),
                        end = Offset(lineX, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                for (j in -rows/2..rows/2) {
                    val lineY = screenCenterY + (j * verticalLineSpacing)
                    drawLine(
                        color = AccentCyan.copy(alpha = 0.03f),
                        start = Offset(0f, lineY),
                        end = Offset(size.width, lineY),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // 2. Draw user location blue animated dot if active
                userLocation?.let { uLoc ->
                    val dLatMeters = (uLoc.first - center.first) * 111320.0
                    val dLonMeters = (uLoc.second - center.second) *
                            (111320.0 * cos(Math.toRadians(center.first)))

                    val ux = screenCenterX + (dLonMeters * zoomScale).toFloat()
                    val uy = screenCenterY - (dLatMeters * zoomScale).toFloat()

                    // Pulse ring
                    drawCircle(
                        color = AccentCyan.copy(alpha = pulseAlpha),
                        radius = 24.dp.toPx() * pulseRadiusFactor,
                        center = Offset(ux, uy)
                    )

                    // Solid Core Loc Dot
                    drawCircle(
                        color = BgDark,
                        radius = 12.dp.toPx(),
                        center = Offset(ux, uy)
                    )
                    drawCircle(
                        color = AccentCyan,
                        radius = 8.dp.toPx(),
                        center = Offset(ux, uy)
                    )
                }

                // 3. Draw Water Drop markers for each fountain coordinate
                displayFountains.forEach { fountain ->
                    val dLatMeters = (fountain.latitude - center.first) * 111320.0
                    val dLonMeters = (fountain.longitude - center.second) *
                            (111320.0 * cos(Math.toRadians(center.first)))

                    val fx = screenCenterX + (dLonMeters * zoomScale).toFloat()
                    val fy = screenCenterY - (dLatMeters * zoomScale).toFloat()

                    val isSelected = selectedFountain?.id == fountain.id
                    val markerColor = if (fountain.isUserCreated) NeonPurple else AccentCyan
                    val glowColor = markerColor.copy(alpha = 0.25f)

                    if (isSelected) {
                        // Drawing highlighted aura ring
                        drawCircle(
                            color = glowColor,
                            radius = 28.dp.toPx(),
                            center = Offset(fx, fy)
                        )
                    }

                    // Render custom water drop shape custom path
                    val mWidth = (if (isSelected) 28.dp else 22.dp).toPx()
                    val mHeight = (if (isSelected) 38.dp else 30.dp).toPx()

                    // Center teardrop on the base anchor
                    val left = fx - (mWidth / 2f)
                    val top = fy - mHeight

                    drawWaterDropMarker(
                        left = left,
                        top = top,
                        width = mWidth,
                        height = mHeight,
                        color = if (isSelected) markerColor else markerColor.copy(alpha = 0.82f),
                        outlineColor = if (isSelected) Color.White else markerColor
                    )
                }
            }
        } else {
                // Render beautiful grid empty loading page
                CenterLocationPlaceholder(
                    onGrantSimulate = {
                        // Paris Default location for instant user simulation
                        viewModel.updateUserLocation(48.8584, 2.2945)
                    }
                )
            }
        }

        if (selectedTab == "explore") {
            // --- HUD Overlay components ---

        // Top Status Header Overlay
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 44.dp, start = 16.dp, end = 16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = BgDark.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AccentCyan.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "HYDROMAP // GEO-TRACKER",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = AccentCyan
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(if (isLoading) NeonPurple else AccentCyan, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isLoading) "SYNCING OSM API..." else "SATELLITE INTERFACE ACTIVE",
                                color = TextWhite.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        // Gamification stats display
                        if (currentUser != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MilitaryTech, contentDescription = "Rank", tint = Color(0xFFFFC107), modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${currentUser!!.rank.uppercase()} // XP: ${currentUser!!.xp}", color = Color(0xFFFFC107), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }

                    // Display search radius details
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "R = ${String.format("%.1f", scanningRadius)} KM",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Quality Filter 
                Box(
                    modifier = Modifier
                        .clickable { filterPotableOnly = !filterPotableOnly }
                        .border(1.dp, if (filterPotableOnly) AccentCyan else TextMuted.copy(alpha=0.5f), RoundedCornerShape(12.dp))
                        .background(if (filterPotableOnly) AccentCyan.copy(alpha=0.25f) else BgDark.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("POTABLE ONLY", color = if (filterPotableOnly) AccentCyan else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                // Wheelchair Filter
                Box(
                    modifier = Modifier
                        .clickable { filterWheelchair = !filterWheelchair }
                        .border(1.dp, if (filterWheelchair) AccentCyan else TextMuted.copy(alpha=0.5f), RoundedCornerShape(12.dp))
                        .background(if (filterWheelchair) AccentCyan.copy(alpha=0.25f) else BgDark.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("WHEELCHAIR", color = if (filterWheelchair) AccentCyan else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }

        // Zoom Contoller Overlay Sliders at left edge
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FloatingActionButton(
                onClick = { zoomScale = (zoomScale + 0.5f).coerceAtMost(6.0f) },
                containerColor = SurfaceCard,
                contentColor = AccentCyan,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("zoom_in"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            FloatingActionButton(
                onClick = { zoomScale = (zoomScale - 0.5f).coerceAtLeast(0.5f) },
                containerColor = SurfaceCard,
                contentColor = AccentCyan,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("zoom_out"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
            }
        }

        // Center crosshair / targeting sight
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .border(1.dp, AccentCyan.copy(alpha = 0.4f), CircleShape)
            )
            Divider(
                modifier = Modifier
                    .fillMaxWidth(0.04f)
                    .height(1.dp)
                    .background(AccentCyan.copy(alpha = 0.4f))
            )
            Divider(
                modifier = Modifier
                    .fillMaxHeight(0.04f)
                    .width(1.dp)
                    .background(AccentCyan.copy(alpha = 0.4f))
            )
        }

        // Map Control Floating Utilities columns (right end)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 120.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Orbital GPS tracker button
            FloatingActionButton(
                onClick = {
                    userLocation?.let { uLoc ->
                        viewModel.updateMapCenter(uLoc.first, uLoc.second)
                        Toast.makeText(context, "Centered on GPS", Toast.LENGTH_SHORT).show()
                    } ?: run {
                        Toast.makeText(context, "GPS location data unavailable", Toast.LENGTH_SHORT).show()
                    }
                },
                containerColor = SurfaceCard,
                contentColor = AccentCyan,
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("recenter_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Center Live Position")
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Overpass API Query trigger
            FloatingActionButton(
                onClick = {
                    mapCenter?.let { mCtr ->
                        viewModel.refreshFountains(mCtr.first, mCtr.second)
                        Toast.makeText(context, "Scanning OSM dynamic records...", Toast.LENGTH_SHORT).show()
                    }
                },
                containerColor = SurfaceCard,
                contentColor = AccentCyan,
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("refresh_osm")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Query Area Records")
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Add Custom Fountain FAB
            FloatingActionButton(
                onClick = {
                    // Prefill current viewport coordinates to make placements effortless
                    mapCenter?.let { mCtr ->
                        addFountainLatitude = String.format("%.6f", mCtr.first)
                        addFountainLongitude = String.format("%.6f", mCtr.second)
                    }
                    addFountainName = "Local Oasis Fountain"
                    addFountainDescription = "Carbon-filtered drinking tap"
                    showAddDialog = true
                },
                containerColor = AccentCyan,
                contentColor = BgDark,
                shape = CircleShape,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("add_fountain_fab")
            ) {
                Icon(Icons.Default.AddLocation, contentDescription = "Register New Fountain")
            }
        }

        // --- Custom sliding Bottom Sheet View ---
        androidx.compose.animation.AnimatedVisibility(
            visible = selectedFountain != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            selectedFountain?.let { fountain ->
                val distanceMeters = viewModel.getDistanceFromUser(fountain)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .testTag("detail_panel")
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Sliding panels top handlebar
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(36.dp, 4.dp)
                                .background(TextMuted.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Operational / Verified Badges Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(AccentCyan.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (fountain.isUserCreated) "USER VERIFIED" else "OPERATIONAL",
                                    color = AccentCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Text(
                                text = "• Verified recently",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }

                        // Optional Image Preview if provided
                        if (fountain.imageUrl != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            AsyncImage(
                                model = fountain.imageUrl,
                                contentDescription = "Fountain Photo",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fountain.name.uppercase(),
                                    color = TextWhite,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = fountain.description,
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val averageRating = if (selectedFountainReviews.isNotEmpty()) {
                                    selectedFountainReviews.map { it.rating }.average()
                                } else {
                                    null
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (averageRating != null) {
                                        Text(
                                            text = "★ ${String.format("%.1f", averageRating)}",
                                            color = Color(0xFFFFC107),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = "(${selectedFountainReviews.size} reports)",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                    } else {
                                        Text(
                                            text = "No reports filed yet",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            // Range / Distance info
                            Column(
                                modifier = Modifier.padding(start = 12.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = if (distanceMeters != null) {
                                        if (distanceMeters < 1000) {
                                            "${distanceMeters.toInt()}m"
                                        } else {
                                            String.format("%.1fkm", distanceMeters / 1000.0)
                                        }
                                    } else {
                                        "ACTIVE"
                                    },
                                    color = AccentCyan,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "DISTANCE",
                                    fontSize = 9.sp,
                                    color = TextMuted,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${fountain.latitude},${fountain.longitude}"))
                                        context.startActivity(intent)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(28.dp).testTag("navigate_button"),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Icon(Icons.Default.Navigation, contentDescription = "Navigate", modifier = Modifier.size(12.dp), tint = BgDark)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("NAVIGATE", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = BgDark)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Immersive 2 Grid Cells Structure
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Quality Cell
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(BgDark, RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = "Quality Icon", tint = AccentCyan, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("QUALITY", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                                        Text(if (fountain.isPotable) "Potable" else "Unknown", fontSize = 12.sp, color = TextWhite, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Flow Cell
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(BgDark, RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.WaterDrop, contentDescription = "Flow icon", tint = AccentCyan, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("FLOW", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                                        Text(if (fountain.id.hashCode() % 2 == 0) "High" else "Medium", fontSize = 12.sp, color = TextWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            
                            // Second Row for Extracted Tags
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Cost Cell
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(BgDark, RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.AttachMoney, contentDescription = "Cost Icon", tint = AccentCyan, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("COST", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                                        Text(if (fountain.hasFee) "Paid" else "Free", fontSize = 12.sp, color = TextWhite, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Refill Cell
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(BgDark, RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.LocalDrink, contentDescription = "Refill icon", tint = AccentCyan, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("REFILL", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                                        Text(if (fountain.hasBottleRefill) "Available" else "N/A", fontSize = 12.sp, color = TextWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        HorizontalDivider(color = Color(0xFF1E293B))
                        Spacer(modifier = Modifier.height(12.dp))

                        // Ratings and Reviews panel
                        Text(
                            text = "REGIONAL REPORT ANALYSIS // SENSOR INTEL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        // 1. Leave a report card
                        var newRatingInput by remember { mutableStateOf(5) }
                        var newCommentInput by remember { mutableStateOf("") }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BgDark, RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (currentUser != null) "FILE NEW STATUS REPORT" else "FILE NEW STATUS REPORT (GUEST)",
                                    fontSize = 9.sp,
                                    color = TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                // Star Rating Input Selector
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    (1..5).forEach { star ->
                                        Icon(
                                            imageVector = if (star <= newRatingInput) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = "Star Rating $star",
                                            tint = if (star <= newRatingInput) Color(0xFFFFC107) else TextMuted,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clickable { newRatingInput = star }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = newCommentInput,
                                    onValueChange = { newCommentInput = it },
                                    placeholder = { Text("Quality report comments...", fontSize = 12.sp, color = TextMuted) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .testTag("review_comment_input"),
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = TextWhite),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AccentCyan,
                                        unfocusedBorderColor = Color(0xFF1E293B),
                                        focusedLabelColor = AccentCyan,
                                        unfocusedLabelColor = TextMuted
                                    )
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        if (newCommentInput.isNotBlank()) {
                                            viewModel.addReview(fountain.id, newRatingInput, newCommentInput)
                                            newCommentInput = ""
                                            Toast.makeText(context, "Water quality report filed", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Report comments cannot be empty", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .height(32.dp)
                                        .testTag("submit_review_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text("POST FIELD REPORT", color = BgDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 2. Reviews Feed
                        if (selectedFountainReviews.isEmpty()) {
                            Text(
                                text = "No telemetry reports logged for this station.",
                                color = TextMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            selectedFountainReviews.forEach { report ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = report.userName.uppercase(),
                                            color = AccentCyan,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Row {
                                            (1..5).forEach { star ->
                                                Icon(
                                                    imageVector = if (star <= report.rating) Icons.Default.Star else Icons.Default.StarBorder,
                                                    contentDescription = null,
                                                    tint = if (star <= report.rating) Color(0xFFFFC107) else TextMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = report.comment,
                                        color = TextWhite,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = Color(0xFF1E293B).copy(alpha = 0.5f))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Large CTA button / Actions row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Close Sheet Button
                            OutlinedButton(
                                onClick = { viewModel.selectFountain(null) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(48.dp),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                                border = BorderStroke(1.dp, Color(0xFF1E293B))
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Detail Panel")
                            }

                            Button(
                                onClick = {
                                    val geoUri = "geo:${fountain.latitude},${fountain.longitude}?q=${fountain.latitude},${fountain.longitude}(${fountain.name})"
                                    val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse(geoUri)).apply {
                                        setPackage("com.google.android.apps.maps")
                                    }
                                    if (mapIntent.resolveActivity(context.packageManager) != null) {
                                        context.startActivity(mapIntent)
                                    } else {
                                        val webUri = "https://www.google.com/maps/search/?api=1&query=${fountain.latitude},${fountain.longitude}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUri)))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = "Navigation Direction", tint = BgDark)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "START NAVIGATION",
                                    color = BgDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            if (fountain.isUserCreated) {
                                Button(
                                    onClick = {
                                        viewModel.deleteLocalFountain(fountain.id)
                                        Toast.makeText(context, "Fountain deleted", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple.copy(alpha = 0.2f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(48.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Local Source", tint = NeonPurple)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Tab-based Secondary Screens ---
    if (selectedTab == "saved") {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "SAVED OASIS STATIONS // COGNITIVE GEOPOSITION REGISTER",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AccentCyan,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Access offline cached resources and registered user-defined sources in real-time.",
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            val savedFountains = fountains.filter { it.isUserCreated }
            if (savedFountains.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(1.dp, AccentCyan.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .background(SurfaceCard.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.WaterDrop,
                            contentDescription = "No saved fountains",
                            tint = AccentCyan.copy(alpha = 0.3f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "NO LOCAL SENSORS SAVED",
                            fontSize = 12.sp,
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(savedFountains.size) { index ->
                        val item = savedFountains[index]
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp)),
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(AccentCyan.copy(alpha = 0.1f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.WaterDrop,
                                            contentDescription = "Saved icon",
                                            tint = AccentCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = item.name.uppercase(),
                                            color = TextWhite,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = item.description,
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = "LAT: ${String.format("%.4f", item.latitude)} | LON: ${String.format("%.4f", item.longitude)}",
                                            color = AccentCyan.copy(alpha = 0.8f),
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            viewModel.updateMapCenter(item.latitude, item.longitude)
                                            viewModel.selectFountain(item)
                                            selectedTab = "explore"
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.MyLocation,
                                            contentDescription = "Locate",
                                            tint = AccentCyan
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            viewModel.deleteLocalFountain(item.id)
                                            Toast.makeText(context, "Removed saved source", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = NeonPurple
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedTab == "profile") {
        var isSignInMode by remember { mutableStateOf(true) }
        var emailInput by remember { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        var displayNameInput by remember { mutableStateOf("") }

        val currentUser by viewModel.currentUser.collectAsState()
        val authError by viewModel.authError.collectAsState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "AUTHENTICATION TERMINAL // USER IDENT LOG",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AccentCyan,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Verify your credentials, manage active secure sessions, or integrate social networks.",
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            if (currentUser == null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BgDark, RoundedCornerShape(8.dp))
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSignInMode) AccentCyan else Color.Transparent)
                                    .clickable { 
                                        isSignInMode = true
                                        viewModel.clearAuthError()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "SIGN IN",
                                    color = if (isSignInMode) BgDark else TextWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (!isSignInMode) AccentCyan else Color.Transparent)
                                    .clickable { 
                                        isSignInMode = false
                                        viewModel.clearAuthError()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "REGISTER",
                                    color = if (!isSignInMode) BgDark else TextWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        if (!isSignInMode) {
                            OutlinedTextField(
                                value = displayNameInput,
                                onValueChange = { displayNameInput = it },
                                label = { Text("Agent Display Name", color = TextMuted) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentCyan,
                                    unfocusedBorderColor = Color(0xFF1E293B),
                                    focusedLabelColor = AccentCyan,
                                    unfocusedLabelColor = TextMuted,
                                    focusedTextColor = TextWhite,
                                    unfocusedTextColor = TextWhite
                                )
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Cyber-Email Coordinates", color = TextMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentCyan,
                                unfocusedBorderColor = Color(0xFF1E293B),
                                focusedLabelColor = AccentCyan,
                                unfocusedLabelColor = TextMuted,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Security Access Password", color = TextMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentCyan,
                                unfocusedBorderColor = Color(0xFF1E293B),
                                focusedLabelColor = AccentCyan,
                                unfocusedLabelColor = TextMuted,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            )
                        )

                        if (authError != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = authError!!,
                                color = Color.Red,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Submit Button
                        Button(
                            onClick = {
                                if (isSignInMode) {
                                    viewModel.login(emailInput, passwordInput)
                                } else {
                                    viewModel.signUp(emailInput, passwordInput, displayNameInput)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auth_action_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                if (isSignInMode) "ACCESS TERMINAL" else "INITIALIZE IDENTITY",
                                color = BgDark,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF1E293B))
                            Text(
                                text = " OR CHOOSE SINGLE SIGN-ON ",
                                color = TextMuted,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF1E293B))
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.loginWithSocial("Google") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("google_login_button"),
                                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AlternateEmail,
                                    contentDescription = "Google SSO",
                                    tint = AccentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("GOOGLE", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { viewModel.loginWithSocial("Apple") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("apple_login_button"),
                                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "Apple SSO",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("APPLE ID", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(AccentCyan.copy(alpha = 0.15f), CircleShape)
                                .border(2.dp, AccentCyan, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Active Agent",
                                tint = AccentCyan,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = currentUser!!.displayName.uppercase(),
                            color = TextWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        
                        Text(
                            text = currentUser!!.email,
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )

                        Box(
                            modifier = Modifier
                                .background(Color(0xFF1C2D3D), RoundedCornerShape(24.dp))
                                .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(24.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "METHOD: ${currentUser!!.socialProvider.uppercase()}",
                                fontSize = 9.sp,
                                color = AccentCyan,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        HorizontalDivider(color = Color(0xFF1E293B))

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("AGENT RATING KEY", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                                Text("AQUA-SEC-5", fontSize = 14.sp, color = TextWhite, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("SESSION STATUS", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                                Text("CONNECTED", fontSize = 14.sp, color = Color.Green, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = { viewModel.logout() },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .border(1.dp, NeonPurple.copy(alpha = 0.8f), RoundedCornerShape(8.dp)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "TERMINATE SESSION // LOG OUT",
                                color = TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    if (selectedTab == "settings") {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "RADAR CONTROL TERMINAL // OSM API LINK",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AccentCyan,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Modulate systemic radar signals, sweep diameters, and inspect system telemetry.",
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SCANNING REACH SWEEP",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite,
                            fontFamily = FontFamily.Monospace
                        )
                        Card(
                            colors = CardDefaults.cardColors(containerColor = BgDark),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${String.format("%.1f", scanningRadius)} KM",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Slider(
                        value = scanningRadius,
                        onValueChange = { scanningRadius = it },
                        valueRange = 0.5f..10.0f,
                        modifier = Modifier.testTag("radius_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = AccentCyan,
                            activeTrackColor = AccentCyan,
                            inactiveTrackColor = Color(0xFF1E293B)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0.5 km", fontSize = 10.sp, color = TextMuted)
                        Text("10.0 km", fontSize = 10.sp, color = TextMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // OFFLINE MODE AND MAP CACHE CARD
            val isOfflineMode by viewModel.isOfflineMode.collectAsState()
            val offlineRegions by viewModel.offlineRegions.collectAsState()

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "OFFLINE OPERATION MODE",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Simulate and browse strictly local assets",
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = isOfflineMode,
                            onCheckedChange = { viewModel.toggleOfflineMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentCyan,
                                checkedTrackColor = AccentCyan.copy(alpha = 0.5f),
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color(0xFF1E293B)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color(0xFF1E293B))
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "SELECT MAP REGIONS TO CACHE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    offlineRegions.forEach { region ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(BgDark, RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
                                .padding(12.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = region.name,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextWhite,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = "Radius: ${region.radiusKm} km | Lat: ${region.latitude} Lon: ${region.longitude}",
                                            fontSize = 10.sp,
                                            color = TextMuted
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.width(8.dp))

                                    if (region.isDownloaded) {
                                        Box(
                                            modifier = Modifier
                                                .background(Color(0xFF1C3D2D), RoundedCornerShape(4.dp))
                                                .border(1.dp, Color(0xFF2E7D32), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "CACHED (${region.fountainCount} FP)",
                                                color = Color.Green,
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else if (region.downloadProgress > 0f) {
                                        Text(
                                            text = "${(region.downloadProgress * 100).toInt()}% DOWNLOADING...",
                                            color = AccentCyan,
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Button(
                                            onClick = { viewModel.downloadRegion(region) },
                                            modifier = Modifier
                                                .height(28.dp)
                                                .testTag("download_region_${region.id}"),
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text("DOWNLOAD", color = BgDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }

                                if (!region.isDownloaded && region.downloadProgress > 0f) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = region.downloadProgress,
                                        color = AccentCyan,
                                        trackColor = Color(0xFF1E293B),
                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                    ) {
                        Text(
                            text = "SYSTEM INTEGRATION TELEMETRY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(BgDark, RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
                                .padding(12.dp)
                        ) {
                            androidx.compose.foundation.lazy.LazyColumn {
                                item {
                                    Text(
                                        text = "[OK] BOOT ENGINES INITIALIZED",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = Color.Green.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = "[OK] GPS SECTOR LINK ACTIVE",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = Color.Green.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = "[SECURE] SSL PIPELINE CONFIRMED",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = Color.Green.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = "[OSM API] SCAN RADIUS: ${String.format("%.1f", scanningRadius)} KM",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = AccentCyan
                                    )
                                    Text(
                                        text = "[RECORDS] TOTAL REGISTERED: ${fountains.size}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = AccentCyan
                                    )
                                    Text(
                                        text = "[STATUS] SATELLITE INTERFACE ACTIVE",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = AccentCyan
                                    )
                                    Text(
                                        text = "[GPS] POLLING LAT: ${userLocation?.first ?: 48.8584} | LON: ${userLocation?.second ?: 2.2945}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- Simulated Native Navigation Bar ---
        Surface(
            color = Color(0xFF161B22),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 16.dp)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Explore Tab Option
            BottomNavItem(
                icon = Icons.Default.Explore,
                label = "Explore",
                isSelected = selectedTab == "explore",
                onClick = { selectedTab = "explore" }
            )

            // Saved Tab Option
            BottomNavItem(
                icon = Icons.Default.Favorite,
                label = "Saved",
                isSelected = selectedTab == "saved",
                onClick = { selectedTab = "saved" }
            )

            // Profile Tab Option
            BottomNavItem(
                icon = Icons.Default.Person,
                label = "Profile",
                isSelected = selectedTab == "profile",
                onClick = { selectedTab = "profile" }
            )

            // Settings Tab Option
            BottomNavItem(
                icon = Icons.Default.Settings,
                label = "Settings",
                isSelected = selectedTab == "settings",
                onClick = { selectedTab = "settings" }
            )
        }
    }

    // --- Add Fountain Configuration Sheet/Dialogue ---
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            confirmButton = {
                Button(
                    onClick = {
                        val latVal = addFountainLatitude.toDoubleOrNull()
                        val lonVal = addFountainLongitude.toDoubleOrNull()

                        if (addFountainName.isBlank()) {
                            Toast.makeText(context, "Name standard cannot be blank", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (latVal == null || latVal !in -90.0..90.0) {
                            Toast.makeText(context, "Provide valid Lat (-90 to 90)", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (lonVal == null || lonVal !in -180.0..180.0) {
                            Toast.makeText(context, "Provide valid Lon (-180 to 180)", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        viewModel.addCustomFountain(
                            name = addFountainName,
                            latitude = latVal,
                            longitude = lonVal,
                            description = addFountainDescription,
                            imageUrl = addFountainImageUrl
                        )
                        showAddDialog = false
                        addFountainImageUrl = null
                        Toast.makeText(context, "Localized fountain recorded", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                ) {
                    Text("SAVE FOUNTAIN", color = BgDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextWhite)
                ) {
                    Text("CANCEL")
                }
            },
            title = {
                Text(
                    text = "REGISTER FRESH WATER SOURCE",
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    color = AccentCyan,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    OutlinedTextField(
                        value = addFountainName,
                        onValueChange = { addFountainName = it },
                        label = { Text("Fountain Identifier") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                            focusedLabelColor = AccentCyan,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_name_field")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = addFountainDescription,
                        onValueChange = { addFountainDescription = it },
                        label = { Text("Details / Filtering Details") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                            focusedLabelColor = AccentCyan,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Image Upload Section
                    val imagePickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.GetContent()
                    ) { uri: Uri? -> uri?.let { addFountainImageUrl = it.toString() } }
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { imagePickerLauncher.launch("image/*") }
                            .background(BgDark, RoundedCornerShape(6.dp))
                            .border(1.dp, if (addFountainImageUrl != null) AccentCyan else TextMuted.copy(alpha=0.5f), RoundedCornerShape(6.dp))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (addFountainImageUrl != null) "PHOTO ATTACHED // TAP TO CHANGE" else "ATTACH TRANSMISSION PHOTO",
                            color = if (addFountainImageUrl != null) AccentCyan else TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = addFountainLatitude,
                            onValueChange = { addFountainLatitude = it },
                            label = { Text("Latitude") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentCyan,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedLabelColor = AccentCyan,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 4.dp)
                        )

                        OutlinedTextField(
                            value = addFountainLongitude,
                            onValueChange = { addFountainLongitude = it },
                            label = { Text("Longitude") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentCyan,
                                unfocusedBorderColor = TextMuted.copy(alpha = 0.5f),
                                focusedLabelColor = AccentCyan,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                        )
                    }
                }
            },
            containerColor = SurfaceCard,
            modifier = Modifier.border(1.dp, AccentCyan.copy(alpha = 0.3f), RoundedCornerShape(28.dp))
        )
    }
    }
}

@Composable
fun CenterLocationPlaceholder(
    onGrantSimulate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.WaterDrop,
            contentDescription = "Oasis locator branding logo",
            tint = AccentCyan.copy(alpha = 0.3f),
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "HYDROMAP RADAR SYSTEM",
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            color = AccentCyan,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Satellite locator needs global positioning system metadata coordinates. Authorize device permissions when requested.",
            fontSize = 12.sp,
            color = TextMuted,
            lineHeight = 16.sp,
            modifier = Modifier.fillMaxWidth(0.9f)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onGrantSimulate,
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.testTag("simulate_location_button")
        ) {
            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = BgDark)
            Spacer(modifier = Modifier.width(8.dp))
            Text("INITIALIZE GPS ANTENNA", color = BgDark, fontWeight = FontWeight.Bold)
        }
    }
}

// Custom Draw Teardrop Marker rendering helper
fun DrawScope.drawWaterDropMarker(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    color: Color,
    outlineColor: Color
) {
    val teardropPath = Path().apply {
        // Point down starts at base bottom center
        moveTo(left + (width / 2f), top + height)
        // Left side curve upwards
        cubicTo(
            left, top + (height * 0.70f),
            left, top + (height * 0.15f),
            left + (width / 2f), top
        )
        // Right side curve downwards
        cubicTo(
            left + width, top + (height * 0.15f),
            left + width, top + (height * 0.70f),
            left + (width / 2f), top + height
        )
        close()
    }

    // Base solid fill
    drawPath(path = teardropPath, color = color)

    // Glowing outline
    drawPath(
        path = teardropPath,
        color = outlineColor,
        style = Stroke(width = 2.dp.toPx())
    )

    // Aesthetic shine bubble near the top left core
    drawCircle(
        color = Color.White.copy(alpha = 0.5f),
        radius = width * 0.1f,
        center = Offset(left + (width * 0.35f), top + (height * 0.35f))
    )
}

@Composable
fun BottomNavItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val duration = 250
    val colorTransition = animateColorAsState(
        targetValue = if (isSelected) AccentCyan else TextMuted,
        animationSpec = tween(durationMillis = duration),
        label = "color"
    )
    val scaleTransition = animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 0.95f,
        animationSpec = tween(durationMillis = duration),
        label = "scale"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 12.dp)
            .graphicsLayer(scaleX = scaleTransition.value, scaleY = scaleTransition.value),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colorTransition.value,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label.uppercase(),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = colorTransition.value,
            letterSpacing = 0.5.sp
        )
    }
}
