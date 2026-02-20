package com.example.order.application.domain

import com.example.support.exception.BusinessException
import com.example.support.exception.ErrorCode
import java.time.LocalDateTime

class Order private constructor(
    val id: OrderId,
    val customerId: CustomerId,
    private val _items: MutableList<OrderItem>,
    var status: OrderStatus,
    val createdAt: LocalDateTime,
    var updatedAt: LocalDateTime,
) {
    val items: List<OrderItem> get() = _items.toList()

    val totalAmount: Money
        get() = _items.fold(Money.ZERO) { acc, item -> acc + item.totalPrice }

    private val _domainEvents: MutableList<OrderDomainEvent> = mutableListOf()
    val domainEvents: List<OrderDomainEvent> get() = _domainEvents.toList()

    fun approve() {
        if (!status.canApprove()) {
            throw BusinessException(ErrorCode.INVALID_ORDER_STATUS)
        }
        status = OrderStatus.CONFIRMED
        updatedAt = LocalDateTime.now()
        _domainEvents.add(OrderDomainEvent.Approved(id, customerId, totalAmount))
    }

    fun cancel() {
        if (!status.canCancel()) {
            throw BusinessException(ErrorCode.INVALID_ORDER_STATUS)
        }
        status = OrderStatus.CANCELLED
        updatedAt = LocalDateTime.now()
        _domainEvents.add(OrderDomainEvent.Cancelled(id, customerId, items))
    }

    fun clearDomainEvents(): List<OrderDomainEvent> {
        val events = _domainEvents.toList()
        _domainEvents.clear()
        return events
    }

    companion object {
        fun create(
            customerId: CustomerId,
            items: List<OrderItem>,
        ): Order {
            if (items.isEmpty()) {
                throw BusinessException(ErrorCode.INVALID_ORDER_ITEMS)
            }
            val now = LocalDateTime.now()
            val order = Order(
                id = OrderId.generate(),
                customerId = customerId,
                _items = items.toMutableList(),
                status = OrderStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            )
            order._domainEvents.add(OrderDomainEvent.Created(order.id, order.customerId, items))
            return order
        }

        fun restore(
            id: OrderId,
            customerId: CustomerId,
            items: List<OrderItem>,
            status: OrderStatus,
            createdAt: LocalDateTime,
            updatedAt: LocalDateTime,
        ): Order = Order(
            id = id,
            customerId = customerId,
            _items = items.toMutableList(),
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }
}
