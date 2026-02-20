rootProject.name = "hexagonal"

include(
    "order-support",
    "order-application",
    "infra:jpa",
    "infra:kafka",
    "infra:redis",
    "adapter:api",
    "adapter:admin",
    "adapter:batch",
)
