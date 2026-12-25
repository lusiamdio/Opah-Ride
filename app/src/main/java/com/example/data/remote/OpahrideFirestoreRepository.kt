package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.DriverMotionState
import com.example.data.model.PaymentMethod
import com.example.data.model.TripReceipt
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = UserRole.PASSAGEIRO.name,
    val displayName: String = "",
    val phone: String = "",
    val phoneVerified: Boolean = false,
    val verifiedPhone: String = "",
    val walletBalanceKz: Long = 0L,
    val completedKycIds: List<String> = emptyList(),
    val kycStatusMap: Map<String, String> = emptyMap(),
    val fatigueControlEnabled: Boolean = true,
    val onlineMinutesToday: Long = 0L,
    val preferredPayment: String = PaymentMethod.MULTICAIXA.name,
    val ratingAvg: Double = 0.0,
    val tripCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRideDispatch(
    @DocumentId val id: String = "",
    val riderUid: String = "",
    val driverUid: String? = null,
    val participantUids: List<String> = emptyList(),
    val riderFirstName: String = "",
    val driverFirstName: String? = null,
    val pickupName: String = "",
    val destinationName: String = "",
    val pickupLat: Double = 0.0,
    val pickupLng: Double = 0.0,
    val destLat: Double = 0.0,
    val destLng: Double = 0.0,
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val driverSpeedKmh: Long = 0L,
    val driverMotion: String = DriverMotionState.MOVING.name,
    val category: String = "OPAH_GO",
    val paymentMethod: String = "MULTICAIXA",
    val offerFareKz: Long = 0L,
    val status: String = "SEARCHING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRideMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSosIncident(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = UserRole.PASSAGEIRO.name,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val actionTaken: String = "",
    val tripRef: String = "",
    val status: String = "RECORDED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

class OpahrideFirestoreRepository(private val db: FirebaseFirestore) {

    // Always resolve the provisioned named database ID (never parameterless Firebase.firestore).
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sessão Google obrigatória para aceder à nuvem Opahride.")
    }

    fun observeProfile(): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(
        role: UserRole,
        displayName: String,
        phone: String,
        walletBalanceKz: Int,
        completedKycIds: Set<String>,
        kycStatusMap: Map<String, String>,
        fatigueControlEnabled: Boolean,
        onlineMinutesToday: Int,
        preferredPayment: PaymentMethod
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { role.labelPt }.take(100)
            val safePhone = phone.trim().take(30)
            val safeKyc = completedKycIds.take(10).toList()

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "role" to role.name,
                    "displayName" to safeName,
                    "phone" to safePhone,
                    "walletBalanceKz" to walletBalanceKz.toLong().coerceAtLeast(0L),
                    "completedKycIds" to safeKyc,
                    "kycStatusMap" to kycStatusMap,
                    "fatigueControlEnabled" to fatigueControlEnabled,
                    "onlineMinutesToday" to onlineMinutesToday.toLong().coerceIn(0L, 1440L),
                    "preferredPayment" to preferredPayment.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "role" to role.name,
                    "displayName" to safeName,
                    "phone" to safePhone,
                    "walletBalanceKz" to walletBalanceKz.toLong().coerceAtLeast(0L),
                    "completedKycIds" to safeKyc,
                    "kycStatusMap" to kycStatusMap,
                    "fatigueControlEnabled" to fatigueControlEnabled,
                    "onlineMinutesToday" to onlineMinutesToday.toLong().coerceIn(0L, 1440L),
                    "preferredPayment" to preferredPayment.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTripReceipt(
        receipt: TripReceipt,
        ratingStars: Int? = null,
        reviewComment: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        val safeId = receipt.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "users/$uid/trips/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("trips").document(safeId)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "role" to receipt.role.name,
                "tripRef" to receipt.id.take(40),
                "pickupName" to receipt.pickupName.take(160),
                "destinationName" to receipt.destinationName.take(160),
                "categoryLabel" to receipt.categoryLabel.take(40),
                "paymentLabel" to receipt.paymentLabel.take(40),
                "grossFareKz" to receipt.grossFareKz.toLong().coerceIn(0L, 500000L),
                "commissionKz" to receipt.commissionKz.toLong().coerceIn(0L, 500000L),
                "netDriverKz" to receipt.netDriverKz.toLong().coerceIn(0L, 500000L),
                "distanceKm" to receipt.distanceKm.coerceIn(0.0, 500.0),
                "durationMin" to receipt.durationMin.toLong().coerceIn(0L, 1440L),
                "counterpartyName" to receipt.counterpartyName.take(100),
                "vehicleInfo" to receipt.vehicleInfo.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (ratingStars != null && ratingStars in 1..5) {
                payload["ratingStars"] = ratingStars.toLong()
            }
            if (!reviewComment.isNullOrBlank()) {
                payload["reviewComment"] = reviewComment.trim().take(300)
            }
            docRef.set(payload).await()
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTripRating(
        tripId: String,
        stars: Int,
        comment: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        val safeId = tripId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "users/$uid/trips/$safeId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "ratingStars" to stars.coerceIn(1, 5).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (comment.isNotBlank()) {
                updates["reviewComment"] = comment.trim().take(300)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserTrips(): Flow<List<TripReceipt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/trips"
        emitAll(
            db.collection("users").document(uid).collection("trips")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val roleStr = doc.getString("role") ?: UserRole.PASSAGEIRO.name
                        val role = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.PASSAGEIRO)
                        TripReceipt(
                            id = doc.getString("tripRef") ?: doc.id,
                            role = role,
                            pickupName = doc.getString("pickupName").orEmpty(),
                            destinationName = doc.getString("destinationName").orEmpty(),
                            categoryLabel = doc.getString("categoryLabel").orEmpty(),
                            paymentLabel = doc.getString("paymentLabel").orEmpty(),
                            grossFareKz = (doc.getLong("grossFareKz") ?: 0L).toInt(),
                            commissionKz = (doc.getLong("commissionKz") ?: 0L).toInt(),
                            netDriverKz = (doc.getLong("netDriverKz") ?: 0L).toInt(),
                            distanceKm = doc.getDouble("distanceKm") ?: 0.0,
                            durationMin = (doc.getLong("durationMin") ?: 0L).toInt(),
                            counterpartyName = doc.getString("counterpartyName").orEmpty(),
                            vehicleInfo = doc.getString("vehicleInfo").orEmpty(),
                            timestampMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRideById(rideId: String): Flow<CloudRideDispatch?> = flow {
        val uid = requireUserId()
        val path = "rides/$rideId"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CloudRideDispatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSosIncidents(): Flow<List<CloudSosIncident>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sos_incidents"
        emitAll(
            db.collection("users").document(uid).collection("sos_incidents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap -> snap.toObjects(CloudSosIncident::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun recordSosIncident(
        role: UserRole,
        latitude: Double,
        longitude: Double,
        actionTaken: String,
        tripRef: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        var docPath = "users/$uid/sos_incidents"
        return try {
            val docRef = db.collection("users").document(uid).collection("sos_incidents").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "role" to role.name,
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "actionTaken" to actionTaken.trim().ifBlank { "SOS accionado" }.take(120),
                "status" to "RECORDED",
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (tripRef.isNotBlank()) payload["tripRef"] = tripRef.take(40)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // Real-time searching rides (aligned with firestore.rules `status == 'SEARCHING'`)
    fun observeOpenRides(): Flow<List<CloudRideDispatch>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "SEARCHING")
                .limit(20)
                .snapshots()
                .map { snap -> snap.toObjects(CloudRideDispatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createRideDispatch(
        riderFirstName: String,
        pickupName: String,
        destinationName: String,
        pickupLat: Double,
        pickupLng: Double,
        destLat: Double,
        destLng: Double,
        category: String,
        paymentMethod: String,
        offerFareKz: Int
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        val docRef = db.collection("rides").document()
        return try {
            val payload = mapOf(
                "riderUid" to uid,
                "participantUids" to listOf(uid),
                "riderFirstName" to riderFirstName.trim().substringBefore(" ").ifBlank { "Passageiro" }.take(60),
                "pickupName" to pickupName.take(160),
                "destinationName" to destinationName.take(160),
                "pickupLat" to pickupLat.coerceIn(-90.0, 90.0),
                "pickupLng" to pickupLng.coerceIn(-180.0, 180.0),
                "destLat" to destLat.coerceIn(-90.0, 90.0),
                "destLng" to destLng.coerceIn(-180.0, 180.0),
                "category" to category.take(30),
                "paymentMethod" to paymentMethod.take(30),
                "offerFareKz" to offerFareKz.toLong().coerceIn(200L, 200000L),
                "status" to "SEARCHING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptCloudRide(
        rideId: String,
        riderUid: String,
        driverFirstName: String,
        agreedFareKz: Int,
        driverLat: Double,
        driverLng: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        val path = "rides/$rideId"
        return try {
            val participants = listOf(riderUid, uid).distinct().take(2)
            val updates = mapOf(
                "driverUid" to uid,
                "driverFirstName" to driverFirstName.trim().substringBefore(" ").ifBlank { "Motorista" }.take(60),
                "participantUids" to participants,
                "offerFareKz" to agreedFareKz.toLong().coerceIn(200L, 200000L),
                "driverLat" to driverLat.coerceIn(-90.0, 90.0),
                "driverLng" to driverLng.coerceIn(-180.0, 180.0),
                "driverSpeedKmh" to 0L,
                "driverMotion" to DriverMotionState.MOVING.name,
                "status" to "ACCEPTED",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRideTelemetry(
        rideId: String,
        driverLat: Double,
        driverLng: Double,
        speedKmh: Int,
        motion: DriverMotionState,
        status: String? = null
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "driverLat" to driverLat.coerceIn(-90.0, 90.0),
                "driverLng" to driverLng.coerceIn(-180.0, 180.0),
                "driverSpeedKmh" to speedKmh.toLong().coerceIn(0L, 250L),
                "driverMotion" to motion.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status != null) updates["status"] = status
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRideMessages(rideId: String): Flow<List<CloudRideMessage>> = flow {
        val uid = requireUserId()
        val path = "rides/$rideId/messages"
        emitAll(
            db.collection("rides").document(rideId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudRideMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendRideMessage(
        rideId: String,
        senderName: String,
        participantUids: List<String>,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sem sessão."))
        val safeParticipants = (participantUids + uid).distinct().take(2)
        val docRef = db.collection("rides").document(rideId).collection("messages").document()
        return try {
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.trim().substringBefore(" ").ifBlank { "Opahride" }.take(60),
                "participantUids" to safeParticipants,
                "text" to text.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountDataAndAuth(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sem sessão iniciada."))
        val uid = user.uid
        return try {
            val userDoc = db.collection("users").document(uid)
            val subCollections = listOf("trips", "sos_incidents")
            for (sub in subCollections) {
                while (true) {
                    val snap = userDoc.collection(sub).limit(200).get().await()
                    if (snap.isEmpty) break
                    val batch = db.batch()
                    snap.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc.delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("Por segurança, termine sessão e volte a entrar com Google antes de eliminar a conta.")
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
