package com.example.qrreader

data class TransactionRecord(
    val id: Long,
    val amount: Double,
    val formattedAmount: String,
    val sourceApp: String,
    val timeText: String,
    val dateText: String,
    val referenceNo: String
)
