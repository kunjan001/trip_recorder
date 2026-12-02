package com.triprecorder.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.UUID

@Composable
fun TripRecorderScreen(
    onOpenHistory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenDetectedStops: () -> Unit,
    onOpenTripSimulation: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as androidx.activity.ComponentActivity
    val viewModel: TripRecorderViewModel = remember {
        androidx.lifecycle.ViewModelProvider(activity)[TripRecorderViewModel::class.java]
    }
    val uiState by viewModel.uiState.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showActivityDialog by remember { mutableStateOf(false) }
    var activityName by remember { mutableStateOf("") }
    var activityTrackGps by remember { mutableStateOf(false) }
    var tripPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var dayPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var planningDocuments by remember { mutableStateOf<List<PlanningDocument>>(emptyList()) }
    var planningNotes by remember { mutableStateOf("") }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val trip = uiState.currentTrip ?: return@rememberLauncherForActivityResult
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) { }

            val document = PlanningDocument(
                id = UUID.randomUUID().toString(),
                tripId = trip.id,
                uri = uri.toString(),
                displayName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val index = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && index >= 0) c.getString(index) else null
                },
                mimeType = context.contentResolver.getType(uri),
                timestamp = System.currentTimeMillis()
            )
            TripRepository(context).savePlanningDocument(document)
        }
        planningDocuments = TripRepository(context).getPlanningDocuments(trip.id)
    }

    LaunchedEffect(uiState.currentTrip?.id, uiState.currentTrip?.currentDay) {
        val trip = uiState.currentTrip
        if (trip != null) {
            val repository = TripRepository(context)
            tripPhotos = repository.getTripPhotos(trip.id, null)
                .filter { it.stopId == null && it.activityId == null }
                .map { it.uri }
            dayPhotos = repository.getTripPhotos(trip.id, trip.currentDay)
                .filter { it.stopId == null && it.activityId == null }
                .map { it.uri }
            planningDocuments = repository.getPlanningDocuments(trip.id)
            planningNotes = trip.planningNotes.orEmpty()
        } else {
            tripPhotos = emptyList()
            dayPhotos = emptyList()
            planningDocuments = emptyList()
            planningNotes = ""
        }
    }

    fun createFutureTrip() {
        if (planningNotes.isBlank()) planningNotes = ""
        showCreateDialog = true
    }

    fun startTrip() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        viewModel.startPlannedTrip()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Trip Recorder", style = MaterialTheme.typography.headlineMedium)
            OutlinedButton(onClick = onOpenHistory) { Text("History") }
        }

        val trip = uiState.currentTrip

        if (trip == null) {
            Text("No current trip")
            Button(onClick = { createFutureTrip() }, modifier = Modifier.fillMaxWidth()) {
                Text("Create Future Trip")
            }
        } else {
            Text("Trip: ${trip.name}", style = MaterialTheme.typography.titleLarge)
            Text("Status: ${trip.status}")

            if (trip.status == TripStatus.PLANNING) {
                Text("Planning")
                Text("Planning notes")
                OutlinedTextField(
                    value = planningNotes,
                    onValueChange = { newValue ->
                        planningNotes = newValue
                        TripRepository(context).saveTrip(trip.copy(planningNotes = newValue))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4
                )

                Text("Planning documents", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = { documentPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Add Planning Documents") }

                planningDocuments.forEach { doc ->
                    Text("📎 ${doc.displayName ?: "Document"}")
                }

                Text("Planning photos", style = MaterialTheme.typography.titleMedium)
                PhotoEvidencePicker(
                    selectedPhotos = tripPhotos,
                    onPhotosChanged = { photos ->
                        tripPhotos = photos
                        val metadata = photos.map {
                            PhotoMetadataReader.read(context, it)
                        }
                        viewModel.saveEvidencePhotos(
                            tripId = trip.id,
                            dayNumber = null,
                            activityId = null,
                            photos = photos,
                            metadata = metadata
                        )
                    }
                )

                Text("Planning voice notes", style = MaterialTheme.typography.titleMedium)

                VoiceNoteRecorder(
                    tripId = trip.id
                )

                Button(onClick = { startTrip() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Start Trip")
                }
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onOpenTripSimulation,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Run Trip Simulation")
                }
            } else {
                Text("Day: ${trip.currentDay}")
                Text("Mode: ${trip.mode}")
                Text("GPS points: ${uiState.locationCount}")

                Text(
                    "Today distance: %.1f km".format(
                        uiState.currentDayDistanceMeters / 1000.0
                    )
                )

                Text(
                    "Trip distance: %.1f km".format(
                        uiState.totalDistanceMeters / 1000.0
                    )
                )

                uiState.latestLocation?.let {
                    Text(
                        "Location: %.6f, %.6f".format(
                            it.latitude,
                            it.longitude
                        )
                    )
                }

                Text("Trip Photos", style = MaterialTheme.typography.titleMedium)
                PhotoEvidencePicker(
                    selectedPhotos = tripPhotos,
                    onPhotosChanged = { photos ->
                        tripPhotos = photos
                        val metadata = photos.map {
                            PhotoMetadataReader.read(context, it)
                        }
                        viewModel.saveEvidencePhotos(
                            tripId = trip.id,
                            dayNumber = null,
                            activityId = null,
                            photos = photos,
                            metadata = metadata
                        )
                    }
                )

                if (trip.status == TripStatus.TRACKING || trip.status == TripStatus.OVERNIGHT) {
                    Text("Day ${trip.currentDay} Photos", style = MaterialTheme.typography.titleMedium)
                    PhotoEvidencePicker(
                        selectedPhotos = dayPhotos,
                        onPhotosChanged = { photos ->
                            dayPhotos = photos
                            val metadata = photos.map {
                                PhotoMetadataReader.read(context, it)
                            }
                            viewModel.saveEvidencePhotos(
                                tripId = trip.id,
                                dayNumber = trip.currentDay,
                                activityId = null,
                                photos = photos,
                                metadata = metadata
                            )
                        }
                    )
                }

                Button(
                    onClick = onOpenExpenses,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Expenses / Fuel")
                }

                Button(
                    onClick = onOpenDetectedStops,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (uiState.pendingDetectedStopCount > 0) "Detected Stops (${uiState.pendingDetectedStopCount})" else "Detected Stops")
                }

                if (uiState.activeActivity != null) {
                    val active = uiState.activeActivity!!
                    Text("Activity: ${active.name}")
                    Text("Activity GPS: ${if (active.trackGps) "ON" else "OFF"}")
                    Spacer(
                        modifier = Modifier.height(8.dp)
                    )

                    VoiceNoteRecorder(
                        tripId = trip.id,
                        dayNumber = trip.currentDay,
                        activityId = active.id
                    )
                    Button(onClick = { viewModel.endActivity() }, modifier = Modifier.fillMaxWidth()) { Text("End Activity") }
                } else if (trip.status == TripStatus.TRACKING) {
                    Button(onClick = { showActivityDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Start Activity") }
                }
                if (uiState.activeStop != null) {
                    val activeStop = uiState.activeStop!!

                    Text("Stop: ${activeStop.type}")

                    VoiceNoteRecorder(
                        tripId = trip.id,
                        dayNumber = trip.currentDay,
                        stopId = activeStop.id
                    )
                }
                if (trip.status == TripStatus.TRACKING && uiState.activeActivity == null) {
                    Button(onClick = { viewModel.endDay() }, modifier = Modifier.fillMaxWidth()) { Text("End Day") }
                }
                if (trip.status == TripStatus.OVERNIGHT) {
                    Button(onClick = { viewModel.resumeDay() }, modifier = Modifier.fillMaxWidth()) { Text("Resume Day") }
                }
                if (trip.status == TripStatus.TRACKING || trip.status == TripStatus.OVERNIGHT) {
                    Button(onClick = { viewModel.endTrip() }, modifier = Modifier.fillMaxWidth()) { Text("End Trip") }
                }
            }
        }

        if (trip?.status == TripStatus.COMPLETED) {
            Button(onClick = { createFutureTrip() }, modifier = Modifier.fillMaxWidth()) { Text("Create Future Trip") }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Future Trip") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Trip name") }, singleLine = true)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Planning notes (optional)") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.createPlanningTrip(name, planningNotes = notes)
                        showCreateDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showActivityDialog) {
        AlertDialog(
            onDismissRequest = {
                showActivityDialog = false
                activityName = ""
                activityTrackGps = false
            },
            title = { Text("Start Activity") },
            text = {
                Column {
                    OutlinedTextField(value = activityName, onValueChange = { activityName = it }, label = { Text("Activity name") }, singleLine = true)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Track GPS during activity")
                        OutlinedButton(onClick = { activityTrackGps = !activityTrackGps }) { Text(if (activityTrackGps) "ON" else "OFF") }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = activityName.isNotBlank(),
                    onClick = {
                        viewModel.startActivity(activityName, activityTrackGps)
                        showActivityDialog = false
                        activityName = ""
                        activityTrackGps = false
                    }
                ) { Text("Start") }
            },
            dismissButton = { TextButton(onClick = { showActivityDialog = false }) { Text("Cancel") } }
        )
    }
}

