package com.example.order.application.domain

import java.util.UUID

data class OrderItem(
    val id: UUID = UUID.randomUUID(),
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: Money,
) {
    init {
        require(quantity > 0) { "Quantity must be positive" }
    }

    val totalPrice: Money get() = unitPrice * quantity
}
