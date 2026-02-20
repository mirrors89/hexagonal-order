package com.example.order.application.domain

import java.util.UUID

@JvmInline
value class OrderId(val value: UUID) {
    companion object {
        fun generate(): OrderId = OrderId(UUID.randomUUID())
        fun from(value: String): OrderId = OrderId(UUID.fromString(value))
        fun from(value: UUID): OrderId = OrderId(value)
    }

    override fun toString(): String = value.toString()
}
