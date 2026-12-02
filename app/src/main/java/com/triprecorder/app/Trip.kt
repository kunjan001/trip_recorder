package com.triprecorder.app

data class Trip(
    val id: String,
    val name: String,
    val status: TripStatus,
    val currentDay: Int,
    val mode: TripMode = TripMode.DRIVING,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val planningNotes: String? = null
)
