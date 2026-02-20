package com.example.order.application.domain

import com.example.support.exception.BusinessException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.UUID

class OrderTest : DescribeSpec({

    val customerId = CustomerId.from(UUID.randomUUID())
    val item = OrderItem(
        productId = UUID.randomUUID(),
        productName = "Product A",
        quantity = 2,
        unitPrice = Money.of(10_000L),
    )

    describe("Order.create()") {
        it("should create order with PENDING status") {
            val order = Order.create(customerId = customerId, items = listOf(item))

            order.status shouldBe OrderStatus.PENDING
            order.items.size shouldBe 1
            order.domainEvents.size shouldBe 1
            order.domainEvents.first() shouldNotBe null
        }

        it("should calculate total amount correctly") {
            val order = Order.create(customerId = customerId, items = listOf(item))

            order.totalAmount shouldBe Money.of(20_000L) // 10000 * 2
        }

        it("should throw BusinessException when items are empty") {
            shouldThrow<BusinessException> {
                Order.create(customerId = customerId, items = emptyList())
            }
        }
    }

    describe("Order.approve()") {
        it("should change status to CONFIRMED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.clearDomainEvents()

            order.approve()

            order.status shouldBe OrderStatus.CONFIRMED
            order.domainEvents.size shouldBe 1
        }

        it("should throw when already CONFIRMED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.approve()

            shouldThrow<BusinessException> {
                order.approve()
            }
        }

        it("should throw when CANCELLED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.cancel()

            shouldThrow<BusinessException> {
                order.approve()
            }
        }
    }

    describe("Order.cancel()") {
        it("should change status to CANCELLED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.clearDomainEvents()

            order.cancel()

            order.status shouldBe OrderStatus.CANCELLED
            order.domainEvents.size shouldBe 1
        }

        it("should throw when CONFIRMED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.approve()

            shouldThrow<BusinessException> {
                order.cancel()
            }
        }
    }
})
