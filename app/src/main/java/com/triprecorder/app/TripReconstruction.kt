package com.triprecorder.app

import android.content.Context


enum class ReconstructionEventType {
    ACTIVITY,
    STOP,
    EXPENSE,
    VOICE_NOTE
}

data class ReconstructedEvent(
    val time: Long,
    val type: ReconstructionEventType,
    val title: String,
    val detail: String? = null
)

data class ReconstructedDay(
    val day: TripDayRecord,
    val distanceMeters: Double,
    val durationSummary: DurationSummary,
    val activities: List<ActivityRecord>,
    val stops: List<StopRecord>,
    val expenses: List<ExpenseRecord>,
    val photos: List<TripPhotoRecord>,
    val voiceNotes: List<VoiceNoteRecord>,
    val events: List<ReconstructedEvent>
)

data class ExpenseSummary(
    val total: Double,
    val byType: Map<ExpenseType, Double>,
    val fuelLitres: Double,
    val fuelAmount: Double,
    val averageFuelPrice: Double?,
    val costPerKm: Double?
)

data class ReconstructedTrip(
    val trip: Trip,
    val days: List<ReconstructedDay>,
    val tripPhotos: List<TripPhotoRecord>,
    val tripVoiceNotes: List<VoiceNoteRecord>,
    val totalDistanceMeters: Double,
    val expenseSummary: ExpenseSummary
)

object TripReconstructionBuilder {

    fun build(
        context: Context,
        tripId: String
    ): ReconstructedTrip? {
        val repository = TripRepository(context)
        val voiceRepository = VoiceNoteRepository(context)
        val trip = repository.getTrip(tripId) ?: return null

        val days = repository.getTripDays(tripId)
        val activities = repository.getActivities(tripId)
        val stops = repository.getStops(tripId)
        val expenses = repository.getExpenses(tripId)
        val allPhotos = repository.getAllTripPhotos(tripId)
        val allVoiceNotes = voiceRepository.getForTrip(tripId)

        val reconstructedDays = days.map { day ->
            val dayActivities = activities.filter { it.dayNumber == day.dayNumber }
            val dayStops = stops.filter { it.dayNumber == day.dayNumber }
            val dayExpenses = expenses.filter { it.dayNumber == day.dayNumber }
            val dayPhotos = allPhotos.filter { it.dayNumber == day.dayNumber }
            // Include every note recorded on this day, including notes attached to
            // an activity, stop, or expense. Filtering to unattached notes hid evidence.
            val dayVoiceNotes = allVoiceNotes.filter { it.dayNumber == day.dayNumber }

            val durationSummary = TripDurationCalculator.calculateDaySummary(
                day = day,
                activities = dayActivities,
                stops = dayStops
            )

            val events = mutableListOf<ReconstructedEvent>()

            dayActivities.forEach { activity ->
                events += ReconstructedEvent(
                    time = activity.startTime,
                    type = ReconstructionEventType.ACTIVITY,
                    title = activity.name,
                    detail = buildString {
                        append(formatDuration(activity.endTime?.minus(activity.startTime) ?: 0L))
                        append(" • GPS ")
                        append(if (activity.trackGps) "ON" else "OFF")
                        activity.notes?.takeIf { it.isNotBlank() }?.let {
                            append(" • ")
                            append(it)
                        }
                    }
                )
            }

            dayStops.forEach { stop ->
                events += ReconstructedEvent(
                    time = stop.startTime,
                    type = ReconstructionEventType.STOP,
                    title = stop.type.name.replace('_', ' '),
                    detail = buildString {
                        append(formatDuration(stop.endTime?.minus(stop.startTime) ?: 0L))
                        stop.notes?.takeIf { it.isNotBlank() }?.let {
                            append(" • ")
                            append(it)
                        }
                    }
                )
            }

            dayExpenses.forEach { expense ->
                events += ReconstructedEvent(
                    time = expense.timestamp,
                    type = ReconstructionEventType.EXPENSE,
                    title = expense.type.name,
                    detail = buildString {
                        append(expense.amount?.let { "₹%.2f".format(it) } ?: "Amount not recorded")
                        expense.notes?.takeIf { it.isNotBlank() }?.let {
                            append(" • ")
                            append(it)
                        }
                    }
                )
            }

            dayVoiceNotes.forEach { note ->
                events += ReconstructedEvent(
                    time = note.timestamp,
                    type = ReconstructionEventType.VOICE_NOTE,
                    title = "Voice note",
                    detail = formatDuration(note.durationMillis)
                )
            }

            ReconstructedDay(
                day = day,
                distanceMeters = repository.getDistanceMeters(tripId, day.dayNumber),
                durationSummary = durationSummary,
                activities = dayActivities,
                stops = dayStops,
                expenses = dayExpenses,
                photos = dayPhotos,
                voiceNotes = dayVoiceNotes,
                events = events.sortedBy { it.time }
            )
        }

        return ReconstructedTrip(
            trip = trip,
            days = reconstructedDays,
            tripPhotos = allPhotos.filter { it.dayNumber == null },
            // Trip-level notes may also be attached to an activity, stop, or expense.
            // Keep them in the trip-level collection so they remain visible in reports.
            tripVoiceNotes = allVoiceNotes.filter { it.dayNumber == null },
            totalDistanceMeters = repository.getDistanceMeters(tripId),
            expenseSummary = buildExpenseSummary(expenses, repository.getDistanceMeters(tripId))
        )
    }

    private fun buildExpenseSummary(
        expenses: List<ExpenseRecord>,
        distanceMeters: Double
    ): ExpenseSummary {
        val byType = ExpenseType.values().associateWith { type ->
            expenses
                .filter { it.type == type }
                .mapNotNull { it.amount }
                .sum()
        }

        val fuel = expenses.filter { it.type == ExpenseType.FUEL }
        val fuelLitres = fuel.mapNotNull { it.quantity }.sum()
        val fuelAmount = fuel.mapNotNull { it.amount }.sum()

        return ExpenseSummary(
            total = expenses.mapNotNull { it.amount }.sum(),
            byType = byType,
            fuelLitres = fuelLitres,
            fuelAmount = fuelAmount,
            averageFuelPrice = if (fuelLitres > 0.0) fuelAmount / fuelLitres else null,
            costPerKm = if (distanceMeters > 0.0) {
                expenses.mapNotNull { it.amount }.sum() / (distanceMeters / 1000.0)
            } else {
                null
            }
        )
    }

    private fun formatDuration(millis: Long): String {
        if (millis <= 0L) return "0m"
        val totalMinutes = millis / 60_000L
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }
}
