package com.example.order.application.service

import com.example.order.application.domain.CustomerId
import com.example.order.application.domain.Money
import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderItem
import com.example.order.application.port.`in`.ApproveOrderCommand
import com.example.order.application.port.`in`.ApproveOrderUseCase
import com.example.order.application.port.`in`.CancelOrderCommand
import com.example.order.application.port.`in`.CancelOrderUseCase
import com.example.order.application.port.`in`.CreateOrderCommand
import com.example.order.application.port.`in`.CreateOrderUseCase
import com.example.order.application.port.`in`.GetOrderQuery
import com.example.order.application.port.out.InventoryItem
import com.example.order.application.port.out.InventoryPort
import com.example.order.application.port.out.LoadOrderPort
import com.example.order.application.port.out.OrderEventPublisher
import com.example.order.application.port.out.PaymentPort
import com.example.order.application.port.out.SaveOrderPort
import com.example.support.exception.BusinessException
import com.example.support.exception.ErrorCode
import java.util.UUID

class OrderService(
    private val saveOrderPort: SaveOrderPort,
    private val loadOrderPort: LoadOrderPort,
    private val paymentPort: PaymentPort,
    private val inventoryPort: InventoryPort,
    private val orderEventPublisher: OrderEventPublisher,
) : CreateOrderUseCase, ApproveOrderUseCase, CancelOrderUseCase, GetOrderQuery {

    override fun createOrder(command: CreateOrderCommand): Order {
        val items = command.items.map { itemCmd ->
            OrderItem(
                productId = itemCmd.productId,
                productName = itemCmd.productName,
                quantity = itemCmd.quantity,
                unitPrice = Money.of(itemCmd.unitPrice),
            )
        }

        inventoryPort.deduct(
            items.map { InventoryItem(productId = it.productId, quantity = it.quantity) }
        )

        val order = Order.create(
            customerId = CustomerId.from(command.customerId),
            items = items,
        )

        val savedOrder = saveOrderPort.save(order)
        savedOrder.clearDomainEvents().forEach { orderEventPublisher.publish(it) }

        return savedOrder
    }

    override fun approveOrder(command: ApproveOrderCommand): Order {
        val order = loadOrderPort.findById(command.orderId)
            ?: throw BusinessException(ErrorCode.ORDER_NOT_FOUND)

        val paymentResult = paymentPort.requestPayment(
            orderId = command.orderId,
            amount = order.totalAmount.amount,
            currency = order.totalAmount.currency,
        )

        if (!paymentResult.success) {
            throw BusinessException(ErrorCode.PAYMENT_FAILED)
        }

        order.approve()
        val savedOrder = saveOrderPort.save(order)
        savedOrder.clearDomainEvents().forEach { orderEventPublisher.publish(it) }

        return savedOrder
    }

    override fun cancelOrder(command: CancelOrderCommand): Order {
        val order = loadOrderPort.findById(command.orderId)
            ?: throw BusinessException(ErrorCode.ORDER_NOT_FOUND)

        order.cancel()
        val savedOrder = saveOrderPort.save(order)

        inventoryPort.restore(
            order.items.map { InventoryItem(productId = it.productId, quantity = it.quantity) }
        )

        savedOrder.clearDomainEvents().forEach { orderEventPublisher.publish(it) }

        return savedOrder
    }

    override fun getOrder(orderId: UUID): Order {
        return loadOrderPort.findById(orderId)
            ?: throw BusinessException(ErrorCode.ORDER_NOT_FOUND)
    }
}
