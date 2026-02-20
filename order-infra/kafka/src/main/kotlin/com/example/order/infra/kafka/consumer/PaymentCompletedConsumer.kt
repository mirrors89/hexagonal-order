package com.example.order.infra.kafka.consumer

import com.example.order.application.port.`in`.ApproveOrderCommand
import com.example.order.application.port.`in`.ApproveOrderUseCase
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PaymentCompletedConsumer(
    private val approveOrderUseCase: ApproveOrderUseCase,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @KafkaListener(topics = ["payment.completed"], groupId = "order-service")
    fun consume(message: PaymentCompletedMessage) {
        log.info("Received payment.completed event: orderId={}, paymentId={}", message.orderId, message.paymentId)
        approveOrderUseCase.approveOrder(ApproveOrderCommand(orderId = message.orderId))
    }
}

data class PaymentCompletedMessage(
    val orderId: UUID,
    val paymentId: String,
)
