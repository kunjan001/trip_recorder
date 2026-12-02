package com.triprecorder.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TripHistoryScreen(
    onBack: () -> Unit,
    onSelectTrip: (String) -> Unit,
    onOpenJournal: (String) -> Unit,
    onOpenReport: (String) -> Unit,
    onCreateTrip: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { TripRepository(context) }
    val voiceRepository = remember { VoiceNoteRepository(context) }
    var trips by remember { mutableStateOf<List<Trip>>(emptyList()) }

    LaunchedEffect(Unit) { trips = repository.getAllTrips() }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Trip History", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onCreateTrip, modifier = Modifier.fillMaxWidth()) { Text("Create Future Trip") }
        Spacer(Modifier.height(12.dp))

        if (trips.isEmpty()) {
            Text("No trips yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(trips, key = { it.id }) { trip ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(trip.name, style = MaterialTheme.typography.titleMedium)
                            Text("Status: ${trip.status}")
                            if (trip.status != TripStatus.PLANNING) Text("Day: ${trip.currentDay}")
                            trip.startDate?.let { Text("Start: ${formatDate(it)}") }
                            trip.endDate?.let { Text("End: ${formatDate(it)}") }

                            val voiceNoteCount =
                                voiceRepository.getForTrip(trip.id).size

                            Text("Voice notes: $voiceNoteCount")

                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onSelectTrip(trip.id) }, modifier = Modifier.weight(1f)) {
                                        Text(if (trip.status == TripStatus.COMPLETED) "View Trip" else "Open Trip")
                                    }
                                    OutlinedButton(onClick = { onOpenJournal(trip.id) }, modifier = Modifier.weight(1f)) {
                                        Text("Journal")
                                    }
                                }
                                OutlinedButton(onClick = { onOpenReport(trip.id) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Report / Export")
                                }

                                VoiceNoteRecorder(
                                    tripId = trip.id
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
