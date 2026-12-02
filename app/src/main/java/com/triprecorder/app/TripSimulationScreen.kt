package com.triprecorder.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun TripSimulationScreen(
    context: Context,
    storage: TripStateStorage,
    onClose: () -> Unit,
    onSimulationCreated: (TripSimulationEngine.Result) -> Unit
) {
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TripSimulationEngine.Result?>(null) }
    var selected by remember { mutableStateOf<TripSimulationEngine.Scenario?>(null) }

    AlertDialog(
        onDismissRequest = { if (!running) onClose() },
        title = { Text("Trip Simulation") },
        text = {
            Column {
                Text("Creates a completed simulated trip using the real database/repository. No GPS permission or real location is used.")
                Spacer(Modifier.height(16.dp))

                TripSimulationEngine.Scenario.entries.forEach { scenario ->
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !running,
                        onClick = { selected = scenario }
                    ) {
                        Text(scenario.label)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                result?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("Created: ${it.days} days • ${it.gpsPoints} GPS points")
                    Text("Stops: ${it.stops} • Activities: ${it.activities} • Expenses: ${it.expenses}")
                    Text("Distance: %.1f km".format(it.distanceKm))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selected != null && !running,
                onClick = {
                    val scenario = selected ?: return@Button
                    running = true
                    val generated = TripSimulationEngine.run(context, scenario)
                    storage.saveCurrentTripId(generated.tripId)
                    result = generated
                    running = false
                    onSimulationCreated(generated)
                }
            ) {
                Text(if (running) "Generating…" else "Generate")
            }
        },
        dismissButton = {
            Text(
                if (result != null) "Close" else "Cancel",
                modifier = Modifier.padding(8.dp)
            )
        }
    )
}
