package com.example.order.adapter.batch.config

import com.example.order.application.port.out.InventoryPort
import com.example.order.application.port.out.LoadOrderPort
import com.example.order.application.port.out.OrderEventPublisher
import com.example.order.application.port.out.PaymentPort
import com.example.order.application.port.out.SaveOrderPort
import com.example.order.application.service.OrderService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OrderServiceConfig {

    @Bean
    fun orderService(
        saveOrderPort: SaveOrderPort,
        loadOrderPort: LoadOrderPort,
        paymentPort: PaymentPort,
        inventoryPort: InventoryPort,
        orderEventPublisher: OrderEventPublisher,
    ): OrderService = OrderService(
        saveOrderPort = saveOrderPort,
        loadOrderPort = loadOrderPort,
        paymentPort = paymentPort,
        inventoryPort = inventoryPort,
        orderEventPublisher = orderEventPublisher,
    )
}
