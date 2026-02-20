package com.example.order.infra.kafka.event

import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

sealed class OrderEventMessage {
    abstract val eventType: String
    abstract val orderId: UUID
    abstract val occurredAt: LocalDateTime

    data class OrderCreated(
        override val orderId: UUID,
        val customerId: UUID,
        val items: List<OrderItemMessage>,
        override val occurredAt: LocalDateTime = LocalDateTime.now(),
    ) : OrderEventMessage() {
        override val eventType: String = "ORDER_CREATED"
    }

    data class OrderApproved(
        override val orderId: UUID,
        val customerId: UUID,
        val totalAmount: BigDecimal,
        val currency: String,
        override val occurredAt: LocalDateTime = LocalDateTime.now(),
    ) : OrderEventMessage() {
        override val eventType: String = "ORDER_APPROVED"
    }

    data class OrderCancelled(
        override val orderId: UUID,
        val customerId: UUID,
        override val occurredAt: LocalDateTime = LocalDateTime.now(),
    ) : OrderEventMessage() {
        override val eventType: String = "ORDER_CANCELLED"
    }
}

data class OrderItemMessage(
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
)
