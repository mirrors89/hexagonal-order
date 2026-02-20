package com.example.order.infra.jpa

import com.example.order.application.domain.Order
import com.example.order.application.port.out.LoadOrderPort
import com.example.order.application.port.out.SaveOrderPort
import com.example.order.infra.jpa.mapper.OrderMapper
import com.example.order.infra.jpa.repository.OrderJpaRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderPersistenceAdapter(
    private val orderJpaRepository: OrderJpaRepository,
    private val orderMapper: OrderMapper,
) : SaveOrderPort, LoadOrderPort {

    override fun save(order: Order): Order {
        val entity = orderMapper.toEntity(order)
        val saved = orderJpaRepository.save(entity)
        return orderMapper.toDomain(saved)
    }

    override fun findById(orderId: UUID): Order? {
        return orderJpaRepository.findById(orderId)
            .map { orderMapper.toDomain(it) }
            .orElse(null)
    }
}
