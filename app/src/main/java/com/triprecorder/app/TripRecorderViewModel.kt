package com.triprecorder.app

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class TripRecorderUiState(
    val currentTrip: Trip? = null,
    val locationCount: Int = 0,
    val latestLocation: LocationPoint? = null,
    val activeActivity: ActivityRecord? = null,
    val activeStop: StopRecord? = null,
    val pendingDetectedStopCount: Int = 0,
    val totalDistanceMeters: Double = 0.0,
    val currentDayDistanceMeters: Double = 0.0
)

class TripRecorderViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val context: Context =
        application.applicationContext

    private val repository =
        TripRepository(context)

    private val storage =
        TripStateStorage(context)

    private val _uiState =
        MutableStateFlow(TripRecorderUiState())

    val uiState: StateFlow<TripRecorderUiState> =
        _uiState.asStateFlow()

    init {
        recoverTripState()

        viewModelScope.launch {
            while (true) {
                refreshState()
                delay(2_000)
            }
        }
    }

    private fun recoverTripState() {

        val tripId =
            storage.getCurrentTripId()
                ?: return

        val trip =
            repository.getTrip(tripId)
                ?: run {
                    storage.clearCurrentTripId()
                    return
                }

        when (trip.status) {

            TripStatus.TRACKING -> {

                /*
                 * The Android process may have been killed while
                 * the trip was active.
                 *
                 * The database is the source of truth, so restart
                 * GPS from the persisted trip/day state.
                 */
                val activeActivity =
                    repository.getActiveActivity(trip.id)

                if (
                    activeActivity == null ||
                    activeActivity.trackGps
                ) {
                    startLocationService(
                        trip.id,
                        trip.currentDay
                    )
                } else {
                    /*
                     * We were inside an activity where GPS tracking
                     * was explicitly disabled.
                     */
                    stopLocationService()
                }
            }

            TripStatus.OVERNIGHT -> {
                /*
                 * End Day means GPS must remain stopped overnight.
                 */
                stopLocationService()
            }

            TripStatus.COMPLETED,
            TripStatus.PLANNING,
            TripStatus.NOT_STARTED -> {
                /*
                 * These states must not have active GPS tracking.
                 */
                stopLocationService()
            }
        }

        refreshState()
    }

    private fun refreshState() {

        val tripId =
            storage.getCurrentTripId()

        val trip =
            tripId?.let {
                repository.getTrip(it)
            }

        if (trip == null) {
            _uiState.value =
                TripRecorderUiState()
            return
        }

        _uiState.value =
            TripRecorderUiState(
                currentTrip = trip,
                locationCount =
                    repository.getLocationPointCount(trip.id),
                latestLocation =
                    repository.getLatestLocation(trip.id),
                activeActivity =
                    repository.getActiveActivity(trip.id),
                activeStop =
                    repository.getActiveStop(trip.id),
                pendingDetectedStopCount =
                    repository.getPendingDetectedStopCount(trip.id),
                totalDistanceMeters =
                    repository.getDistanceMeters(trip.id),
                currentDayDistanceMeters =
                    repository.getDistanceMeters(
                        trip.id,
                        trip.currentDay
                    )
            )
    }

    fun createPlanningTrip(
        name: String,
        startDate: Long? = null,
        endDate: Long? = null,
        planningNotes: String? = null
    ) {

        val trip =
            Trip(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                status = TripStatus.PLANNING,
                currentDay = 1,
                mode = TripMode.DRIVING,
                startDate = startDate,
                endDate = endDate,
                planningNotes =
                    planningNotes
                        ?.trim()
                        ?.ifBlank { null }
            )

        repository.saveTrip(trip)
        storage.saveCurrentTripId(trip.id)

        refreshState()
    }

    fun startTrip(name: String) {
        createPlanningTrip(name)
    }

    fun startPlannedTrip() {

        val currentTrip =
            _uiState.value.currentTrip
                ?: return

        if (
            currentTrip.status != TripStatus.PLANNING &&
            currentTrip.status != TripStatus.NOT_STARTED
        ) {
            return
        }

        val now =
            System.currentTimeMillis()

        val updatedTrip =
            currentTrip.copy(
                status = TripStatus.TRACKING,
                mode = TripMode.DRIVING,
                startDate =
                    currentTrip.startDate ?: now,
                endDate = null
            )

        repository.saveTrip(updatedTrip)

        storage.saveCurrentTripId(
            updatedTrip.id
        )

        /*
         * Create Day 1 only when the actual trip starts.
         */
        val existingDays =
            repository.getTripDays(
                updatedTrip.id
            )

        if (existingDays.none { it.dayNumber == 1 }) {

            repository.saveTripDay(
                TripDayRecord(
                    id = UUID.randomUUID().toString(),
                    tripId = updatedTrip.id,
                    dayNumber = 1,
                    startTime = now
                )
            )
        }

        startLocationService(
            updatedTrip.id,
            updatedTrip.currentDay
        )

        refreshState()
    }

    fun startActivity(
        name: String,
        trackGps: Boolean
    ) {

        val currentTrip =
            _uiState.value.currentTrip
                ?: return

        if (
            currentTrip.status != TripStatus.TRACKING ||
            name.isBlank()
        ) {
            return
        }

        /*
         * Don't allow two activities at once.
         */
        if (
            repository.getActiveActivity(
                currentTrip.id
            ) != null
        ) {
            return
        }

        val activity =
            ActivityRecord(
                id = UUID.randomUUID().toString(),
                tripId = currentTrip.id,
                dayNumber = currentTrip.currentDay,
                name = name.trim(),
                startTime = System.currentTimeMillis(),
                trackGps = trackGps
            )

        repository.saveActivity(activity)

        repository.saveTrip(
            currentTrip.copy(
                mode = TripMode.ACTIVITY
            )
        )

        if (trackGps) {
            startLocationService(
                currentTrip.id,
                currentTrip.currentDay
            )
        } else {
            stopLocationService()
        }

        refreshState()
    }

    fun endActivity() {

        val currentTrip =
            _uiState.value.currentTrip
                ?: return

        val activity =
            repository.getActiveActivity(
                currentTrip.id
            )
                ?: return

        repository.endActivity(
            activity.id,
            System.currentTimeMillis()
        )

        repository.saveTrip(
            currentTrip.copy(
                mode = TripMode.DRIVING
            )
        )

        startLocationService(
            currentTrip.id,
            currentTrip.currentDay
        )

        refreshState()
    }

    fun endDay() {

        val currentTrip =
            _uiState.value.currentTrip
                ?: return

        if (
            currentTrip.status != TripStatus.TRACKING
        ) {
            return
        }

        val now =
            System.currentTimeMillis()

        /*
         * Safety: close anything accidentally left open.
         */
        repository.getActiveActivity(
            currentTrip.id
        )?.let {
            repository.endActivity(
                it.id,
                now
            )
        }

        repository.getActiveStop(
            currentTrip.id
        )?.let {
            repository.endStop(
                it.id,
                now
            )
        }

        /*
         * Close the actual day boundary.
         */
        repository.endTripDay(
            tripId = currentTrip.id,
            dayNumber = currentTrip.currentDay,
            endTime = now
        )

        repository.saveTrip(
            currentTrip.copy(
                status = TripStatus.OVERNIGHT,
                mode = TripMode.DRIVING
            )
        )

        stopLocationService()

        refreshState()
    }

    fun resumeDay() {

        val currentTrip =
            _uiState.value.currentTrip
                ?: return

        if (
            currentTrip.status != TripStatus.OVERNIGHT
        ) {
            return
        }

        val nextDay =
            currentTrip.currentDay + 1

        val now =
            System.currentTimeMillis()

        val updatedTrip =
            currentTrip.copy(
                status = TripStatus.TRACKING,
                currentDay = nextDay,
                mode = TripMode.DRIVING
            )

        repository.saveTrip(
            updatedTrip
        )

        repository.saveTripDay(
            TripDayRecord(
                id = UUID.randomUUID().toString(),
                tripId = updatedTrip.id,
                dayNumber = nextDay,
                startTime = now
            )
        )

        startLocationService(
            updatedTrip.id,
            updatedTrip.currentDay
        )

        refreshState()
    }

    fun endTrip() {

        val currentTrip =
            _uiState.value.currentTrip
                ?: return

        if (
            currentTrip.status == TripStatus.COMPLETED ||
            currentTrip.status == TripStatus.PLANNING
        ) {
            return
        }

        val now =
            System.currentTimeMillis()

        /*
         * If the user ends the trip while actively
         * tracking, close the current day.
         *
         * If the trip is already OVERNIGHT, that day
         * was already closed by End Day.
         */
        if (currentTrip.status == TripStatus.TRACKING) {

            repository.getActiveActivity(
                currentTrip.id
            )?.let {
                repository.endActivity(
                    it.id,
                    now
                )
            }

            repository.getActiveStop(
                currentTrip.id
            )?.let {
                repository.endStop(
                    it.id,
                    now
                )
            }

            repository.endTripDay(
                tripId = currentTrip.id,
                dayNumber = currentTrip.currentDay,
                endTime = now
            )
        }

        repository.saveTrip(
            currentTrip.copy(
                status = TripStatus.COMPLETED,
                mode = TripMode.DRIVING,
                endDate = now
            )
        )

        stopLocationService()

        refreshState()
    }

    fun saveFuelExpense(
        stopId: String?,
        amount: Double?,
        quantity: Double?,
        unitPrice: Double?,
        paymentMethod: PaymentMethod?,
        notes: String?
    ) {

        val trip =
            _uiState.value.currentTrip
                ?: return

        repository.saveExpense(
            ExpenseRecord(
                id = UUID.randomUUID().toString(),
                tripId = trip.id,
                dayNumber = trip.currentDay,
                stopId = stopId,
                type = ExpenseType.FUEL,
                amount = amount,
                quantity = quantity,
                unitPrice = unitPrice,
                paymentMethod = paymentMethod,
                notes =
                    notes
                        ?.trim()
                        ?.ifBlank { null },
                timestamp =
                    System.currentTimeMillis()
            )
        )
    }

    fun saveEvidencePhotos(
        tripId: String,
        dayNumber: Int?,
        activityId: String?,
        photos: List<String>,
        metadata: List<PhotoMetadata>
    ) {

        val metadataByUri =
            metadata.associateBy {
                it.uri
            }

        photos.forEach { uri ->

            val alreadyExists =
                repository
                    .getTripPhotos(
                        tripId,
                        dayNumber
                    )
                    .any {
                        it.uri == uri &&
                                it.activityId == activityId &&
                                it.stopId == null
                    }

            if (alreadyExists) {
                return@forEach
            }

            val photoMetadata =
                metadataByUri[uri]

            repository.saveTripPhoto(
                TripPhotoRecord(
                    id =
                        UUID.randomUUID()
                            .toString(),
                    tripId = tripId,
                    dayNumber = dayNumber,
                    stopId = null,
                    activityId = activityId,
                    uri = uri,
                    timestamp =
                        System.currentTimeMillis(),
                    photoTimestamp =
                        photoMetadata?.timestamp,
                    latitude =
                        photoMetadata?.latitude,
                    longitude =
                        photoMetadata?.longitude
                )
            )
        }
    }

    private fun startLocationService(
        tripId: String,
        dayNumber: Int
    ) {

        val intent =
            Intent(
                context,
                LocationTrackingService::class.java
            ).apply {

                putExtra(
                    LocationTrackingService.EXTRA_TRIP_ID,
                    tripId
                )

                putExtra(
                    LocationTrackingService.EXTRA_DAY_NUMBER,
                    dayNumber
                )
            }

        ContextCompat.startForegroundService(
            context,
            intent
        )
    }

    private fun stopLocationService() {

        context.stopService(
            Intent(
                context,
                LocationTrackingService::class.java
            )
        )
    }

    override fun onCleared() {
        super.onCleared()

        /*
         * Do NOT stop the location service here.
         *
         * ViewModel destruction can happen because the Activity
         * is recreated. GPS tracking must continue independently.
         */
    }
}