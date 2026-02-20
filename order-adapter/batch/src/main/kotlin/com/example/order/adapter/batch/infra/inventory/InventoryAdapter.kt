package com.example.order.adapter.batch.infra.inventory

import com.example.order.application.port.out.InventoryItem
import com.example.order.application.port.out.InventoryPort
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class InventoryAdapter : InventoryPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun deduct(items: List<InventoryItem>) {
        items.forEach { log.info("Deducting - productId={}, qty={}", it.productId, it.quantity) }
    }

    override fun restore(items: List<InventoryItem>) {
        items.forEach { log.info("Restoring - productId={}, qty={}", it.productId, it.quantity) }
    }
}
