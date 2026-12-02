package com.triprecorder.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    private var screen by mutableStateOf(AppScreen.HOME)
    private var selectedTripId by mutableStateOf<String?>(null)

    private enum class AppScreen {
        HOME,
        RECORDER,
        HISTORY,
        JOURNAL,
        REPORT,
        EXPENSES,
        DETECTED_STOPS,
        TRIP_SIMULATION
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        screen = try {
            AppScreen.valueOf(
                savedInstanceState?.getString("screen") ?: AppScreen.HOME.name
            )
        } catch (_: Exception) {
            AppScreen.HOME
        }

        selectedTripId = savedInstanceState?.getString("selected_trip_id")

        // Detected stops can still be opened from the recorder service intent.
        if (intent.getBooleanExtra("open_detected_stops", false)) {
            screen = AppScreen.DETECTED_STOPS
            selectedTripId = TripStateStorage(applicationContext).getCurrentTripId()
        }

        render()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)

        if (intent?.getBooleanExtra("open_detected_stops", false) == true) {
            screen = AppScreen.DETECTED_STOPS
            selectedTripId = TripStateStorage(applicationContext).getCurrentTripId()
            render()
        } else if (intent?.getBooleanExtra("open_expenses", false) == true) {
            val tripId = TripStateStorage(applicationContext).getCurrentTripId()
            if (tripId != null) openExpenses(tripId)
        }
    }

    private fun goHome() {
        screen = AppScreen.HOME
        selectedTripId = null
        render()
    }

    private fun openRecorder() {
        screen = AppScreen.RECORDER
        selectedTripId = null
        render()
    }

    private fun openSimulation() {
        screen = AppScreen.TRIP_SIMULATION
        selectedTripId = null
        render()
    }

    private fun goHistory() {
        screen = AppScreen.HISTORY
        selectedTripId = null
        render()
    }

    private fun openJournal(tripId: String) {
        selectedTripId = tripId
        screen = AppScreen.JOURNAL
        render()
    }

    private fun openReport(tripId: String) {
        selectedTripId = tripId
        screen = AppScreen.REPORT
        render()
    }

    private fun openExpenses(tripId: String) {
        selectedTripId = tripId
        screen = AppScreen.EXPENSES
        render()
    }

    private fun render() {
        setContent {
            MaterialTheme {
                when (screen) {
                    AppScreen.HOME -> {
                        HomeScreen(
                            context = applicationContext,
                            onOpenCurrentTrip = { openRecorder() },
                            onOpenHistory = { goHistory() },
                            onOpenSimulation = { openSimulation() }
                        )
                    }

                    AppScreen.RECORDER -> {
                        TripRecorderScreen(
                            onOpenHistory = { goHistory() },
                            onOpenExpenses = {
                                val tripId = TripStateStorage(applicationContext).getCurrentTripId()
                                if (tripId != null) openExpenses(tripId)
                            },
                            onOpenTripSimulation = { openSimulation() },
                            onOpenDetectedStops = {
                                selectedTripId = TripStateStorage(applicationContext).getCurrentTripId()
                                if (selectedTripId != null) {
                                    screen = AppScreen.DETECTED_STOPS
                                    render()
                                }
                            }
                        )
                    }

                    AppScreen.HISTORY -> {
                        TripHistoryScreen(
                            onBack = { goHome() },
                            onSelectTrip = { tripId ->
                                // Selecting a trip means OPEN THE TRIP RECORDER.
                                TripStateStorage(applicationContext)
                                    .saveCurrentTripId(tripId)
                                openRecorder()
                            },
                            onOpenJournal = { tripId ->
                                openJournal(tripId)
                            },
                            onOpenReport = { tripId ->
                                openReport(tripId)
                            },
                            onCreateTrip = {
                                TripStateStorage(applicationContext)
                                    .clearCurrentTripId()
                                goHome()
                            }
                        )
                    }

                    AppScreen.JOURNAL -> {
                        val tripId = selectedTripId
                        if (tripId == null) {
                            goHistory()
                        } else {
                            TripJournalScreen(
                                tripId = tripId,
                                onBack = { goHistory() }
                            )
                        }
                    }

                    AppScreen.REPORT -> {
                        val tripId = selectedTripId
                        if (tripId == null) {
                            goHistory()
                        } else {
                            TripReportScreen(
                                tripId = tripId,
                                onBack = { goHistory() }
                            )
                        }
                    }

                    AppScreen.EXPENSES -> {
                        val tripId = selectedTripId
                        if (tripId == null) {
                            goHome()
                        } else {
                            ExpenseScreen(
                                tripId = tripId,
                                onBack = { goHome() }
                            )
                        }
                    }

                    AppScreen.DETECTED_STOPS -> {
                        val tripId = selectedTripId
                        if (tripId == null) {
                            goHome()
                        } else {
                            DetectedStopsScreen(
                                tripId = tripId,
                                onBack = { goHome() }
                            )
                        }
                    }

                    AppScreen.TRIP_SIMULATION -> {
                        TripSimulationScreen(
                            context = applicationContext,
                            storage = TripStateStorage(applicationContext),
                            onClose = { goHome() },
                            onSimulationCreated = { openRecorder() }
                        )
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen.name)
        outState.putString("selected_trip_id", selectedTripId)
        super.onSaveInstanceState(outState)
    }
}
