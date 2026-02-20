package com.example.order.application.domain

enum class OrderStatus {
    PENDING,
    CONFIRMED,
    CANCELLED;

    fun canApprove(): Boolean = this == PENDING
    fun canCancel(): Boolean = this == PENDING
}
