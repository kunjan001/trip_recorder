package com.triprecorder.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID


class DetectedStopsViewModel(
    private val tripId: String,
    private val repository: TripRepository
) : ViewModel() {

    private val _stops =
        mutableStateOf<List<DetectedStopRecord>>(emptyList())

    val stops: State<List<DetectedStopRecord>>
        get() = _stops

    init {
        loadStops()
    }

    fun loadStops() {
        _stops.value =
            repository.getPendingDetectedStops(tripId)
    }

    fun ignoreStop(
        stopId: String
    ) {
        repository.ignoreDetectedStop(stopId)
        loadStops()
    }

    fun classifyAsStop(
        detectedStop: DetectedStopRecord,
        type: StopType,
        notes: String?,
        photoUris: List<String>
    ): String {

        val stopId =
            UUID.randomUUID().toString()

        val stop =
            StopRecord(
                id = stopId,
                tripId = detectedStop.tripId,
                dayNumber = detectedStop.dayNumber,
                type = type,
                startTime = detectedStop.startTime,
                endTime = detectedStop.endTime,
                latitude = detectedStop.latitude,
                longitude = detectedStop.longitude,
                notes =
                    notes
                        ?.trim()
                        ?.ifBlank { null }
            )

        repository.saveStop(stop)

        photoUris.forEach { uri ->

            repository.saveStopPhoto(
                StopPhotoRecord(
                    id =
                        UUID.randomUUID().toString(),
                    stopId = stopId,
                    uri = uri,
                    timestamp =
                        System.currentTimeMillis()
                )
            )
        }

        repository.classifyDetectedStop(
            detectedStopId =
                detectedStop.id,
            stopId =
                stopId
        )

        loadStops()
        return stopId
    }
}


class DetectedStopsViewModelFactory(
    private val tripId: String,
    private val repository: TripRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (
            modelClass.isAssignableFrom(
                DetectedStopsViewModel::class.java
            )
        ) {
            @Suppress("UNCHECKED_CAST")
            return DetectedStopsViewModel(
                tripId,
                repository
            ) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class"
        )
    }
}


@Composable
fun DetectedStopsScreen(
    tripId: String,
    onBack: () -> Unit
) {

    val context = LocalContext.current

    val repository =
        remember {
            TripRepository(context)
        }

    val viewModel =
        remember(tripId) {

            ViewModelProvider(
                context as androidx.activity.ComponentActivity,
                DetectedStopsViewModelFactory(
                    tripId,
                    repository
                )
            )[DetectedStopsViewModel::class.java]
        }

    val stops by viewModel.stops

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Row(
            modifier =
                Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.SpaceBetween
        ) {

            Text(
                text = "Detected Stops",
                style =
                    MaterialTheme.typography.headlineSmall
            )

            OutlinedButton(
                onClick = onBack
            ) {
                Text("Back")
            }
        }

        Spacer(
            modifier =
                Modifier.height(16.dp)
        )

        if (stops.isEmpty()) {

            Text(
                text =
                    "No detected stops waiting for review.",
                style =
                    MaterialTheme.typography.bodyLarge
            )

        } else {

            LazyColumn(
                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                items(
                    items = stops,
                    key = { it.id }
                ) { stop ->

                    DetectedStopCard(
                        stop = stop,
                        onIgnore = {
                            viewModel.ignoreStop(
                                stop.id
                            )
                        },
                        onClassify = { type, amount, payment, notes, photos ->
                            val stopId = viewModel.classifyAsStop(
                                detectedStop = stop,
                                type = type,
                                notes = notes,
                                photoUris = photos
                            )

                            if (type == StopType.TOLL && amount != null) {
                                repository.saveExpense(
                                    ExpenseRecord(
                                        id = UUID.randomUUID().toString(),
                                        tripId = tripId,
                                        dayNumber = stop.dayNumber,
                                        stopId = stopId,
                                        type = ExpenseType.TOLL,
                                        amount = amount,
                                        quantity = null,
                                        unitPrice = null,
                                        paymentMethod = payment,
                                        notes = notes?.trim()?.ifBlank { null },
                                        timestamp = System.currentTimeMillis()
                                    )
                                )
                            }
                        },
                        onFuelClassify = { amount, quantity, unitPrice, payment, notes, photos ->
                            val stopId = viewModel.classifyAsStop(
                                detectedStop = stop,
                                type = StopType.FUEL,
                                notes = notes,
                                photoUris = photos
                            )
                            repository.saveExpense(
                                ExpenseRecord(
                                    id = UUID.randomUUID().toString(),
                                    tripId = tripId,
                                    dayNumber = stop.dayNumber,
                                    stopId = stopId,
                                    type = ExpenseType.FUEL,
                                    amount = amount,
                                    quantity = quantity,
                                    unitPrice = unitPrice,
                                    paymentMethod = payment,
                                    notes = notes?.trim()?.ifBlank { null },
                                    timestamp = System.currentTimeMillis()
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}