package com.triprecorder.app

enum class DetectedStopStatus {
    PENDING,
    CLASSIFIED,
    IGNORED
}

data class DetectedStopRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int,
    val startTime: Long,
    val endTime: Long? = null,
    val latitude: Double,
    val longitude: Double,
    val status: DetectedStopStatus = DetectedStopStatus.PENDING,
    val stopId: String? = null
)