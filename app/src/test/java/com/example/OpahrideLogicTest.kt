package com.example

import com.example.data.local.OpahrideGeoUtils
import com.example.data.maps.GoogleMapsApiService
import com.example.data.model.DriverMotionState
import com.example.data.model.SessionState
import com.example.data.model.VehicleCategory
import com.example.data.remote.BackendProxyService
import com.example.location.ForegroundLocationService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpahrideLogicTest {

    @Test
    fun vehicleCategories_estimateFaresInKwanzaRoundingToHundred() {
        val distanceKm = 10.0
        VehicleCategory.entries.forEach { category ->
            val estimate = category.estimateFareKz(distanceKm)
            assertTrue("Fare must be >= baseFare for $category", estimate >= category.baseFareKz)
            assertEquals("Fare should round to 100 Kz for $category", 0, estimate % 100)
        }
        assertTrue(VehicleCategory.MOTO.estimateFareKz(distanceKm) < VehicleCategory.OPAH_GO.estimateFareKz(distanceKm))
        assertTrue(VehicleCategory.OPAH_GO.estimateFareKz(distanceKm) < VehicleCategory.PREMIUM.estimateFareKz(distanceKm))
    }

    @Test
    fun commissionCalculation_matchesTwelvePercentTransparency() {
        val grossKz = 5000
        val commissionKz = (grossKz * OpahrideGeoUtils.COMMISSION_RATE).roundToInt()
        val netKz = grossKz - commissionKz
        assertEquals(600, commissionKz)
        assertEquals(4400, netKz)
        assertEquals(grossKz, commissionKz + netKz)
    }

    @Test
    fun cleanSessionDefaults_haveZeroDemoData() {
        val s = SessionState()
        assertEquals(0, s.walletBalanceKz)
        assertEquals(0, s.onlineMinutesToday)
        assertTrue(s.completedKycIds.isEmpty())
        assertTrue(s.phone.isEmpty())
        assertTrue(s.fullName.isEmpty())
    }

    @Test
    fun decodePolyline_decodesStandardEncodedPathAccurately() {
        val encoded = "_p~iF~ps|U_ulLnnqC_mqNvxq`@"
        val points = GoogleMapsApiService.decodePolyline(encoded)
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].latitude, 0.001)
        assertEquals(-120.2, points[0].longitude, 0.001)
        assertEquals(40.7, points[1].latitude, 0.001)
        assertEquals(-120.95, points[1].longitude, 0.001)
        assertEquals(43.252, points[2].latitude, 0.001)
        assertEquals(-126.453, points[2].longitude, 0.001)
    }

    @Test
    fun classifyMotionState_distinguishesMovingTrafficAndParked() {
        assertEquals(
            DriverMotionState.MOVING,
            ForegroundLocationService.classifyMotionState(speedKmh = 35, msSinceLastMovement = 0L)
        )
        assertEquals(
            DriverMotionState.TRAFFIC_STOPPED,
            ForegroundLocationService.classifyMotionState(speedKmh = 0, msSinceLastMovement = 45_000L)
        )
        assertEquals(
            DriverMotionState.PARKED,
            ForegroundLocationService.classifyMotionState(speedKmh = 0, msSinceLastMovement = 240_000L)
        )
    }

    @Test
    fun distanceKm_computesPositiveUrbanDistance() {
        val maianga = OpahrideGeoUtils.luandaPlaces[4].latLng
        val talatona = OpahrideGeoUtils.luandaPlaces[0].latLng
        val dist = OpahrideGeoUtils.distanceKm(maianga, talatona)
        assertTrue(dist > 5.0 && dist < 30.0)
    }

    @Test
    fun buildMapsGroundingUrl_handlesDirectUriPlaceIdAndTitle() {
        assertEquals(
            "https://maps.google.com/?cid=123",
            com.example.data.ai.OficinaAiService.buildMapsGroundingUrl(
                uri = "https://maps.google.com/?cid=123",
                title = "Posto Sonangol Talatona",
                placeId = "abc"
            )
        )
        val placeIdUrl = com.example.data.ai.OficinaAiService.buildMapsGroundingUrl(
            uri = null,
            title = "Belas Shopping",
            placeId = "ChIJ123"
        )
        assertTrue(placeIdUrl.contains("query_place_id=ChIJ123"))
        assertTrue(placeIdUrl.contains("Belas"))
        val titleOnlyUrl = com.example.data.ai.OficinaAiService.buildMapsGroundingUrl(
            uri = null,
            title = "Aeroporto Humberto Delgado",
            placeId = null
        )
        assertTrue(titleOnlyUrl.contains("Aeroporto"))
        assertEquals(false, titleOnlyUrl.contains("Luanda"))
    }

    @Test
    fun backendProxy_validatesGlobalE164PhonesOtpEmailAndErrorMapping() {
        assertEquals("+244923000001", BackendProxyService.normalizeInternationalPhone("+244 923 000 001"))
        assertEquals("+351912345678", BackendProxyService.normalizeInternationalPhone("+351 912 345 678"))
        assertEquals("+14155550199", BackendProxyService.normalizeInternationalPhone("001 (415) 555-0199"))
        assertNull(BackendProxyService.normalizeInternationalPhone("923000001"))
        assertNull(BackendProxyService.normalizeInternationalPhone("+0123456789"))
        assertTrue(BackendProxyService.isValidOtpCode("244244"))
        assertEquals(false, BackendProxyService.isValidOtpCode("12ab"))
        assertTrue(BackendProxyService.isValidEmail("user@opahride.com"))
        assertEquals(false, BackendProxyService.isValidEmail("not-an-email"))
        assertEquals(
            "Código expirado.",
            BackendProxyService.mapHttpErrorMessage(410, "{\"error\":\"Código expirado.\"}")
        )
        assertTrue(
            BackendProxyService.mapHttpErrorMessage(404, "").contains("Cloud Functions")
        )
    }
}
