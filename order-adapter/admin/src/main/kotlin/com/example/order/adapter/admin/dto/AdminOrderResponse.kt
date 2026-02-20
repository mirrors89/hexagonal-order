package com.example.order.adapter.admin.dto

import com.example.order.application.domain.Order
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

data class AdminOrderResponse(
    val orderId: UUID,
    val customerId: UUID,
    val status: String,
    val itemCount: Int,
    val totalAmount: BigDecimal,
    val currency: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        fun from(order: Order): AdminOrderResponse = AdminOrderResponse(
            orderId = order.id.value,
            customerId = order.customerId.value,
            status = order.status.name,
            itemCount = order.items.size,
            totalAmount = order.totalAmount.amount,
            currency = order.totalAmount.currency,
            createdAt = order.createdAt,
            updatedAt = order.updatedAt,
        )
    }
}
