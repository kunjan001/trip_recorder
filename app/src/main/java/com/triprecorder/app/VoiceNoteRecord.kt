package com.triprecorder.app

data class VoiceNoteRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int? = null,
    val activityId: String? = null,
    val stopId: String? = null,
    val expenseId: String? = null,
    val filePath: String,
    val timestamp: Long,
    val durationMillis: Long
)
