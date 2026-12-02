package com.triprecorder.app

data class TripDayRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int,
    val startTime: Long,
    val endTime: Long? = null
)