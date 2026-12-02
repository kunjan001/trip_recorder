package com.triprecorder.app

data class ExpenseRecord(
    val id: String,
    val tripId: String,
    val dayNumber: Int,
    val stopId: String? = null,
    val type: ExpenseType,
    val amount: Double? = null,
    val quantity: Double? = null,
    val unitPrice: Double? = null,
    val paymentMethod: PaymentMethod? = null,
    val notes: String? = null,
    val timestamp: Long,
    val photoUris: List<String> = emptyList()
)
