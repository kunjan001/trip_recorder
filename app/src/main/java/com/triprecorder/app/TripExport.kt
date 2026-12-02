package com.triprecorder.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TripExport {

    data class ExportedFile(
        val uri: android.net.Uri,
        val displayName: String,
        val mimeType: String
    )

    fun buildText(reconstruction: ReconstructedTrip): String = buildString {
        val trip = reconstruction.trip
        val expense = reconstruction.expenseSummary

        appendLine("TRIP REPORT")
        appendLine("==============================")
        appendLine("Trip: ${trip.name}")
        appendLine("Status: ${trip.status}")
        trip.startDate?.let { appendLine("Start: ${formatDate(it)}") }
        trip.endDate?.let { appendLine("End: ${formatDate(it)}") }
        appendLine("Days: ${reconstruction.days.size}")
        appendLine("Total distance: ${formatDistance(reconstruction.totalDistanceMeters)}")
        appendLine()

        appendLine("EXPENSE SUMMARY")
        ExpenseType.values().forEach { type ->
            appendLine("${type.name}: ${formatMoney(expense.byType[type] ?: 0.0)}")
        }
        appendLine("Total: ${formatMoney(expense.total)}")
        appendLine("Fuel litres: %.2f".format(expense.fuelLitres))
        expense.averageFuelPrice?.let { appendLine("Average fuel price: ${formatMoney(it)}/L") }
        expense.costPerKm?.let { appendLine("Recorded expense/km: ${formatMoney(it)}") }
        appendLine()

        appendLine("ACTUAL TRIP RECONSTRUCTION")
        appendLine("==============================")
        reconstruction.days.forEach { day ->
            appendLine("DAY ${day.day.dayNumber}")
            appendLine("Start: ${formatDate(day.day.startTime)}")
            appendLine("End: ${day.day.endTime?.let(::formatDate) ?: "still open"}")
            appendLine("Distance: ${formatDistance(day.distanceMeters)}")
            appendLine("Elapsed: ${formatDuration(day.durationSummary.dayDurationMillis)}")
            appendLine("Estimated driving: ${formatDuration(day.durationSummary.estimatedDrivingDurationMillis)}")
            appendLine("Activity time: ${formatDuration(day.durationSummary.activityDurationMillis)}")
            appendLine("Stop time: ${formatDuration(day.durationSummary.stopDurationMillis)}")
            appendLine("Photos: ${day.photos.size}")
            appendLine("Expense receipt photos: ${day.expenses.sumOf { it.photoUris.size }}")
            appendLine("Voice notes: ${day.voiceNotes.size}")

            day.events.forEach { event ->
                appendLine("  ${formatTime(event.time)}  ${event.title}${event.detail?.let { " — $it" } ?: ""}")
            }

            appendLine()
        }

        if (reconstruction.tripPhotos.isNotEmpty()) {
            appendLine("TRIP-LEVEL PHOTOS: ${reconstruction.tripPhotos.size}")
        }
        if (reconstruction.tripVoiceNotes.isNotEmpty()) {
            appendLine("TRIP-LEVEL VOICE NOTES: ${reconstruction.tripVoiceNotes.size}")
        }

        trip.planningNotes?.takeIf { it.isNotBlank() }?.let {
            appendLine()
            appendLine("PLANNING NOTES")
            appendLine(it)
        }
    }

    fun exportText(
        context: Context,
        displayName: String,
        text: String
    ): ExportedFile = writeToDownloads(
        context = context,
        displayName = displayName,
        mimeType = "text/plain",
        bytes = text.toByteArray(Charsets.UTF_8)
    )

    fun aiPromptFileName(tripName: String): String =
        fileName(tripName, "ai_report_prompt.txt")

    fun exportJson(
        context: Context,
        reconstruction: ReconstructedTrip
    ): ExportedFile {
        val json = JSONObject()
        val trip = reconstruction.trip

        json.put("trip", JSONObject().apply {
            put("id", trip.id)
            put("name", trip.name)
            put("status", trip.status.name)
            put("currentDay", trip.currentDay)
            put("startDate", trip.startDate)
            put("endDate", trip.endDate)
            put("planningNotes", trip.planningNotes)
        })
        json.put("totalDistanceMeters", reconstruction.totalDistanceMeters)

        json.put("expenseSummary", JSONObject().apply {
            put("total", reconstruction.expenseSummary.total)
            put("fuelLitres", reconstruction.expenseSummary.fuelLitres)
            put("fuelAmount", reconstruction.expenseSummary.fuelAmount)
            put("averageFuelPrice", reconstruction.expenseSummary.averageFuelPrice)
            put("costPerKm", reconstruction.expenseSummary.costPerKm)
            put("byType", JSONObject().apply {
                reconstruction.expenseSummary.byType.forEach { (type, amount) ->
                    put(type.name, amount)
                }
            })
        })

        val days = JSONArray()
        reconstruction.days.forEach { day ->
            days.put(JSONObject().apply {
                put("dayNumber", day.day.dayNumber)
                put("startTime", day.day.startTime)
                put("endTime", day.day.endTime)
                put("distanceMeters", day.distanceMeters)
                put("elapsedMillis", day.durationSummary.dayDurationMillis)
                put("estimatedDrivingMillis", day.durationSummary.estimatedDrivingDurationMillis)
                put("activityMillis", day.durationSummary.activityDurationMillis)
                put("stopMillis", day.durationSummary.stopDurationMillis)
                put("photos", photosJson(day.photos))
                put("voiceNotes", voiceNotesJson(day.voiceNotes))
                put("activities", JSONArray().apply {
                    day.activities.forEach { activity ->
                        put(JSONObject().apply {
                            put("id", activity.id)
                            put("name", activity.name)
                            put("startTime", activity.startTime)
                            put("endTime", activity.endTime)
                            put("notes", activity.notes)
                            put("trackGps", activity.trackGps)
                        })
                    }
                })
                put("stops", JSONArray().apply {
                    day.stops.forEach { stop ->
                        put(JSONObject().apply {
                            put("id", stop.id)
                            put("type", stop.type.name)
                            put("startTime", stop.startTime)
                            put("endTime", stop.endTime)
                            put("latitude", stop.latitude)
                            put("longitude", stop.longitude)
                            put("placeName", reverseGeocodePlaceName(context, stop.latitude, stop.longitude))
                            put("notes", stop.notes)
                        })
                    }
                })
                put("expenses", JSONArray().apply {
                    day.expenses.forEach { expense ->
                        put(JSONObject().apply {
                            put("id", expense.id)
                            put("type", expense.type.name)
                            put("amount", expense.amount)
                            put("quantity", expense.quantity)
                            put("unitPrice", expense.unitPrice)
                            put("paymentMethod", expense.paymentMethod?.name)
                            put("timestamp", expense.timestamp)
                            put("notes", expense.notes)
                            put("photoUris", JSONArray(expense.photoUris))
                        })
                    }
                })
            })
        }
        json.put("days", days)
        json.put("tripPhotos", photosJson(reconstruction.tripPhotos))
        json.put("tripVoiceNotes", voiceNotesJson(reconstruction.tripVoiceNotes))

        // Raw GPS points are included because JSON is the archival/raw-data export.
        val repository = TripRepository(context)
        val locations = JSONArray()
        repository.getLocationPoints(trip.id).forEach { point ->
            locations.put(JSONObject().apply {
                put("timestamp", point.timestamp)
                put("latitude", point.latitude)
                put("longitude", point.longitude)
            })
        }
        json.put("locationPoints", locations)

        val displayName = fileName(trip.name, "json")
        return writeToDownloads(
            context = context,
            displayName = displayName,
            mimeType = "application/json",
            bytes = json.toString(2).toByteArray(Charsets.UTF_8)
        )
    }

    fun exportPdf(
        context: Context,
        reconstruction: ReconstructedTrip
    ): ExportedFile {
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }

        val lines = buildPdfLines(reconstruction)
        val pageWidth = 595
        val pageHeight = 842
        val left = 40f
        val top = 45f
        val lineHeight = 18f
        val maxLines = 42

        var pageNumber = 1
        var index = 0

        while (index < lines.size) {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            var y = top
            var lineCount = 0

            while (index < lines.size && lineCount < maxLines) {
                val line = lines[index]
                val currentPaint = if (line.startsWith("## ")) boldPaint else paint
                val text = line.removePrefix("## ")
                page.canvas.drawText(text, left, y, currentPaint)
                y += lineHeight
                lineCount++
                index++
            }

            document.finishPage(page)
            pageNumber++
        }

        val output = java.io.ByteArrayOutputStream()
        document.writeTo(output)
        document.close()

        val displayName = fileName(reconstruction.trip.name, "pdf")
        return writeToDownloads(
            context = context,
            displayName = displayName,
            mimeType = "application/pdf",
            bytes = output.toByteArray()
        )
    }

    fun share(
        context: Context,
        exportedFile: ExportedFile
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = exportedFile.mimeType
            putExtra(Intent.EXTRA_STREAM, exportedFile.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share ${exportedFile.displayName}")
        )
    }

    private fun photosJson(photos: List<TripPhotoRecord>): JSONArray = JSONArray().apply {
        photos.forEach { photo ->
            put(JSONObject().apply {
                put("id", photo.id)
                put("uri", photo.uri)
                put("dayNumber", photo.dayNumber)
                put("stopId", photo.stopId)
                put("activityId", photo.activityId)
                put("timestamp", photo.timestamp)
                put("photoTimestamp", photo.photoTimestamp)
                put("latitude", photo.latitude)
                put("longitude", photo.longitude)
            })
        }
    }

    private fun voiceNotesJson(notes: List<VoiceNoteRecord>): JSONArray = JSONArray().apply {
        notes.forEach { note ->
            put(JSONObject().apply {
                put("id", note.id)
                put("dayNumber", note.dayNumber)
                put("activityId", note.activityId)
                put("stopId", note.stopId)
                put("expenseId", note.expenseId)
                put("filePath", note.filePath)
                put("timestamp", note.timestamp)
                put("durationMillis", note.durationMillis)
            })
        }
    }

    private fun buildPdfLines(reconstruction: ReconstructedTrip): List<String> {
        val lines = mutableListOf<String>()
        val trip = reconstruction.trip
        val expense = reconstruction.expenseSummary

        lines += "## TRIP REPORT"
        lines += "Trip: ${trip.name}"
        lines += "Status: ${trip.status}"
        trip.startDate?.let { lines += "Start: ${formatDate(it)}" }
        trip.endDate?.let { lines += "End: ${formatDate(it)}" }
        lines += "Days: ${reconstruction.days.size}"
        lines += "Distance: ${formatDistance(reconstruction.totalDistanceMeters)}"
        lines += ""
        lines += "## EXPENSE SUMMARY"
        ExpenseType.values().forEach { type ->
            lines += "${type.name}: ${formatMoney(expense.byType[type] ?: 0.0)}"
        }
        lines += "Total: ${formatMoney(expense.total)}"
        lines += "Fuel: %.2f L / ${formatMoney(expense.fuelAmount)}".format(expense.fuelLitres)
        expense.averageFuelPrice?.let { lines += "Average fuel price: ${formatMoney(it)}/L" }
        expense.costPerKm?.let { lines += "Recorded expense/km: ${formatMoney(it)}" }
        lines += ""
        lines += "## ACTUAL TRIP RECONSTRUCTION"

        reconstruction.days.forEach { day ->
            lines += "## DAY ${day.day.dayNumber}"
            lines += "Start: ${formatDate(day.day.startTime)}"
            lines += "End: ${day.day.endTime?.let(::formatDate) ?: "still open"}"
            lines += "Distance: ${formatDistance(day.distanceMeters)}"
            lines += "Elapsed: ${formatDuration(day.durationSummary.dayDurationMillis)}"
            lines += "Estimated driving: ${formatDuration(day.durationSummary.estimatedDrivingDurationMillis)}"
            lines += "Activities: ${day.activities.size}, Stops: ${day.stops.size}, Photos: ${day.photos.size}, Receipt photos: ${day.expenses.sumOf { it.photoUris.size }}, Voice notes: ${day.voiceNotes.size}"
            day.events.forEach { event ->
                lines += "${formatTime(event.time)}  ${event.title}${event.detail?.let { " — $it" } ?: ""}"
            }
            lines += ""
        }

        return lines
    }

    private fun writeToDownloads(
        context: Context,
        displayName: String,
        mimeType: String,
        bytes: ByteArray
    ): ExportedFile {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/TripRecorder"
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val uri = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            values
        ) ?: error("Unable to create export file")

        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Unable to open export stream")

            resolver.update(
                uri,
                ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                },
                null,
                null
            )

            return ExportedFile(uri, displayName, mimeType)
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun fileName(tripName: String, extension: String): String {
        val safeName = tripName
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .ifBlank { "trip" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${safeName}_${stamp}.$extension"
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
    private fun reverseGeocodePlaceName(
        context: Context,
        latitude: Double?,
        longitude: Double?
    ): String? {
        if (latitude == null || longitude == null) return null
        return try {
            if (!Geocoder.isPresent()) return null
            @Suppress("DEPRECATION")
            val addresses = Geocoder(context, Locale.getDefault())
                .getFromLocation(latitude, longitude, 1)
            addresses?.firstOrNull()?.let { address ->
                address.getAddressLine(0)
                    ?: address.locality
                    ?: address.subAdminArea
                    ?: address.adminArea
            }
        } catch (_: Exception) {
            null
        }
    }

}
