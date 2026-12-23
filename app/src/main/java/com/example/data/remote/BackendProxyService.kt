package com.example.data.remote

import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class OtpDispatchResult(
    val maskedPhone: String,
    val expiresInSec: Int
)

sealed interface BackendActionState {
    data object Idle : BackendActionState
    data object Loading : BackendActionState
    data class Success(val message: String) : BackendActionState
    data class Error(val message: String) : BackendActionState
}

/**
 * Secure client for Opahride Firebase Cloud Functions proxy.
 * Zero private SMS/Email secrets live in the APK — requests are authenticated
 * with Firebase Auth ID tokens and Firebase App Check attestation.
 */
class BackendProxyService(
    private val baseUrl: String = BuildConfig.BACKEND_BASE_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendPhoneOtp(rawPhone: String): Result<OtpDispatchResult> {
        val phone = normalizeInternationalPhone(rawPhone)
            ?: return Result.failure(IllegalArgumentException("Insira um número internacional válido (ex.: +244..., +351..., +1...)."))

        val payload = JSONObject().put("phone", phone)
        return postJson("sendPhoneOtp", payload).mapCatching { json ->
            OtpDispatchResult(
                maskedPhone = json.optString("maskedPhone", phone),
                expiresInSec = json.optInt("expiresInSec", 300)
            )
        }
    }

    suspend fun verifyPhoneOtp(rawPhone: String, rawCode: String): Result<String> {
        val phone = normalizeInternationalPhone(rawPhone)
            ?: return Result.failure(IllegalArgumentException("Número de telemóvel inválido."))
        val code = rawCode.trim()
        if (!isValidOtpCode(code)) {
            return Result.failure(IllegalArgumentException("O código OTP deve ter 6 dígitos."))
        }

        val payload = JSONObject()
            .put("phone", phone)
            .put("code", code)
        return postJson("verifyPhoneOtp", payload).map { json ->
            json.optString("message", "Número verificado com sucesso.")
        }
    }

    suspend fun sendTripReceiptEmail(tripId: String, rawEmail: String): Result<String> {
        val cleanTripId = tripId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        if (cleanTripId.isBlank()) {
            return Result.failure(IllegalArgumentException("Recibo inválido."))
        }
        val email = rawEmail.trim().lowercase()
        if (!isValidEmail(email)) {
            return Result.failure(IllegalArgumentException("Insira um endereço de email válido."))
        }

        val payload = JSONObject()
            .put("tripId", cleanTripId)
            .put("recipientEmail", email)
        return postJson("sendTripReceiptEmail", payload).map { json ->
            json.optString("message", "Recibo enviado para $email.")
        }
    }

    private suspend fun postJson(endpoint: String, body: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (!normalizedBase.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalStateException("Endpoint de servidor inválido (requer HTTPS).")
            )
        }

        val user = Firebase.auth.currentUser
            ?: return@withContext Result.failure(
                IllegalStateException("Inicie sessão Google para usar este serviço.")
            )

        return@withContext try {
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Sessão inválida. Entre novamente."))
            val appCheckToken = FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token

            val request = Request.Builder()
                .url("$normalizedBase/$endpoint")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("X-Firebase-AppCheck", appCheckToken)
                .addHeader("Accept", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(mapHttpErrorMessage(resp.code, rawBody))
                    )
                }
                val parsed = if (rawBody.isBlank()) JSONObject() else JSONObject(rawBody)
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(
                IllegalStateException("Sem ligação ao servidor Opahride. Verifique a internet e tente novamente.")
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Não foi possível concluir o pedido seguro.")
            )
        }
    }

    companion object {
        private val E164_PHONE_REGEX = Regex("^\\+[1-9]\\d{7,14}$")
        private val OTP_REGEX = Regex("^\\d{6}$")
        private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")

        fun normalizeInternationalPhone(raw: String): String? {
            val compact = raw.replace(Regex("[\\s\\-()]"), "")
            val normalized = if (compact.startsWith("00")) {
                "+${compact.drop(2)}"
            } else {
                compact
            }
            return normalized.takeIf { E164_PHONE_REGEX.matches(it) }
        }

        fun isValidOtpCode(raw: String): Boolean = OTP_REGEX.matches(raw.trim())

        fun isValidEmail(raw: String): Boolean {
            val clean = raw.trim()
            return clean.length in 5..254 && EMAIL_REGEX.matches(clean)
        }

        fun mapHttpErrorMessage(httpCode: Int, responseBody: String): String {
            val serverMsg = runCatching {
                JSONObject(responseBody).optString("error").takeIf { it.isNotBlank() }
            }.getOrNull()

            if (!serverMsg.isNullOrBlank()) return serverMsg

            return when (httpCode) {
                404 -> "Backend Cloud Functions ainda não publicado neste projecto."
                503 -> "Credenciais do servidor ainda não configuradas (Secret Manager)."
                401, 403 -> "Sessão ou validação de segurança inválida."
                429 -> "Demasiados pedidos. Aguarde alguns segundos e tente novamente."
                else -> "Erro do servidor ($httpCode). Tente novamente."
            }
        }
    }
}
