package com.example.order.infra.redis

import com.example.order.application.domain.Order
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.UUID

@Component
class OrderCacheAdapter(
    private val redisTemplate: RedisTemplate<String, Any>,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun cacheOrder(order: Order) {
        val key = cacheKey(order.id.value)
        redisTemplate.opsForValue().set(key, order.id.value.toString(), Duration.ofMinutes(30))
        log.debug("Cached order: orderId={}", order.id)
    }

    fun evictOrder(orderId: UUID) {
        redisTemplate.delete(cacheKey(orderId))
        log.debug("Evicted order cache: orderId={}", orderId)
    }

    fun existsInCache(orderId: UUID): Boolean =
        redisTemplate.hasKey(cacheKey(orderId)) == true

    private fun cacheKey(orderId: UUID): String = "order:$orderId"
}
