package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.OpahrideGeoUtils
import com.example.data.maps.PlacePrediction
import com.example.data.model.DriverMotionState
import com.example.data.model.DriverOffer
import com.example.data.model.LuandaPlace
import com.example.data.model.PaymentMethod
import com.example.data.model.RadarUiState
import com.example.data.model.RideChatItem
import com.example.data.model.RiderRideStage
import com.example.data.model.TripReceipt
import com.example.data.model.VehicleCategory
import com.example.ui.components.ElevatedWhiteSearchBar
import com.example.ui.components.LuandaMapView
import com.example.ui.components.MapsHandoffChip
import com.example.ui.components.OpahridePrimaryButton
import com.example.ui.components.RideChatDialog
import com.example.ui.components.TripRatingBar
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
import com.example.ui.viewmodel.RiderFlowState

@Composable
fun RiderHomeScreen(
    state: RiderFlowState,
    walletBalanceKz: Int,
    radarState: RadarUiState,
    onOpenPlanner: () -> Unit,
    onClosePlanner: () -> Unit,
    onSelectPickup: (LuandaPlace) -> Unit,
    onSelectDestination: (LuandaPlace) -> Unit,
    onSelectCategory: (VehicleCategory) -> Unit,
    onAdjustFare: (Int) -> Unit,
    onSelectPayment: (PaymentMethod) -> Unit,
    onRequestOffers: () -> Unit,
    onCancelRide: () -> Unit,
    onCompleteNow: () -> Unit,
    onDismissReceipt: () -> Unit,
    onOpenRadarAi: () -> Unit,
    placePredictions: List<PlacePrediction> = emptyList(),
    placesSearchLoading: Boolean = false,
    placesSearchError: String? = null,
    hasMapsApiKey: Boolean = false,
    chatMessages: List<RideChatItem> = emptyList(),
    onSearchPlaces: (String) -> Unit = {},
    onSelectPrediction: (PlacePrediction, Boolean, (LuandaPlace) -> Unit) -> Unit = { _, _, _ -> },
    onClearPlaceSearch: () -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onSubmitRating: (String, Int, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pickingPickup by remember { mutableStateOf<Boolean?>(null) }
    var showChatDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = state.stage == RiderRideStage.PLANNING || state.stage == RiderRideStage.OFFERS_RECEIVED) {
        if (state.stage == RiderRideStage.OFFERS_RECEIVED) {
            onOpenPlanner()
        } else {
            onClosePlanner()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(PureWhite)) {
        // Full-bleed Google Maps / Luanda View
        val showDriverOnMap = state.stage == RiderRideStage.DRIVER_EN_ROUTE ||
            state.stage == RiderRideStage.DRIVER_ARRIVED ||
            state.stage == RiderRideStage.IN_PROGRESS

        LuandaMapView(
            pickupLatLng = state.pickup.latLng,
            pickupLabel = state.pickup.name,
            destinationLatLng = state.destination.latLng,
            destinationLabel = state.destination.name,
            driverLatLng = if (showDriverOnMap) state.liveDriverPosition else null,
            driverMotionState = state.liveDriverMotion,
            driverSpeedKmh = state.liveDriverSpeedKmh,
            routePoints = state.routeWaypoints,
            modifier = Modifier.fillMaxSize()
        )

        // Top floating pure-white search bar (when IDLE)
        AnimatedVisibility(
            visible = state.stage == RiderRideStage.IDLE,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ElevatedWhiteSearchBar(
                    text = "",
                    placeholder = "Para onde vamos hoje?",
                    onClick = onOpenPlanner,
                    leadingIcon = Icons.Rounded.Search,
                    testTag = "rider_search_bar"
                )
                // Compact Radar Luanda ao Vivo pill card
                Surface(
                    onClick = onOpenRadarAi,
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radar_compact_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(OpahOrangeTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Radar Luanda ao Vivo",
                                tint = OpahOrange,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Radar Luanda ao Vivo",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkBlack
                            )
                            val radarSub = when (radarState) {
                                is RadarUiState.Ready -> radarState.summary.take(70) + "..."
                                is RadarUiState.Loading -> "A consultar trânsito e locais em tempo real..."
                                is RadarUiState.Error -> "Toque para actualizar via Gemini"
                                RadarUiState.Idle -> "Trânsito, obras, combustível e paragens seguras"
                            }
                            Text(
                                text = radarSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (radarState is RadarUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = OpahOrange,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }
        }

        // Bottom Sheet Card by stage
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = PureWhite,
            shadowElevation = 18.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            when (state.stage) {
                RiderRideStage.IDLE -> {
                    IdleRiderBottomPanel(
                        pickup = state.pickup,
                        destination = state.destination,
                        estimatedFareKz = state.recommendedFareKz,
                        walletBalanceKz = walletBalanceKz,
                        onQuickDestination = {
                            onSelectDestination(it)
                            onOpenPlanner()
                        },
                        onStartPlan = onOpenPlanner
                    )
                }

                RiderRideStage.PLANNING -> {
                    TripPlannerSheet(
                        state = state,
                        onPickPickup = { pickingPickup = true },
                        onPickDestination = { pickingPickup = false },
                        onSelectCategory = onSelectCategory,
                        onAdjustFare = onAdjustFare,
                        onSelectPayment = onSelectPayment,
                        onRequestOffers = onRequestOffers,
                        onClose = onClosePlanner
                    )
                }

                RiderRideStage.OFFERS_RECEIVED -> {
                    SearchingDriversSheet(
                        pickupName = state.pickup.name,
                        destName = state.destination.name,
                        offerFareKz = state.activeFareKz,
                        onCancel = onCancelRide
                    )
                }

                RiderRideStage.DRIVER_EN_ROUTE,
                RiderRideStage.DRIVER_ARRIVED,
                RiderRideStage.IN_PROGRESS -> {
                    ActiveRiderTripSheet(
                        state = state,
                        onOpenMaps = {
                            openExternalGoogleMapsNavigation(
                                context,
                                state.destination.latLng,
                                state.destination.name
                            )
                        },
                        onOpenChat = { showChatDialog = true },
                        onCompleteNow = onCompleteNow,
                        onCancel = onCancelRide
                    )
                }

                RiderRideStage.COMPLETED -> {
                    Box(modifier = Modifier.padding(24.dp)) {
                        Text("Viagem concluída!", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }

    // Luanda landmark & Google Places picker dialog
    if (pickingPickup != null) {
        val isPickup = pickingPickup == true
        LuandaPlacePickerDialog(
            title = if (isPickup) "Escolher recolha" else "Escolher destino",
            places = OpahrideGeoUtils.luandaPlaces,
            predictions = placePredictions,
            isSearching = placesSearchLoading,
            searchError = placesSearchError,
            hasMapsApiKey = hasMapsApiKey,
            onSearchQueryChange = onSearchPlaces,
            onSelectPrediction = { pred ->
                onSelectPrediction(pred, isPickup) { pickingPickup = null }
            },
            onSelect = { place ->
                if (isPickup) onSelectPickup(place) else onSelectDestination(place)
                onClearPlaceSearch()
                pickingPickup = null
            },
            onDismiss = {
                onClearPlaceSearch()
                pickingPickup = null
            }
        )
    }

    if (showChatDialog && state.activeOffer != null) {
        RideChatDialog(
            counterpartyName = "${state.activeOffer.driverName} · ${state.activeOffer.plate}",
            messages = chatMessages,
            onSendMessage = onSendChatMessage,
            onDismiss = { showChatDialog = false }
        )
    }

    // Completed Receipt Dialog with Post-Trip Rating
    state.lastReceipt?.let { receipt ->
        TripReceiptDialog(
            receipt = receipt,
            onSubmitRating = { stars, comment -> onSubmitRating(receipt.id, stars, comment) },
            onDismiss = onDismissReceipt
        )
    }
}

@Composable
private fun IdleRiderBottomPanel(
    pickup: LuandaPlace,
    destination: LuandaPlace,
    estimatedFareKz: Int,
    walletBalanceKz: Int,
    onQuickDestination: (LuandaPlace) -> Unit,
    onStartPlan: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Destinos frequentes em Luanda",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkBlack
                )
                Text(
                    text = "Carteira: ${formatKz(walletBalanceKz)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
            Surface(
                shape = CircleShape,
                color = OpahOrangeTint
            ) {
                Text(
                    text = "Desde ${formatKz(estimatedFareKz)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = OpahOrange,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OpahrideGeoUtils.luandaPlaces.take(6).forEach { place ->
                Surface(
                    onClick = { onQuickDestination(place) },
                    shape = RoundedCornerShape(14.dp),
                    color = SurfacePill,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = if (place.id == destination.id) OpahOrange else InkBlack,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkBlack,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        OpahridePrimaryButton(
            text = "Planear viagem · ${pickup.name.take(10)} → ${destination.name.take(10)}",
            onClick = onStartPlan,
            modifier = Modifier.fillMaxWidth(),
            testTag = "plan_trip_cta"
        )
    }
}

@Composable
private fun TripPlannerSheet(
    state: RiderFlowState,
    onPickPickup: () -> Unit,
    onPickDestination: () -> Unit,
    onSelectCategory: (VehicleCategory) -> Unit,
    onAdjustFare: (Int) -> Unit,
    onSelectPayment: (PaymentMethod) -> Unit,
    onRequestOffers: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Planear viagem", style = MaterialTheme.typography.titleLarge, color = InkBlack)
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = InkBlack)
            }
        }

        // Pickup & Destination elevated selectors
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = onPickPickup,
                shape = RoundedCornerShape(16.dp),
                color = SurfacePill,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("select_pickup")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = InkBlack, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("Recolha", style = MaterialTheme.typography.labelSmall, color = MutedGray)
                        Text(
                            state.pickup.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = InkBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Surface(
                onClick = onPickDestination,
                shape = RoundedCornerShape(16.dp),
                color = SurfacePill,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("select_destination")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = OpahOrange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("Destino", style = MaterialTheme.typography.labelSmall, color = MutedGray)
                        Text(
                            state.destination.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = InkBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${"%.1f".format(state.distanceKm)} km · cerca de ${state.durationMin} min em Luanda",
                style = MaterialTheme.typography.bodySmall,
                color = MutedGray
            )
            Surface(
                shape = CircleShape,
                color = if (state.isLiveTrafficRoute) StatusEmeraldTint else SurfacePill
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Traffic,
                        contentDescription = null,
                        tint = if (state.isLiveTrafficRoute) StatusEmerald else MutedGray,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (state.isLiveTrafficRoute) "Trânsito ao vivo" else "Rota estimada",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isLiveTrafficRoute) StatusEmerald else MutedGray,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Category selector (OPAH Go, Comfort, XL, Premium, Moto)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VehicleCategory.entries.forEach { cat ->
                val active = cat == state.selectedCategory
                Surface(
                    onClick = { onSelectCategory(cat) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) InkBlack else SurfacePill,
                    modifier = Modifier
                        .width(114.dp)
                        .heightIn(min = 82.dp)
                        .testTag("category_${cat.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (cat == VehicleCategory.MOTO) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar,
                            contentDescription = cat.label,
                            tint = if (active) OpahOrange else InkBlack,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) PureWhite else InkBlack,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = formatKz(cat.estimateFareKz(state.distanceKm)),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) PureWhite.copy(alpha = 0.85f) else MutedGray,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Kwanza Fare Negotiation (-300 Kz / +300 Kz)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = OpahOrangeTint,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { onAdjustFare(-300) },
                    shape = CircleShape,
                    color = PureWhite,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(48.dp).testTag("fare_minus_300")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Baixar 300 Kz", tint = InkBlack)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Sua oferta (Kz)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedGray
                    )
                    Text(
                        text = formatKz(state.activeFareKz),
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkBlack,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Ajuste de -300 / +300 Kz",
                        style = MaterialTheme.typography.labelSmall,
                        color = OpahOrange
                    )
                }
                Surface(
                    onClick = { onAdjustFare(300) },
                    shape = CircleShape,
                    color = PureWhite,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(48.dp).testTag("fare_plus_300")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Aumentar 300 Kz", tint = InkBlack)
                    }
                }
            }
        }

        // Payment Method Selector (Carteira, Multicaixa, Dinheiro)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentMethod.entries.forEach { method ->
                val active = method == state.paymentMethod
                Surface(
                    onClick = { onSelectPayment(method) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) InkBlack else SurfacePill,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pay_${method.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (method) {
                                PaymentMethod.CARTEIRA -> Icons.Rounded.AccountBalanceWallet
                                PaymentMethod.MULTICAIXA -> Icons.Rounded.CreditCard
                                PaymentMethod.DINHEIRO -> Icons.Rounded.Payments
                            },
                            contentDescription = method.label,
                            tint = if (active) OpahOrange else InkBlack,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = method.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) PureWhite else InkBlack,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        OpahridePrimaryButton(
            text = "Procurar motoristas · ${formatKz(state.activeFareKz)}",
            onClick = onRequestOffers,
            modifier = Modifier.fillMaxWidth(),
            testTag = "request_offers_button"
        )
    }
}

@Composable
private fun SearchingDriversSheet(
    pickupName: String,
    destName: String,
    offerFareKz: Int,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("A procurar motoristas reais", style = MaterialTheme.typography.titleLarge, color = InkBlack)
                Text("$pickupName → $destName · ${formatKz(offerFareKz)}", style = MaterialTheme.typography.bodySmall, color = MutedGray)
            }
            androidx.compose.material3.CircularProgressIndicator(
                color = OpahOrange,
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp)
            )
        }
        Surface(shape = RoundedCornerShape(16.dp), color = SurfacePill, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "O seu pedido foi publicado em tempo real na nuvem. Assim que um motorista aceitar, verá a sua localização GPS ao vivo aqui.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedGray,
                modifier = Modifier.padding(14.dp)
            )
        }
        OpahridePrimaryButton(
            text = "Cancelar pedido",
            containerColor = SurfacePill,
            contentColor = InkBlack,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cancel_searching_ride_button"
        )
    }
}

@Composable
private fun ActiveRiderTripSheet(
    state: RiderFlowState,
    onOpenMaps: () -> Unit,
    onOpenChat: () -> Unit,
    onCompleteNow: () -> Unit,
    onCancel: () -> Unit
) {
    val offer = state.activeOffer ?: return
    val statusBg = when (state.liveDriverMotion) {
        DriverMotionState.MOVING -> StatusEmeraldTint
        DriverMotionState.TRAFFIC_STOPPED -> StatusAmberTint
        DriverMotionState.PARKED -> SurfacePill
    }
    val statusFg = when (state.liveDriverMotion) {
        DriverMotionState.MOVING -> StatusEmerald
        DriverMotionState.TRAFFIC_STOPPED -> StatusAmber
        DriverMotionState.PARKED -> InkBlack
    }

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
                val stageTitle = when (state.stage) {
                    RiderRideStage.DRIVER_EN_ROUTE -> "Motorista a caminho"
                    RiderRideStage.DRIVER_ARRIVED -> "Motorista chegou ao ponto"
                    else -> "Viagem em curso"
                }
                Text(stageTitle, style = MaterialTheme.typography.titleLarge, color = InkBlack)
                Text(
                    text = if (offer.plate.isNotBlank()) {
                        "${offer.driverName} · ${offer.vehicleModel} (${offer.plate})"
                    } else {
                        "${offer.driverName} · ${offer.vehicleModel}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
            Surface(shape = CircleShape, color = statusBg) {
                Text(
                    text = if (state.liveDriverMotion == DriverMotionState.MOVING) {
                        "${state.liveDriverSpeedKmh} km/h"
                    } else {
                        state.liveDriverMotion.labelPt
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = statusFg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        LinearProgressIndicator(
            progress = { (state.tripProgressPercent / 100f).coerceIn(0f, 1f) },
            color = OpahOrange,
            trackColor = SurfacePill,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
        )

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
                modifier = Modifier.heightIn(min = 48.dp).testTag("rider_open_chat")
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
                text = "Concluir",
                onClick = onCompleteNow,
                containerColor = InkBlack,
                modifier = Modifier.weight(1f),
                testTag = "complete_rider_trip"
            )
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Cancelar viagem", color = MutedGray)
        }
    }
}

@Composable
private fun LuandaPlacePickerDialog(
    title: String,
    places: List<LuandaPlace>,
    predictions: List<PlacePrediction>,
    isSearching: Boolean,
    searchError: String?,
    hasMapsApiKey: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectPrediction: (PlacePrediction) -> Unit,
    onSelect: (LuandaPlace) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredPlaces = remember(query, places) {
        if (query.isBlank()) places
        else places.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.zone.contains(query, ignoreCase = true) ||
                it.address.contains(query, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = PureWhite,
            shadowElevation = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = InkBlack)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = InkBlack)
                    }
                }

                TextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onSearchQueryChange(it)
                    },
                    placeholder = { Text("Pesquisar rua, bairro ou local em Luanda...", color = MutedGray) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = OpahOrange) },
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = OpahOrange)
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = SurfacePill,
                        unfocusedContainerColor = SurfacePill,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = InkBlack,
                        unfocusedTextColor = InkBlack
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("place_search_input")
                )

                if (!hasMapsApiKey) {
                    Surface(shape = RoundedCornerShape(12.dp), color = OpahOrangeTint, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Locais populares de Luanda activos. Adicione sep_api_key nos Segredos para pesquisa Google Places livre.",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpahOrange,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else if (searchError != null) {
                    Text(searchError, style = MaterialTheme.typography.labelSmall, color = StatusAmber)
                }

                LazyColumn(
                    modifier = Modifier.height(310.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (predictions.isNotEmpty()) {
                        items(predictions, key = { "pred_${it.placeId}" }) { pred ->
                            Surface(
                                onClick = { onSelectPrediction(pred) },
                                shape = RoundedCornerShape(14.dp),
                                color = OpahOrangeTint,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = OpahOrange)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(pred.primaryText, style = MaterialTheme.typography.titleSmall, color = InkBlack)
                                        Text(pred.secondaryText, style = MaterialTheme.typography.bodySmall, color = MutedGray)
                                    }
                                }
                            }
                        }
                    }
                    items(filteredPlaces, key = { it.id }) { place ->
                        Surface(
                            onClick = { onSelect(place) },
                            shape = RoundedCornerShape(14.dp),
                            color = SurfacePill,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = OpahOrange)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(place.name, style = MaterialTheme.typography.titleSmall, color = InkBlack)
                                    Text("${place.zone} · ${place.address}", style = MaterialTheme.typography.bodySmall, color = MutedGray)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TripReceiptDialog(
    receipt: TripReceipt,
    onDismiss: () -> Unit,
    onSubmitRating: ((Int, String) -> Unit)? = null,
    defaultEmail: String = "",
    emailReceiptState: com.example.data.remote.BackendActionState = com.example.data.remote.BackendActionState.Idle,
    onSendEmailReceipt: ((String) -> Unit)? = null,
    onClearEmailReceiptState: () -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = PureWhite,
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StatusEmerald,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text("Recibo da viagem", style = MaterialTheme.typography.titleLarge, color = InkBlack)
                        Text("Ref. ${receipt.id} · ${receipt.categoryLabel}", style = MaterialTheme.typography.bodySmall, color = MutedGray)
                    }
                }

                Surface(shape = RoundedCornerShape(16.dp), color = SurfacePill, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReceiptRow("Percurso", "${receipt.pickupName} → ${receipt.destinationName}")
                        ReceiptRow("Pagamento", receipt.paymentLabel)
                        ReceiptRow("Distância / Tempo", "${"%.1f".format(receipt.distanceKm)} km · ${receipt.durationMin} min")
                        ReceiptRow("Parceiro", receipt.counterpartyName)
                        ReceiptRow("Total bruto", formatKz(receipt.grossFareKz), bold = true)
                        ReceiptRow("Comissão Opahride (12%)", "- ${formatKz(receipt.commissionKz)}")
                        ReceiptRow("Líquido motorista", formatKz(receipt.netDriverKz), highlight = true)
                    }
                }

                if (onSendEmailReceipt != null) {
                    com.example.ui.components.EmailReceiptSection(
                        defaultEmail = defaultEmail,
                        actionState = emailReceiptState,
                        onSendEmail = onSendEmailReceipt,
                        onClearState = onClearEmailReceiptState
                    )
                }

                if (onSubmitRating != null) {
                    TripRatingBar(onSubmitRating = onSubmitRating)
                }

                OpahridePrimaryButton(
                    text = "Concluir",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "dismiss_receipt_button"
                )
            }
        }
    }
}

@Composable
private fun ReceiptRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedGray)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold || highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight) StatusEmerald else InkBlack
        )
    }
}
