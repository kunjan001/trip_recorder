package com.triprecorder.app

import org.json.JSONArray
import org.json.JSONObject

data class EvidenceReference(
    val reference: String,
    val kind: String,
    val recordId: String,
    val fileName: String,
    val timestamp: Long?,
    val dayNumber: Int?,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val relatedActivityId: String? = null,
    val relatedStopId: String? = null,
    val relatedExpenseId: String? = null
)

object EvidenceTraceability {

    fun build(
        photos: List<TripPhotoRecord>,
        voiceNotes: List<VoiceNoteRecord>,
        planningDocuments: List<PlanningDocument>,
        fileNameForPhoto: (Int, TripPhotoRecord) -> String,
        fileNameForVoice: (Int, VoiceNoteRecord) -> String,
        fileNameForPlanning: (Int, PlanningDocument) -> String
    ): List<EvidenceReference> {
        val result = mutableListOf<EvidenceReference>()

        photos.forEachIndexed { index, photo ->
            result += EvidenceReference(
                reference = "PHOTO-${"%03d".format(index + 1)}",
                kind = "photo",
                recordId = photo.id,
                fileName = fileNameForPhoto(index + 1, photo),
                timestamp = photo.photoTimestamp ?: photo.timestamp,
                dayNumber = photo.dayNumber,
                latitude = photo.latitude,
                longitude = photo.longitude,
                relatedActivityId = photo.activityId,
                relatedStopId = photo.stopId,
                relatedExpenseId = photo.expenseId
            )
        }

        voiceNotes.forEachIndexed { index, note ->
            result += EvidenceReference(
                reference = "VOICE-${"%03d".format(index + 1)}",
                kind = "voice_note",
                recordId = note.id,
                fileName = fileNameForVoice(index + 1, note),
                timestamp = note.timestamp,
                dayNumber = note.dayNumber,
                relatedActivityId = note.activityId,
                relatedStopId = note.stopId,
                relatedExpenseId = note.expenseId
            )
        }

        planningDocuments.forEachIndexed { index, document ->
            result += EvidenceReference(
                reference = "PLAN-${"%03d".format(index + 1)}",
                kind = "planning_document",
                recordId = document.id,
                fileName = fileNameForPlanning(index + 1, document),
                timestamp = document.timestamp,
                dayNumber = null
            )
        }

        return result
    }

    fun toJson(
        trip: Trip,
        references: List<EvidenceReference>
    ): String {
        val root = JSONObject().apply {
            put("format", "TripRecorder evidence manifest")
            put("tripId", trip.id)
            put("tripName", trip.name)
            put("instruction", "Use reference IDs in this manifest when citing evidence in the AI report.")
            put("evidence", JSONArray().apply {
                references.forEach { ref ->
                    put(JSONObject().apply {
                        put("reference", ref.reference)
                        put("kind", ref.kind)
                        put("recordId", ref.recordId)
                        put("fileName", ref.fileName)
                        put("timestamp", ref.timestamp)
                        put("dayNumber", ref.dayNumber)
                        put("latitude", ref.latitude)
                        put("longitude", ref.longitude)
                        put("relatedActivityId", ref.relatedActivityId)
                        put("relatedStopId", ref.relatedStopId)
                        put("relatedExpenseId", ref.relatedExpenseId)
                    })
                }
            })
        }
        return root.toString(2)
    }
}
