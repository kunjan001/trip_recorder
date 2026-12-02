package com.triprecorder.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class JournalItem(
    val time: Long,
    val title: String,
    val detail: String? = null
)

@Composable
fun TripJournalScreen(
    tripId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember { TripRepository(context) }
    val voiceRepository = remember { VoiceNoteRepository(context) }

    val trip = remember(tripId) {
        repository.getTrip(tripId)
    }

    if (trip == null) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                "Trip not found",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(Modifier.height(12.dp))

            OutlinedButton(onClick = onBack) {
                Text("Back")
            }
        }

        return
    }

    val days = remember(tripId) {
        repository.getTripDays(tripId)
    }

    val activities = remember(tripId) {
        repository.getActivities(tripId)
    }

    val stops = remember(tripId) {
        repository.getStops(tripId)
    }

    val expenses = remember(tripId) {
        repository.getExpenses(tripId)
    }

    val tripPhotos = remember(tripId) {
        repository.getAllTripPhotos(tripId)
    }

    val planningDocuments = remember(tripId) {
        repository.getPlanningDocuments(tripId)
    }

    var refreshVoiceNotes by remember {
        mutableStateOf(0)
    }

    val totalExpense =
        expenses.mapNotNull { it.amount }.sum()

    /*
     * Microphone permission.
     */
    var pendingRecordingDay by remember {
        mutableStateOf<Int?>(null)
    }

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                /*
                 * Changing this value forces the voice-note
                 * component to be recreated after permission.
                 */
                refreshVoiceNotes++
            }

            pendingRecordingDay = null
        }

    fun requestVoicePermission(dayNumber: Int) {
        pendingRecordingDay = dayNumber

        val granted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            refreshVoiceNotes++
            pendingRecordingDay = null
        } else {
            microphonePermissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Journal",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedButton(onClick = onBack) {
                Text("Back")
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            trip.name,
            style = MaterialTheme.typography.titleLarge
        )

        Text("Status: ${trip.status}")
        Text("Days: ${maxOf(trip.currentDay, days.size)}")

        trip.startDate?.let {
            Text("Trip started: ${formatDateTime(it)}")
        }

        trip.endDate?.let {
            Text("Trip ended: ${formatDateTime(it)}")
        }

        Spacer(Modifier.height(12.dp))

        if (
            !trip.planningNotes.isNullOrBlank() ||
            planningDocuments.isNotEmpty()
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Planning",
                        style = MaterialTheme.typography.titleMedium
                    )

                    trip.planningNotes
                        ?.takeIf { it.isNotBlank() }
                        ?.let {
                            Text(it)
                        }

                    if (planningDocuments.isNotEmpty()) {
                        Text(
                            "Planning documents: ${planningDocuments.size}"
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }

        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(12.dp),
                verticalArrangement =
                    Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Trip summary",
                    style = MaterialTheme.typography.titleMedium
                )

                Text("Activities: ${activities.size}")
                Text("Stops: ${stops.size}")
                Text("Photos: ${tripPhotos.size}")
                Text(
                    "Recorded expenses: ${
                        formatMoney(totalExpense)
                    }"
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Trip voice notes",
                    style = MaterialTheme.typography.titleMedium
                )

                VoiceNoteRecorder(
                    tripId = tripId
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "Daily timeline",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            verticalArrangement =
                Arrangement.spacedBy(10.dp)
        ) {
            if (days.isEmpty()) {
                item {
                    Text("No day boundary records yet.")
                }
            }

            days.forEach { day ->

                val timelineItems =
                    buildList {
                        add(
                            JournalItem(
                                day.startTime,
                                "Day ${day.dayNumber} started"
                            )
                        )

                        activities
                            .filter {
                                it.dayNumber ==
                                        day.dayNumber
                            }
                            .forEach {
                                add(
                                    JournalItem(
                                        it.startTime,
                                        "Activity: ${it.name}",
                                        it.endTime?.let { end ->
                                            "Ended ${
                                                formatDateTime(end)
                                            }"
                                        }
                                    )
                                )
                            }

                        stops
                            .filter {
                                it.dayNumber ==
                                        day.dayNumber
                            }
                            .forEach {
                                add(
                                    JournalItem(
                                        it.startTime,
                                        "Stop: ${
                                            it.type.name
                                                .lowercase()
                                                .replace(
                                                    '_',
                                                    ' '
                                                )
                                        }",
                                        it.endTime?.let { end ->
                                            "Ended ${
                                                formatDateTime(end)
                                            }"
                                        }
                                    )
                                )
                            }

                        expenses
                            .filter {
                                it.dayNumber ==
                                        day.dayNumber
                            }
                            .forEach {
                                val amount =
                                    it.amount?.let { value ->
                                        formatMoney(value)
                                    }
                                        ?: "amount not recorded"

                                add(
                                    JournalItem(
                                        it.timestamp,
                                        "Expense: ${it.type.name}",
                                        amount
                                    )
                                )
                            }

                        day.endTime?.let {
                            add(
                                JournalItem(
                                    it,
                                    "Day ${day.dayNumber} ended"
                                )
                            )
                        }
                    }.sortedBy { it.time }

                item {
                    val durationSummary =
                        TripDurationCalculator
                            .calculateDaySummary(
                                day = day,
                                activities = activities,
                                stops = stops
                            )

                    val dayDistanceMeters =
                        repository.getDistanceMeters(
                            tripId,
                            day.dayNumber
                        )

                    val voiceNotes =
                        voiceRepository.getForDay(
                            tripId,
                            day.dayNumber
                        )

                    Card(
                        Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(12.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                "Day ${day.dayNumber}",
                                style =
                                    MaterialTheme.typography
                                        .titleMedium
                            )

                            Text(
                                "Start: ${
                                    formatDateTime(
                                        day.startTime
                                    )
                                }"
                            )

                            Text(
                                "End: ${
                                    day.endTime
                                        ?.let(::formatDateTime)
                                        ?: "still open"
                                }"
                            )

                            Spacer(
                                Modifier.height(4.dp)
                            )

                            Text(
                                "Elapsed: ${
                                    formatJournalDuration(
                                        durationSummary
                                            .dayDurationMillis
                                    )
                                }"
                            )

                            Text(
                                "Estimated driving: ${
                                    formatJournalDuration(
                                        durationSummary
                                            .estimatedDrivingDurationMillis
                                    )
                                }"
                            )

                            Text(
                                "Activity time: ${
                                    formatJournalDuration(
                                        durationSummary
                                            .activityDurationMillis
                                    )
                                }"
                            )

                            Text(
                                "Stop time: ${
                                    formatJournalDuration(
                                        durationSummary
                                            .stopDurationMillis
                                    )
                                }"
                            )

                            Text(
                                "Distance: ${
                                    formatJournalDistance(
                                        dayDistanceMeters
                                    )
                                }"
                            )

                            Spacer(
                                Modifier.height(8.dp)
                            )

                            /*
                             * Voice notes
                             */
                            Text(
                                "Voice notes",
                                style =
                                    MaterialTheme.typography
                                        .titleSmall
                            )

                            VoiceNoteRecorder(
                                tripId = tripId,
                                dayNumber = day.dayNumber
                            )

                            Spacer(Modifier.height(10.dp))

                            Text(
                                "Activities",
                                style = MaterialTheme.typography.titleSmall
                            )

                            activities
                                .filter { it.dayNumber == day.dayNumber }
                                .forEach { activity ->
                                    Text("Activity: ${activity.name}")

                                    VoiceNoteRecorder(
                                        tripId = tripId,
                                        dayNumber = day.dayNumber,
                                        activityId = activity.id
                                    )

                                    Spacer(Modifier.height(6.dp))
                                }

                            Text(
                                "Stops",
                                style = MaterialTheme.typography.titleSmall
                            )

                            stops
                                .filter { it.dayNumber == day.dayNumber }
                                .forEach { stop ->
                                    Text("Stop: ${stop.type.name.replace('_', ' ')}")

                                    VoiceNoteRecorder(
                                        tripId = tripId,
                                        dayNumber = day.dayNumber,
                                        stopId = stop.id
                                    )

                                    Spacer(Modifier.height(6.dp))
                                }

                            Spacer(Modifier.height(8.dp))

                            /*
                             * Timeline
                             */
                            timelineItems.forEach { entry ->

                                Text(
                                    "${formatTime(entry.time)}  •  ${entry.title}",
                                    style =
                                        MaterialTheme.typography
                                            .bodyMedium
                                )

                                entry.detail?.let {
                                    Text(
                                        "    $it",
                                        style =
                                            MaterialTheme.typography
                                                .bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDateTime(
    timestamp: Long
): String =
    SimpleDateFormat(
        "dd MMM yyyy, hh:mm a",
        Locale.getDefault()
    ).format(Date(timestamp))

private fun formatTime(
    timestamp: Long
): String =
    SimpleDateFormat(
        "hh:mm a",
        Locale.getDefault()
    ).format(Date(timestamp))

private fun formatMoney(
    value: Double
): String =
    "₹%.2f".format(
        Locale.getDefault(),
        value
    )

private fun formatJournalDuration(
    millis: Long
): String {
    val totalMinutes =
        millis / 60_000L

    val hours =
        totalMinutes / 60

    val minutes =
        totalMinutes % 60

    return if (hours > 0) {
        "${hours}h ${minutes}m"
    } else {
        "${minutes}m"
    }
}

private fun formatJournalDistance(
    meters: Double
): String {
    return if (meters >= 1000.0) {
        "%.1f km".format(
            Locale.getDefault(),
            meters / 1000.0
        )
    } else {
        "%.0f m".format(
            Locale.getDefault(),
            meters
        )
    }
}