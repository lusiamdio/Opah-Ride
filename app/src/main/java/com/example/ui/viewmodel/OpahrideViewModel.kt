package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.OficinaAiService
import com.example.data.local.AiMessageEntity
import com.example.data.local.OpahrideDatabase
import com.example.data.local.OpahrideGeoUtils
import com.example.data.local.SessionPreferences
import com.example.data.local.TripEntity
import com.example.data.local.WalletTxEntity
import com.example.data.maps.GoogleMapsApiService
import com.example.data.maps.PlacePrediction
import com.example.data.model.AiChatMessage
import com.example.data.model.AiUiState
import com.example.data.model.AppTab
import com.example.data.model.DriverMotionState
import com.example.data.model.DriverOffer
import com.example.data.model.DriverTripStage
import com.example.data.model.GroundedSource
import com.example.data.model.GroundingMode
import com.example.data.model.LuandaPlace
import com.example.data.model.PaymentMethod
import com.example.data.model.RadarUiState
import com.example.data.model.RideChatItem
import com.example.data.model.RideRequest
import com.example.data.model.RiderRideStage
import com.example.data.model.SessionState
import com.example.data.model.TripReceipt
import com.example.data.model.UserRole
import com.example.data.model.VehicleCategory
import com.example.data.model.WalletTransaction
import com.example.data.remote.BackendActionState
import com.example.data.remote.BackendProxyService
import com.example.data.remote.CloudRideDispatch
import com.example.data.remote.CloudSosIncident
import com.example.data.remote.OpahrideFirestoreRepository
import com.example.location.ForegroundLocationService
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val TAG = "OpahrideViewModel"

class OpahrideViewModel(application: Application) : AndroidViewModel(application) {

    private val db = OpahrideDatabase.getInstance(application)
    private val tripDao = db.tripDao()
    private val walletDao = db.walletDao()
    private val aiMessageDao = db.aiMessageDao()
    private val prefs = SessionPreferences(application)
    private val aiService = OficinaAiService()
    private val mapsApi = GoogleMapsApiService()
    private val firestoreRepo = OpahrideFirestoreRepository(application)
    private val backendProxy = BackendProxyService()

    val hasMapsApiKey: Boolean get() = mapsApi.hasValidKey

    val session: StateFlow<SessionState> = prefs.sessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SessionState()
    )

    val kycPhotos: StateFlow<Map<String, String>> = prefs.observeKycPhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val kycStatuses: StateFlow<Map<String, String>> = prefs.observeKycStatuses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val tripHistory: StateFlow<List<TripReceipt>> = tripDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walletTransactions: StateFlow<List<WalletTransaction>> = walletDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isForegroundGpsActive: StateFlow<Boolean> = ForegroundLocationService.isTracking

    val aiMessages: StateFlow<List<AiChatMessage>> = aiMessageDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.MAPA)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showSosDialog = MutableStateFlow(false)
    val showSosDialog: StateFlow<Boolean> = _showSosDialog.asStateFlow()

    private val _riderState = MutableStateFlow(
        RiderFlowState().let { it.copy(negotiatedFareKz = it.recommendedFareKz) }
    )
    val riderState: StateFlow<RiderFlowState> = _riderState.asStateFlow()

    private val _driverState = MutableStateFlow(DriverFlowState())
    val driverState: StateFlow<DriverFlowState> = _driverState.asStateFlow()

    private val _groundingMode = MutableStateFlow(GroundingMode.GOOGLE_SEARCH)
    val groundingMode: StateFlow<GroundingMode> = _groundingMode.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _radarUiState = MutableStateFlow<RadarUiState>(RadarUiState.Idle)
    val radarUiState: StateFlow<RadarUiState> = _radarUiState.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow<String?>(null)
    val cloudSyncStatus: StateFlow<String?> = _cloudSyncStatus.asStateFlow()

    private val _sosIncidents = MutableStateFlow<List<CloudSosIncident>>(emptyList())
    val sosIncidents: StateFlow<List<CloudSosIncident>> = _sosIncidents.asStateFlow()

    private val _openCloudRides = MutableStateFlow<List<CloudRideDispatch>>(emptyList())
    val openCloudRides: StateFlow<List<CloudRideDispatch>> = _openCloudRides.asStateFlow()

    private val _activeCloudRideId = MutableStateFlow<String?>(null)
    private val _activeCloudParticipants = MutableStateFlow<List<String>>(emptyList())

    private val _rideChatMessages = MutableStateFlow<List<RideChatItem>>(emptyList())
    val rideChatMessages: StateFlow<List<RideChatItem>> = _rideChatMessages.asStateFlow()

    private val _placePredictions = MutableStateFlow<List<PlacePrediction>>(emptyList())
    val placePredictions: StateFlow<List<PlacePrediction>> = _placePredictions.asStateFlow()

    private val _placesSearchLoading = MutableStateFlow(false)
    val placesSearchLoading: StateFlow<Boolean> = _placesSearchLoading.asStateFlow()

    private val _placesSearchError = MutableStateFlow<String?>(null)
    val placesSearchError: StateFlow<String?> = _placesSearchError.asStateFlow()

    private val _phoneVerified = MutableStateFlow(false)
    val phoneVerified: StateFlow<Boolean> = _phoneVerified.asStateFlow()

    private val _verifiedPhone = MutableStateFlow("")
    val verifiedPhone: StateFlow<String> = _verifiedPhone.asStateFlow()

    private val _otpSentToMasked = MutableStateFlow<String?>(null)
    val otpSentToMasked: StateFlow<String?> = _otpSentToMasked.asStateFlow()

    private val _otpActionState = MutableStateFlow<BackendActionState>(BackendActionState.Idle)
    val otpActionState: StateFlow<BackendActionState> = _otpActionState.asStateFlow()

    private val _emailReceiptState = MutableStateFlow<BackendActionState>(BackendActionState.Idle)
    val emailReceiptState: StateFlow<BackendActionState> = _emailReceiptState.asStateFlow()

    private val _deleteAccountState = MutableStateFlow<BackendActionState>(BackendActionState.Idle)
    val deleteAccountState: StateFlow<BackendActionState> = _deleteAccountState.asStateFlow()

    private var boundUid: String? = null
    private var gpsObserverJob: Job? = null
    private var profileListenerJob: Job? = null
    private var tripsListenerJob: Job? = null
    private var sosListenerJob: Job? = null
    private var openRidesListenerJob: Job? = null
    private var activeRideListenerJob: Job? = null
    private var rideMessagesListenerJob: Job? = null
    private var searchDebounceJob: Job? = null

    init {
        gpsObserverJob = viewModelScope.launch {
            ForegroundLocationService.latestFix.collect { fix ->
                if (fix != null) {
                    _driverState.update { cur ->
                        cur.copy(
                            currentPosition = fix.latLng,
                            currentSpeedKmh = fix.speedKmh,
                            currentMotion = fix.motionState
                        )
                    }
                    val rideId = _activeCloudRideId.value
                    if (rideId != null && boundUid != null && session.value.role == UserRole.MOTORISTA) {
                        firestoreRepo.updateRideTelemetry(
                            rideId = rideId,
                            driverLat = fix.latLng.latitude,
                            driverLng = fix.latLng.longitude,
                            speedKmh = fix.speedKmh,
                            motion = fix.motionState
                        )
                    }
                }
            }
        }
    }

    // --- Cloud Authentication & Real-Time Firestore Listeners ---
    fun bindAuthenticatedUser(uid: String, displayName: String?, preferredRole: UserRole) {
        if (uid.isBlank() || boundUid == uid) return
        clearCloudListeners()
        boundUid = uid
        _cloudSyncStatus.value = "A sincronizar com a nuvem Opahride..."

        viewModelScope.launch {
            val safeName = displayName?.takeIf { it.isNotBlank() } ?: session.value.fullName.ifBlank { preferredRole.labelPt }
            prefs.saveLogin(role = preferredRole, phone = session.value.phone, name = safeName)
            firestoreRepo.upsertUserProfile(
                role = preferredRole,
                displayName = safeName,
                phone = session.value.phone,
                walletBalanceKz = session.value.walletBalanceKz,
                completedKycIds = session.value.completedKycIds,
                kycStatusMap = kycStatuses.value,
                fatigueControlEnabled = session.value.fatigueControlEnabled,
                onlineMinutesToday = session.value.onlineMinutesToday,
                preferredPayment = session.value.preferredPayment
            ).onSuccess {
                _cloudSyncStatus.value = "Sincronizado"
            }.onFailure {
                _cloudSyncStatus.value = "Sem ligação à nuvem"
            }
        }

        profileListenerJob = viewModelScope.launch {
            firestoreRepo.observeProfile()
                .catch { e ->
                    if (e !is CancellationException) {
                        Log.w(TAG, "Profile listener error: ${e.message}")
                        _cloudSyncStatus.value = "Sincronização em espera"
                    }
                }
                .collect { profile ->
                    if (profile != null) {
                        val role = runCatching { UserRole.valueOf(profile.role) }.getOrDefault(preferredRole)
                        prefs.saveLogin(role, profile.phone, profile.displayName)
                        prefs.updateWalletBalance(profile.walletBalanceKz.toInt())
                        prefs.setFatigueControl(profile.fatigueControlEnabled)
                        prefs.setOnlineMinutes(profile.onlineMinutesToday.toInt())
                        _phoneVerified.value = profile.phoneVerified
                        _verifiedPhone.value = profile.verifiedPhone
                        _cloudSyncStatus.value = "Sincronizado"
                    }
                }
        }

        tripsListenerJob = viewModelScope.launch {
            firestoreRepo.observeUserTrips()
                .catch { e -> if (e !is CancellationException) Log.w(TAG, "Trips listener: ${e.message}") }
                .collect { cloudTrips ->
                    if (cloudTrips.isNotEmpty()) {
                        tripDao.insertAll(cloudTrips.map { TripEntity.fromDomain(it) })
                    }
                }
        }

        sosListenerJob = viewModelScope.launch {
            firestoreRepo.observeSosIncidents()
                .catch { e -> if (e !is CancellationException) Log.w(TAG, "SOS listener: ${e.message}") }
                .collect { _sosIncidents.value = it }
        }

        openRidesListenerJob = viewModelScope.launch {
            firestoreRepo.observeOpenRides()
                .catch { e -> if (e !is CancellationException) Log.w(TAG, "Rides listener: ${e.message}") }
                .collect { rides ->
                    _openCloudRides.value = rides.filter { it.riderUid != boundUid }
                }
        }
    }

    fun clearCloudListeners() {
        profileListenerJob?.cancel()
        tripsListenerJob?.cancel()
        sosListenerJob?.cancel()
        openRidesListenerJob?.cancel()
        activeRideListenerJob?.cancel()
        rideMessagesListenerJob?.cancel()
        boundUid = null
        _activeCloudRideId.value = null
        _activeCloudParticipants.value = emptyList()
        _rideChatMessages.value = emptyList()
        _sosIncidents.value = emptyList()
        _openCloudRides.value = emptyList()
        _cloudSyncStatus.value = null
        _phoneVerified.value = false
        _verifiedPhone.value = ""
        _otpSentToMasked.value = null
        _otpActionState.value = BackendActionState.Idle
        _emailReceiptState.value = BackendActionState.Idle
    }

    private fun attachActiveRideListener(rideId: String) {
        activeRideListenerJob?.cancel()
        activeRideListenerJob = viewModelScope.launch {
            firestoreRepo.observeRideById(rideId)
                .catch { e -> if (e !is CancellationException) Log.w(TAG, "Active ride listener: ${e.message}") }
                .collect { ride ->
                    if (ride == null) return@collect
                    _activeCloudParticipants.value = ride.participantUids
                    if (session.value.role == UserRole.PASSAGEIRO) {
                        val driverPos = if (ride.driverLat != null && ride.driverLng != null) {
                            LatLng(ride.driverLat, ride.driverLng)
                        } else {
                            null
                        }
                        val motion = runCatching { DriverMotionState.valueOf(ride.driverMotion) }
                            .getOrDefault(DriverMotionState.PARKED)
                        when (ride.status) {
                            "SEARCHING" -> {
                                _riderState.update { it.copy(stage = RiderRideStage.OFFERS_RECEIVED) }
                            }
                            "ACCEPTED", "ARRIVED", "IN_PROGRESS" -> {
                                val nextStage = when (ride.status) {
                                    "ARRIVED" -> RiderRideStage.DRIVER_ARRIVED
                                    "IN_PROGRESS" -> RiderRideStage.IN_PROGRESS
                                    else -> RiderRideStage.DRIVER_EN_ROUTE
                                }
                                val progress = when (ride.status) {
                                    "ACCEPTED" -> 30
                                    "ARRIVED" -> 50
                                    else -> 75
                                }
                                val activeOffer = DriverOffer(
                                    id = ride.id,
                                    driverName = ride.driverFirstName?.ifBlank { "Motorista" } ?: "Motorista",
                                    rating = 0.0,
                                    completedTrips = 0,
                                    vehicleModel = "Viatura Opahride",
                                    plate = "",
                                    color = "",
                                    category = runCatching { VehicleCategory.valueOf(ride.category) }
                                        .getOrDefault(_riderState.value.selectedCategory),
                                    fareKz = ride.offerFareKz.toInt(),
                                    etaMinutes = _riderState.value.durationMin,
                                    distanceKm = _riderState.value.distanceKm,
                                    motionState = motion,
                                    speedKmh = ride.driverSpeedKmh.toInt(),
                                    position = driverPos ?: _riderState.value.pickup.latLng
                                )
                                _riderState.update {
                                    it.copy(
                                        stage = nextStage,
                                        activeOffer = activeOffer,
                                        liveDriverPosition = driverPos,
                                        liveDriverMotion = motion,
                                        liveDriverSpeedKmh = ride.driverSpeedKmh.toInt(),
                                        tripProgressPercent = progress
                                    )
                                }
                            }
                            "COMPLETED" -> completeRiderTrip(ride.offerFareKz.toInt(), ride.driverFirstName)
                            "CANCELLED" -> {
                                _riderState.update {
                                    it.copy(
                                        stage = RiderRideStage.IDLE,
                                        activeOffer = null,
                                        liveDriverPosition = null,
                                        tripProgressPercent = 0
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }

    private fun attachRideMessagesListener(rideId: String) {
        rideMessagesListenerJob?.cancel()
        rideMessagesListenerJob = viewModelScope.launch {
            firestoreRepo.observeRideMessages(rideId)
                .catch { e -> if (e !is CancellationException) Log.w(TAG, "Chat listener: ${e.message}") }
                .collect { cloudMsgs ->
                    val myUid = boundUid
                    _rideChatMessages.value = cloudMsgs.map { msg ->
                        RideChatItem(
                            id = msg.id.ifBlank { "${msg.createdAt?.seconds ?: 0}_${msg.senderUid}" },
                            senderName = msg.senderName,
                            text = msg.text,
                            isMine = msg.senderUid == myUid,
                            timestampMs = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setSosDialogVisible(visible: Boolean) {
        _showSosDialog.value = visible
    }

    fun switchRole(newRole: UserRole) {
        viewModelScope.launch {
            prefs.switchRole(newRole)
            _selectedTab.value = AppTab.MAPA
            syncProfileToCloud(roleOverride = newRole)
        }
    }

    fun prepareSignOut(context: Context) {
        stopDriverGpsService(context)
        clearCloudListeners()
        viewModelScope.launch {
            prefs.signOut()
            _selectedTab.value = AppTab.MAPA
        }
    }

    private fun syncProfileToCloud(roleOverride: UserRole? = null) {
        if (boundUid == null) return
        val s = session.value
        val role = roleOverride ?: s.role
        viewModelScope.launch {
            firestoreRepo.upsertUserProfile(
                role = role,
                displayName = s.fullName.ifBlank { role.labelPt },
                phone = s.phone,
                walletBalanceKz = s.walletBalanceKz,
                completedKycIds = s.completedKycIds,
                kycStatusMap = kycStatuses.value,
                fatigueControlEnabled = s.fatigueControlEnabled,
                onlineMinutesToday = s.onlineMinutesToday,
                preferredPayment = s.preferredPayment
            )
        }
    }

    // --- Global Google Places & Directions API ---
    fun searchPlaces(query: String) {
        searchDebounceJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _placePredictions.value = emptyList()
            _placesSearchError.value = null
            _placesSearchLoading.value = false
            return
        }
        if (!mapsApi.hasValidKey) {
            _placePredictions.value = emptyList()
            _placesSearchError.value = "Adicione sep_api_key nos Segredos para pesquisa Google Places."
            return
        }
        val biasLoc = activeAiLocation()
        searchDebounceJob = viewModelScope.launch {
            delay(280)
            _placesSearchLoading.value = true
            _placesSearchError.value = null
            mapsApi.searchPlaces(trimmed, biasLoc)
                .onSuccess { _placePredictions.value = it }
                .onFailure { _placesSearchError.value = it.message }
            _placesSearchLoading.value = false
        }
    }

    fun clearPlaceSearch() {
        searchDebounceJob?.cancel()
        _placePredictions.value = emptyList()
        _placesSearchError.value = null
        _placesSearchLoading.value = false
    }

    fun selectPlacePrediction(prediction: PlacePrediction, isPickup: Boolean, onResolved: (LuandaPlace) -> Unit) {
        viewModelScope.launch {
            _placesSearchLoading.value = true
            mapsApi.fetchPlaceDetails(prediction)
                .onSuccess { place ->
                    if (isPickup) setPickup(place) else setDestination(place)
                    clearPlaceSearch()
                    onResolved(place)
                }
                .onFailure { _placesSearchError.value = it.message }
            _placesSearchLoading.value = false
        }
    }

    private fun refreshRoutePolyline() {
        val origin = _riderState.value.pickup.latLng
        val dest = _riderState.value.destination.latLng
        val directLine = listOf(origin, dest)
        _riderState.update {
            it.copy(
                routeWaypoints = directLine,
                routeDistanceKmOverride = null,
                routeDurationMinOverride = null,
                isLiveTrafficRoute = false
            )
        }
        if (!mapsApi.hasValidKey) return
        viewModelScope.launch {
            mapsApi.fetchDrivingRoute(origin, dest).onSuccess { route ->
                _riderState.update { cur ->
                    val updated = cur.copy(
                        routeWaypoints = route.points.ifEmpty { directLine },
                        routeDistanceKmOverride = route.distanceKm,
                        routeDurationMinOverride = route.durationMin,
                        isLiveTrafficRoute = route.isLiveTraffic
                    )
                    updated.copy(negotiatedFareKz = updated.recommendedFareKz)
                }
            }
        }
    }

    // --- Real-Time Rider Flow (Cloud Firestore Only) ---
    fun openTripPlanner() {
        _riderState.update { it.copy(stage = RiderRideStage.PLANNING) }
        refreshRoutePolyline()
    }

    fun closeTripPlannerToIdle() {
        _riderState.update { it.copy(stage = RiderRideStage.IDLE) }
    }

    fun setPickup(place: LuandaPlace) {
        _riderState.update { cur ->
            val updated = cur.copy(pickup = place, routeDistanceKmOverride = null, routeDurationMinOverride = null)
            updated.copy(negotiatedFareKz = updated.recommendedFareKz)
        }
        refreshRoutePolyline()
    }

    fun setDestination(place: LuandaPlace) {
        _riderState.update { cur ->
            val updated = cur.copy(destination = place, routeDistanceKmOverride = null, routeDurationMinOverride = null)
            updated.copy(negotiatedFareKz = updated.recommendedFareKz)
        }
        refreshRoutePolyline()
    }

    fun selectCategory(category: VehicleCategory) {
        _riderState.update { cur ->
            val updated = cur.copy(selectedCategory = category)
            updated.copy(negotiatedFareKz = updated.recommendedFareKz)
        }
    }

    fun adjustRiderOffer(deltaKz: Int) {
        _riderState.update { cur ->
            val minFare = cur.selectedCategory.baseFareKz
            val maxFare = (cur.recommendedFareKz * 2.5).roundToInt()
            cur.copy(negotiatedFareKz = (cur.activeFareKz + deltaKz).coerceIn(minFare, maxFare))
        }
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        _riderState.update { it.copy(paymentMethod = method) }
        viewModelScope.launch {
            prefs.setPreferredPayment(method)
            syncProfileToCloud()
        }
    }

    fun requestDriverOffers() {
        val cur = _riderState.value
        _riderState.update { it.copy(stage = RiderRideStage.OFFERS_RECEIVED, offers = emptyList()) }
        if (boundUid != null) {
            viewModelScope.launch {
                firestoreRepo.createRideDispatch(
                    riderFirstName = session.value.fullName.ifBlank { "Passageiro" },
                    pickupName = cur.pickup.name,
                    destinationName = cur.destination.name,
                    pickupLat = cur.pickup.latLng.latitude,
                    pickupLng = cur.pickup.latLng.longitude,
                    destLat = cur.destination.latLng.latitude,
                    destLng = cur.destination.latLng.longitude,
                    category = cur.selectedCategory.name,
                    paymentMethod = cur.paymentMethod.name,
                    offerFareKz = cur.activeFareKz
                ).onSuccess { rideId ->
                    _activeCloudRideId.value = rideId
                    _activeCloudParticipants.value = listOfNotNull(boundUid)
                    attachActiveRideListener(rideId)
                    attachRideMessagesListener(rideId)
                }
            }
        }
    }

    fun completeRiderTripNow() {
        val cur = _riderState.value
        val offer = cur.activeOffer ?: return
        completeRiderTrip(offer.fareKz, offer.driverName)
    }

    private fun completeRiderTrip(grossFareKz: Int, driverName: String?) {
        activeRideListenerJob?.cancel()
        val cur = _riderState.value
        val commission = (grossFareKz * OpahrideGeoUtils.COMMISSION_RATE).roundToInt()
        val receipt = TripReceipt(
            id = _activeCloudRideId.value?.take(12)?.uppercase() ?: "OP-${System.currentTimeMillis() % 100000}",
            role = UserRole.PASSAGEIRO,
            pickupName = cur.pickup.name,
            destinationName = cur.destination.name,
            categoryLabel = cur.selectedCategory.label,
            paymentLabel = cur.paymentMethod.label,
            grossFareKz = grossFareKz,
            commissionKz = commission,
            netDriverKz = grossFareKz - commission,
            distanceKm = cur.distanceKm,
            durationMin = cur.durationMin,
            counterpartyName = driverName?.ifBlank { "Motorista" } ?: "Motorista",
            vehicleInfo = "Viatura Opahride",
            timestampMs = System.currentTimeMillis()
        )
        _riderState.update {
            it.copy(
                stage = RiderRideStage.COMPLETED,
                liveDriverMotion = DriverMotionState.PARKED,
                liveDriverSpeedKmh = 0,
                tripProgressPercent = 100,
                lastReceipt = receipt
            )
        }
        viewModelScope.launch {
            tripDao.insert(TripEntity.fromDomain(receipt))
            if (cur.paymentMethod == PaymentMethod.CARTEIRA && session.value.walletBalanceKz > 0) {
                val bal = session.value.walletBalanceKz
                prefs.updateWalletBalance((bal - grossFareKz).coerceAtLeast(0))
                walletDao.insert(
                    WalletTxEntity(
                        title = "Viagem · ${cur.pickup.name} → ${cur.destination.name}",
                        amountKz = grossFareKz,
                        isCredit = false,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
            if (boundUid != null) {
                firestoreRepo.saveTripReceipt(receipt)
                _activeCloudRideId.value?.let { rideId ->
                    firestoreRepo.updateRideTelemetry(
                        rideId = rideId,
                        driverLat = cur.destination.latLng.latitude,
                        driverLng = cur.destination.latLng.longitude,
                        speedKmh = 0,
                        motion = DriverMotionState.PARKED,
                        status = "COMPLETED"
                    )
                }
                syncProfileToCloud()
            }
        }
    }

    fun cancelRiderRide() {
        activeRideListenerJob?.cancel()
        val rideId = _activeCloudRideId.value
        val pickupPos = _riderState.value.pickup.latLng
        if (rideId != null && boundUid != null) {
            viewModelScope.launch {
                firestoreRepo.updateRideTelemetry(rideId, pickupPos.latitude, pickupPos.longitude, 0, DriverMotionState.PARKED, "CANCELLED")
            }
        }
        _activeCloudRideId.value = null
        _riderState.update {
            it.copy(
                stage = RiderRideStage.IDLE,
                activeOffer = null,
                offers = emptyList(),
                liveDriverPosition = null,
                tripProgressPercent = 0
            )
        }
    }

    fun dismissRiderReceipt() {
        _activeCloudRideId.value = null
        _riderState.update {
            it.copy(
                stage = RiderRideStage.IDLE,
                activeOffer = null,
                offers = emptyList(),
                liveDriverPosition = null,
                lastReceipt = null,
                tripProgressPercent = 0
            )
        }
    }

    // --- Real-Time Driver Flow & Foreground GPS Service ---
    fun startDriverGpsService(context: Context) {
        try {
            ForegroundLocationService.start(context)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start foreground GPS service: ${e.message}")
        }
    }

    fun stopDriverGpsService(context: Context) {
        try {
            ForegroundLocationService.stop(context)
        } catch (_: Exception) {
        }
    }

    fun toggleDriverOnline(online: Boolean) {
        val currentSession = session.value
        if (online && currentSession.fatigueControlEnabled && currentSession.onlineMinutesToday >= 240) {
            _driverState.update { it.copy(statusBanner = "Limite de fadiga de 4h atingido. Faça uma pausa segura.") }
            return
        }
        _driverState.update {
            it.copy(
                isOnline = online,
                statusBanner = if (online) "Online com GPS activo." else "Ficou offline."
            )
        }
    }

    fun toggleFatigueControl(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setFatigueControl(enabled)
            syncProfileToCloud()
        }
    }

    fun resetFatigueTimer() {
        viewModelScope.launch {
            prefs.setOnlineMinutes(0)
            _driverState.update { it.copy(statusBanner = "Pausa concluída. Contador de fadiga reiniciado.") }
            syncProfileToCloud()
        }
    }

    fun saveKycPhoto(itemId: String, photoUri: String) {
        viewModelScope.launch {
            prefs.saveKycPhotoUri(itemId, photoUri)
            syncProfileToCloud()
        }
    }

    fun adjustDriverCounterOffer(requestId: String, baseOfferKz: Int, deltaKz: Int) {
        _driverState.update { cur ->
            val currentVal = cur.counterOfferMap[requestId] ?: baseOfferKz
            cur.copy(counterOfferMap = cur.counterOfferMap + (requestId to (currentVal + deltaKz).coerceIn(500, 100000)))
        }
    }

    fun acceptOpenCloudRide(cloudRide: CloudRideDispatch, agreedFareOverrideKz: Int? = null) {
        val pickup = LuandaPlace(
            id = "cloud_p_${cloudRide.id}",
            name = cloudRide.pickupName,
            zone = "",
            address = cloudRide.pickupName,
            latLng = LatLng(cloudRide.pickupLat, cloudRide.pickupLng),
            coveredStopName = "Paragem Coberta · ${cloudRide.pickupName}"
        )
        val dest = LuandaPlace(
            id = "cloud_d_${cloudRide.id}",
            name = cloudRide.destinationName,
            zone = "",
            address = cloudRide.destinationName,
            latLng = LatLng(cloudRide.destLat, cloudRide.destLng)
        )
        val dist = OpahrideGeoUtils.distanceKm(pickup.latLng, dest.latLng)
        val cat = runCatching { VehicleCategory.valueOf(cloudRide.category) }.getOrDefault(VehicleCategory.OPAH_GO)
        val pay = runCatching { PaymentMethod.valueOf(cloudRide.paymentMethod) }.getOrDefault(PaymentMethod.MULTICAIXA)
        val agreedFare = agreedFareOverrideKz ?: cloudRide.offerFareKz.toInt()
        val req = RideRequest(
            id = cloudRide.id,
            riderName = cloudRide.riderFirstName.ifBlank { "Passageiro" },
            riderRating = 0.0,
            pickup = pickup,
            destination = dest,
            category = cat,
            paymentMethod = pay,
            riderOfferKz = cloudRide.offerFareKz.toInt(),
            distanceKm = dist,
            durationMin = OpahrideGeoUtils.estimateMinutes(dist, cat),
            initialRiderSpot = pickup.latLng,
            coveredStopSpot = pickup.latLng
        )
        _activeCloudRideId.value = cloudRide.id
        _activeCloudParticipants.value = listOfNotNull(cloudRide.riderUid, boundUid).distinct()
        attachRideMessagesListener(cloudRide.id)
        _driverState.update {
            it.copy(
                isOnline = true,
                tripStage = DriverTripStage.HEADING_TO_PICKUP,
                activeRequest = req,
                agreedFareKz = agreedFare,
                riderCurrentSpot = pickup.latLng,
                riderWalkProgress = 0f,
                routeWaypoints = listOf(it.currentPosition, pickup.latLng),
                statusBanner = "A dirigir para ${pickup.coveredStopName}."
            )
        }
        viewModelScope.launch {
            firestoreRepo.acceptCloudRide(
                rideId = cloudRide.id,
                riderUid = cloudRide.riderUid,
                driverFirstName = session.value.fullName.ifBlank { "Motorista" },
                agreedFareKz = agreedFare,
                driverLat = _driverState.value.currentPosition.latitude,
                driverLng = _driverState.value.currentPosition.longitude
            )
        }
    }

    fun advanceDriverTripStage() {
        val cur = _driverState.value
        val req = cur.activeRequest ?: return
        val rideId = _activeCloudRideId.value
        when (cur.tripStage) {
            DriverTripStage.HEADING_TO_PICKUP -> {
                _driverState.update {
                    it.copy(
                        tripStage = DriverTripStage.AT_PICKUP,
                        statusBanner = "No ponto: ${req.pickup.coveredStopName}"
                    )
                }
                if (rideId != null) {
                    viewModelScope.launch {
                        firestoreRepo.updateRideTelemetry(
                            rideId, cur.currentPosition.latitude, cur.currentPosition.longitude, 0, DriverMotionState.PARKED, "ARRIVED"
                        )
                    }
                }
            }
            DriverTripStage.AT_PICKUP -> {
                _driverState.update {
                    it.copy(
                        tripStage = DriverTripStage.IN_PROGRESS,
                        routeWaypoints = listOf(req.coveredStopSpot, req.destination.latLng),
                        statusBanner = "Viagem em curso até ${req.destination.name}"
                    )
                }
                if (rideId != null) {
                    viewModelScope.launch {
                        firestoreRepo.updateRideTelemetry(
                            rideId, cur.currentPosition.latitude, cur.currentPosition.longitude, cur.currentSpeedKmh, cur.currentMotion, "IN_PROGRESS"
                        )
                    }
                }
            }
            DriverTripStage.IN_PROGRESS -> completeDriverTrip()
            else -> Unit
        }
    }

    private fun completeDriverTrip() {
        val cur = _driverState.value
        val req = cur.activeRequest ?: return
        val gross = cur.agreedFareKz.takeIf { it > 0 } ?: req.riderOfferKz
        val commission = (gross * OpahrideGeoUtils.COMMISSION_RATE).roundToInt()
        val net = gross - commission
        val receipt = TripReceipt(
            id = req.id.take(12).uppercase(),
            role = UserRole.MOTORISTA,
            pickupName = req.pickup.name,
            destinationName = req.destination.name,
            categoryLabel = req.category.label,
            paymentLabel = req.paymentMethod.label,
            grossFareKz = gross,
            commissionKz = commission,
            netDriverKz = net,
            distanceKm = req.distanceKm,
            durationMin = req.durationMin,
            counterpartyName = req.riderName,
            vehicleInfo = "Viatura Opahride",
            timestampMs = System.currentTimeMillis()
        )
        _driverState.update {
            it.copy(
                tripStage = DriverTripStage.COMPLETED,
                lastReceipt = receipt,
                statusBanner = "Viagem concluída! Receita líquida: $net Kz"
            )
        }
        viewModelScope.launch {
            tripDao.insert(TripEntity.fromDomain(receipt))
            prefs.setOnlineMinutes(session.value.onlineMinutesToday + req.durationMin)
            if (boundUid != null) {
                firestoreRepo.saveTripReceipt(receipt)
                _activeCloudRideId.value?.let { rideId ->
                    firestoreRepo.updateRideTelemetry(
                        rideId, cur.currentPosition.latitude, cur.currentPosition.longitude, 0, DriverMotionState.PARKED, "COMPLETED"
                    )
                }
                syncProfileToCloud()
            }
        }
    }

    fun dismissDriverReceipt() {
        _activeCloudRideId.value = null
        _driverState.update {
            it.copy(
                tripStage = DriverTripStage.IDLE,
                activeRequest = null,
                riderCurrentSpot = null,
                riderWalkProgress = 0f,
                lastReceipt = null,
                routeWaypoints = emptyList()
            )
        }
    }

    fun updateUserGpsLocation(latLng: LatLng) {
        if (session.value.role == UserRole.MOTORISTA) {
            _driverState.update { it.copy(currentPosition = latLng) }
        } else {
            _riderState.update { cur ->
                if (cur.stage == RiderRideStage.IDLE) {
                    cur.copy(
                        pickup = LuandaPlace(
                            id = "gps_current",
                            name = "Localização actual",
                            zone = "GPS",
                            address = "${"%.4f".format(latLng.latitude)}, ${"%.4f".format(latLng.longitude)}",
                            latLng = latLng,
                            coveredStopName = "Ponto de recolha GPS"
                        )
                    )
                } else {
                    cur
                }
            }
        }
    }

    // --- Real-Time Ride Chat, Ratings & SOS Log ---
    fun sendRideChatMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val rideId = _activeCloudRideId.value ?: return
        if (boundUid == null) return
        val sender = session.value.fullName.ifBlank { session.value.role.labelPt }
        viewModelScope.launch {
            firestoreRepo.sendRideMessage(
                rideId = rideId,
                senderName = sender,
                participantUids = _activeCloudParticipants.value,
                text = trimmed
            )
        }
    }

    fun submitTripRating(receiptId: String, stars: Int, comment: String) {
        if (boundUid == null) return
        viewModelScope.launch {
            firestoreRepo.updateTripRating(receiptId, stars, comment)
        }
    }

    fun recordSosAction(actionTaken: String, latLng: LatLng) {
        if (boundUid == null) return
        val tripRef = _riderState.value.lastReceipt?.id ?: _driverState.value.lastReceipt?.id ?: ""
        viewModelScope.launch {
            firestoreRepo.recordSosIncident(
                role = session.value.role,
                latitude = latLng.latitude,
                longitude = latLng.longitude,
                actionTaken = actionTaken,
                tripRef = tripRef
            )
        }
    }

    // --- Oficina IA & Radar ao Vivo ---
    fun setGroundingMode(mode: GroundingMode) { _groundingMode.value = mode }

    private fun activeAiLocation(): LatLng = if (session.value.role == UserRole.PASSAGEIRO) {
        _riderState.value.pickup.latLng
    } else {
        _driverState.value.currentPosition
    }

    fun sendAiPrompt(prompt: String, explicitMode: GroundingMode? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        val mode = explicitMode ?: _groundingMode.value
        _groundingMode.value = mode
        val userLoc = activeAiLocation()
        val recentHistory = aiMessages.value

        viewModelScope.launch {
            aiMessageDao.insert(AiMessageEntity(isUser = true, text = trimmed, groundingMode = mode.name, sourcesJson = "[]", timestampMs = System.currentTimeMillis()))
            _aiUiState.value = AiUiState.Loading
            try {
                val result = aiService.askStream(
                    prompt = trimmed,
                    mode = mode,
                    userLocation = userLoc,
                    history = recentHistory
                ) { partial ->
                    _aiUiState.value = AiUiState.Streaming(partial, mode)
                }
                val entity = AiMessageEntity(isUser = false, text = result.text, groundingMode = result.mode.name, sourcesJson = AiMessageEntity.encodeSources(result.sources), timestampMs = System.currentTimeMillis())
                aiMessageDao.insert(entity)
                _aiUiState.value = AiUiState.Success(entity.toDomain())
            } catch (e: TimeoutCancellationException) {
                _aiUiState.value = AiUiState.Error("A ligação demorou demasiado tempo. Verifique a rede e tente novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI grounded call failed", e)
                _aiUiState.value = AiUiState.Error(e.localizedMessage ?: "Não foi possível consultar a Oficina IA agora.")
            }
        }
    }

    fun selectAiPlaceAsDestination(source: GroundedSource) {
        if (!mapsApi.hasValidKey) {
            _aiUiState.value = AiUiState.Error("Adicione sep_api_key nos Segredos para definir destinos no mapa.")
            return
        }
        val userLoc = activeAiLocation()
        viewModelScope.launch {
            _placesSearchLoading.value = true
            try {
                val resolved = if (!source.placeId.isNullOrBlank()) {
                    mapsApi.fetchPlaceDetails(
                        PlacePrediction(
                            placeId = source.placeId,
                            primaryText = source.title,
                            secondaryText = ""
                        )
                    )
                } else {
                    mapsApi.searchPlaces(source.title, userLoc).fold(
                        onSuccess = { list ->
                            val first = list.firstOrNull()
                            if (first != null) {
                                mapsApi.fetchPlaceDetails(first)
                            } else {
                                Result.failure(IllegalStateException("Não foi possível localizar '${source.title}' no Google Maps."))
                            }
                        },
                        onFailure = { Result.failure(it) }
                    )
                }
                resolved.onSuccess { place ->
                    setDestination(place)
                    _selectedTab.value = AppTab.MAPA
                    openTripPlanner()
                }.onFailure { err ->
                    _aiUiState.value = AiUiState.Error(err.message ?: "Não foi possível abrir o local no mapa.")
                }
            } finally {
                _placesSearchLoading.value = false
            }
        }
    }

    fun refreshRadarLuanda(focusZone: String? = null) {
        val mode = _groundingMode.value
        val userLoc = activeAiLocation()
        val zoneLabel = focusZone?.takeIf { it.isNotBlank() }
            ?: _riderState.value.pickup.zone.takeIf { it.isNotBlank() && it != "GPS" }
            ?: "zona actual"
        viewModelScope.launch {
            _radarUiState.value = RadarUiState.Loading
            try {
                val result = aiService.fetchRadarSnapshot(
                    mode = mode,
                    focusZone = zoneLabel,
                    userLocation = userLoc
                ) { partial ->
                    _radarUiState.value = RadarUiState.Ready(
                        summary = partial,
                        mode = mode,
                        sources = emptyList(),
                        updatedLabel = "A receber dados · ${mode.badgePt}"
                    )
                }
                _radarUiState.value = RadarUiState.Ready(
                    summary = result.text,
                    mode = result.mode,
                    sources = result.sources,
                    updatedLabel = "Actualizado agora · ${result.mode.badgePt}",
                    searchQueries = result.searchQueries
                )
            } catch (e: TimeoutCancellationException) {
                _radarUiState.value = RadarUiState.Error("Tempo esgotado ao actualizar o Radar ao Vivo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _radarUiState.value = RadarUiState.Error(e.localizedMessage ?: "Erro ao obter dados ao vivo.")
            }
        }
    }

    fun clearAiHistory() {
        viewModelScope.launch {
            aiMessageDao.clearAll()
            _aiUiState.value = AiUiState.Idle
        }
    }

    // --- Secure Backend Proxy: SMS OTP & Resend Email Receipts ---
    fun requestPhoneOtp(phone: String) {
        viewModelScope.launch {
            _otpActionState.value = BackendActionState.Loading
            backendProxy.sendPhoneOtp(phone)
                .onSuccess { res ->
                    _otpSentToMasked.value = res.maskedPhone
                    _otpActionState.value = BackendActionState.Success(
                        "Código enviado para ${res.maskedPhone} (válido por ${res.expiresInSec / 60} min)."
                    )
                }
                .onFailure { err ->
                    _otpActionState.value = BackendActionState.Error(
                        err.message ?: "Não foi possível enviar o código SMS."
                    )
                }
        }
    }

    fun confirmPhoneOtp(phone: String, code: String) {
        viewModelScope.launch {
            _otpActionState.value = BackendActionState.Loading
            backendProxy.verifyPhoneOtp(phone, code)
                .onSuccess { message ->
                    val normalized = BackendProxyService.normalizeInternationalPhone(phone) ?: phone
                    _phoneVerified.value = true
                    _verifiedPhone.value = normalized
                    _otpSentToMasked.value = null
                    _otpActionState.value = BackendActionState.Success(message)
                }
                .onFailure { err ->
                    _otpActionState.value = BackendActionState.Error(
                        err.message ?: "Código inválido."
                    )
                }
        }
    }

    fun clearOtpActionState() {
        _otpActionState.value = BackendActionState.Idle
    }

    fun sendTripReceiptByEmail(tripId: String, recipientEmail: String) {
        viewModelScope.launch {
            _emailReceiptState.value = BackendActionState.Loading
            backendProxy.sendTripReceiptEmail(tripId, recipientEmail)
                .onSuccess { message ->
                    _emailReceiptState.value = BackendActionState.Success(message)
                }
                .onFailure { err ->
                    _emailReceiptState.value = BackendActionState.Error(
                        err.message ?: "Não foi possível enviar o recibo por email."
                    )
                }
        }
    }

    fun clearEmailReceiptState() {
        _emailReceiptState.value = BackendActionState.Idle
    }

    fun deleteAccount(context: Context, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _deleteAccountState.value = BackendActionState.Loading
            stopDriverGpsService(context)
            clearCloudListeners()
            firestoreRepo.deleteAccountDataAndAuth()
                .onSuccess {
                    tripDao.clearAll()
                    walletDao.clearAll()
                    aiMessageDao.clearAll()
                    prefs.clearAll()
                    boundUid = null
                    _phoneVerified.value = false
                    _verifiedPhone.value = ""
                    _deleteAccountState.value = BackendActionState.Success("Conta eliminada com sucesso.")
                    onDeleted()
                }
                .onFailure { err ->
                    _deleteAccountState.value = BackendActionState.Error(
                        err.message ?: "Não foi possível eliminar a conta. Tente novamente."
                    )
                }
        }
    }

    fun clearDeleteAccountState() {
        _deleteAccountState.value = BackendActionState.Idle
    }

    override fun onCleared() {
        gpsObserverJob?.cancel()
        clearCloudListeners()
        super.onCleared()
    }
}
