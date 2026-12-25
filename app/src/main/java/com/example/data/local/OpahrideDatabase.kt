package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AiChatMessage
import com.example.data.model.GroundedSource
import com.example.data.model.GroundingMode
import com.example.data.model.TripReceipt
import com.example.data.model.UserRole
import com.example.data.model.WalletTransaction
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey val id: String,
    val role: String,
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
) {
    fun toDomain(): TripReceipt = TripReceipt(
        id = id,
        role = runCatching { UserRole.valueOf(role) }.getOrDefault(UserRole.PASSAGEIRO),
        pickupName = pickupName,
        destinationName = destinationName,
        categoryLabel = categoryLabel,
        paymentLabel = paymentLabel,
        grossFareKz = grossFareKz,
        commissionKz = commissionKz,
        netDriverKz = netDriverKz,
        distanceKm = distanceKm,
        durationMin = durationMin,
        counterpartyName = counterpartyName,
        vehicleInfo = vehicleInfo,
        timestampMs = timestampMs
    )

    companion object {
        fun fromDomain(r: TripReceipt): TripEntity = TripEntity(
            id = r.id,
            role = r.role.name,
            pickupName = r.pickupName,
            destinationName = r.destinationName,
            categoryLabel = r.categoryLabel,
            paymentLabel = r.paymentLabel,
            grossFareKz = r.grossFareKz,
            commissionKz = r.commissionKz,
            netDriverKz = r.netDriverKz,
            distanceKm = r.distanceKm,
            durationMin = r.durationMin,
            counterpartyName = r.counterpartyName,
            vehicleInfo = r.vehicleInfo,
            timestampMs = r.timestampMs
        )
    }
}

@Entity(tableName = "wallet_transactions")
data class WalletTxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amountKz: Int,
    val isCredit: Boolean,
    val timestampMs: Long
) {
    fun toDomain(): WalletTransaction = WalletTransaction(
        id = id,
        title = title,
        amountKz = amountKz,
        isCredit = isCredit,
        timestampMs = timestampMs
    )
}

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val groundingMode: String,
    val sourcesJson: String,
    val timestampMs: Long
) {
    fun toDomain(): AiChatMessage {
        val parsedSources = runCatching {
            val array = JSONArray(sourcesJson)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                GroundedSource(
                    title = obj.optString("title", "Fonte"),
                    uri = obj.optString("uri", ""),
                    isMapsLink = obj.optBoolean("isMapsLink", false),
                    placeId = obj.optString("placeId").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())

        return AiChatMessage(
            id = id,
            isUser = isUser,
            text = text,
            groundingMode = runCatching { GroundingMode.valueOf(groundingMode) }
                .getOrDefault(GroundingMode.GOOGLE_SEARCH),
            sources = parsedSources,
            timestampMs = timestampMs
        )
    }

    companion object {
        fun encodeSources(sources: List<GroundedSource>): String {
            val array = JSONArray()
            sources.forEach { src ->
                array.put(
                    JSONObject().apply {
                        put("title", src.title)
                        put("uri", src.uri)
                        put("isMapsLink", src.isMapsLink)
                        if (!src.placeId.isNullOrBlank()) {
                            put("placeId", src.placeId)
                        }
                    }
                )
            }
            return array.toString()
        }
    }
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<TripEntity>>

    @Query("SELECT COUNT(*) FROM trips")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(trip: TripEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(trips: List<TripEntity>)

    @Query("DELETE FROM trips")
    suspend fun clearAll()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_transactions ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<WalletTxEntity>>

    @Query("SELECT COUNT(*) FROM wallet_transactions")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: WalletTxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<WalletTxEntity>)

    @Query("DELETE FROM wallet_transactions")
    suspend fun clearAll()
}

@Dao
interface AiMessageDao {
    @Query("SELECT * FROM ai_messages ORDER BY timestampMs ASC")
    fun observeAll(): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: AiMessageEntity)

    @Query("DELETE FROM ai_messages")
    suspend fun clearAll()
}

@Database(
    entities = [TripEntity::class, WalletTxEntity::class, AiMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class OpahrideDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun walletDao(): WalletDao
    abstract fun aiMessageDao(): AiMessageDao

    companion object {
        @Volatile
        private var INSTANCE: OpahrideDatabase? = null

        fun getInstance(context: Context): OpahrideDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OpahrideDatabase::class.java,
                    "opahride_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
