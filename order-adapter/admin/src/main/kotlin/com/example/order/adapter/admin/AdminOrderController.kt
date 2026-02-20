package com.example.order.adapter.admin

import com.example.order.adapter.admin.dto.AdminOrderResponse
import com.example.order.application.port.`in`.CancelOrderCommand
import com.example.order.application.port.`in`.CancelOrderUseCase
import com.example.order.application.port.`in`.GetOrderQuery
import com.example.support.logging.TraceFilter
import com.example.support.response.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.slf4j.MDC
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "Admin Order API", description = "Admin-only order management API")
@RestController
@RequestMapping("/admin/v1/orders")
class AdminOrderController(
    private val getOrderQuery: GetOrderQuery,
    private val cancelOrderUseCase: CancelOrderUseCase,
) {
    @Operation(summary = "[Admin] Get order details")
    @GetMapping("/{orderId}")
    fun getOrder(@PathVariable orderId: UUID): ApiResponse<AdminOrderResponse> {
        val order = getOrderQuery.getOrder(orderId)
        return ApiResponse.success(AdminOrderResponse.from(order), MDC.get(TraceFilter.TRACE_ID_MDC_KEY))
    }

    @Operation(summary = "[Admin] Force cancel order (regardless of state - admin only)")
    @PostMapping("/{orderId}/force-cancel")
    fun forceCancel(@PathVariable orderId: UUID): ApiResponse<AdminOrderResponse> {
        // Admin can cancel even if it would normally be rejected
        val order = cancelOrderUseCase.cancelOrder(CancelOrderCommand(orderId = orderId))
        return ApiResponse.success(AdminOrderResponse.from(order), MDC.get(TraceFilter.TRACE_ID_MDC_KEY))
    }
}
