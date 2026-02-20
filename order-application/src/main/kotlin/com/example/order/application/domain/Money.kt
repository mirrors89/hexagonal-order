package com.example.order.application.domain

import com.example.support.exception.BusinessException
import com.example.support.exception.ErrorCode
import java.math.BigDecimal
import java.math.RoundingMode

data class Money(
    val amount: BigDecimal,
    val currency: String = "KRW",
) {
    init {
        if (amount < BigDecimal.ZERO) {
            throw BusinessException(ErrorCode.INVALID_MONEY_AMOUNT)
        }
    }

    operator fun plus(other: Money): Money {
        require(currency == other.currency) { "Currency mismatch: $currency vs ${other.currency}" }
        return Money(amount.add(other.amount), currency)
    }

    operator fun times(quantity: Int): Money =
        Money(amount.multiply(BigDecimal.valueOf(quantity.toLong())), currency)

    companion object {
        val ZERO = Money(BigDecimal.ZERO)

        fun of(amount: Long, currency: String = "KRW"): Money =
            Money(BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP), currency)

        fun of(amount: BigDecimal, currency: String = "KRW"): Money =
            Money(amount.setScale(2, RoundingMode.HALF_UP), currency)
    }
}
