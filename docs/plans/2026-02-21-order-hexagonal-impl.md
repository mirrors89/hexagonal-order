# Order Hexagonal Architecture Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Kotlin 2.x + Spring Boot 3.x 기반의 Gradle 멀티 모듈 헥사고날 아키텍처 Order 샘플 프로젝트 구현

**Architecture:** order-support(공통) → order-application(도메인+포트) ← order-infra(Secondary Adapter) / order-adapter(Primary Adapter + Spring Boot Entry). 의존성은 항상 도메인 방향으로 흐름.

**Tech Stack:** Kotlin 2.1, Spring Boot 3.4, Gradle Kotlin DSL, PostgreSQL + JPA, Kafka, Springdoc OpenAPI 3, Kotest + MockK + Testcontainers

**Working directory:** `/Users/keeseung/Documents/another-workspace/hexagonal`

---

## Task 1: Gradle 멀티 모듈 루트 설정

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `docker-compose.yml`
- Create: `.gitignore`

**Step 1: settings.gradle.kts 생성**

```kotlin
// settings.gradle.kts
rootProject.name = "hexagonal"

include(
    "order-support",
    "order-application",
    "order-infra",
    "order-adapter",
)
```

**Step 2: 루트 build.gradle.kts 생성**

```kotlin
// build.gradle.kts
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.1.0" apply false
    kotlin("plugin.spring") version "2.1.0" apply false
    kotlin("plugin.jpa") version "2.1.0" apply false
    id("org.springframework.boot") version "3.4.2" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
}

allprojects {
    group = "com.example"
    version = "0.0.1-SNAPSHOT"
    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")

    configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    tasks.withType<KotlinCompile> {
        compilerOptions {
            freeCompilerArgs.addAll("-Xjsr305=strict")
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }
}
```

**Step 3: docker-compose.yml 생성**

```yaml
version: '3.8'

services:
  postgres:
    image: postgres:16-alpine
    container_name: order-postgres
    environment:
      POSTGRES_DB: orderdb
      POSTGRES_USER: order_user
      POSTGRES_PASSWORD: order_pass
    ports:
      - "5432:5432"
    volumes:
      - postgres-data:/var/lib/postgresql/data

  zookeeper:
    image: confluentinc/cp-zookeeper:7.6.0
    container_name: order-zookeeper
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181

  kafka:
    image: confluentinc/cp-kafka:7.6.0
    container_name: order-kafka
    depends_on:
      - zookeeper
    ports:
      - "9092:9092"
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"

volumes:
  postgres-data:
```

**Step 4: .gitignore 생성**

```
.gradle/
build/
*.class
.idea/
*.iml
out/
.DS_Store
```

**Step 5: 디렉토리 구조 생성**

```bash
mkdir -p order-support/src/{main,test}/kotlin/com/example/support/{exception,logging,response}
mkdir -p order-application/src/{main,test}/kotlin/com/example/order/application/{domain,port/{in,out},service}
mkdir -p order-infra/src/{main,test}/kotlin/com/example/order/infra/{persistence/{entity,repository,mapper},messaging/event,payment,inventory}
mkdir -p order-adapter/src/{main,test}/kotlin/com/example/order/adapter/{in/{web/dto,messaging},config}
mkdir -p order-adapter/src/main/resources
```

---

## Task 2: order-support 모듈

**Files:**
- Create: `order-support/build.gradle.kts`
- Create: `order-support/src/main/kotlin/com/example/support/exception/ErrorCode.kt`
- Create: `order-support/src/main/kotlin/com/example/support/exception/BusinessException.kt`
- Create: `order-support/src/main/kotlin/com/example/support/response/ApiResponse.kt`
- Create: `order-support/src/main/kotlin/com/example/support/logging/TraceFilter.kt`

**Step 1: build.gradle.kts**

```kotlin
// order-support/build.gradle.kts
plugins {
    kotlin("jvm")
    id("io.spring.dependency-management")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:3.4.2")
    }
}

dependencies {
    implementation("org.springframework:spring-web")
    compileOnly("jakarta.servlet:jakarta.servlet-api")

    testImplementation(kotlin("test"))
    testImplementation("io.kotest:kotest-runner-junit5:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
}
```

**Step 2: ErrorCode.kt**

```kotlin
package com.example.support.exception

enum class ErrorCode(
    val code: String,
    val message: String,
) {
    ORDER_NOT_FOUND("ORDER_001", "Order not found"),
    INVALID_ORDER_STATUS("ORDER_002", "Invalid order status transition"),
    INSUFFICIENT_STOCK("ORDER_003", "Insufficient stock"),
    PAYMENT_FAILED("ORDER_004", "Payment processing failed"),
    INVALID_ORDER_ITEMS("ORDER_005", "Order must have at least one item"),
    INVALID_MONEY_AMOUNT("COMMON_001", "Money amount cannot be negative"),
}
```

**Step 3: BusinessException.kt**

```kotlin
package com.example.support.exception

class BusinessException(
    val errorCode: ErrorCode,
    override val message: String = errorCode.message,
) : RuntimeException(message)
```

**Step 4: ApiResponse.kt**

```kotlin
package com.example.support.response

data class ApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val error: ErrorResponse? = null,
    val traceId: String? = null,
) {
    companion object {
        fun <T> success(data: T, traceId: String? = null): ApiResponse<T> =
            ApiResponse(success = true, data = data, traceId = traceId)

        fun <T> error(error: ErrorResponse, traceId: String? = null): ApiResponse<T> =
            ApiResponse(success = false, error = error, traceId = traceId)
    }
}

data class ErrorResponse(
    val code: String,
    val message: String,
)
```

**Step 5: TraceFilter.kt**

```kotlin
package com.example.support.logging

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.MDC
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

class TraceFilter : OncePerRequestFilter() {
    companion object {
        const val TRACE_ID_HEADER = "X-Trace-Id"
        const val TRACE_ID_MDC_KEY = "traceId"
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val traceId = request.getHeader(TRACE_ID_HEADER) ?: UUID.randomUUID().toString()
        try {
            MDC.put(TRACE_ID_MDC_KEY, traceId)
            response.setHeader(TRACE_ID_HEADER, traceId)
            filterChain.doFilter(request, response)
        } finally {
            MDC.clear()
        }
    }
}
```

---

## Task 3: order-application 모듈 - 도메인 모델

**Files:**
- Create: `order-application/build.gradle.kts`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/OrderId.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/CustomerId.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/Money.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/OrderStatus.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/OrderItem.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/OrderDomainEvent.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/domain/Order.kt`

**Step 1: build.gradle.kts**

```kotlin
// order-application/build.gradle.kts
plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":order-support"))

    testImplementation(kotlin("test"))
    testImplementation("io.kotest:kotest-runner-junit5:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
    testImplementation("io.mockk:mockk:1.14.0")
}
```

**Step 2: OrderId.kt**

```kotlin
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
```

**Step 3: CustomerId.kt**

```kotlin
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
```

**Step 4: Money.kt**

```kotlin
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
```

**Step 5: OrderStatus.kt**

```kotlin
package com.example.order.application.domain

enum class OrderStatus {
    PENDING,
    CONFIRMED,
    CANCELLED;

    fun canApprove(): Boolean = this == PENDING
    fun canCancel(): Boolean = this == PENDING
}
```

**Step 6: OrderItem.kt**

```kotlin
package com.example.order.application.domain

import java.util.UUID

data class OrderItem(
    val id: UUID = UUID.randomUUID(),
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: Money,
) {
    init {
        require(quantity > 0) { "Quantity must be positive" }
    }

    val totalPrice: Money get() = unitPrice * quantity
}
```

**Step 7: OrderDomainEvent.kt**

```kotlin
package com.example.order.application.domain

import java.time.LocalDateTime

sealed class OrderDomainEvent {
    abstract val orderId: OrderId
    val occurredAt: LocalDateTime = LocalDateTime.now()

    data class Created(
        override val orderId: OrderId,
        val customerId: CustomerId,
        val items: List<OrderItem>,
    ) : OrderDomainEvent()

    data class Approved(
        override val orderId: OrderId,
        val customerId: CustomerId,
        val totalAmount: Money,
    ) : OrderDomainEvent()

    data class Cancelled(
        override val orderId: OrderId,
        val customerId: CustomerId,
        val items: List<OrderItem>,
    ) : OrderDomainEvent()
}
```

**Step 8: Order.kt (Aggregate Root)**

```kotlin
package com.example.order.application.domain

import com.example.support.exception.BusinessException
import com.example.support.exception.ErrorCode
import java.time.LocalDateTime

class Order private constructor(
    val id: OrderId,
    val customerId: CustomerId,
    private val _items: MutableList<OrderItem>,
    var status: OrderStatus,
    val createdAt: LocalDateTime,
    var updatedAt: LocalDateTime,
) {
    val items: List<OrderItem> get() = _items.toList()

    val totalAmount: Money
        get() = _items.fold(Money.ZERO) { acc, item -> acc + item.totalPrice }

    private val _domainEvents: MutableList<OrderDomainEvent> = mutableListOf()
    val domainEvents: List<OrderDomainEvent> get() = _domainEvents.toList()

    fun approve() {
        if (!status.canApprove()) {
            throw BusinessException(ErrorCode.INVALID_ORDER_STATUS)
        }
        status = OrderStatus.CONFIRMED
        updatedAt = LocalDateTime.now()
        _domainEvents.add(OrderDomainEvent.Approved(id, customerId, totalAmount))
    }

    fun cancel() {
        if (!status.canCancel()) {
            throw BusinessException(ErrorCode.INVALID_ORDER_STATUS)
        }
        status = OrderStatus.CANCELLED
        updatedAt = LocalDateTime.now()
        _domainEvents.add(OrderDomainEvent.Cancelled(id, customerId, items))
    }

    fun clearDomainEvents(): List<OrderDomainEvent> {
        val events = _domainEvents.toList()
        _domainEvents.clear()
        return events
    }

    companion object {
        fun create(
            customerId: CustomerId,
            items: List<OrderItem>,
        ): Order {
            if (items.isEmpty()) {
                throw BusinessException(ErrorCode.INVALID_ORDER_ITEMS)
            }
            val now = LocalDateTime.now()
            val order = Order(
                id = OrderId.generate(),
                customerId = customerId,
                _items = items.toMutableList(),
                status = OrderStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            )
            order._domainEvents.add(OrderDomainEvent.Created(order.id, order.customerId, items))
            return order
        }

        fun restore(
            id: OrderId,
            customerId: CustomerId,
            items: List<OrderItem>,
            status: OrderStatus,
            createdAt: LocalDateTime,
            updatedAt: LocalDateTime,
        ): Order = Order(
            id = id,
            customerId = customerId,
            _items = items.toMutableList(),
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }
}
```

---

## Task 4: order-application 모듈 - Port 인터페이스 & UseCase

**Files:**
- Create: `order-application/src/main/kotlin/com/example/order/application/port/in/CreateOrderUseCase.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/in/ApproveOrderUseCase.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/in/CancelOrderUseCase.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/in/GetOrderQuery.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/out/SaveOrderPort.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/out/LoadOrderPort.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/out/PaymentPort.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/out/InventoryPort.kt`
- Create: `order-application/src/main/kotlin/com/example/order/application/port/out/OrderEventPublisher.kt`

**Step 1: Inbound ports 생성**

```kotlin
// port/in/CreateOrderUseCase.kt
package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.math.BigDecimal
import java.util.UUID

interface CreateOrderUseCase {
    fun createOrder(command: CreateOrderCommand): Order
}

data class CreateOrderCommand(
    val customerId: UUID,
    val items: List<OrderItemCommand>,
)

data class OrderItemCommand(
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
)
```

```kotlin
// port/in/ApproveOrderUseCase.kt
package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.util.UUID

interface ApproveOrderUseCase {
    fun approveOrder(command: ApproveOrderCommand): Order
}

data class ApproveOrderCommand(
    val orderId: UUID,
)
```

```kotlin
// port/in/CancelOrderUseCase.kt
package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.util.UUID

interface CancelOrderUseCase {
    fun cancelOrder(command: CancelOrderCommand): Order
}

data class CancelOrderCommand(
    val orderId: UUID,
)
```

```kotlin
// port/in/GetOrderQuery.kt
package com.example.order.application.port.`in`

import com.example.order.application.domain.Order
import java.util.UUID

interface GetOrderQuery {
    fun getOrder(orderId: UUID): Order
}
```

**Step 2: Outbound ports 생성**

```kotlin
// port/out/SaveOrderPort.kt
package com.example.order.application.port.out

import com.example.order.application.domain.Order

interface SaveOrderPort {
    fun save(order: Order): Order
}
```

```kotlin
// port/out/LoadOrderPort.kt
package com.example.order.application.port.out

import com.example.order.application.domain.Order
import java.util.UUID

interface LoadOrderPort {
    fun findById(orderId: UUID): Order?
}
```

```kotlin
// port/out/PaymentPort.kt
package com.example.order.application.port.out

import java.math.BigDecimal
import java.util.UUID

interface PaymentPort {
    fun requestPayment(orderId: UUID, amount: BigDecimal, currency: String): PaymentResult
}

data class PaymentResult(
    val paymentId: String,
    val success: Boolean,
)
```

```kotlin
// port/out/InventoryPort.kt
package com.example.order.application.port.out

import java.util.UUID

interface InventoryPort {
    fun deduct(items: List<InventoryItem>)
    fun restore(items: List<InventoryItem>)
}

data class InventoryItem(
    val productId: UUID,
    val quantity: Int,
)
```

```kotlin
// port/out/OrderEventPublisher.kt
package com.example.order.application.port.out

import com.example.order.application.domain.OrderDomainEvent

interface OrderEventPublisher {
    fun publish(event: OrderDomainEvent)
}
```

---

## Task 5: order-application 모듈 - OrderService

**Files:**
- Create: `order-application/src/main/kotlin/com/example/order/application/service/OrderService.kt`

**Step 1: OrderService.kt 생성**

```kotlin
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
```

---

## Task 6: order-application 모듈 - 도메인 단위 테스트

**Files:**
- Create: `order-application/src/test/kotlin/com/example/order/application/domain/OrderTest.kt`
- Create: `order-application/src/test/kotlin/com/example/order/application/service/OrderServiceTest.kt`

**Step 1: OrderTest.kt (도메인 단위 테스트)**

```kotlin
package com.example.order.application.domain

import com.example.support.exception.BusinessException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.UUID

class OrderTest : DescribeSpec({

    val customerId = CustomerId.from(UUID.randomUUID())
    val item = OrderItem(
        productId = UUID.randomUUID(),
        productName = "Product A",
        quantity = 2,
        unitPrice = Money.of(10_000L),
    )

    describe("Order.create()") {
        it("should create order with PENDING status") {
            val order = Order.create(customerId = customerId, items = listOf(item))

            order.status shouldBe OrderStatus.PENDING
            order.items.size shouldBe 1
            order.domainEvents.size shouldBe 1
            order.domainEvents.first() shouldNotBe null
        }

        it("should calculate total amount correctly") {
            val order = Order.create(customerId = customerId, items = listOf(item))

            order.totalAmount shouldBe Money.of(20_000L) // 10000 * 2
        }

        it("should throw BusinessException when items are empty") {
            shouldThrow<BusinessException> {
                Order.create(customerId = customerId, items = emptyList())
            }
        }
    }

    describe("Order.approve()") {
        it("should change status to CONFIRMED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.clearDomainEvents()

            order.approve()

            order.status shouldBe OrderStatus.CONFIRMED
            order.domainEvents.size shouldBe 1
        }

        it("should throw when already CONFIRMED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.approve()

            shouldThrow<BusinessException> {
                order.approve()
            }
        }

        it("should throw when CANCELLED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.cancel()

            shouldThrow<BusinessException> {
                order.approve()
            }
        }
    }

    describe("Order.cancel()") {
        it("should change status to CANCELLED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.clearDomainEvents()

            order.cancel()

            order.status shouldBe OrderStatus.CANCELLED
            order.domainEvents.size shouldBe 1
        }

        it("should throw when CONFIRMED") {
            val order = Order.create(customerId = customerId, items = listOf(item))
            order.approve()

            shouldThrow<BusinessException> {
                order.cancel()
            }
        }
    }
})
```

**Step 2: OrderServiceTest.kt**

```kotlin
package com.example.order.application.service

import com.example.order.application.domain.CustomerId
import com.example.order.application.domain.Money
import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderItem
import com.example.order.application.domain.OrderStatus
import com.example.order.application.port.`in`.CancelOrderCommand
import com.example.order.application.port.`in`.CreateOrderCommand
import com.example.order.application.port.`in`.OrderItemCommand
import com.example.order.application.port.out.InventoryPort
import com.example.order.application.port.out.LoadOrderPort
import com.example.order.application.port.out.OrderEventPublisher
import com.example.order.application.port.out.PaymentPort
import com.example.order.application.port.out.PaymentResult
import com.example.order.application.port.out.SaveOrderPort
import com.example.support.exception.BusinessException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

class OrderServiceTest : DescribeSpec({

    val saveOrderPort = mockk<SaveOrderPort>()
    val loadOrderPort = mockk<LoadOrderPort>()
    val paymentPort = mockk<PaymentPort>()
    val inventoryPort = mockk<InventoryPort>()
    val orderEventPublisher = mockk<OrderEventPublisher>(relaxed = true)

    val orderService = OrderService(
        saveOrderPort = saveOrderPort,
        loadOrderPort = loadOrderPort,
        paymentPort = paymentPort,
        inventoryPort = inventoryPort,
        orderEventPublisher = orderEventPublisher,
    )

    val customerId = UUID.randomUUID()

    describe("createOrder()") {
        it("should create order, deduct inventory, and publish event") {
            val command = CreateOrderCommand(
                customerId = customerId,
                items = listOf(
                    OrderItemCommand(
                        productId = UUID.randomUUID(),
                        productName = "Product A",
                        quantity = 2,
                        unitPrice = BigDecimal("10000"),
                    )
                ),
            )

            every { inventoryPort.deduct(any()) } just runs
            every { saveOrderPort.save(any()) } answers { firstArg() }

            val result = orderService.createOrder(command)

            result.status shouldBe OrderStatus.PENDING
            verify { inventoryPort.deduct(any()) }
            verify { saveOrderPort.save(any()) }
            verify { orderEventPublisher.publish(any()) }
        }
    }

    describe("cancelOrder()") {
        it("should cancel order and restore inventory") {
            val orderId = UUID.randomUUID()
            val existingOrder = Order.restore(
                id = com.example.order.application.domain.OrderId.from(orderId),
                customerId = CustomerId.from(customerId),
                items = listOf(
                    OrderItem(
                        productId = UUID.randomUUID(),
                        productName = "Product A",
                        quantity = 1,
                        unitPrice = Money.of(5000L),
                    )
                ),
                status = OrderStatus.PENDING,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )

            every { loadOrderPort.findById(orderId) } returns existingOrder
            every { saveOrderPort.save(any()) } answers { firstArg() }
            every { inventoryPort.restore(any()) } just runs

            val result = orderService.cancelOrder(CancelOrderCommand(orderId = orderId))

            result.status shouldBe OrderStatus.CANCELLED
            verify { inventoryPort.restore(any()) }
        }

        it("should throw when order not found") {
            val orderId = UUID.randomUUID()
            every { loadOrderPort.findById(orderId) } returns null

            shouldThrow<BusinessException> {
                orderService.cancelOrder(CancelOrderCommand(orderId = orderId))
            }
        }
    }
})
```

**Step 3: 테스트 실행**

```bash
./gradlew :order-application:test
```
Expected: All tests PASS

---

## Task 7: order-infra 모듈 - JPA Persistence Adapter

**Files:**
- Create: `order-infra/build.gradle.kts`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/persistence/entity/OrderJpaEntity.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/persistence/entity/OrderItemJpaEntity.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/persistence/repository/OrderJpaRepository.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/persistence/mapper/OrderMapper.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/persistence/OrderPersistenceAdapter.kt`

**Step 1: build.gradle.kts**

```kotlin
// order-infra/build.gradle.kts
plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
    id("io.spring.dependency-management")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:3.4.2")
    }
}

// JPA entity는 open class여야 하므로 all-open 설정
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

dependencies {
    implementation(project(":order-support"))
    implementation(project(":order-application"))

    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.kafka:spring-kafka")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:postgresql:1.20.4")
    testImplementation("io.kotest:kotest-runner-junit5:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
}
```

**Step 2: OrderJpaEntity.kt**

```kotlin
package com.example.order.infra.persistence.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

@Entity
@Table(name = "orders")
class OrderJpaEntity(
    @Id
    val id: UUID,

    @Column(nullable = false)
    val customerId: UUID,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: OrderStatusJpa,

    @Column(nullable = false, precision = 19, scale = 2)
    val totalAmount: BigDecimal,

    @Column(nullable = false, length = 10)
    val currency: String,

    @Column(nullable = false)
    val createdAt: LocalDateTime,

    @Column(nullable = false)
    var updatedAt: LocalDateTime,

    @OneToMany(
        mappedBy = "order",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    val items: MutableList<OrderItemJpaEntity> = mutableListOf(),
)

enum class OrderStatusJpa {
    PENDING, CONFIRMED, CANCELLED
}
```

**Step 3: OrderItemJpaEntity.kt**

```kotlin
package com.example.order.infra.persistence.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.util.UUID

@Entity
@Table(name = "order_items")
class OrderItemJpaEntity(
    @Id
    val id: UUID,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    val order: OrderJpaEntity,

    @Column(nullable = false)
    val productId: UUID,

    @Column(nullable = false, length = 200)
    val productName: String,

    @Column(nullable = false)
    val quantity: Int,

    @Column(nullable = false, precision = 19, scale = 2)
    val unitPrice: BigDecimal,

    @Column(nullable = false, length = 10)
    val currency: String,
)
```

**Step 4: OrderJpaRepository.kt**

```kotlin
package com.example.order.infra.persistence.repository

import com.example.order.infra.persistence.entity.OrderJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderJpaRepository : JpaRepository<OrderJpaEntity, UUID>
```

**Step 5: OrderMapper.kt**

```kotlin
package com.example.order.infra.persistence.mapper

import com.example.order.application.domain.CustomerId
import com.example.order.application.domain.Money
import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderId
import com.example.order.application.domain.OrderItem
import com.example.order.application.domain.OrderStatus
import com.example.order.infra.persistence.entity.OrderItemJpaEntity
import com.example.order.infra.persistence.entity.OrderJpaEntity
import com.example.order.infra.persistence.entity.OrderStatusJpa
import org.springframework.stereotype.Component

@Component
class OrderMapper {

    fun toDomain(entity: OrderJpaEntity): Order {
        return Order.restore(
            id = OrderId.from(entity.id),
            customerId = CustomerId.from(entity.customerId),
            items = entity.items.map { toDomainItem(it) },
            status = OrderStatus.valueOf(entity.status.name),
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
        )
    }

    fun toEntity(order: Order): OrderJpaEntity {
        val entity = OrderJpaEntity(
            id = order.id.value,
            customerId = order.customerId.value,
            status = OrderStatusJpa.valueOf(order.status.name),
            totalAmount = order.totalAmount.amount,
            currency = order.totalAmount.currency,
            createdAt = order.createdAt,
            updatedAt = order.updatedAt,
        )
        order.items.forEach { item ->
            entity.items.add(
                OrderItemJpaEntity(
                    id = item.id,
                    order = entity,
                    productId = item.productId,
                    productName = item.productName,
                    quantity = item.quantity,
                    unitPrice = item.unitPrice.amount,
                    currency = item.unitPrice.currency,
                )
            )
        }
        return entity
    }

    private fun toDomainItem(entity: OrderItemJpaEntity): OrderItem {
        return OrderItem(
            id = entity.id,
            productId = entity.productId,
            productName = entity.productName,
            quantity = entity.quantity,
            unitPrice = Money.of(entity.unitPrice, entity.currency),
        )
    }
}
```

**Step 6: OrderPersistenceAdapter.kt**

```kotlin
package com.example.order.infra.persistence

import com.example.order.application.domain.Order
import com.example.order.application.port.out.LoadOrderPort
import com.example.order.application.port.out.SaveOrderPort
import com.example.order.infra.persistence.mapper.OrderMapper
import com.example.order.infra.persistence.repository.OrderJpaRepository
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
```

---

## Task 8: order-infra 모듈 - Kafka Event Publisher & 외부 어댑터

**Files:**
- Create: `order-infra/src/main/kotlin/com/example/order/infra/messaging/event/OrderEventMessage.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/messaging/KafkaOrderEventPublisher.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/payment/PaymentGatewayAdapter.kt`
- Create: `order-infra/src/main/kotlin/com/example/order/infra/inventory/InventoryAdapter.kt`

**Step 1: OrderEventMessage.kt**

```kotlin
package com.example.order.infra.messaging.event

import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

sealed class OrderEventMessage {
    abstract val eventType: String
    abstract val orderId: UUID
    abstract val occurredAt: LocalDateTime

    data class OrderCreated(
        override val orderId: UUID,
        val customerId: UUID,
        val items: List<OrderItemMessage>,
        override val occurredAt: LocalDateTime = LocalDateTime.now(),
    ) : OrderEventMessage() {
        override val eventType: String = "ORDER_CREATED"
    }

    data class OrderApproved(
        override val orderId: UUID,
        val customerId: UUID,
        val totalAmount: BigDecimal,
        val currency: String,
        override val occurredAt: LocalDateTime = LocalDateTime.now(),
    ) : OrderEventMessage() {
        override val eventType: String = "ORDER_APPROVED"
    }

    data class OrderCancelled(
        override val orderId: UUID,
        val customerId: UUID,
        override val occurredAt: LocalDateTime = LocalDateTime.now(),
    ) : OrderEventMessage() {
        override val eventType: String = "ORDER_CANCELLED"
    }
}

data class OrderItemMessage(
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
)
```

**Step 2: KafkaOrderEventPublisher.kt**

```kotlin
package com.example.order.infra.messaging

import com.example.order.application.domain.OrderDomainEvent
import com.example.order.application.port.out.OrderEventPublisher
import com.example.order.infra.messaging.event.OrderEventMessage
import com.example.order.infra.messaging.event.OrderItemMessage
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component

@Component
class KafkaOrderEventPublisher(
    private val kafkaTemplate: KafkaTemplate<String, Any>,
) : OrderEventPublisher {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(event: OrderDomainEvent) {
        val (topic, message) = when (event) {
            is OrderDomainEvent.Created -> TOPIC_ORDER_CREATED to OrderEventMessage.OrderCreated(
                orderId = event.orderId.value,
                customerId = event.customerId.value,
                items = event.items.map {
                    OrderItemMessage(
                        productId = it.productId,
                        productName = it.productName,
                        quantity = it.quantity,
                        unitPrice = it.unitPrice.amount,
                    )
                },
                occurredAt = event.occurredAt,
            )
            is OrderDomainEvent.Approved -> TOPIC_ORDER_APPROVED to OrderEventMessage.OrderApproved(
                orderId = event.orderId.value,
                customerId = event.customerId.value,
                totalAmount = event.totalAmount.amount,
                currency = event.totalAmount.currency,
                occurredAt = event.occurredAt,
            )
            is OrderDomainEvent.Cancelled -> TOPIC_ORDER_CANCELLED to OrderEventMessage.OrderCancelled(
                orderId = event.orderId.value,
                customerId = event.customerId.value,
                occurredAt = event.occurredAt,
            )
        }

        kafkaTemplate.send(topic, event.orderId.value.toString(), message)
            .whenComplete { result, ex ->
                if (ex != null) {
                    log.error("Failed to publish event type={}, orderId={}", event::class.simpleName, event.orderId, ex)
                } else {
                    log.info("Published event type={} to topic={}, offset={}", event::class.simpleName, topic, result.recordMetadata.offset())
                }
            }
    }

    companion object {
        const val TOPIC_ORDER_CREATED = "order.created"
        const val TOPIC_ORDER_APPROVED = "order.approved"
        const val TOPIC_ORDER_CANCELLED = "order.cancelled"
    }
}
```

**Step 3: PaymentGatewayAdapter.kt (Mock)**

```kotlin
package com.example.order.infra.payment

import com.example.order.application.port.out.PaymentPort
import com.example.order.application.port.out.PaymentResult
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.util.UUID

@Component
class PaymentGatewayAdapter : PaymentPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun requestPayment(orderId: UUID, amount: BigDecimal, currency: String): PaymentResult {
        log.info("Requesting payment for orderId={}, amount={} {}", orderId, amount, currency)
        // TODO: integrate with actual payment gateway
        return PaymentResult(
            paymentId = UUID.randomUUID().toString(),
            success = true,
        )
    }
}
```

**Step 4: InventoryAdapter.kt (Mock)**

```kotlin
package com.example.order.infra.inventory

import com.example.order.application.port.out.InventoryItem
import com.example.order.application.port.out.InventoryPort
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class InventoryAdapter : InventoryPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun deduct(items: List<InventoryItem>) {
        items.forEach { item ->
            log.info("Deducting inventory - productId={}, quantity={}", item.productId, item.quantity)
        }
        // TODO: integrate with actual inventory service
    }

    override fun restore(items: List<InventoryItem>) {
        items.forEach { item ->
            log.info("Restoring inventory - productId={}, quantity={}", item.productId, item.quantity)
        }
        // TODO: integrate with actual inventory service
    }
}
```

---

## Task 9: order-adapter 모듈 - REST Controller & Kafka Consumer

**Files:**
- Create: `order-adapter/build.gradle.kts`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/in/web/dto/CreateOrderRequest.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/in/web/dto/OrderResponse.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/in/web/OrderController.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/in/web/OrderControllerAdvice.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/in/messaging/PaymentCompletedConsumer.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/config/OrderServiceConfig.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/config/WebConfig.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/adapter/config/KafkaConfig.kt`
- Create: `order-adapter/src/main/kotlin/com/example/order/OrderApplication.kt`
- Create: `order-adapter/src/main/resources/application.yml`

**Step 1: build.gradle.kts**

```kotlin
// order-adapter/build.gradle.kts
plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

dependencies {
    implementation(project(":order-support"))
    implementation(project(":order-application"))
    implementation(project(":order-infra"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.kafka:spring-kafka")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.3")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("io.mockk:mockk:1.14.0")
    testImplementation("com.ninja-squad:springmockk:4.0.2")
    testImplementation("io.kotest:kotest-runner-junit5:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
}
```

**Step 2: CreateOrderRequest.kt**

```kotlin
package com.example.order.adapter.`in`.web.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import java.math.BigDecimal
import java.util.UUID

data class CreateOrderRequest(
    val customerId: UUID,
    @field:NotEmpty(message = "Items must not be empty")
    @field:Valid
    val items: List<OrderItemRequest>,
)

data class OrderItemRequest(
    val productId: UUID,
    @field:NotBlank(message = "Product name must not be blank")
    val productName: String,
    @field:Min(value = 1, message = "Quantity must be at least 1")
    val quantity: Int,
    val unitPrice: BigDecimal,
)
```

**Step 3: OrderResponse.kt**

```kotlin
package com.example.order.adapter.`in`.web.dto

import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderItem
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

data class OrderResponse(
    val orderId: UUID,
    val customerId: UUID,
    val status: String,
    val items: List<OrderItemResponse>,
    val totalAmount: BigDecimal,
    val currency: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    companion object {
        fun from(order: Order): OrderResponse = OrderResponse(
            orderId = order.id.value,
            customerId = order.customerId.value,
            status = order.status.name,
            items = order.items.map { OrderItemResponse.from(it) },
            totalAmount = order.totalAmount.amount,
            currency = order.totalAmount.currency,
            createdAt = order.createdAt,
            updatedAt = order.updatedAt,
        )
    }
}

data class OrderItemResponse(
    val productId: UUID,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val totalPrice: BigDecimal,
) {
    companion object {
        fun from(item: OrderItem): OrderItemResponse = OrderItemResponse(
            productId = item.productId,
            productName = item.productName,
            quantity = item.quantity,
            unitPrice = item.unitPrice.amount,
            totalPrice = item.totalPrice.amount,
        )
    }
}
```

**Step 4: OrderController.kt**

```kotlin
package com.example.order.adapter.`in`.web

import com.example.order.adapter.`in`.web.dto.CreateOrderRequest
import com.example.order.adapter.`in`.web.dto.OrderResponse
import com.example.order.application.port.`in`.ApproveOrderCommand
import com.example.order.application.port.`in`.ApproveOrderUseCase
import com.example.order.application.port.`in`.CancelOrderCommand
import com.example.order.application.port.`in`.CancelOrderUseCase
import com.example.order.application.port.`in`.CreateOrderCommand
import com.example.order.application.port.`in`.CreateOrderUseCase
import com.example.order.application.port.`in`.GetOrderQuery
import com.example.order.application.port.`in`.OrderItemCommand
import com.example.support.logging.TraceFilter
import com.example.support.response.ApiResponse
import jakarta.validation.Valid
import org.slf4j.MDC
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/orders")
class OrderController(
    private val createOrderUseCase: CreateOrderUseCase,
    private val approveOrderUseCase: ApproveOrderUseCase,
    private val cancelOrderUseCase: CancelOrderUseCase,
    private val getOrderQuery: GetOrderQuery,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createOrder(
        @RequestBody @Valid request: CreateOrderRequest,
    ): ApiResponse<OrderResponse> {
        val order = createOrderUseCase.createOrder(
            CreateOrderCommand(
                customerId = request.customerId,
                items = request.items.map {
                    OrderItemCommand(
                        productId = it.productId,
                        productName = it.productName,
                        quantity = it.quantity,
                        unitPrice = it.unitPrice,
                    )
                },
            )
        )
        return ApiResponse.success(OrderResponse.from(order), traceId())
    }

    @GetMapping("/{orderId}")
    fun getOrder(@PathVariable orderId: UUID): ApiResponse<OrderResponse> {
        val order = getOrderQuery.getOrder(orderId)
        return ApiResponse.success(OrderResponse.from(order), traceId())
    }

    @PostMapping("/{orderId}/approve")
    fun approveOrder(@PathVariable orderId: UUID): ApiResponse<OrderResponse> {
        val order = approveOrderUseCase.approveOrder(ApproveOrderCommand(orderId = orderId))
        return ApiResponse.success(OrderResponse.from(order), traceId())
    }

    @PostMapping("/{orderId}/cancel")
    fun cancelOrder(@PathVariable orderId: UUID): ApiResponse<OrderResponse> {
        val order = cancelOrderUseCase.cancelOrder(CancelOrderCommand(orderId = orderId))
        return ApiResponse.success(OrderResponse.from(order), traceId())
    }

    private fun traceId(): String? = MDC.get(TraceFilter.TRACE_ID_MDC_KEY)
}
```

**Step 5: OrderControllerAdvice.kt**

```kotlin
package com.example.order.adapter.`in`.web

import com.example.support.exception.BusinessException
import com.example.support.logging.TraceFilter
import com.example.support.response.ApiResponse
import com.example.support.response.ErrorResponse
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.http.HttpStatus
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class OrderControllerAdvice {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(BusinessException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleBusinessException(e: BusinessException): ApiResponse<Nothing> {
        log.warn("BusinessException: code={}, message={}", e.errorCode.code, e.message)
        return ApiResponse.error(
            ErrorResponse(code = e.errorCode.code, message = e.message ?: e.errorCode.message),
            traceId = MDC.get(TraceFilter.TRACE_ID_MDC_KEY),
        )
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleValidationException(e: MethodArgumentNotValidException): ApiResponse<Nothing> {
        val message = e.bindingResult.fieldErrors.firstOrNull()?.defaultMessage ?: "Validation failed"
        return ApiResponse.error(
            ErrorResponse(code = "VALIDATION_ERROR", message = message),
            traceId = MDC.get(TraceFilter.TRACE_ID_MDC_KEY),
        )
    }

    @ExceptionHandler(Exception::class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    fun handleException(e: Exception): ApiResponse<Nothing> {
        log.error("Unexpected error", e)
        return ApiResponse.error(
            ErrorResponse(code = "INTERNAL_ERROR", message = "Internal server error"),
            traceId = MDC.get(TraceFilter.TRACE_ID_MDC_KEY),
        )
    }
}
```

**Step 6: PaymentCompletedConsumer.kt**

```kotlin
package com.example.order.adapter.`in`.messaging

import com.example.order.application.port.`in`.ApproveOrderCommand
import com.example.order.application.port.`in`.ApproveOrderUseCase
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PaymentCompletedConsumer(
    private val approveOrderUseCase: ApproveOrderUseCase,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @KafkaListener(topics = ["payment.completed"], groupId = "order-service")
    fun consume(message: PaymentCompletedMessage) {
        log.info("Received payment.completed event: orderId={}, paymentId={}", message.orderId, message.paymentId)
        approveOrderUseCase.approveOrder(ApproveOrderCommand(orderId = message.orderId))
    }
}

data class PaymentCompletedMessage(
    val orderId: UUID,
    val paymentId: String,
)
```

**Step 7: OrderServiceConfig.kt**

```kotlin
package com.example.order.adapter.config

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
```

**Step 8: WebConfig.kt**

```kotlin
package com.example.order.adapter.config

import com.example.support.logging.TraceFilter
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class WebConfig {

    @Bean
    fun traceFilter(): FilterRegistrationBean<TraceFilter> {
        val registration = FilterRegistrationBean(TraceFilter())
        registration.addUrlPatterns("/api/*")
        registration.order = 1
        return registration
    }
}
```

**Step 9: KafkaConfig.kt**

```kotlin
package com.example.order.adapter.config

import com.fasterxml.jackson.databind.ObjectMapper
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.common.serialization.StringSerializer
import org.springframework.boot.autoconfigure.kafka.KafkaProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.core.DefaultKafkaProducerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.core.ProducerFactory
import org.springframework.kafka.support.serializer.JsonSerializer

@Configuration
class KafkaConfig(private val kafkaProperties: KafkaProperties) {

    @Bean
    fun producerFactory(objectMapper: ObjectMapper): ProducerFactory<String, Any> {
        val props = kafkaProperties.buildProducerProperties(null).toMutableMap<String, Any>()
        props[ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG] = StringSerializer::class.java
        props[ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG] = JsonSerializer::class.java
        return DefaultKafkaProducerFactory(props, StringSerializer(), JsonSerializer(objectMapper))
    }

    @Bean
    fun kafkaTemplate(producerFactory: ProducerFactory<String, Any>): KafkaTemplate<String, Any> =
        KafkaTemplate(producerFactory)
}
```

**Step 10: OrderApplication.kt**

```kotlin
package com.example.order

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.example"])
class OrderApplication

fun main(args: Array<String>) {
    runApplication<OrderApplication>(*args)
}
```

**Step 11: application.yml**

```yaml
spring:
  application:
    name: order-service

  datasource:
    url: jdbc:postgresql://localhost:5432/orderdb
    username: order_user
    password: order_pass
    driver-class-name: org.postgresql.Driver

  jpa:
    hibernate:
      ddl-auto: create-drop  # dev only; use validate + Flyway in production
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
        format_sql: true
    show-sql: false

  kafka:
    bootstrap-servers: localhost:9092
    consumer:
      group-id: order-service
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
      properties:
        spring.json.trusted.packages: "com.example.*"
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer

  jackson:
    serialization:
      write-dates-as-timestamps: false

springdoc:
  api-docs:
    path: /api-docs
  swagger-ui:
    path: /swagger-ui.html

logging:
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] [traceId=%X{traceId}] %-5level %logger{36} - %msg%n"
  level:
    com.example: DEBUG
    org.hibernate.SQL: DEBUG
```

---

## Task 10: Controller 슬라이스 테스트

**Files:**
- Create: `order-adapter/src/test/kotlin/com/example/order/adapter/in/web/OrderControllerTest.kt`

**Step 1: OrderControllerTest.kt**

```kotlin
package com.example.order.adapter.`in`.web

import com.example.order.adapter.`in`.web.dto.CreateOrderRequest
import com.example.order.adapter.`in`.web.dto.OrderItemRequest
import com.example.order.application.domain.CustomerId
import com.example.order.application.domain.Money
import com.example.order.application.domain.Order
import com.example.order.application.domain.OrderItem
import com.example.order.application.domain.OrderStatus
import com.example.order.application.port.`in`.ApproveOrderUseCase
import com.example.order.application.port.`in`.CancelOrderUseCase
import com.example.order.application.port.`in`.CreateOrderUseCase
import com.example.order.application.port.`in`.GetOrderQuery
import com.fasterxml.jackson.databind.ObjectMapper
import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.get
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

@WebMvcTest(OrderController::class)
@Import(OrderControllerAdvice::class)
class OrderControllerTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    @MockkBean
    lateinit var createOrderUseCase: CreateOrderUseCase

    @MockkBean
    lateinit var approveOrderUseCase: ApproveOrderUseCase

    @MockkBean
    lateinit var cancelOrderUseCase: CancelOrderUseCase

    @MockkBean
    lateinit var getOrderQuery: GetOrderQuery

    private fun sampleOrder(status: OrderStatus = OrderStatus.PENDING): Order {
        return Order.restore(
            id = com.example.order.application.domain.OrderId.generate(),
            customerId = CustomerId.from(UUID.randomUUID()),
            items = listOf(
                OrderItem(
                    productId = UUID.randomUUID(),
                    productName = "Product A",
                    quantity = 2,
                    unitPrice = Money.of(10_000L),
                )
            ),
            status = status,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now(),
        )
    }

    @Test
    fun `POST orders - should return 201 with created order`() {
        val order = sampleOrder()
        every { createOrderUseCase.createOrder(any()) } returns order

        val request = CreateOrderRequest(
            customerId = UUID.randomUUID(),
            items = listOf(
                OrderItemRequest(
                    productId = UUID.randomUUID(),
                    productName = "Product A",
                    quantity = 2,
                    unitPrice = BigDecimal("10000"),
                )
            ),
        )

        mockMvc.post("/api/v1/orders") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.status") { value("PENDING") }
        }
    }

    @Test
    fun `POST orders - should return 400 when items are empty`() {
        val request = CreateOrderRequest(
            customerId = UUID.randomUUID(),
            items = emptyList(),
        )

        mockMvc.post("/api/v1/orders") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.success") { value(false) }
        }
    }
}
```

**Step 2: 테스트 실행**

```bash
./gradlew :order-adapter:test
```
Expected: All tests PASS

---

## Task 11: 빌드 검증 & 최종 확인

**Step 1: 전체 빌드**

```bash
./gradlew build -x test
```
Expected: BUILD SUCCESSFUL

**Step 2: 전체 테스트**

```bash
./gradlew test
```
Expected: All tests PASS

**Step 3: Docker Compose 실행**

```bash
docker-compose up -d
```
Expected: postgres, zookeeper, kafka 컨테이너 시작

**Step 4: 앱 실행**

```bash
./gradlew :order-adapter:bootRun
```
Expected: Spring Boot 앱 시작 (port 8080)

**Step 5: Swagger UI 확인**

브라우저에서: `http://localhost:8080/swagger-ui.html`

**Step 6: API 테스트 (curl)**

```bash
# 주문 생성
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "550e8400-e29b-41d4-a716-446655440000",
    "items": [
      {
        "productId": "550e8400-e29b-41d4-a716-446655440001",
        "productName": "Product A",
        "quantity": 2,
        "unitPrice": 10000
      }
    ]
  }'
```

---

## 최종 디렉토리 구조 요약

```
hexagonal/
├── settings.gradle.kts
├── build.gradle.kts
├── docker-compose.yml
├── .gitignore
├── docs/plans/
│
├── order-support/
│   └── src/main/kotlin/com/example/support/
│       ├── exception/{ErrorCode,BusinessException}.kt
│       ├── logging/TraceFilter.kt
│       └── response/{ApiResponse,ErrorResponse}.kt
│
├── order-application/
│   └── src/main/kotlin/com/example/order/application/
│       ├── domain/{Order,OrderItem,OrderStatus,Money,OrderId,CustomerId,OrderDomainEvent}.kt
│       ├── port/
│       │   ├── in/{CreateOrderUseCase,ApproveOrderUseCase,CancelOrderUseCase,GetOrderQuery}.kt
│       │   └── out/{SaveOrderPort,LoadOrderPort,PaymentPort,InventoryPort,OrderEventPublisher}.kt
│       └── service/OrderService.kt
│
├── order-infra/
│   └── src/main/kotlin/com/example/order/infra/
│       ├── persistence/{entity,repository,mapper,OrderPersistenceAdapter}.kt
│       ├── messaging/{event/OrderEventMessage,KafkaOrderEventPublisher}.kt
│       ├── payment/PaymentGatewayAdapter.kt
│       └── inventory/InventoryAdapter.kt
│
└── order-adapter/
    ├── src/main/kotlin/com/example/order/
    │   ├── adapter/
    │   │   ├── in/web/{OrderController,OrderControllerAdvice,dto/}.kt
    │   │   ├── in/messaging/PaymentCompletedConsumer.kt
    │   │   └── config/{OrderServiceConfig,WebConfig,KafkaConfig}.kt
    │   └── OrderApplication.kt
    └── src/main/resources/application.yml
```
