package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.util.UUID

interface GetOrderQuery {
    fun getOrder(orderId: UUID): Order
}
