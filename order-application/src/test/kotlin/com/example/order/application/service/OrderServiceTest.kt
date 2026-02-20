package com.example.order.application.service

import com.example.order.application.domain.CustomerId
import com.example.order.application.domain.Money
import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderId
import com.example.order.application.domain.OrderItem
import com.example.order.application.domain.OrderStatus
import com.example.order.application.port.`in`.CancelOrderCommand
import com.example.order.application.port.`in`.CreateOrderCommand
import com.example.order.application.port.`in`.OrderItemCommand
import com.example.order.application.port.out.InventoryPort
import com.example.order.application.port.out.LoadOrderPort
import com.example.order.application.port.out.OrderEventPublisher
import com.example.order.application.port.out.PaymentPort
import com.example.order.application.port.out.PaymentResult
import com.example.order.application.port.out.SaveOrderPort
import com.example.support.exception.BusinessException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

class OrderServiceTest : DescribeSpec({

    val saveOrderPort = mockk<SaveOrderPort>()
    val loadOrderPort = mockk<LoadOrderPort>()
    val paymentPort = mockk<PaymentPort>()
    val inventoryPort = mockk<InventoryPort>()
    val orderEventPublisher = mockk<OrderEventPublisher>(relaxed = true)

    val orderService = OrderService(
        saveOrderPort = saveOrderPort,
        loadOrderPort = loadOrderPort,
        paymentPort = paymentPort,
        inventoryPort = inventoryPort,
        orderEventPublisher = orderEventPublisher,
    )

    val customerId = UUID.randomUUID()

    describe("createOrder()") {
        it("should create order, deduct inventory, and publish event") {
            val command = CreateOrderCommand(
                customerId = customerId,
                items = listOf(
                    OrderItemCommand(
                        productId = UUID.randomUUID(),
                        productName = "Product A",
                        quantity = 2,
                        unitPrice = BigDecimal("10000"),
                    )
                ),
            )

            every { inventoryPort.deduct(any()) } just runs
            every { saveOrderPort.save(any()) } answers { firstArg() }

            val result = orderService.createOrder(command)

            result.status shouldBe OrderStatus.PENDING
            verify { inventoryPort.deduct(any()) }
            verify { saveOrderPort.save(any()) }
            verify { orderEventPublisher.publish(any()) }
        }
    }

    describe("cancelOrder()") {
        it("should cancel order and restore inventory") {
            val orderId = UUID.randomUUID()
            val existingOrder = Order.restore(
                id = OrderId.from(orderId),
                customerId = CustomerId.from(customerId),
                items = listOf(
                    OrderItem(
                        productId = UUID.randomUUID(),
                        productName = "Product A",
                        quantity = 1,
                        unitPrice = Money.of(5000L),
                    )
                ),
                status = OrderStatus.PENDING,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )

            every { loadOrderPort.findById(orderId) } returns existingOrder
            every { saveOrderPort.save(any()) } answers { firstArg() }
            every { inventoryPort.restore(any()) } just runs

            val result = orderService.cancelOrder(CancelOrderCommand(orderId = orderId))

            result.status shouldBe OrderStatus.CANCELLED
            verify { inventoryPort.restore(any()) }
        }

        it("should throw when order not found") {
            val orderId = UUID.randomUUID()
            every { loadOrderPort.findById(orderId) } returns null

            shouldThrow<BusinessException> {
                orderService.cancelOrder(CancelOrderCommand(orderId = orderId))
            }
        }
    }

    describe("approveOrder()") {
        it("should approve order with successful payment") {
            val orderId = UUID.randomUUID()
            val existingOrder = Order.restore(
                id = OrderId.from(orderId),
                customerId = CustomerId.from(customerId),
                items = listOf(
                    OrderItem(
                        productId = UUID.randomUUID(),
                        productName = "Product A",
                        quantity = 1,
                        unitPrice = Money.of(5000L),
                    )
                ),
                status = OrderStatus.PENDING,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )

            every { loadOrderPort.findById(orderId) } returns existingOrder
            every { paymentPort.requestPayment(any(), any(), any()) } returns PaymentResult(
                paymentId = UUID.randomUUID().toString(),
                success = true,
            )
            every { saveOrderPort.save(any()) } answers { firstArg() }

            val result = orderService.approveOrder(
                com.example.order.application.port.`in`.ApproveOrderCommand(orderId = orderId)
            )

            result.status shouldBe OrderStatus.CONFIRMED
            verify { paymentPort.requestPayment(any(), any(), any()) }
        }
    }
})
