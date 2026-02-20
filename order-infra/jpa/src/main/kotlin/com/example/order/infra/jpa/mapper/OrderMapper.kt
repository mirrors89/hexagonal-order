package com.example.order.infra.jpa.mapper

import com.example.order.application.domain.CustomerId
import com.example.order.application.domain.Money
import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderId
import com.example.order.application.domain.OrderItem
import com.example.order.application.domain.OrderStatus
import com.example.order.infra.jpa.entity.OrderItemJpaEntity
import com.example.order.infra.jpa.entity.OrderJpaEntity
import com.example.order.infra.jpa.entity.OrderStatusJpa
import org.springframework.stereotype.Component

@Component
class OrderMapper {

    fun toDomain(entity: OrderJpaEntity): Order {
        return Order.restore(
            id = OrderId.from(entity.id),
            customerId = CustomerId.from(entity.customerId),
            items = entity.items.map { toDomainItem(it) },
            status = OrderStatus.valueOf(entity.status.name),
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
        )
    }

    fun toEntity(order: Order): OrderJpaEntity {
        val entity = OrderJpaEntity(
            id = order.id.value,
            customerId = order.customerId.value,
            status = OrderStatusJpa.valueOf(order.status.name),
            totalAmount = order.totalAmount.amount,
            currency = order.totalAmount.currency,
            createdAt = order.createdAt,
            updatedAt = order.updatedAt,
        )
        order.items.forEach { item ->
            entity.items.add(
                OrderItemJpaEntity(
                    id = item.id,
                    order = entity,
                    productId = item.productId,
                    productName = item.productName,
                    quantity = item.quantity,
                    unitPrice = item.unitPrice.amount,
                    currency = item.unitPrice.currency,
                )
            )
        }
        return entity
    }

    private fun toDomainItem(entity: OrderItemJpaEntity): OrderItem {
        return OrderItem(
            id = entity.id,
            productId = entity.productId,
            productName = entity.productName,
            quantity = entity.quantity,
            unitPrice = Money.of(entity.unitPrice, entity.currency),
        )
    }
}
