package com.example.order.application.domain

import java.util.UUID

@JvmInline
value class CustomerId(val value: UUID) {
    companion object {
        fun from(value: String): CustomerId = CustomerId(UUID.fromString(value))
        fun from(value: UUID): CustomerId = CustomerId(value)
    }

    override fun toString(): String = value.toString()
}
