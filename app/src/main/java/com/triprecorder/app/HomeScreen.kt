package com.triprecorder.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(
    context: Context,
    onOpenCurrentTrip: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSimulation: () -> Unit
) {
    val storage = remember { TripStateStorage(context) }
    val repository = remember { TripRepository(context) }
    val currentTripId = storage.getCurrentTripId()
    val currentTrip = remember(currentTripId) {
        currentTripId?.let { repository.getTrip(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Trip Recorder",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Plan, record and preserve your trip evidence.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(8.dp))

        if (currentTrip != null) {
            Text("Current trip", style = MaterialTheme.typography.titleMedium)
            Text(currentTrip.name)
            Text("Status: ${currentTrip.status}")
            Text("Day: ${currentTrip.currentDay}")

            Button(
                onClick = onOpenCurrentTrip,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Current Trip")
            }
        } else {
            Text("No current trip", style = MaterialTheme.typography.titleMedium)

            Button(
                onClick = onOpenCurrentTrip,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start / Create Trip")
            }
        }

        OutlinedButton(
            onClick = onOpenHistory,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Trip History")
        }

        OutlinedButton(
            onClick = onOpenSimulation,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Trip Simulation")
        }
    }
}
