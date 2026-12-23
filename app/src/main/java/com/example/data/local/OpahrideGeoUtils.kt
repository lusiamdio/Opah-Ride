package com.example.data.local

import com.example.data.model.KycItem
import com.example.data.model.LuandaPlace
import com.example.data.model.VehicleCategory
import com.google.android.gms.maps.model.LatLng
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic utilities, curated Luanda landmark presets, and platform constants.
 * Contains zero mock trips, users, driver offers, or simulated telemetry.
 */
object OpahrideGeoUtils {
    const val COMMISSION_RATE = 0.12

    val LUANDA_CENTER = LatLng(-8.8390, 13.2894)

    val luandaPlaces = listOf(
        LuandaPlace(
            id = "talatona",
            name = "Talatona",
            zone = "Luanda Sul",
            address = "Belas Business Park, Talatona",
            latLng = LatLng(-8.9188, 13.1950),
            coveredStopName = "Paragem Coberta · Belas Park"
        ),
        LuandaPlace(
            id = "mutamba",
            name = "Mutamba",
            zone = "Centro Histórico",
            address = "Largo da Mutamba, Ingombota",
            latLng = LatLng(-8.8147, 13.2344),
            coveredStopName = "Paragem Coberta · Largo da Mutamba"
        ),
        LuandaPlace(
            id = "aeroporto",
            name = "Aeroporto 4 de Fevereiro",
            zone = "Maianga",
            address = "Terminal de Partidas, Estrada do Aeroporto",
            latLng = LatLng(-8.8584, 13.2312),
            coveredStopName = "Paragem Coberta · Terminal 1"
        ),
        LuandaPlace(
            id = "ilha",
            name = "Ilha do Cabo",
            zone = "Marginal",
            address = "Av. Murtala Mohamed, Ilha de Luanda",
            latLng = LatLng(-8.7867, 13.2248),
            coveredStopName = "Paragem Coberta · Jardim da Ilha"
        ),
        LuandaPlace(
            id = "maianga",
            name = "Maianga",
            zone = "Centro Sul",
            address = "Rua Marien N'Gouabi, Maianga",
            latLng = LatLng(-8.8365, 13.2360),
            coveredStopName = "Paragem Coberta · Alvalade/Maianga"
        ),
        LuandaPlace(
            id = "benfica",
            name = "Benfica",
            zone = "Sul",
            address = "Mercado do Artesanato, Estrada da Samba",
            latLng = LatLng(-8.9585, 13.1538),
            coveredStopName = "Paragem Coberta · Entrada Benfica"
        ),
        LuandaPlace(
            id = "marginal",
            name = "Marginal de Luanda",
            zone = "Baía",
            address = "Av. 4 de Fevereiro, Baía de Luanda",
            latLng = LatLng(-8.8075, 13.2315),
            coveredStopName = "Paragem Coberta · Baía"
        ),
        LuandaPlace(
            id = "morro_bento",
            name = "Morro Bento",
            zone = "Samba",
            address = "Av. 21 de Janeiro, Morro Bento",
            latLng = LatLng(-8.8842, 13.1920),
            coveredStopName = "Paragem Coberta · Kero Morro Bento"
        ),
        LuandaPlace(
            id = "belas_shopping",
            name = "Belas Shopping",
            zone = "Talatona",
            address = "Via S8, Entrada Principal Talatona",
            latLng = LatLng(-8.9265, 13.1862),
            coveredStopName = "Paragem Coberta · Porta Sul"
        ),
        LuandaPlace(
            id = "kilamba",
            name = "Centralidade do Kilamba",
            zone = "Belas",
            address = "Bloco B, Av. Fidel Castro",
            latLng = LatLng(-8.9990, 13.2580),
            coveredStopName = "Paragem Coberta · Praça Kilamba"
        )
    )

    val kycChecklist = listOf(
        KycItem("bi", "Documento de Identificação (BI / Passaporte)", "Frente e verso válidos e legíveis"),
        KycItem("carta", "Carta de Condução", "Categoria B ou superior válida"),
        KycItem("livrete", "Livrete / Registo do Veículo", "Documento de propriedade ou autorização"),
        KycItem("seguro", "Seguro Automóvel", "Apólice obrigatória contra terceiros activa"),
        KycItem("inspecao", "Inspecção Técnica Periódica", "Selo de inspecção anual válido"),
        KycItem("selfie", "Foto de Perfil Verificada", "Rosto iluminado sem óculos escuros")
    )

    fun distanceKm(a: LatLng, b: LatLng): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val sinLat = sin(dLat / 2)
        val sinLon = sin(dLon / 2)
        val c = sinLat * sinLat +
            cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) *
            sinLon * sinLon
        val km = 2 * r * atan2(sqrt(c), sqrt(1 - c))
        return (km * 1.28).coerceAtLeast(0.5)
    }

    fun estimateMinutes(distanceKm: Double, category: VehicleCategory): Int {
        val avgSpeedKmh = if (category == VehicleCategory.MOTO) 31.0 else 22.0
        return ((distanceKm / avgSpeedKmh) * 60.0).roundToInt().coerceAtLeast(3)
    }
}
