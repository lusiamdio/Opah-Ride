package com.example.data.model

import com.google.android.gms.maps.model.LatLng

enum class UserRole(val labelPt: String) {
    PASSAGEIRO(labelPt = "Passageiro"),
    MOTORISTA(labelPt = "Motorista")
}

enum class AppTab(val labelPt: String) {
    MAPA("Mapa"),
    IA("Oficina IA"),
    ATIVIDADE("Viagens"),
    PERFIL("Perfil")
}

data class LuandaPlace(
    val id: String,
    val name: String,
    val zone: String,
    val address: String,
    val latLng: LatLng,
    val coveredStopName: String = "Paragem Coberta"
)

enum class VehicleCategory(
    val id: String,
    val label: String,
    val subtitle: String,
    val seats: Int,
    val etaBaseMin: Int,
    val baseFareKz: Int,
    val perKmKz: Int
) {
    OPAH_GO("go", "OPAH Go", "Económico diário", 4, 3, 900, 320),
    COMFORT("comfort", "Comfort", "AC garantido", 4, 4, 1400, 420),
    XL("xl", "XL", "Carrinha familiar", 6, 6, 1900, 520),
    PREMIUM("premium", "Premium", "Executivo", 4, 5, 2800, 680),
    MOTO("moto", "Moto", "Rápido no trânsito", 1, 2, 550, 210);

    fun estimateFareKz(distanceKm: Double): Int {
        val raw = baseFareKz + (distanceKm * perKmKz)
        return ((raw / 100.0).toInt() * 100).coerceAtLeast(baseFareKz)
    }
}

enum class PaymentMethod(val id: String, val label: String, val hint: String) {
    CARTEIRA("carteira", "Carteira", "Saldo Opahride"),
    MULTICAIXA("multicaixa", "Multicaixa", "Express / TPA"),
    DINHEIRO("dinheiro", "Dinheiro", "Pagar ao motorista")
}

enum class DriverMotionState(val labelPt: String) {
    MOVING("Em movimento"),
    TRAFFIC_STOPPED("Parado no trânsito"),
    PARKED("Estacionado")
}

data class DriverOffer(
    val id: String,
    val driverName: String,
    val rating: Double,
    val completedTrips: Int,
    val vehicleModel: String,
    val plate: String,
    val color: String,
    val category: VehicleCategory,
    val fareKz: Int,
    val etaMinutes: Int,
    val distanceKm: Double,
    val motionState: DriverMotionState,
    val speedKmh: Int,
    val position: LatLng
)

enum class RiderRideStage {
    IDLE,
    PLANNING,
    OFFERS_RECEIVED,
    DRIVER_EN_ROUTE,
    DRIVER_ARRIVED,
    IN_PROGRESS,
    COMPLETED
}

data class RideRequest(
    val id: String,
    val riderName: String,
    val riderRating: Double,
    val pickup: LuandaPlace,
    val destination: LuandaPlace,
    val category: VehicleCategory,
    val paymentMethod: PaymentMethod,
    val riderOfferKz: Int,
    val distanceKm: Double,
    val durationMin: Int,
    val initialRiderSpot: LatLng,
    val coveredStopSpot: LatLng,
    val isUrgent: Boolean = false
)

enum class DriverTripStage {
    IDLE,
    HEADING_TO_PICKUP,
    AT_PICKUP,
    IN_PROGRESS,
    COMPLETED
}

data class KycItem(
    val id: String,
    val title: String,
    val description: String,
    val isRequired: Boolean = true
)

data class SurgeHotspot(
    val id: String,
    val name: String,
    val latLng: LatLng,
    val multiplier: Double,
    val demandLabel: String,
    val radiusMeters: Double
)

enum class GroundingMode(val labelPt: String, val badgePt: String) {
    GOOGLE_SEARCH("Pesquisa Google", "Web ao vivo"),
    GOOGLE_MAPS("Google Maps", "Locais verificados")
}

data class GroundedSource(
    val title: String,
    val uri: String,
    val isMapsLink: Boolean,
    val placeId: String? = null
)

data class AiChatMessage(
    val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val groundingMode: GroundingMode,
    val sources: List<GroundedSource> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String, val mode: GroundingMode) : AiUiState
    data class Success(val message: AiChatMessage) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface RadarUiState {
    data object Idle : RadarUiState
    data object Loading : RadarUiState
    data class Ready(
        val summary: String,
        val mode: GroundingMode,
        val sources: List<GroundedSource>,
        val updatedLabel: String,
        val searchQueries: List<String> = emptyList()
    ) : RadarUiState
    data class Error(val message: String) : RadarUiState
}

data class TripReceipt(
    val id: String,
    val role: UserRole,
    val pickupName: String,
    val destinationName: String,
    val categoryLabel: String,
    val paymentLabel: String,
    val grossFareKz: Int,
    val commissionKz: Int,
    val netDriverKz: Int,
    val distanceKm: Double,
    val durationMin: Int,
    val counterpartyName: String,
    val vehicleInfo: String,
    val timestampMs: Long
)

data class WalletTransaction(
    val id: Long = 0,
    val title: String,
    val amountKz: Int,
    val isCredit: Boolean,
    val timestampMs: Long
)

enum class KycStatus(val labelPt: String) {
    PENDENTE("Pendente"),
    EM_ANALISE("Em análise"),
    APROVADO("Aprovado"),
    REJEITADO("Rejeitado")
}

data class RideChatItem(
    val id: String,
    val senderName: String,
    val text: String,
    val isMine: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

data class SessionState(
    val isLoggedIn: Boolean = false,
    val role: UserRole = UserRole.PASSAGEIRO,
    val phone: String = "",
    val fullName: String = "",
    val walletBalanceKz: Int = 0,
    val completedKycIds: Set<String> = emptySet(),
    val fatigueControlEnabled: Boolean = true,
    val onlineMinutesToday: Int = 0,
    val preferredPayment: PaymentMethod = PaymentMethod.MULTICAIXA,
    val phoneVerified: Boolean = false,
    val verifiedPhone: String = ""
)
