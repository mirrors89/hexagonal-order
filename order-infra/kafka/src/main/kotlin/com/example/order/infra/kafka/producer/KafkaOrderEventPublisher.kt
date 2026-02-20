package com.example.order.infra.kafka.producer

import com.example.order.application.domain.OrderDomainEvent
import com.example.order.application.port.out.OrderEventPublisher
import com.example.order.infra.kafka.event.OrderEventMessage
import com.example.order.infra.kafka.event.OrderItemMessage
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component

@Component
class KafkaOrderEventPublisher(
    private val kafkaTemplate: KafkaTemplate<String, Any>,
) : OrderEventPublisher {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(event: OrderDomainEvent) {
        val (topic, message) = when (event) {
            is OrderDomainEvent.Created -> TOPIC_ORDER_CREATED to OrderEventMessage.OrderCreated(
                orderId = event.orderId.value,
                customerId = event.customerId.value,
                items = event.items.map {
                    OrderItemMessage(
                        productId = it.productId,
                        productName = it.productName,
                        quantity = it.quantity,
                        unitPrice = it.unitPrice.amount,
                    )
                },
                occurredAt = event.occurredAt,
            )
            is OrderDomainEvent.Approved -> TOPIC_ORDER_APPROVED to OrderEventMessage.OrderApproved(
                orderId = event.orderId.value,
                customerId = event.customerId.value,
                totalAmount = event.totalAmount.amount,
                currency = event.totalAmount.currency,
                occurredAt = event.occurredAt,
            )
            is OrderDomainEvent.Cancelled -> TOPIC_ORDER_CANCELLED to OrderEventMessage.OrderCancelled(
                orderId = event.orderId.value,
                customerId = event.customerId.value,
                occurredAt = event.occurredAt,
            )
        }

        kafkaTemplate.send(topic, event.orderId.value.toString(), message)
            .whenComplete { result, ex ->
                if (ex != null) {
                    log.error("Failed to publish event type={}, orderId={}", event::class.simpleName, event.orderId, ex)
                } else {
                    log.info(
                        "Published event type={} to topic={}, offset={}",
                        event::class.simpleName,
                        topic,
                        result.recordMetadata.offset(),
                    )
                }
            }
    }

    companion object {
        const val TOPIC_ORDER_CREATED = "order.created"
        const val TOPIC_ORDER_APPROVED = "order.approved"
        const val TOPIC_ORDER_CANCELLED = "order.cancelled"
    }
}
