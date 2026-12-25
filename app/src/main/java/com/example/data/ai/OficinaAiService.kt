package com.example.data.ai

import android.util.Log
import com.example.data.local.OpahrideGeoUtils
import com.example.data.model.AiChatMessage
import com.example.data.model.GroundedSource
import com.example.data.model.GroundingMode
import com.google.android.gms.maps.model.LatLng as MapsLatLng
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.LatLng as AiLatLng
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.ToolConfig
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.retrievalConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.net.URLEncoder
import kotlin.math.roundToInt

private const val TAG = "OficinaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GroundedAiResult(
    val text: String,
    val mode: GroundingMode,
    val sources: List<GroundedSource>,
    val searchQueries: List<String> = emptyList()
)

class OficinaAiService {

    private val systemPromptSearch: Content = content {
        text(
            "És a Oficina IA da Opahride. " +
                "Responde SEMPRE em português (pt-AO), de forma clara, directa e útil. " +
                "Neste modo estás ligado EXCLUSIVAMENTE à Pesquisa Google para consultar trânsito em tempo real, " +
                "obras nas vias, meteorologia, estado de voos e eventos locais na zona actual do utilizador. " +
                "Apresenta factos objectivos em tópicos curtos."
        )
    }

    private val systemPromptMaps: Content = content {
        text(
            "És a Oficina IA da Opahride. " +
                "Responde SEMPRE em português (pt-AO), de forma clara e prática. " +
                "Neste modo estás ligado EXCLUSIVAMENTE ao Google Maps para recomendar locais verificados perto " +
                "da localização actual do utilizador: postos de combustível, restaurantes, cafés, hospitais, " +
                "aeroportos e pontos seguros de recolha (Paragem Coberta). " +
                "Inclui a zona, ponto de referência e motivo de segurança/conveniência."
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        mode: GroundingMode,
        location: MapsLatLng = OpahrideGeoUtils.LUANDA_CENTER
    ): GenerativeModel {
        val tool = when (mode) {
            GroundingMode.GOOGLE_SEARCH -> Tool.googleSearch()
            GroundingMode.GOOGLE_MAPS -> Tool.googleMaps()
        }
        val sysInstruction = when (mode) {
            GroundingMode.GOOGLE_SEARCH -> systemPromptSearch
            GroundingMode.GOOGLE_MAPS -> systemPromptMaps
        }
        val toolConfig = if (mode == GroundingMode.GOOGLE_MAPS) {
            ToolConfig(
                retrievalConfig = retrievalConfig {
                    latLng = AiLatLng(location.latitude, location.longitude)
                    languageCode = "pt-PT"
                }
            )
        } else {
            null
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            tools = listOf(tool), // Strictly mutually exclusive grounding tool per request
            toolConfig = toolConfig,
            systemInstruction = sysInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val searchPrimary by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, GroundingMode.GOOGLE_SEARCH)
    }

    private val searchFallback by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, GroundingMode.GOOGLE_SEARCH)
    }

    // Cache location-scoped Maps models by ~1km grid cell to avoid unnecessary allocations
    private val mapsPrimaryCache = mutableMapOf<String, GenerativeModel>()
    private val mapsFallbackCache = mutableMapOf<String, GenerativeModel>()

    private fun locationBucket(loc: MapsLatLng): String {
        val lat = (loc.latitude * 100.0).roundToInt()
        val lng = (loc.longitude * 100.0).roundToInt()
        return "${lat}_$lng"
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        mode: GroundingMode,
        location: MapsLatLng,
        block: suspend (GenerativeModel) -> T
    ): T {
        val (primary, fallback) = if (mode == GroundingMode.GOOGLE_SEARCH) {
            searchPrimary to searchFallback
        } else {
            val key = locationBucket(location)
            val p = synchronized(mapsPrimaryCache) {
                mapsPrimaryCache.getOrPut(key) {
                    createModel("gemini-4-hydrogen", ThinkingLevel.LOW, GroundingMode.GOOGLE_MAPS, location)
                }
            }
            val f = synchronized(mapsFallbackCache) {
                mapsFallbackCache.getOrPut(key) {
                    createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, GroundingMode.GOOGLE_MAPS, location)
                }
            }
            p to f
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out for $mode; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error for $mode; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun askStream(
        prompt: String,
        mode: GroundingMode,
        userLocation: MapsLatLng = OpahrideGeoUtils.LUANDA_CENTER,
        history: List<AiChatMessage> = emptyList(),
        onPartialText: (String) -> Unit
    ): GroundedAiResult = runWithFallback(mode, userLocation) { model ->
        val buffer = StringBuilder()
        val sourcesMap = linkedMapOf<String, GroundedSource>()
        val queriesSet = linkedSetOf<String>()
        val chatHistory = buildChatHistory(history, mode)

        val stream = if (chatHistory.isNotEmpty()) {
            model.startChat(history = chatHistory).sendMessageStream(prompt)
        } else {
            model.generateContentStream(prompt)
        }

        stream.collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onPartialText(buffer.toString())
            }

            // Collect both web AND native Google Maps grounding chunks
            val metadata = chunk.candidates.firstOrNull()?.groundingMetadata
            metadata?.webSearchQueries?.forEach { q ->
                val clean = q.trim()
                if (clean.isNotEmpty()) queriesSet.add(clean)
            }
            metadata?.groundingChunks?.forEach { gChunk ->
                // 1. Native Google Maps grounding chunk (uri, title, placeId)
                val mapsChunk = gChunk.maps
                if (mapsChunk != null) {
                    val cleanPlaceId = mapsChunk.placeId?.trim()?.takeIf { it.isNotEmpty() }
                    val resolvedUri = buildMapsGroundingUrl(
                        uri = mapsChunk.uri,
                        title = mapsChunk.title,
                        placeId = cleanPlaceId
                    )
                    if (resolvedUri.isNotBlank()) {
                        sourcesMap.putIfAbsent(
                            resolvedUri,
                            GroundedSource(
                                title = mapsChunk.title?.takeIf { it.isNotBlank() } ?: "Abrir no Google Maps",
                                uri = resolvedUri,
                                isMapsLink = true,
                                placeId = cleanPlaceId
                            )
                        )
                    }
                }

                // 2. Web grounding chunk (Google Search results)
                val web = gChunk.web
                if (web != null && !web.uri.isNullOrBlank()) {
                    val uri = web.uri!!
                    val isMaps = mode == GroundingMode.GOOGLE_MAPS ||
                        uri.contains("maps.google", ignoreCase = true) ||
                        uri.contains("google.com/maps", ignoreCase = true) ||
                        uri.contains("goo.gl/maps", ignoreCase = true)
                    sourcesMap.putIfAbsent(
                        uri,
                        GroundedSource(
                            title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                            uri = uri,
                            isMapsLink = isMaps
                        )
                    )
                }
            }
        }

        val finalText = buffer.toString().trim()
        if (finalText.isBlank()) {
            throw IllegalStateException("O modelo devolveu uma resposta vazia.")
        }

        GroundedAiResult(
            text = finalText,
            mode = mode,
            sources = sourcesMap.values.toList(),
            searchQueries = queriesSet.toList()
        )
    }

    suspend fun fetchRadarSnapshot(
        mode: GroundingMode,
        focusZone: String,
        userLocation: MapsLatLng = OpahrideGeoUtils.LUANDA_CENTER,
        onPartialText: (String) -> Unit = {}
    ): GroundedAiResult {
        val coordLabel = "%.4f, %.4f".format(userLocation.latitude, userLocation.longitude)
        val prompt = when (mode) {
            GroundingMode.GOOGLE_SEARCH ->
                "Dá um resumo muito curto (máximo 3 tópicos) do estado actual de trânsito, obras, meteorologia ou alertas para a zona de $focusZone (coordenadas aproximadas: $coordLabel)."
            GroundingMode.GOOGLE_MAPS ->
                "Indica 3 locais verificados perto das coordenadas $coordLabel (zona: $focusZone) úteis para passageiros e motoristas Opahride agora: 1 posto de combustível, 1 ponto seguro de recolha e 1 restaurante/café."
        }
        return askStream(
            prompt = prompt,
            mode = mode,
            userLocation = userLocation,
            history = emptyList(),
            onPartialText = onPartialText
        )
    }

    private fun buildChatHistory(
        history: List<AiChatMessage>,
        mode: GroundingMode
    ): List<Content> {
        val filtered = history
            .filter { it.groundingMode == mode && it.text.isNotBlank() }
            .takeLast(10)
            .dropWhile { !it.isUser }
        return filtered.map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
    }

    companion object {
        fun buildMapsGroundingUrl(uri: String?, title: String?, placeId: String?): String {
            val cleanUri = uri?.trim().orEmpty()
            if (cleanUri.isNotEmpty()) return cleanUri
            val cleanPlaceId = placeId?.trim().orEmpty()
            val cleanTitle = title?.trim().orEmpty()
            return when {
                cleanPlaceId.isNotEmpty() -> {
                    val encodedName = URLEncoder.encode(cleanTitle.ifEmpty { "Local" }, "UTF-8")
                    "https://www.google.com/maps/search/?api=1&query=$encodedName&query_place_id=$cleanPlaceId"
                }
                cleanTitle.isNotEmpty() -> {
                    val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
                    "https://www.google.com/maps/search/?api=1&query=$encoded"
                }
                else -> ""
            }
        }
    }
}
