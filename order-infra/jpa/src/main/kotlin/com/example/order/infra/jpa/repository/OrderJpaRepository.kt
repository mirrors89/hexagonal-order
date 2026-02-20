package com.example.order.infra.jpa.repository

import com.example.order.infra.jpa.entity.OrderJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderJpaRepository : JpaRepository<OrderJpaEntity, UUID>
