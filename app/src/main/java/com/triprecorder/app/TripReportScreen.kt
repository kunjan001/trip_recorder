package com.triprecorder.app

import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TripReportScreen(
    tripId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    var showEvidenceSelection by remember { mutableStateOf(false) }
    var showRouteMap by remember { mutableStateOf(false) }

    if (showRouteMap) {
        TripRouteMapScreen(
            tripId = tripId,
            repository = TripRepository(context),
            onBack = { showRouteMap = false }
        )
        return
    }

    if (showEvidenceSelection) {
        AiEvidenceSelectionScreen(
            tripId = tripId,
            onBack = { showEvidenceSelection = false }
        )
        return
    }

    val reconstruction = remember(tripId) {
        TripReconstructionBuilder.build(context, tripId)
    }

    if (reconstruction == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Trip not found", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        return
    }

    val trip = reconstruction.trip
    val expense = reconstruction.expenseSummary
    val allExpenses = reconstruction.days.flatMap { it.expenses }
    val fuel = FuelIntelligenceCalculator.calculate(
        expenses = allExpenses,
        distanceMeters = reconstruction.totalDistanceMeters
    )

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Trip Report", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onBack) { Text("Back") }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(trip.name, style = MaterialTheme.typography.titleLarge)
                        Text("Status: ${trip.status}")
                        trip.startDate?.let { Text("Start: ${formatDate(it)}") }
                        trip.endDate?.let { Text("End: ${formatDate(it)}") }
                        Text("Days: ${reconstruction.days.size}")
                        Text("Distance: ${formatDistance(reconstruction.totalDistanceMeters)}")
                        Text("Photos: ${reconstruction.tripPhotos.size + reconstruction.days.sumOf { it.photos.size } + expensePhotoCount} (including receipts)")
                        Text("Voice notes: ${reconstruction.tripVoiceNotes.size + reconstruction.days.sumOf { it.voiceNotes.size }}")
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Expense Summary", style = MaterialTheme.typography.titleMedium)
                        ExpenseType.values().forEach { type ->
                            Text("${type.name}: ${formatMoney(expense.byType[type] ?: 0.0)}")
                        }
                        Text("Total: ${formatMoney(expense.total)}")
                        Text("Fuel: %.2f L".format(expense.fuelLitres))
                        expense.averageFuelPrice?.let { Text("Average fuel price: ${formatMoney(it)}/L") }
                        expense.costPerKm?.let { Text("Recorded expense/km: ${formatMoney(it)}") }
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Fuel Intelligence", style = MaterialTheme.typography.titleMedium)
                        Text("Fuel events: ${fuel.fuelEventCount}")
                        Text("Fuel spend: ${formatMoney(fuel.totalFuelSpend)}")
                        Text("Fuel quantity: %.2f L".format(fuel.totalFuelLitres))
                        fuel.averagePricePerLitre?.let {
                            Text("Average price: ${formatMoney(it)}/L")
                        }
                        fuel.kmPerLitre?.let {
                            Text("Recorded efficiency: %.2f km/L".format(it))
                        }
                        fuel.fuelCostPerKm?.let {
                            Text("Fuel cost/km: ${formatMoney(it)}")
                        }
                        fuel.fuelCostPer100Km?.let {
                            Text("Fuel cost/100 km: ${formatMoney(it)}")
                        }
                        fuel.averageLitresPerFuelEvent?.let {
                            Text("Average litres/fuel event: %.2f L".format(it))
                        }
                        Text(
                            fuel.completenessNote,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Map & Route", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "View the recorded GPS route, stops, and geotagged photos on a map.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { showRouteMap = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("View Route Map")
                        }
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("AI Evidence", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Choose exactly which photos, voice notes, and planning documents the external AI should receive.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { showEvidenceSelection = true },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Select AI Evidence") }

                        Spacer(Modifier.height(8.dp))

                        Text("Export", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = {
                                try {
                                    val file = TripExport.exportPdf(context, reconstruction)
                                    Toast.makeText(context, "PDF saved to Downloads/TripRecorder", Toast.LENGTH_LONG).show()
                                    TripExport.share(context, file)
                                } catch (error: Exception) {
                                    Toast.makeText(context, "PDF export failed: ${error.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Export PDF") }

                        OutlinedButton(
                            onClick = {
                                try {
                                    val file = TripExport.exportJson(context, reconstruction)
                                    Toast.makeText(context, "JSON saved to Downloads/TripRecorder", Toast.LENGTH_LONG).show()
                                    TripExport.share(context, file)
                                } catch (error: Exception) {
                                    Toast.makeText(context, "JSON export failed: ${error.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Export JSON (raw data)") }

                        OutlinedButton(
                            onClick = {
                                try {
                                    val prompt = AiReportPrompt.build(reconstruction)
                                    val file = TripExport.exportText(
                                        context = context,
                                        displayName = TripExport.aiPromptFileName(trip.name),
                                        text = prompt
                                    )
                                    Toast.makeText(context, "AI report prompt saved", Toast.LENGTH_LONG).show()
                                    TripExport.share(context, file)
                                } catch (error: Exception) {
                                    Toast.makeText(context, "AI prompt export failed: ${error.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Export AI Report Prompt") }
                    }
                }
            }

            item {
                Text("Actual Trip Reconstruction", style = MaterialTheme.typography.titleLarge)
            }

            reconstruction.days.forEach { day ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Day ${day.day.dayNumber}", style = MaterialTheme.typography.titleMedium)
                            Text("Start: ${formatDate(day.day.startTime)}")
                            Text("End: ${day.day.endTime?.let(::formatDate) ?: "still open"}")
                            Text("Distance: ${formatDistance(day.distanceMeters)}")
                            Text("Elapsed: ${formatDuration(day.durationSummary.dayDurationMillis)}")
                            Text("Estimated driving: ${formatDuration(day.durationSummary.estimatedDrivingDurationMillis)}")
                            Text("Activities: ${day.activities.size} • Stops: ${day.stops.size} • Photos: ${day.photos.size} • Receipts: ${day.expenses.sumOf { it.photoUris.size }} • Voice: ${day.voiceNotes.size}")

                            day.events.forEach { event ->
                                Text(
                                    "${formatTime(event.time)}  ${event.title}${event.detail?.let { " — $it" } ?: ""}"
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
    SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun formatTime(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun formatMoney(amount: Double): String =
    "₹%.2f".format(Locale.getDefault(), amount)

private fun formatDistance(meters: Double): String =
    if (meters >= 1000.0) "%.1f km".format(Locale.getDefault(), meters / 1000.0)
    else "%.0f m".format(Locale.getDefault(), meters)

private fun formatDuration(millis: Long): String {
    if (millis <= 0L) return "0m"
    val totalMinutes = millis / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
