package com.triprecorder.app

enum class EventType {
    STOP,
    ACTIVITY,
    FUEL,
    NOTE
}

data class TripEvent(
    val id: String,
    val tripId: String,
    val dayNumber: Int,
    val type: EventType,
    val title: String,
    val startTime: Long,
    val endTime: Long?,
    val latitude: Double?,
    val longitude: Double?,
    val notes: String?
)