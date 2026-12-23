package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.OpahrideGeoUtils
import com.example.data.model.DriverTripStage
import com.example.data.model.RideChatItem
import com.example.data.model.RideRequest
import com.example.data.model.SessionState
import com.example.data.remote.CloudRideDispatch
import com.example.ui.components.LuandaMapView
import com.example.ui.components.MapsHandoffChip
import com.example.ui.components.OpahridePrimaryButton
import com.example.ui.components.RideChatDialog
import com.example.ui.components.formatKz
import com.example.ui.components.openExternalGoogleMapsNavigation
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberTint
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldTint
import com.example.ui.theme.SurfacePill
import com.example.ui.viewmodel.DriverFlowState

@Composable
fun DriverHomeScreen(
    state: DriverFlowState,
    session: SessionState,
    onToggleOnline: (Boolean) -> Unit,
    onToggleFatigueControl: (Boolean) -> Unit,
    onAdjustCounterOffer: (String, Int, Int) -> Unit,
    onAdvanceTrip: () -> Unit,
    onDismissReceipt: () -> Unit,
    onGpsUpdated: (com.google.android.gms.maps.model.LatLng) -> Unit,
    isForegroundGpsActive: Boolean = false,
    openCloudRides: List<CloudRideDispatch> = emptyList(),
    chatMessages: List<RideChatItem> = emptyList(),
    onStartGpsService: () -> Unit = {},
    onStopGpsService: () -> Unit = {},
    onAcceptCloudRide: (CloudRideDispatch, Int?) -> Unit = { _, _ -> },
    onSendChatMessage: (String) -> Unit = {},
    onSubmitRating: (String, Int, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeReq = state.activeRequest
    val remainingFatigueMin = (240 - session.onlineMinutesToday).coerceAtLeast(0)
    var showChatDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onToggleOnline(true)
        if (fineGranted) onStartGpsService()
    }

    val handleOnlineToggle: (Boolean) -> Unit = { turnOn ->
        if (turnOn) {
            val hasLoc = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val perms = buildList {
                if (!hasLoc) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (perms.isEmpty()) {
                onToggleOnline(true)
                onStartGpsService()
            } else {
                permissionLauncher.launch(perms.toTypedArray())
            }
        } else {
            onToggleOnline(false)
            onStopGpsService()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(PureWhite)) {
        LuandaMapView(
            pickupLatLng = activeReq?.coveredStopSpot,
            pickupLabel = activeReq?.pickup?.coveredStopName ?: "Paragem Coberta",
            destinationLatLng = activeReq?.destination?.latLng,
            destinationLabel = activeReq?.destination?.name,
            driverLatLng = state.currentPosition,
            routePoints = state.routeWaypoints,
            riderOriginLatLng = activeReq?.initialRiderSpot,
            riderCurrentLatLng = state.riderCurrentSpot,
            coveredStopLatLng = activeReq?.coveredStopSpot,
            showWalkingPolyline = false,
            surgeHotspots = emptyList(),
            onGpsLocationUpdated = onGpsUpdated,
            modifier = Modifier.fillMaxSize()
        )

        // Top floating Driver Control Pill (Online/Offline + 4h Fatigue badge)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = PureWhite,
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (state.isOnline) StatusEmerald else MutedGray)
                        )
                        Column {
                            Text(
                                text = if (state.isOnline) "Online" else "Offline",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkBlack
                            )
                            Text(
                                text = if (isForegroundGpsActive) {
                                    "GPS activo · ${state.currentSpeedKmh} km/h · Comissão 12%"
                                } else {
                                    "KYC ${session.completedKycIds.size}/${OpahrideGeoUtils.kycChecklist.size} · Comissão 12%"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isForegroundGpsActive) StatusEmerald else MutedGray
                            )
                        }
                    }
                    Switch(
                        checked = state.isOnline,
                        onCheckedChange = handleOnlineToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = StatusEmerald,
                            uncheckedThumbColor = PureWhite,
                            uncheckedTrackColor = MutedGray
                        ),
                        modifier = Modifier.testTag("driver_online_toggle")
                    )
                }
            }

            // 4-Hour Fatigue Control Switch
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (remainingFatigueMin < 45 && session.fatigueControlEnabled) StatusAmberTint else PureWhite,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = if (remainingFatigueMin < 45) StatusAmber else OpahOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Controlo de fadiga (4h)",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkBlack
                            )
                            Text(
                                text = if (session.fatigueControlEnabled) {
                                    "Restam ${remainingFatigueMin / 60}h ${remainingFatigueMin % 60}m antes da pausa"
                                } else {
                                    "Aviso desactivado"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedGray
                            )
                        }
                    }
                    Switch(
                        checked = session.fatigueControlEnabled,
                        onCheckedChange = onToggleFatigueControl,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = OpahOrange
                        ),
                        modifier = Modifier.testTag("driver_fatigue_switch")
                    )
                }
            }
        }

        // Bottom Sheet: Active Trip Navigation or Incoming Queue
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = PureWhite,
            shadowElevation = 18.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            if (activeReq != null && state.tripStage != DriverTripStage.IDLE) {
                ActiveDriverTripSheet(
                    request = activeReq,
                    stage = state.tripStage,
                    agreedFareKz = state.agreedFareKz.takeIf { it > 0 } ?: activeReq.riderOfferKz,
                    walkProgress = state.riderWalkProgress,
                    statusBanner = state.statusBanner,
                    onOpenMaps = {
                        val target = if (state.tripStage == DriverTripStage.IN_PROGRESS) {
                            activeReq.destination.latLng
                        } else {
                            activeReq.coveredStopSpot
                        }
                        val label = if (state.tripStage == DriverTripStage.IN_PROGRESS) {
                            activeReq.destination.name
                        } else {
                            activeReq.pickup.coveredStopName
                        }
                        openExternalGoogleMapsNavigation(context, target, label)
                    },
                    onOpenChat = { showChatDialog = true },
                    onAdvance = onAdvanceTrip
                )
            } else {
                IncomingRequestsSheet(
                    openCloudRides = openCloudRides,
                    counterOffers = state.counterOfferMap,
                    isOnline = state.isOnline,
                    onAdjustCounter = onAdjustCounterOffer,
                    onAcceptCloudRide = onAcceptCloudRide
                )
            }
        }
    }

    if (showChatDialog && activeReq != null) {
        RideChatDialog(
            counterpartyName = activeReq.riderName,
            messages = chatMessages,
            onSendMessage = onSendChatMessage,
            onDismiss = { showChatDialog = false }
        )
    }

    state.lastReceipt?.let { receipt ->
        TripReceiptDialog(
            receipt = receipt,
            onSubmitRating = { stars, comment -> onSubmitRating(receipt.id, stars, comment) },
            onDismiss = onDismissReceipt
        )
    }
}

@Composable
private fun IncomingRequestsSheet(
    openCloudRides: List<CloudRideDispatch>,
    counterOffers: Map<String, Int>,
    isOnline: Boolean,
    onAdjustCounter: (String, Int, Int) -> Unit,
    onAcceptCloudRide: (CloudRideDispatch, Int?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Pedidos ao vivo", style = MaterialTheme.typography.titleLarge, color = InkBlack)
                Text(
                    text = if (isOnline) "Pedidos reais sincronizados na nuvem" else "Fique online para receber pedidos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
            if (openCloudRides.isNotEmpty()) {
                Surface(shape = CircleShape, color = OpahOrangeTint) {
                    Text(
                        text = "${openCloudRides.size} activo(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = OpahOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (openCloudRides.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfacePill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isOnline) "A aguardar pedidos reais..." else "Encontra-se offline",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkBlack
                    )
                    Text(
                        text = if (isOnline) {
                            "Assim que um passageiro pedir viagem perto de si, o pedido aparecerá aqui em tempo real."
                        } else {
                            "Active o botão Online no topo para partilhar GPS e receber pedidos de passageiros."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedGray
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.height(250.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(openCloudRides, key = { "cloud_${it.id}" }) { cloud ->
                    val baseOffer = cloud.offerFareKz.toInt()
                    val offerKz = counterOffers[cloud.id] ?: baseOffer
                    val netKz = (offerKz * (1.0 - OpahrideGeoUtils.COMMISSION_RATE)).toInt()
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OpahOrangeTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = OpahOrange, modifier = Modifier.size(14.dp))
                                        Text(cloud.riderFirstName.ifBlank { "Passageiro" }, style = MaterialTheme.typography.titleSmall, color = InkBlack)
                                    }
                                    Text(
                                        text = "${cloud.pickupName} → ${cloud.destinationName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkBlack,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${cloud.category} · ${cloud.paymentMethod}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedGray
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatKz(offerKz), style = MaterialTheme.typography.titleMedium, color = InkBlack, fontWeight = FontWeight.ExtraBold)
                                    Text("Líq. ${formatKz(netKz)}", style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { onAdjustCounter(cloud.id, baseOffer, -300) },
                                    shape = CircleShape,
                                    color = PureWhite,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "-300 Kz", tint = InkBlack)
                                    }
                                }
                                Surface(
                                    onClick = { onAdjustCounter(cloud.id, baseOffer, 300) },
                                    shape = CircleShape,
                                    color = PureWhite,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Add, contentDescription = "+300 Kz", tint = InkBlack)
                                    }
                                }
                                OpahridePrimaryButton(
                                    text = if (offerKz != baseOffer) "Aceitar (${formatKz(offerKz)})" else "Aceitar",
                                    onClick = { onAcceptCloudRide(cloud, offerKz) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "accept_cloud_${cloud.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDriverTripSheet(
    request: RideRequest,
    stage: DriverTripStage,
    agreedFareKz: Int,
    walkProgress: Float,
    statusBanner: String?,
    onOpenMaps: () -> Unit,
    onOpenChat: () -> Unit,
    onAdvance: () -> Unit
) {
    val netKz = (agreedFareKz * (1.0 - OpahrideGeoUtils.COMMISSION_RATE)).toInt()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (stage) {
                        DriverTripStage.HEADING_TO_PICKUP -> "A caminho da Paragem Coberta"
                        DriverTripStage.AT_PICKUP -> "Aguardar ${request.riderName}"
                        else -> "Em viagem para ${request.destination.name}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = InkBlack
                )
                Text(
                    text = statusBanner ?: "${request.pickup.coveredStopName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatKz(agreedFareKz), style = MaterialTheme.typography.titleMedium, color = InkBlack, fontWeight = FontWeight.ExtraBold)
                Text("Líq. ${formatKz(netKz)}", style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
            }
        }

        if (stage != DriverTripStage.IN_PROGRESS) {
            Surface(shape = RoundedCornerShape(14.dp), color = StatusEmeraldTint, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (walkProgress >= 1f) {
                                "${request.riderName} chegou à ${request.pickup.coveredStopName}"
                            } else {
                                "Linha tracejada: passageiro a caminhar até à Paragem Coberta (${(walkProgress * 100).toInt()}%)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusEmerald
                        )
                    }
                    LinearProgressIndicator(
                        progress = { walkProgress.coerceIn(0f, 1f) },
                        color = StatusEmerald,
                        trackColor = PureWhite,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MapsHandoffChip(onClick = onOpenMaps, modifier = Modifier.weight(1f))
            Surface(
                onClick = onOpenChat,
                shape = CircleShape,
                color = OpahOrangeTint,
                modifier = Modifier.heightIn(min = 48.dp).testTag("driver_open_chat")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Chat", tint = OpahOrange, modifier = Modifier.size(18.dp))
                    Text("Chat", style = MaterialTheme.typography.labelMedium, color = OpahOrange, fontWeight = FontWeight.Bold)
                }
            }
            OpahridePrimaryButton(
                text = when (stage) {
                    DriverTripStage.HEADING_TO_PICKUP -> "Cheguei"
                    DriverTripStage.AT_PICKUP -> "Iniciar"
                    else -> "Concluir"
                },
                icon = Icons.Rounded.CheckCircle,
                onClick = onAdvance,
                containerColor = InkBlack,
                modifier = Modifier.weight(1f),
                testTag = "driver_advance_stage"
            )
        }
    }
}
