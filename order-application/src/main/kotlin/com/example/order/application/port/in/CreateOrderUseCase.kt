package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.math.BigDecimal
import java.util.UUID

interface CreateOrderUseCase {
    fun createOrder(command: CreateOrderCommand): Order
}

data class CreateOrderCommand(
    val customerId: UUID,
    val items: List<OrderItemCommand>,
)

data class OrderItemCommand(
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
)
