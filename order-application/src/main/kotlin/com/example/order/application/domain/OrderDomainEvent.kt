package com.example.order.application.domain

import java.time.LocalDateTime

sealed class OrderDomainEvent {
    abstract val orderId: OrderId
    val occurredAt: LocalDateTime = LocalDateTime.now()

    data class Created(
        override val orderId: OrderId,
        val customerId: CustomerId,
        val items: List<OrderItem>,
    ) : OrderDomainEvent()

    data class Approved(
        override val orderId: OrderId,
        val customerId: CustomerId,
        val totalAmount: Money,
    ) : OrderDomainEvent()

    data class Cancelled(
        override val orderId: OrderId,
        val customerId: CustomerId,
        val items: List<OrderItem>,
    ) : OrderDomainEvent()
}
