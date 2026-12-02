package com.triprecorder.app

data class StopPhotoRecord(
    val id: String,
    val stopId: String,
    val uri: String,
    val timestamp: Long
)