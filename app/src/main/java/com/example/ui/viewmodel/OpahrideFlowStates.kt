package com.example.ui.viewmodel

import com.example.data.local.OpahrideGeoUtils
import com.example.data.model.DriverMotionState
import com.example.data.model.DriverOffer
import com.example.data.model.DriverTripStage
import com.example.data.model.LuandaPlace
import com.example.data.model.PaymentMethod
import com.example.data.model.RideRequest
import com.example.data.model.RiderRideStage
import com.example.data.model.TripReceipt
import com.example.data.model.VehicleCategory
import com.google.android.gms.maps.model.LatLng

data class RiderFlowState(
    val pickup: LuandaPlace = OpahrideGeoUtils.luandaPlaces[4], // Default hub: Maianga (updated via GPS/Places)
    val destination: LuandaPlace = OpahrideGeoUtils.luandaPlaces[0], // Default hub: Talatona
    val selectedCategory: VehicleCategory = VehicleCategory.OPAH_GO,
    val negotiatedFareKz: Int = 0,
    val paymentMethod: PaymentMethod = PaymentMethod.MULTICAIXA,
    val stage: RiderRideStage = RiderRideStage.IDLE,
    val offers: List<DriverOffer> = emptyList(),
    val activeOffer: DriverOffer? = null,
    val liveDriverPosition: LatLng? = null,
    val liveDriverMotion: DriverMotionState = DriverMotionState.PARKED,
    val liveDriverSpeedKmh: Int = 0,
    val routeWaypoints: List<LatLng> = emptyList(),
    val routeDistanceKmOverride: Double? = null,
    val routeDurationMinOverride: Int? = null,
    val isLiveTrafficRoute: Boolean = false,
    val tripProgressPercent: Int = 0,
    val lastReceipt: TripReceipt? = null
) {
    val distanceKm: Double
        get() = routeDistanceKmOverride ?: OpahrideGeoUtils.distanceKm(pickup.latLng, destination.latLng)
    val durationMin: Int
        get() = routeDurationMinOverride ?: OpahrideGeoUtils.estimateMinutes(distanceKm, selectedCategory)
    val recommendedFareKz: Int
        get() = selectedCategory.estimateFareKz(distanceKm)
    val activeFareKz: Int
        get() = if (negotiatedFareKz > 0) negotiatedFareKz else recommendedFareKz
}

data class DriverFlowState(
    val isOnline: Boolean = false,
    val tripStage: DriverTripStage = DriverTripStage.IDLE,
    val currentPosition: LatLng = OpahrideGeoUtils.LUANDA_CENTER,
    val currentSpeedKmh: Int = 0,
    val currentMotion: DriverMotionState = DriverMotionState.PARKED,
    val incomingRequests: List<RideRequest> = emptyList(),
    val activeRequest: RideRequest? = null,
    val agreedFareKz: Int = 0,
    val riderCurrentSpot: LatLng? = null,
    val riderWalkProgress: Float = 0f,
    val routeWaypoints: List<LatLng> = emptyList(),
    val counterOfferMap: Map<String, Int> = emptyMap(),
    val statusBanner: String? = null,
    val lastReceipt: TripReceipt? = null
)
