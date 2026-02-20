package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.util.UUID

interface ApproveOrderUseCase {
    fun approveOrder(command: ApproveOrderCommand): Order
}

data class ApproveOrderCommand(
    val orderId: UUID,
)
