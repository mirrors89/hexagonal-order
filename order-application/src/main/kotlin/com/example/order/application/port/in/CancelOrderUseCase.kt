package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.util.UUID

interface CancelOrderUseCase {
    fun cancelOrder(command: CancelOrderCommand): Order
}

data class CancelOrderCommand(
    val orderId: UUID,
)
