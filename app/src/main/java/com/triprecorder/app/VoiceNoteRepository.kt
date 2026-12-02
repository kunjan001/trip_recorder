package com.triprecorder.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class VoiceNoteRepository(context: Context) {

    private val appContext = context.applicationContext

    private val metadataFile =
        File(appContext.filesDir, "voice_notes.json")

    private fun readAll(): MutableList<VoiceNoteRecord> {
        if (!metadataFile.exists()) {
            return mutableListOf()
        }

        return try {
            val json = JSONArray(metadataFile.readText())
            val result = mutableListOf<VoiceNoteRecord>()

            for (i in 0 until json.length()) {
                val item = json.getJSONObject(i)

                result += VoiceNoteRecord(
                    id = item.getString("id"),
                    tripId = item.getString("tripId"),
                    dayNumber = item.optIntOrNull("dayNumber"),
                    activityId = item.optStringOrNull("activityId"),
                    stopId = item.optStringOrNull("stopId"),
                    expenseId = item.optStringOrNull("expenseId"),
                    filePath = item.getString("filePath"),
                    timestamp = item.getLong("timestamp"),
                    durationMillis = item.getLong("durationMillis")
                )
            }

            result
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun writeAll(notes: List<VoiceNoteRecord>) {
        val json = JSONArray()

        notes.forEach { note ->
            json.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("tripId", note.tripId)

                    if (note.dayNumber != null) {
                        put("dayNumber", note.dayNumber)
                    }

                    if (note.activityId != null) {
                        put("activityId", note.activityId)
                    }

                    if (note.stopId != null) {
                        put("stopId", note.stopId)
                    }

                    if (note.expenseId != null) {
                        put("expenseId", note.expenseId)
                    }

                    put("filePath", note.filePath)
                    put("timestamp", note.timestamp)
                    put("durationMillis", note.durationMillis)
                }
            )
        }

        metadataFile.writeText(json.toString())
    }

    fun save(note: VoiceNoteRecord) {
        val notes = readAll()
        notes.removeAll { it.id == note.id }
        notes += note
        writeAll(notes)
    }

    fun getForTrip(tripId: String): List<VoiceNoteRecord> =
        readAll()
            .filter { it.tripId == tripId }
            .sortedBy { it.timestamp }

    fun getForDay(
        tripId: String,
        dayNumber: Int
    ): List<VoiceNoteRecord> =
        readAll()
            .filter {
                it.tripId == tripId &&
                        it.dayNumber == dayNumber
            }
            .sortedBy { it.timestamp }

    fun getForTripUnattached(tripId: String): List<VoiceNoteRecord> =
        readAll()
            .filter {
                it.tripId == tripId &&
                        it.dayNumber == null &&
                        it.activityId == null &&
                        it.stopId == null
            }
            .sortedBy { it.timestamp }

    fun getForDayUnattached(
        tripId: String,
        dayNumber: Int
    ): List<VoiceNoteRecord> =
        readAll()
            .filter {
                it.tripId == tripId &&
                        it.dayNumber == dayNumber &&
                        it.activityId == null &&
                        it.stopId == null
            }
            .sortedBy { it.timestamp }

    fun getForActivity(
        activityId: String
    ): List<VoiceNoteRecord> =
        readAll()
            .filter { it.activityId == activityId }
            .sortedBy { it.timestamp }

    fun getForStop(
        stopId: String
    ): List<VoiceNoteRecord> =
        readAll()
            .filter { it.stopId == stopId }
            .sortedBy { it.timestamp }

    fun getForExpense(
        expenseId: String
    ): List<VoiceNoteRecord> =
        readAll()
            .filter { it.expenseId == expenseId }
            .sortedBy { it.timestamp }

    fun delete(note: VoiceNoteRecord) {
        try {
            File(note.filePath).delete()
        } catch (_: Exception) {
        }

        val notes = readAll()
        notes.removeAll { it.id == note.id }
        writeAll(notes)
    }
}

private fun JSONObject.optIntOrNull(
    key: String
): Int? {
    return if (has(key) && !isNull(key)) {
        getInt(key)
    } else {
        null
    }
}

private fun JSONObject.optStringOrNull(
    key: String
): String? {
    return if (has(key) && !isNull(key)) {
        getString(key)
    } else {
        null
    }
}