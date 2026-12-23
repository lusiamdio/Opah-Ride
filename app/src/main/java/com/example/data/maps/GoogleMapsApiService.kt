package com.example.data.maps

import com.example.BuildConfig
import com.example.data.model.LuandaPlace
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class PlacePrediction(
    val placeId: String,
    val primaryText: String,
    val secondaryText: String
)

data class RouteResult(
    val points: List<LatLng>,
    val distanceKm: Double,
    val durationMin: Int,
    val isLiveTraffic: Boolean
)

class GoogleMapsApiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    private val apiKey: String
        get() = BuildConfig.sep_api_key

    val hasValidKey: Boolean
        get() = apiKey.isNotBlank() && !apiKey.startsWith("MY_")

    suspend fun searchPlaces(
        query: String,
        biasLatLng: LatLng? = null
    ): Result<List<PlacePrediction>> = withContext(Dispatchers.IO) {
        if (!hasValidKey) {
            return@withContext Result.failure(IllegalStateException("Adicione sep_api_key nos Segredos para pesquisa global de locais."))
        }
        val clean = query.trim()
        if (clean.length < 2) return@withContext Result.success(emptyList())
        return@withContext try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val biasParam = if (biasLatLng != null) {
                "&location=${biasLatLng.latitude},${biasLatLng.longitude}&radius=50000"
            } else {
                ""
            }
            val url = "https://maps.googleapis.com/maps/api/place/autocomplete/json" +
                "?input=$encoded" +
                biasParam +
                "&language=pt-PT" +
                "&key=$apiKey"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Places HTTP ${resp.code}"))
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val status = json.optString("status")
                if (status != "OK" && status != "ZERO_RESULTS") {
                    return@withContext Result.failure(IllegalStateException("Places: $status"))
                }
                val preds = json.optJSONArray("predictions")
                val list = if (preds != null) {
                    (0 until preds.length()).map { i ->
                        val item = preds.getJSONObject(i)
                        val formatting = item.optJSONObject("structured_formatting")
                        PlacePrediction(
                            placeId = item.optString("place_id"),
                            primaryText = formatting?.optString("main_text")
                                ?: item.optString("description"),
                            secondaryText = formatting?.optString("secondary_text") ?: "Luanda, Angola"
                        )
                    }
                } else {
                    emptyList()
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPlaceDetails(prediction: PlacePrediction): Result<LuandaPlace> = withContext(Dispatchers.IO) {
        if (!hasValidKey) return@withContext Result.failure(IllegalStateException("sep_api_key em falta."))
        return@withContext try {
            val encoded = URLEncoder.encode(prediction.placeId, "UTF-8")
            val url = "https://maps.googleapis.com/maps/api/place/details/json" +
                "?place_id=$encoded" +
                "&fields=geometry,formatted_address,name" +
                "&language=pt-PT" +
                "&key=$apiKey"
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("Details HTTP ${resp.code}"))
                val json = JSONObject(resp.body?.string().orEmpty())
                val result = json.optJSONObject("result")
                    ?: return@withContext Result.failure(IllegalStateException("Local não encontrado."))
                val loc = result.getJSONObject("geometry").getJSONObject("location")
                val lat = loc.getDouble("lat")
                val lng = loc.getDouble("lng")
                val name = result.optString("name", prediction.primaryText)
                Result.success(
                    LuandaPlace(
                        id = prediction.placeId,
                        name = name,
                        zone = prediction.secondaryText.ifBlank { "Luanda" },
                        address = result.optString("formatted_address", prediction.secondaryText),
                        latLng = LatLng(lat, lng),
                        coveredStopName = "Paragem Coberta · $name"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchDrivingRoute(origin: LatLng, destination: LatLng): Result<RouteResult> = withContext(Dispatchers.IO) {
        if (!hasValidKey) {
            return@withContext Result.failure(IllegalStateException("sep_api_key não configurada."))
        }
        return@withContext try {
            val url = "https://maps.googleapis.com/maps/api/directions/json" +
                "?origin=${origin.latitude},${origin.longitude}" +
                "&destination=${destination.latitude},${destination.longitude}" +
                "&mode=driving" +
                "&departure_time=now" +
                "&language=pt-PT" +
                "&key=$apiKey"
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("Directions HTTP ${resp.code}"))
                val json = JSONObject(resp.body?.string().orEmpty())
                val routes = json.optJSONArray("routes")
                if (routes == null || routes.length() == 0) {
                    return@withContext Result.failure(IllegalStateException("Sem rota disponível."))
                }
                val route0 = routes.getJSONObject(0)
                val encodedPolyline = route0.getJSONObject("overview_polyline").getString("points")
                val leg0 = route0.getJSONArray("legs").getJSONObject(0)
                val distMeters = leg0.getJSONObject("distance").getDouble("value")
                val trafficObj = leg0.optJSONObject("duration_in_traffic")
                val durSeconds = (trafficObj ?: leg0.getJSONObject("duration")).getDouble("value")
                Result.success(
                    RouteResult(
                        points = decodePolyline(encodedPolyline),
                        distanceKm = (distMeters / 1000.0).coerceAtLeast(0.5),
                        durationMin = (durSeconds / 60.0).roundToInt().coerceAtLeast(2),
                        isLiveTraffic = trafficObj != null
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun decodePolyline(encoded: String): List<LatLng> {
            val poly = mutableListOf<LatLng>()
            var index = 0
            val len = encoded.length
            var lat = 0
            var lng = 0

            while (index < len) {
                var b: Int
                var shift = 0
                var result = 0
                do {
                    b = encoded[index++].code - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20 && index < len)
                val dLat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
                lat += dLat

                shift = 0
                result = 0
                if (index < len) {
                    do {
                        b = encoded[index++].code - 63
                        result = result or ((b and 0x1f) shl shift)
                        shift += 5
                    } while (b >= 0x20 && index < len)
                    val dLng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
                    lng += dLng
                }

                poly.add(LatLng(lat / 1E5, lng / 1E5))
            }
            return poly
        }
    }
}
