package com.triprecorder.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*

class LocationTrackingService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    private var tripId: String? = null
    private var dayNumber: Int = 0

    private var stationarySince: Long? = null
    private var stopPromptSent = false

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Trip Recorder")
            .setContentText("Recording your trip location")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .build()

        startForeground(
            NOTIFICATION_ID,
            notification,
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )

        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val currentTripId = tripId ?: return
                val repository = TripRepository(applicationContext)

                for (location in result.locations) {
                    repository.saveLocationPoint(
                        tripId = currentTripId,
                        dayNumber = dayNumber,
                        timestamp = location.time,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracy = location.accuracy,
                        speed = location.speed
                    )

                    detectStop(
                        repository = repository,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedMetersPerSecond = location.speed,
                        timestamp = location.time
                    )
                }
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        tripId = intent?.getStringExtra(EXTRA_TRIP_ID)
        dayNumber = intent?.getIntExtra(EXTRA_DAY_NUMBER, 1) ?: 1

        if (tripId == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        startLocationUpdates()
        return START_NOT_STICKY
    }

    private fun detectStop(
        repository: TripRepository,
        latitude: Double,
        longitude: Double,
        speedMetersPerSecond: Float,
        timestamp: Long
    ) {
        val currentTripId = tripId ?: return
        val stationary = speedMetersPerSecond <= STOP_SPEED_MPS

        if (stationary) {
            if (stationarySince == null) {
                stationarySince = timestamp
                stopPromptSent = false
            }

            val duration = timestamp - (stationarySince ?: timestamp)

            if (duration >= STOP_DETECTION_MILLIS && !stopPromptSent) {
                stopPromptSent = true

                sendBroadcast(
                    Intent(ACTION_STOP_DETECTED).apply {
                        putExtra(EXTRA_TRIP_ID, currentTripId)
                        putExtra(EXTRA_DAY_NUMBER, dayNumber)
                        putExtra(EXTRA_START_TIME, stationarySince ?: timestamp)
                        putExtra(EXTRA_LATITUDE, latitude)
                        putExtra(EXTRA_LONGITUDE, longitude)
                        putExtra(EXTRA_DURATION_MINUTES, duration / 60_000L)
                    }
                )
            }
        } else {
            stationarySince = null
            stopPromptSent = false

            val activeStop = repository.getActiveStop(currentTripId)
            if (activeStop != null) {
                repository.endStop(activeStop.id, timestamp)
            }
        }
    }

    private fun startLocationUpdates() {
        val fineGranted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) {
            stopSelf()
            return
        }

        /*
         * Battery-tuned tracking profile:
         * - 10s target interval is sufficient for road-trip reconstruction.
         * - 5s minimum keeps recovery responsive without forcing a 5s cadence.
         * - distance remains 0m because stop detection needs updates while stationary.
         * - high accuracy is retained because the app is a trip recorder, not a generic
         *   background location app.
         *
         * This is intentionally centralized here so the profile can be tuned after
         * a real Moto G71 battery test without touching the rest of the app.
         */
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            GPS_UPDATE_INTERVAL_MILLIS
        )
            .setMinUpdateIntervalMillis(GPS_MIN_UPDATE_INTERVAL_MILLIS)
            .setMinUpdateDistanceMeters(GPS_MIN_UPDATE_DISTANCE_METERS)
            .setMaxUpdateDelayMillis(GPS_MAX_UPDATE_DELAY_MILLIS)
            .setWaitForAccurateLocation(false)
            .build()

        fusedLocationClient.requestLocationUpdates(
            request,
            locationCallback,
            Looper.getMainLooper()
        )
    }

    override fun onDestroy() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Trip Location",
            NotificationManager.IMPORTANCE_LOW
        )

        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "trip_location"
        private const val NOTIFICATION_ID = 1001

        const val STOP_DETECTION_MINUTES = 5L
        private const val STOP_SPEED_MPS = 1.0f

        private const val STOP_DETECTION_MILLIS =
            STOP_DETECTION_MINUTES * 60_000L

        // GPS tuning knobs.
        const val GPS_UPDATE_INTERVAL_MILLIS = 10_000L
        const val GPS_MIN_UPDATE_INTERVAL_MILLIS = 5_000L
        const val GPS_MAX_UPDATE_DELAY_MILLIS = 20_000L
        const val GPS_MIN_UPDATE_DISTANCE_METERS = 0f

        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_DAY_NUMBER = "day_number"

        const val ACTION_STOP_DETECTED =
            "com.triprecorder.app.STOP_DETECTED"

        const val EXTRA_START_TIME = "start_time"
        const val EXTRA_LATITUDE = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        const val EXTRA_DURATION_MINUTES = "duration_minutes"
    }
}
