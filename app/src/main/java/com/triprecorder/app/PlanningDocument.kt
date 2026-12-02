package com.triprecorder.app

data class PlanningDocument(
    val id: String,
    val tripId: String,
    val uri: String,
    val displayName: String?,
    val mimeType: String?,
    val timestamp: Long
)
