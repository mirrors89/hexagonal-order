package com.example.support.exception

enum class ErrorCode(
    val code: String,
    val message: String,
) {
    ORDER_NOT_FOUND("ORDER_001", "Order not found"),
    INVALID_ORDER_STATUS("ORDER_002", "Invalid order status transition"),
    INSUFFICIENT_STOCK("ORDER_003", "Insufficient stock"),
    PAYMENT_FAILED("ORDER_004", "Payment processing failed"),
    INVALID_ORDER_ITEMS("ORDER_005", "Order must have at least one item"),
    INVALID_MONEY_AMOUNT("COMMON_001", "Money amount cannot be negative"),
}
