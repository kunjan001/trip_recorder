package com.triprecorder.app

data class TripPhotoRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int? = null,
    val stopId: String? = null,
    val activityId: String? = null,
    val uri: String,
    val timestamp: Long,
    val photoTimestamp: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    // Set only for in-memory evidence records synthesized from an expense receipt/photo.
    val expenseId: String? = null
)