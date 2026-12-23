package com.example.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DriverMotionState
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class LiveGpsFix(
    val latLng: LatLng,
    val speedKmh: Int,
    val motionState: DriverMotionState,
    val accuracyMeters: Float,
    val timestampMs: Long
)

class ForegroundLocationService : Service() {

    private lateinit var fusedClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var lastNonZeroMotionMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        startLocationUpdates()
        _isTracking.value = true
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationCallback != null) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
            .setMinUpdateIntervalMillis(1_500L)
            .setMinUpdateDistanceMeters(3f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val fix = toLiveGpsFix(loc)
                _latestFix.value = fix
            }
        }
        locationCallback = callback
        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            stopSelf()
        }
    }

    private fun toLiveGpsFix(loc: Location): LiveGpsFix {
        val speedKmh = if (loc.hasSpeed()) (loc.speed * 3.6f).roundToInt().coerceAtLeast(0) else 0
        val now = System.currentTimeMillis()
        if (speedKmh >= 6) {
            lastNonZeroMotionMs = now
        }
        val motion = classifyMotionState(
            speedKmh = speedKmh,
            msSinceLastMovement = if (lastNonZeroMotionMs == 0L) Long.MAX_VALUE else now - lastNonZeroMotionMs
        )
        return LiveGpsFix(
            latLng = LatLng(loc.latitude, loc.longitude),
            speedKmh = speedKmh,
            motionState = motion,
            accuracyMeters = loc.accuracy,
            timestampMs = now
        )
    }

    private fun stopTracking() {
        locationCallback?.let { fusedClient.removeLocationUpdates(it) }
        locationCallback = null
        _isTracking.value = false
    }

    override fun onDestroy() {
        stopTracking()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Localização em tempo real",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Partilha contínua de GPS enquanto está online na Opahride."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ForegroundLocationService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Opahride · GPS Activo")
            .setContentText("A partilhar localização em tempo real em Luanda.")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Parar", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "opahride_location_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.example.location.START"
        const val ACTION_STOP = "com.example.location.STOP"

        private val _latestFix = MutableStateFlow<LiveGpsFix?>(null)
        val latestFix: StateFlow<LiveGpsFix?> = _latestFix.asStateFlow()

        private val _isTracking = MutableStateFlow(false)
        val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

        fun classifyMotionState(speedKmh: Int, msSinceLastMovement: Long): DriverMotionState = when {
            speedKmh >= 6 -> DriverMotionState.MOVING
            msSinceLastMovement <= 120_000L -> DriverMotionState.TRAFFIC_STOPPED
            else -> DriverMotionState.PARKED
        }

        fun start(context: Context) {
            val intent = Intent(context, ForegroundLocationService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ForegroundLocationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
