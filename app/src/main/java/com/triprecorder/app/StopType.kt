package com.triprecorder.app

enum class StopType {
    FUEL,
    TEA,
    TOILET,
    TOLL,
    TRAFFIC,
    OTHER
}

data class StopRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int,
    val type: StopType,
    val startTime: Long,
    val endTime: Long? = null,
    val latitude: Double?,
    val longitude: Double?,
    val notes: String? = null
)