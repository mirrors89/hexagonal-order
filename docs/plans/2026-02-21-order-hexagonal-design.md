# Order Hexagonal Architecture Design
Date: 2026-02-21

## Tech Stack
- Kotlin 2.x + Spring Boot 3.x + Gradle Kotlin DSL (Multi-Module)
- PostgreSQL + Spring Data JPA + Hibernate
- Apache Kafka (Spring Kafka)
- Springdoc OpenAPI 3 (Swagger UI)
- JUnit 5 + Kotest + Mockk + Testcontainers

## Module Structure

```
hexagonal/
├── settings.gradle.kts
├── build.gradle.kts          # root config
├── order-support/            # common utils - no dependencies
├── order-application/        # domain + port interfaces + services
├── order-infra/              # secondary adapters (JPA, Kafka, external APIs)
└── order-adapter/            # primary adapters (REST, Kafka Consumer) + Spring Boot main
```

## Module Dependency Direction

```
order-adapter ──▶ order-application ──▶ order-support
      │                                        ▲
      └─────────▶ order-infra ────────────────┘
```

## Domain Model

### Order Aggregate
- `OrderId` (UUID Value Object)
- `CustomerId` (UUID Value Object)
- `OrderItem` list (min 1)
- `Money` Value Object (BigDecimal + currency)
- `OrderStatus`: PENDING → CONFIRMED / CANCELLED

### State Flow
```
[PENDING] ──approve──▶ [CONFIRMED]
    └──cancel──▶ [CANCELLED]
```

### Business Rules
- Items must have at least 1
- Money cannot be negative
- CONFIRMED orders cannot be cancelled
- Domain events collected inside Order, published by Service

## Port Interfaces

### Inbound Ports (port/in)
- `CreateOrderUseCase`
- `ApproveOrderUseCase`
- `CancelOrderUseCase`

### Outbound Ports (port/out)
- `SaveOrderPort`
- `LoadOrderPort`
- `PaymentPort` (external payment gateway)
- `InventoryPort` (stock management)
- `OrderEventPublisher` (Kafka event publishing)

## REST API

```
POST   /api/v1/orders                      # Create order
GET    /api/v1/orders/{orderId}            # Get order
POST   /api/v1/orders/{orderId}/approve    # Approve order
POST   /api/v1/orders/{orderId}/cancel     # Cancel order
```

### Common Response (ApiResponse<T>)
```json
{
  "success": true,
  "data": { ... },
  "error": null,
  "traceId": "uuid"
}
```

## Kafka Topics

### Producer (order-infra)
- `order.created` - Order 생성 시
- `order.approved` - 결제 완료 시
- `order.cancelled` - 취소 시

### Consumer (order-adapter)
- `payment.completed` - 결제 시스템으로부터 결제 완료 수신 → Order CONFIRMED

## Support Module
- `BusinessException` + `ErrorCode` enum
- `ApiResponse<T>` wrapper
- MDC Tracing (`X-Trace-Id` header → MDC → log + response)
- `TraceFilter` (OncePerRequestFilter)

## Test Strategy
| Layer       | Tool                          | Strategy                         |
|-------------|-------------------------------|----------------------------------|
| Domain      | JUnit5 + Kotest               | Pure unit tests                  |
| Service     | Mockk                         | Port mock injection              |
| Controller  | MockMvc                       | Slice test (@WebMvcTest)         |
| JPA         | Testcontainers (PostgreSQL)   | Real DB integration test         |
| Kafka       | Embedded Kafka                | Message publish/consume verify   |
