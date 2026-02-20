package com.example.order.adapter.api.infra.payment

import com.example.order.application.port.out.PaymentPort
import com.example.order.application.port.out.PaymentResult
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.util.UUID

@Component
class PaymentGatewayAdapter : PaymentPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun requestPayment(orderId: UUID, amount: BigDecimal, currency: String): PaymentResult {
        log.info("Requesting payment for orderId={}, amount={} {}", orderId, amount, currency)
        // TODO: integrate with actual payment gateway
        return PaymentResult(paymentId = UUID.randomUUID().toString(), success = true)
    }
}
