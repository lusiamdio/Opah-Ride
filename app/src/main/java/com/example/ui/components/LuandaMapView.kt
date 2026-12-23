package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PersonPinCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.local.OpahrideGeoUtils
import com.example.data.model.DriverMotionState
import com.example.data.model.SurgeHotspot
import com.example.ui.theme.InkBlack
import com.example.ui.theme.LuandaArterial
import com.example.ui.theme.LuandaLand
import com.example.ui.theme.LuandaOcean
import com.example.ui.theme.LuandaPark
import com.example.ui.theme.LuandaRoad
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRed
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
@Composable
fun LuandaMapView(
    pickupLatLng: LatLng?,
    pickupLabel: String?,
    destinationLatLng: LatLng?,
    destinationLabel: String?,
    driverLatLng: LatLng?,
    driverMotionState: DriverMotionState = DriverMotionState.MOVING,
    driverSpeedKmh: Int = 0,
    routePoints: List<LatLng> = emptyList(),
    // For Driver view: walking rider polyline to Paragem Coberta
    riderOriginLatLng: LatLng? = null,
    riderCurrentLatLng: LatLng? = null,
    coveredStopLatLng: LatLng? = null,
    showWalkingPolyline: Boolean = false,
    surgeHotspots: List<SurgeHotspot> = emptyList(),
    onGpsLocationUpdated: (LatLng) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val hasValidMapsKey = remember {
        val k = BuildConfig.sep_api_key
        k.isNotBlank() && !k.startsWith("MY_")
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val focusTarget = driverLatLng ?: riderCurrentLatLng ?: pickupLatLng ?: OpahrideGeoUtils.LUANDA_CENTER
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(focusTarget, 12.6f)
    }

    fun recenterOnDeviceGps() {
        if (!hasLocationPermission) return
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            val target = if (loc != null) LatLng(loc.latitude, loc.longitude) else OpahrideGeoUtils.LUANDA_CENTER
            onGpsLocationUpdated(target)
            if (hasValidMapsKey) {
                scope.launch {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(target, 14f))
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) recenterOnDeviceGps()
    }

    LaunchedEffect(pickupLatLng, destinationLatLng) {
        if (hasValidMapsKey && pickupLatLng != null && destinationLatLng != null) {
            val midLat = (pickupLatLng.latitude + destinationLatLng.latitude) / 2.0
            val midLng = (pickupLatLng.longitude + destinationLatLng.longitude) / 2.0
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(midLat, midLng), 12.2f)
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (hasValidMapsKey) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isMyLocationEnabled = hasLocationPermission,
                    isTrafficEnabled = true
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    myLocationButtonEnabled = false,
                    compassEnabled = false,
                    mapToolbarEnabled = false
                )
            ) {
                // Driver Surge Hotspots in Luanda
                surgeHotspots.forEach { spot ->
                    Circle(
                        center = spot.latLng,
                        radius = spot.radiusMeters,
                        fillColor = OpahOrange.copy(alpha = 0.14f),
                        strokeColor = OpahOrange.copy(alpha = 0.45f),
                        strokeWidth = 2f
                    )
                }

                // Active driving route polyline
                if (routePoints.size >= 2) {
                    Polyline(
                        points = routePoints,
                        color = OpahOrange,
                        width = 11f
                    )
                }

                // Dotted walking polyline when rider walks to Paragem Coberta
                if (showWalkingPolyline && riderOriginLatLng != null && coveredStopLatLng != null) {
                    val walkPts = listOfNotNull(riderOriginLatLng, riderCurrentLatLng, coveredStopLatLng)
                    Polyline(
                        points = walkPts,
                        color = InkBlack,
                        width = 8f,
                        pattern = listOf(Dash(18f), Gap(14f))
                    )
                }

                if (pickupLatLng != null) {
                    MarkerComposable(
                        state = MarkerState(position = pickupLatLng),
                        title = pickupLabel ?: "Recolha"
                    ) {
                        MapPinBadge(
                            color = InkBlack,
                            icon = Icons.Rounded.LocationOn,
                            label = pickupLabel?.take(14)
                        )
                    }
                }

                if (destinationLatLng != null) {
                    MarkerComposable(
                        state = MarkerState(position = destinationLatLng),
                        title = destinationLabel ?: "Destino"
                    ) {
                        MapPinBadge(
                            color = OpahOrange,
                            icon = Icons.Rounded.Flag,
                            label = destinationLabel?.take(14)
                        )
                    }
                }

                if (driverLatLng != null) {
                    val motionColor = when (driverMotionState) {
                        DriverMotionState.MOVING -> StatusEmerald
                        DriverMotionState.TRAFFIC_STOPPED -> StatusAmber
                        DriverMotionState.PARKED -> InkBlack
                    }
                    MarkerComposable(
                        state = MarkerState(position = driverLatLng),
                        title = "${driverMotionState.labelPt} · $driverSpeedKmh km/h"
                    ) {
                        DriverCarMarker(
                            tint = motionColor,
                            speedLabel = if (driverMotionState == DriverMotionState.MOVING) {
                                "$driverSpeedKmh km/h"
                            } else {
                                driverMotionState.labelPt
                            }
                        )
                    }
                }

                if (riderCurrentLatLng != null) {
                    MarkerComposable(
                        state = MarkerState(position = riderCurrentLatLng),
                        title = "Passageiro a caminhar"
                    ) {
                        MapPinBadge(
                            color = StatusEmerald,
                            icon = Icons.Rounded.PersonPinCircle,
                            label = "Passageiro"
                        )
                    }
                }
            }
        } else {
            // Minimalist Luanda projected vector radar view when sep_api_key placeholder is not yet replaced
            LuandaVectorRadarCanvas(
                pickupLatLng = pickupLatLng,
                pickupLabel = pickupLabel,
                destinationLatLng = destinationLatLng,
                destinationLabel = destinationLabel,
                driverLatLng = driverLatLng,
                driverMotionState = driverMotionState,
                driverSpeedKmh = driverSpeedKmh,
                routePoints = routePoints,
                riderOriginLatLng = riderOriginLatLng,
                riderCurrentLatLng = riderCurrentLatLng,
                coveredStopLatLng = coveredStopLatLng,
                showWalkingPolyline = showWalkingPolyline,
                surgeHotspots = surgeHotspots,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle status pill when Maps API key isn't configured in Secrets yet
        if (!hasValidMapsKey) {
            Surface(
                shape = CircleShape,
                color = PureWhite.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(OpahOrange)
                    )
                    Text(
                        text = "Luanda · Adicione sep_api_key nos Segredos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedGray
                    )
                }
            }
        }

        // GPS Recenter floating button (48.dp touch target)
        Surface(
            shape = CircleShape,
            color = PureWhite,
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
        ) {
            IconButton(
                onClick = {
                    if (hasLocationPermission) {
                        recenterOnDeviceGps()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("gps_recenter_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = "Centrar no GPS",
                    tint = InkBlack,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun LuandaVectorRadarCanvas(
    pickupLatLng: LatLng?,
    pickupLabel: String?,
    destinationLatLng: LatLng?,
    destinationLabel: String?,
    driverLatLng: LatLng?,
    driverMotionState: DriverMotionState,
    driverSpeedKmh: Int,
    routePoints: List<LatLng>,
    riderOriginLatLng: LatLng?,
    riderCurrentLatLng: LatLng?,
    coveredStopLatLng: LatLng?,
    showWalkingPolyline: Boolean,
    surgeHotspots: List<SurgeHotspot>,
    modifier: Modifier = Modifier
) {
    // Accurate Luanda bounding box covering Ilha do Cabo -> Benfica / Kilamba
    val minLat = -9.010
    val maxLat = -8.765
    val minLng = 13.135
    val maxLng = 13.285

    fun project(latLng: LatLng, width: Float, height: Float): Offset {
        val x = ((latLng.longitude - minLng) / (maxLng - minLng)).toFloat().coerceIn(0.08f, 0.92f) * width
        val y = ((maxLat - latLng.latitude) / (maxLat - minLat)).toFloat().coerceIn(0.14f, 0.80f) * height
        return Offset(x, y)
    }

    val pulseTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(modifier = modifier.background(LuandaLand)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Atlantic Ocean & Baía de Luanda along the West/Northwest coast
            val oceanPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.56f, 0f)
                cubicTo(w * 0.42f, h * 0.14f, w * 0.34f, h * 0.25f, w * 0.30f, h * 0.36f)
                cubicTo(w * 0.24f, h * 0.52f, w * 0.18f, h * 0.72f, w * 0.10f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(oceanPath, color = LuandaOcean)

            // Ilha do Cabo sandbar spit
            drawLine(
                color = LuandaLand,
                start = Offset(w * 0.48f, h * 0.08f),
                end = Offset(w * 0.57f, h * 0.22f),
                strokeWidth = 14f,
                cap = StrokeCap.Round
            )

            // Green park accents (Parque da Cidade / Talatona)
            drawCircle(LuandaPark, radius = w * 0.08f, center = Offset(w * 0.62f, h * 0.52f))
            drawCircle(LuandaPark, radius = w * 0.06f, center = Offset(w * 0.74f, h * 0.34f))

            // Clean minimalist Luanda road grid (Marginal, Av. 21 de Janeiro, Samba, Via Expressa)
            val roadColor = LuandaRoad
            for (i in 1..6) {
                drawLine(
                    color = roadColor,
                    start = Offset(w * 0.18f, h * (i * 0.13f)),
                    end = Offset(w, h * (i * 0.12f)),
                    strokeWidth = 6f
                )
            }
            // Arterial orange-tinted corridors
            val marginal = Path().apply {
                moveTo(w * 0.56f, h * 0.16f)
                quadraticTo(w * 0.44f, h * 0.34f, w * 0.32f, h * 0.58f)
                quadraticTo(w * 0.25f, h * 0.76f, w * 0.18f, h)
            }
            drawPath(marginal, color = LuandaArterial, style = Stroke(width = 10f, cap = StrokeCap.Round))

            val viaExpressa = Path().apply {
                moveTo(w * 0.64f, h * 0.20f)
                quadraticTo(w * 0.72f, h * 0.48f, w * 0.80f, h * 0.85f)
            }
            drawPath(viaExpressa, color = roadColor, style = Stroke(width = 9f, cap = StrokeCap.Round))

            // Surge Hotspots (Driver view)
            surgeHotspots.forEach { spot ->
                val center = project(spot.latLng, w, h)
                drawCircle(
                    color = OpahOrange.copy(alpha = 0.14f),
                    radius = (42f * spot.multiplier.toFloat()) * pulseScale,
                    center = center
                )
                drawCircle(
                    color = OpahOrange.copy(alpha = 0.32f),
                    radius = 22f * spot.multiplier.toFloat(),
                    center = center
                )
            }

            // Solid orange active route polyline
            if (routePoints.size >= 2) {
                val rPath = Path().apply {
                    val start = project(routePoints.first(), w, h)
                    moveTo(start.x, start.y)
                    routePoints.drop(1).forEach { pt ->
                        val p = project(pt, w, h)
                        lineTo(p.x, p.y)
                    }
                }
                drawPath(
                    path = rPath,
                    color = OpahOrange,
                    style = Stroke(width = 10f, cap = StrokeCap.Round)
                )
            }

            // Dotted walking polyline when rider walks to Paragem Coberta
            if (showWalkingPolyline && riderOriginLatLng != null && coveredStopLatLng != null) {
                val start = project(riderOriginLatLng, w, h)
                val mid = riderCurrentLatLng?.let { project(it, w, h) }
                val end = project(coveredStopLatLng, w, h)
                val walkPath = Path().apply {
                    moveTo(start.x, start.y)
                    if (mid != null) lineTo(mid.x, mid.y)
                    lineTo(end.x, end.y)
                }
                drawPath(
                    path = walkPath,
                    color = InkBlack,
                    style = Stroke(
                        width = 6f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                    )
                )
            }

            // Pin Dots aligned to exact projection
            pickupLatLng?.let {
                val p = project(it, w, h)
                drawCircle(InkBlack, radius = 12f, center = p)
                drawCircle(PureWhite, radius = 5f, center = p)
            }
            destinationLatLng?.let {
                val d = project(it, w, h)
                drawCircle(OpahOrange.copy(alpha = 0.25f), radius = 22f * pulseScale, center = d)
                drawCircle(OpahOrange, radius = 12f, center = d)
                drawCircle(PureWhite, radius = 5f, center = d)
            }
            driverLatLng?.let {
                val dr = project(it, w, h)
                val c = when (driverMotionState) {
                    DriverMotionState.MOVING -> StatusEmerald
                    DriverMotionState.TRAFFIC_STOPPED -> StatusAmber
                    DriverMotionState.PARKED -> InkBlack
                }
                drawCircle(c.copy(alpha = 0.2f), radius = 26f * pulseScale, center = dr)
                drawCircle(PureWhite, radius = 15f, center = dr)
                drawCircle(c, radius = 11f, center = dr)
            }
            riderCurrentLatLng?.let {
                val r = project(it, w, h)
                drawCircle(StatusEmerald.copy(alpha = 0.22f), radius = 20f * pulseScale, center = r)
                drawCircle(StatusEmerald, radius = 10f, center = r)
                drawCircle(PureWhite, radius = 4f, center = r)
            }
        }

        // Clean Luanda neighborhood labels overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (driverLatLng != null) {
                DriverStatusFloatBadge(motionState = driverMotionState, speedKmh = driverSpeedKmh)
            }
            if (pickupLabel != null && destinationLabel != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite.copy(alpha = 0.94f),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = "$pickupLabel → $destinationLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkBlack,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DriverStatusFloatBadge(
    motionState: DriverMotionState,
    speedKmh: Int
) {
    val dotColor = when (motionState) {
        DriverMotionState.MOVING -> StatusEmerald
        DriverMotionState.TRAFFIC_STOPPED -> StatusAmber
        DriverMotionState.PARKED -> InkBlack
    }
    Surface(
        shape = CircleShape,
        color = PureWhite,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = if (motionState == DriverMotionState.MOVING) {
                    "${motionState.labelPt} · $speedKmh km/h"
                } else {
                    motionState.labelPt
                },
                style = MaterialTheme.typography.labelSmall,
                color = InkBlack,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MapPinBadge(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!label.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PureWhite,
                shadowElevation = 4.dp
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkBlack,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DriverCarMarker(
    tint: Color,
    speedLabel: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = InkBlack,
            shadowElevation = 4.dp
        ) {
            Text(
                text = speedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DirectionsCar,
                contentDescription = speedLabel,
                tint = PureWhite,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
