# 헥사고날 아키텍처 발표 - Gamma 콘텐츠

> Gamma 앱에서 "Import" → "Paste markdown" 또는 "Generate with AI" 프롬프트로 활용

---

## 사용 방법

1. Gamma 앱 접속
2. "New presentation" → "Paste in text"
3. 아래 `--- SLIDE CONTENT ---` 이하 내용을 붙여넣기
4. 테마와 레이아웃 선택 후 생성

---

--- SLIDE CONTENT ---

# 헥사고날 아키텍처
## 주문 도메인으로 배우는 Port & Adapter 패턴

Kotlin + Spring Boot 실전 적용기

---

# 목차

1. 레이어드 아키텍처의 한계
2. 헥사고날 아키텍처란?
3. 모듈 구조와 의존성 방향 (핵심)
4. 각 모듈의 역할 — support / application / infra / adapter
5. 코드로 보는 각 레이어
6. 테스트 전략
7. 정리 & Q&A

---

# 🚨 익숙한 문제들

- Controller → Service → Repository 순서의 **레이어드 아키텍처**
- 처음엔 깔끔하지만... 시간이 지나면?

```
OrderController
    └── OrderService
            └── OrderRepository (JPA에 강하게 결합)
                    └── OrderEntity (DB 스키마가 도메인)
```

**핵심 문제: 비즈니스 로직이 DB에 끌려다닌다**

---

# 레이어드 아키텍처의 세 가지 고통

**1. 테스트가 어렵다**
- Repository 없이 Service를 테스트할 수 없음
- 단위 테스트가 사실상 통합 테스트

**2. 기술 교체가 두렵다**
- JPA → MyBatis 교체 시 Service 코드도 변경
- Kafka → RabbitMQ 교체 시 전 레이어 영향

**3. 도메인이 인프라에 오염된다**
- `@Entity`, `@Column` 어노테이션이 도메인 객체에 침투
- 비즈니스 규칙보다 JPA 제약이 우선

---

# 의존성 방향이 왜 문제인가?

```
[도메인] ──의존──> [JPA Repository] ──>[PostgreSQL]
```

- 도메인(핵심)이 인프라(세부사항)를 알고 있음
- **변화에 취약한 것이 변화에 둔감해야 할 것에 의존**
- 로버트 마틴의 DIP(의존성 역전 원칙) 위반

---

# 해결책: 의존성을 역전하라

```
[도메인] <──의존──  [JPA Adapter]
    │                     │
    └── 인터페이스 정의       └── 인터페이스 구현
         (Port)                (Adapter)
```

- 도메인이 인터페이스(Port)를 정의
- 인프라(Adapter)가 그 인터페이스를 구현
- **핵심이 세부사항을 모른다**

---

# 헥사고날 아키텍처란?

> "애플리케이션을 외부 세계로부터 격리하라"
> — Alistair Cockburn (2005)

**핵심 아이디어**

- 애플리케이션은 **육각형(헥사곤)** 안에 있다
- 외부 세계와는 오직 **Port**를 통해서만 소통
- Port를 실제로 연결하는 것이 **Adapter**

**별칭**: Port & Adapter Architecture

---

# Port와 Adapter 정의

## Port (인터페이스)

| 종류 | 방향 | 역할 |
|------|------|------|
| **Inbound Port** | 외부 → 앱 | UseCase 인터페이스 |
| **Outbound Port** | 앱 → 외부 | Repository, 외부 API 인터페이스 |

## Adapter (구현체)

| 종류 | 방향 | 예시 |
|------|------|------|
| **Primary Adapter** | 외부 → 앱 | REST Controller, Kafka Consumer |
| **Secondary Adapter** | 앱 → 외부 | JPA, Redis, Kafka Producer |

---

# 헥사고날 다이어그램

```
                  [REST Controller]  [Kafka Consumer]
                        │                  │
                  (Inbound Port)    (Inbound Port)
                        │                  │
            ┌───────────▼──────────────────▼──────────┐
            │                                          │
            │          Application (Domain)            │
            │                                          │
            │  Order ←── OrderService ──→ Port/out    │
            │                                          │
            └──────────────────┬───────────────────────┘
                               │
                    (Outbound Port)
                    │           │           │
              [JPA Adapter] [Kafka] [External API]
              [PostgreSQL]  [Topic]  [Payment/Inventory]
```

---

# 이 프로젝트의 모듈 구조

```
hexagonal/
├── order-support/        # 공통 유틸리티 (의존성 없음)
├── order-application/    # 도메인 + Port 인터페이스 + Service
├── order-infra/          # Secondary Adapter (JPA, Kafka, Redis)
│   ├── jpa/
│   ├── kafka/
│   └── redis/
└── order-adapter/        # Primary Adapter + Spring Boot 진입점
    ├── api/              # REST API 서버
    ├── admin/            # 어드민 서버
    └── batch/            # 배치 서버
```

**4개 모듈 = 역할에 따른 명확한 경계**

---

# 각 모듈이 하는 일 - 큰 그림

```
┌─────────────────────────────────────────────────────┐
│  order-adapter   │  "문을 여는 사람"                  │
│                  │  외부 요청(HTTP/Kafka)을 받아서     │
│                  │  UseCase를 호출하는 진입점          │
├─────────────────────────────────────────────────────┤
│  order-application│ "핵심 두뇌"                      │
│                  │  비즈니스 규칙과 도메인 모델.        │
│                  │  기술을 모른다. 순수 Kotlin         │
├─────────────────────────────────────────────────────┤
│  order-infra     │  "손과 발"                        │
│                  │  DB 저장, Kafka 발행, Redis 캐시.  │
│                  │  application의 Port를 구현          │
├─────────────────────────────────────────────────────┤
│  order-support   │  "공용 도구함"                     │
│                  │  예외, 공통 응답, 로깅 등            │
│                  │  누구나 의존할 수 있는 기반          │
└─────────────────────────────────────────────────────┘
```

---

# order-support: 공용 도구함

**"모든 모듈이 공통으로 쓰는 기반 코드"**

- `BusinessException` + `ErrorCode` — 도메인 예외 표준화
- `ApiResponse<T>` — HTTP 응답 래퍼 형식 통일
- `TraceFilter` — `X-Trace-Id` 헤더를 MDC에 전파, 로그 추적

**특징**
- 다른 어떤 모듈에도 의존하지 않음
- 가장 먼저 컴파일되는 모듈
- 비즈니스 로직 없음. 순수 인프라 공통 코드

```
order-support
    └── exception/   BusinessException, ErrorCode
    └── response/    ApiResponse<T>
    └── logging/     TraceFilter
```

---

# order-application: 핵심 두뇌

**"비즈니스가 무엇인지 정의하는 곳"**

- `domain/` — Order, Money, OrderItem 등 도메인 모델
- `port/in/` — "무엇을 할 수 있나" UseCase 인터페이스 정의
- `port/out/` — "무엇이 필요한가" 외부 의존 인터페이스 정의
- `service/` — UseCase를 구현하는 비즈니스 흐름

**특징**
- Spring, JPA, Kafka 의존성 없음
- `order-support`만 의존
- 인터페이스만 알고, 구현체는 모름 (DI로 주입)

```
"재고를 차감해야 한다" → InventoryPort 인터페이스 호출
"어떻게 차감하는지"   → 모름. 그건 infra가 알아서
```

---

# order-infra: 손과 발

**"application이 필요하다고 선언한 것을 실제로 해주는 곳"**

- `jpa/` — `SaveOrderPort`, `LoadOrderPort` 구현 (PostgreSQL)
- `kafka/` — `OrderEventPublisher` 구현 (Kafka 발행)
- `redis/` — `OrderCacheAdapter` 구현 (캐시)

**특징**
- `order-application`의 Port 인터페이스를 구현
- 기술이 바뀌면 여기만 교체
- Domain 객체와 JPA Entity를 Mapper로 변환

```
application이 말한다: "주문을 저장해줘 (SaveOrderPort)"
infra가 응답한다:    "JPA로 PostgreSQL에 저장할게"
```

---

# order-adapter: 문을 여는 사람

**"외부 세계와 application을 연결하는 진입점"**

- `api/` — REST API 서버, HTTP 요청 → UseCase 호출
- `admin/` — 어드민 서버, 동일 UseCase 재사용
- `batch/` — 배치 서버, 스케줄 작업

**특징**
- Spring Boot `@SpringBootApplication` 진입점
- `OrderServiceConfig`에서 Bean 조립 (DI 설정)
- 같은 `order-application`을 서로 다른 환경에서 재사용

```
HTTP POST /orders
    → OrderController (adapter)
        → CreateOrderUseCase (application)
            → OrderService 실행
                → SaveOrderPort (infra가 구현)
```

---

# 모듈 의존성 방향 (핵심)

```
order-adapter ──▶ order-application ──▶ order-support
      │                                       ▲
      └──────────▶ order-infra ───────────────┘
```

## 규칙

- `order-application`은 **어디에도 의존하지 않는다** (order-support 제외)
- `order-infra`는 `order-application`의 Port를 **구현**한다
- `order-adapter`는 `order-application`의 UseCase를 **호출**한다
- **화살표가 항상 도메인을 향한다**

---

# 의존성 방향 — Gradle로 증명하기

**order-application/build.gradle.kts**
```kotlin
plugins {
    kotlin("jvm")          // Spring 플러그인 없음!
}

dependencies {
    implementation(project(":order-support"))  // 딱 하나
    // JPA 없음, Kafka 없음, Spring Boot 없음
}
```

> application 모듈은 Spring조차 모른다. 순수 Kotlin.

---

# order-infra — Gradle로 보는 의존성

**order-infra/jpa/build.gradle.kts**
```kotlin
dependencies {
    implementation(project(":order-support"))
    implementation(project(":order-application"))  // Port 인터페이스 참조

    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    runtimeOnly("org.postgresql:postgresql")
}
```

**order-infra/kafka/build.gradle.kts**
```kotlin
dependencies {
    implementation(project(":order-support"))
    implementation(project(":order-application"))  // OrderEventPublisher Port 참조

    implementation("org.springframework.kafka:spring-kafka")
}
```

> infra가 application을 알지, application은 infra를 모른다.

---

# order-adapter — Gradle로 보는 조립

**order-adapter/api/build.gradle.kts**
```kotlin
plugins {
    id("org.springframework.boot")  // bootJar 생성 — 실행 가능한 JAR
}

dependencies {
    implementation(project(":order-support"))
    implementation(project(":order-application"))
    implementation(project(":infra:jpa"))      // 모든 infra를
    implementation(project(":infra:kafka"))    // adapter에서
    implementation(project(":infra:redis"))    // 조립

    implementation("org.springframework.boot:spring-boot-starter-web")
}
```

> adapter만 `org.springframework.boot` 플러그인을 가진다.
> 실행 가능한 JAR는 여기서만 만들어진다.

---

# order-application 모듈 (핵심)

```
order-application/
├── domain/
│   ├── Order.kt           # Aggregate Root
│   ├── OrderId.kt         # Value Object
│   ├── CustomerId.kt      # Value Object
│   ├── Money.kt           # Value Object
│   ├── OrderItem.kt       # Entity
│   ├── OrderStatus.kt     # Enum
│   └── OrderDomainEvent.kt
├── port/
│   ├── in/                # Inbound Port (UseCase)
│   │   ├── CreateOrderUseCase.kt
│   │   ├── ApproveOrderUseCase.kt
│   │   └── CancelOrderUseCase.kt
│   └── out/               # Outbound Port
│       ├── SaveOrderPort.kt
│       ├── LoadOrderPort.kt
│       ├── PaymentPort.kt
│       ├── InventoryPort.kt
│       └── OrderEventPublisher.kt
└── service/
    └── OrderService.kt    # Port 구현체를 주입받아 사용
```

**Spring 의존성 없음. 순수 Kotlin.**

---

# order-infra 모듈 (Secondary Adapter)

```
order-infra/
├── jpa/
│   ├── OrderPersistenceAdapter.kt   # SaveOrderPort + LoadOrderPort 구현
│   ├── entity/
│   │   ├── OrderJpaEntity.kt
│   │   └── OrderItemJpaEntity.kt
│   ├── repository/
│   │   └── OrderJpaRepository.kt
│   └── mapper/
│       └── OrderMapper.kt           # Domain ↔ JPA Entity 변환
├── kafka/
│   ├── producer/
│   │   └── KafkaOrderEventPublisher.kt  # OrderEventPublisher 구현
│   └── consumer/
│       └── PaymentCompletedConsumer.kt
└── redis/
    └── OrderCacheAdapter.kt
```

**인프라 기술이 바뀌어도 domain은 변하지 않는다**

---

# order-adapter 모듈 (Primary Adapter)

```
order-adapter/
├── api/                     # REST API 서버
│   ├── ApiApplication.kt    # Spring Boot 진입점
│   ├── OrderController.kt   # UseCase 호출
│   └── config/
│       ├── OrderServiceConfig.kt  # Bean 조립
│       ├── KafkaConfig.kt
│       └── RedisConfig.kt
├── admin/                   # 어드민 서버
│   ├── AdminApplication.kt
│   └── AdminOrderController.kt
└── batch/                   # 배치 서버
    └── BatchApplication.kt
```

**같은 application 모듈을 세 개의 실행 환경에서 재사용**

---

# 핵심 설계: 동일 도메인 × 3가지 실행 환경

```
[order-application] ─── 공유 ───────────────────────┐
        │                                            │
  ┌─────▼─────┐    ┌──────────────┐    ┌────────────▼───┐
  │  api      │    │    admin     │    │    batch       │
  │ REST API  │    │  REST API    │    │  Scheduled Job │
  │ Redis 사용│    │  Redis 없음  │    │  Kafka만 사용  │
  └───────────┘    └──────────────┘    └────────────────┘
```

- **비즈니스 로직은 한 곳** (`order-application`)
- 각 서버는 필요한 인프라 Adapter만 조립
- 새 실행 환경 추가 = Adapter 모듈 하나 추가

---

# 코드: Domain - Order.kt

```kotlin
class Order private constructor(
    val id: OrderId,
    val customerId: CustomerId,
    private val _items: MutableList<OrderItem>,
    var status: OrderStatus,
    // ...
) {
    val totalAmount: Money
        get() = _items.fold(Money.ZERO) { acc, item -> acc + item.totalPrice }

    fun approve() {
        if (!status.canApprove())
            throw BusinessException(ErrorCode.INVALID_ORDER_STATUS)
        status = OrderStatus.CONFIRMED
        _domainEvents.add(OrderDomainEvent.Approved(id, customerId, totalAmount))
    }

    companion object {
        fun create(customerId: CustomerId, items: List<OrderItem>): Order { ... }
        fun restore(...): Order { ... }  // DB에서 재구성 시
    }
}
```

**포인트: JPA 없음, Spring 없음. 순수 비즈니스 규칙만**

---

# 코드: Port 인터페이스

```kotlin
// Inbound Port
interface CreateOrderUseCase {
    fun createOrder(command: CreateOrderCommand): Order
}

// Outbound Port
interface SaveOrderPort {
    fun save(order: Order): Order
}

interface PaymentPort {
    fun requestPayment(orderId: UUID, amount: BigDecimal, currency: String): PaymentResult
}
```

**도메인이 기술을 모른다. 기술이 도메인을 알 뿐.**

---

# 코드: OrderService (Application)

```kotlin
class OrderService(
    private val saveOrderPort: SaveOrderPort,
    private val loadOrderPort: LoadOrderPort,
    private val paymentPort: PaymentPort,
    private val inventoryPort: InventoryPort,
    private val orderEventPublisher: OrderEventPublisher,
) : CreateOrderUseCase, ApproveOrderUseCase, CancelOrderUseCase {

    override fun createOrder(command: CreateOrderCommand): Order {
        inventoryPort.deduct(...)          // 재고 차감
        val order = Order.create(...)       // 도메인 생성
        val saved = saveOrderPort.save(order)
        saved.clearDomainEvents()
            .forEach { orderEventPublisher.publish(it) }
        return saved
    }
}
```

**포트만 알고, 구현체는 모른다 → 런타임에 DI로 주입**

---

# 코드: Secondary Adapter (JPA)

```kotlin
class OrderPersistenceAdapter(
    private val orderJpaRepository: OrderJpaRepository,
    private val orderMapper: OrderMapper,
) : SaveOrderPort, LoadOrderPort {

    override fun save(order: Order): Order {
        val entity = orderMapper.toEntity(order)   // Domain → JPA Entity
        val saved = orderJpaRepository.save(entity)
        return orderMapper.toDomain(saved)          // JPA Entity → Domain
    }

    override fun findById(orderId: UUID): Order? {
        return orderJpaRepository.findById(orderId)
            .map { orderMapper.toDomain(it) }
            .orElse(null)
    }
}
```

**Mapper가 JPA Entity와 Domain 객체를 철저히 분리**

---

# 테스트 전략: 레이어별로 다르게

| 레이어 | 도구 | 전략 |
|--------|------|------|
| **Domain** | JUnit5 + Kotest | 순수 단위 테스트, 외부 없음 |
| **Service** | Mockk | Port를 Mock으로 주입, 빠른 단위 테스트 |
| **Controller** | MockMvc | @WebMvcTest, HTTP 레이어만 |
| **JPA Adapter** | Testcontainers | 실제 PostgreSQL로 통합 테스트 |
| **Kafka** | Embedded Kafka | 메시지 발행/수신 검증 |

**도메인 테스트에 DB가 필요 없다 = 진짜 단위 테스트**

---

# 얻은 것들

**1. 교체 가능성**
- JPA → 다른 ORM: `OrderPersistenceAdapter`만 교체
- Kafka → RabbitMQ: `KafkaOrderEventPublisher`만 교체
- Domain, Service 코드는 건드리지 않아도 됨

**2. 테스트 용이성**
- 도메인 로직을 DB 없이 테스트
- Service를 Mockk 하나로 테스트

**3. 팀 작업 분리**
- 도메인 개발자 / 인프라 개발자 병렬 작업 가능
- Port 인터페이스가 계약서 역할

**4. 실행 환경 확장**
- 새 서버 = Adapter 모듈 하나 추가, Domain은 재사용

---

# 헥사고날 아키텍처가 맞지 않는 경우

**과도한 추상화의 단점**

- 파일 수와 보일러플레이트 증가
- 작은 CRUD 앱에는 오버엔지니어링
- Mapper 코드 작성 부담

**언제 쓸까?**

✅ 비즈니스 로직이 복잡할 때
✅ 인프라 기술 교체 가능성이 있을 때
✅ 팀 규모가 있을 때
✅ 테스트 커버리지가 중요할 때

❌ 단순 CRUD 서비스
❌ 1인 프로젝트, 단기 프로토타입

---

# 정리

```
order-adapter       → Primary Adapter (외부 요청 수신)
    │
    ▼
order-application   → Domain + Port + Service (핵심)
    │
    ▼
order-infra         → Secondary Adapter (외부 시스템 연동)
```

**핵심 원칙**
> "도메인이 인프라를 모른다.
> 인프라가 도메인을 안다."

**의존성은 항상 안쪽(도메인)을 향한다.**

---

# Q & A

**자주 나오는 질문**

Q. Port 인터페이스가 너무 많지 않나요?
A. 명시적 계약이 늘어나는 것이고, 테스트와 교체 편의성이 그 비용을 상쇄합니다.

Q. Mapper 코드 중복이 많지 않나요?
A. MapStruct나 직접 extension function으로 줄일 수 있습니다. 분리의 대가입니다.

Q. 언제부터 적용하면 좋나요?
A. 신규 프로젝트보다 "기존 코드가 고통스러워질 때" 리팩토링하면 동기부여가 생깁니다.

---

감사합니다 🙏

**참고 자료**
- Alistair Cockburn - "Hexagonal Architecture" (2005)
- 톰 홈버그 - "만들면서 배우는 클린 아키텍처"
- 이 발표의 소스코드: hexagonal/ 프로젝트
