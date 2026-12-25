package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PaymentMethod
import com.example.data.model.SessionState
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.opahrideDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "opahride_session"
)

class SessionPreferences(private val context: Context) {
    private object Keys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val USER_ROLE = stringPreferencesKey("user_role")
        val PHONE = stringPreferencesKey("phone")
        val FULL_NAME = stringPreferencesKey("full_name")
        val WALLET_BALANCE = intPreferencesKey("wallet_balance_kz")
        val KYC_IDS = stringSetPreferencesKey("kyc_completed_ids")
        val FATIGUE_ENABLED = booleanPreferencesKey("fatigue_control_enabled")
        val ONLINE_MINUTES = intPreferencesKey("online_minutes_today")
        val PREFERRED_PAYMENT = stringPreferencesKey("preferred_payment")
    }

    val sessionFlow: Flow<SessionState> = context.opahrideDataStore.data.map { prefs ->
        val role = runCatching {
            UserRole.valueOf(prefs[Keys.USER_ROLE] ?: UserRole.PASSAGEIRO.name)
        }.getOrDefault(UserRole.PASSAGEIRO)
        val payment = runCatching {
            PaymentMethod.valueOf(prefs[Keys.PREFERRED_PAYMENT] ?: PaymentMethod.MULTICAIXA.name)
        }.getOrDefault(PaymentMethod.MULTICAIXA)

        SessionState(
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            role = role,
            phone = prefs[Keys.PHONE] ?: "",
            fullName = prefs[Keys.FULL_NAME] ?: "",
            walletBalanceKz = prefs[Keys.WALLET_BALANCE] ?: 0,
            completedKycIds = prefs[Keys.KYC_IDS] ?: emptySet(),
            fatigueControlEnabled = prefs[Keys.FATIGUE_ENABLED] ?: true,
            onlineMinutesToday = prefs[Keys.ONLINE_MINUTES] ?: 0,
            preferredPayment = payment
        )
    }

    suspend fun saveLogin(role: UserRole, phone: String, name: String) {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.USER_ROLE] = role.name
            prefs[Keys.PHONE] = phone
            prefs[Keys.FULL_NAME] = name
        }
    }

    suspend fun switchRole(role: UserRole) {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.USER_ROLE] = role.name
        }
    }

    suspend fun updateWalletBalance(newBalanceKz: Int) {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.WALLET_BALANCE] = newBalanceKz.coerceAtLeast(0)
        }
    }

    suspend fun setPreferredPayment(payment: PaymentMethod) {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_PAYMENT] = payment.name
        }
    }

    suspend fun toggleKycItem(itemId: String) {
        context.opahrideDataStore.edit { prefs ->
            val current = prefs[Keys.KYC_IDS]?.toMutableSet() ?: mutableSetOf()
            if (itemId in current) current.remove(itemId) else current.add(itemId)
            prefs[Keys.KYC_IDS] = current
        }
    }

    suspend fun setFatigueControl(enabled: Boolean) {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.FATIGUE_ENABLED] = enabled
        }
    }

    suspend fun setOnlineMinutes(minutes: Int) {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.ONLINE_MINUTES] = minutes.coerceIn(0, 240)
        }
    }

    suspend fun signOut() {
        context.opahrideDataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = false
        }
    }

    suspend fun clearAll() {
        context.opahrideDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    suspend fun saveKycPhotoUri(itemId: String, uri: String) {
        context.opahrideDataStore.edit { prefs ->
            prefs[stringPreferencesKey("kyc_photo_$itemId")] = uri
            prefs[stringPreferencesKey("kyc_status_$itemId")] = "EM_ANALISE"
        }
    }

    suspend fun saveKycStatus(itemId: String, statusName: String) {
        context.opahrideDataStore.edit { prefs ->
            prefs[stringPreferencesKey("kyc_status_$itemId")] = statusName
            val current = prefs[Keys.KYC_IDS]?.toMutableSet() ?: mutableSetOf()
            if (statusName == "APROVADO") current.add(itemId) else current.remove(itemId)
            prefs[Keys.KYC_IDS] = current
        }
    }

    fun observeKycPhotos(): Flow<Map<String, String>> = context.opahrideDataStore.data.map { prefs ->
        val map = mutableMapOf<String, String>()
        listOf("bi", "carta", "livrete", "seguro", "inspecao", "selfie").forEach { id ->
            prefs[stringPreferencesKey("kyc_photo_$id")]?.let { uri -> map[id] = uri }
        }
        map
    }

    fun observeKycStatuses(): Flow<Map<String, String>> = context.opahrideDataStore.data.map { prefs ->
        val map = mutableMapOf<String, String>()
        listOf("bi", "carta", "livrete", "seguro", "inspecao", "selfie").forEach { id ->
            val stored = prefs[stringPreferencesKey("kyc_status_$id")]
            if (stored != null) {
                map[id] = stored
            } else if (id in (prefs[Keys.KYC_IDS] ?: emptySet())) {
                map[id] = "APROVADO"
            } else {
                map[id] = "PENDENTE"
            }
        }
        map
    }
}
