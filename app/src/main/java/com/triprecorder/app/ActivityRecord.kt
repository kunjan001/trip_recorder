package com.triprecorder.app

data class ActivityRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int,
    val name: String,
    val startTime: Long,
    val endTime: Long? = null,
    val notes: String? = null,
    val trackGps: Boolean = false
)