---
name: spring-api-architecture-standard
description: Apply a pragmatic Hexagonal/Clean Architecture standard for Kotlin/Spring Boot APIs. Use when implementing, reviewing, or refactoring Spring API modules, bounded contexts, REST controllers, use cases, domain models, repositories, messaging adapters, DTO contracts, mappers, or package structure in a modular monolith.
---

# Spring API Architecture Standard

Use this skill to implement or review Kotlin/Spring Boot backend code following
a pragmatic Hexagonal Architecture and Clean Architecture style. Optimize for
clear boundaries, explicit use cases, testability, and simple Spring-friendly
implementation.

## Core Shape

Organize code by business context first, then by internal role:

```text
src/main/kotlin/com/company/product/
  shared/
  booking/
    adapter/
    config/
    usecase/
      command/
      query/
      port/
      authorization/
    domain/
  payments/
    adapter/
    config/
    usecase/
    domain/
```

Do not organize the application globally by technical layer:

```text
controller/
service/
repository/
domain/
```

## Package Responsibilities

`adapter` is the boundary with the outside world:

- REST controllers.
- Message consumers and producers.
- JPA repositories and persistence queries.
- HTTP clients and SDK adapters.
- Storage, payment, notification, and external-system integrations.
- Mapping between external contracts and internal models.

`usecase` is the application layer and orchestrates application flows. It
follows a pragmatic CQRS split inside each context. There is no separate
`application` package: everything that used to live there belongs to the
owning context's `usecase` package.

```text
<context>/usecase/
  command/        write actions: one *UseCase class per explicit action
  query/          read flows: *Query classes (filters, visibility, pagination)
  port/           interfaces for persistence and external systems
  authorization/  access/scope policies
```

- `usecase/command/`: one class per explicit business action that changes
  state. Prefer names like `CreateBookingRequestUseCase`,
  `AcceptProposalUseCase`, `SendBookingReminderUseCase`, and
  `MarkPayoutEligibleUseCase`. Input is a plain Kotlin data class or primitive
  parameters named after the action (for example `AcceptProposalInput`); never
  a REST or broker contract. Do not use the `Command` suffix here: `Command`
  is reserved for imperative broker messages in `adapter/<broker>/commands`.
- `usecase/query/`: read flows named after what they answer, for example
  `ListBookingsQuery` or `GetDishDetailQuery`. They apply filters, visibility
  and pagination and never mutate state. One class per read; do not create a
  broad `*QueryService` that answers unrelated questions.
- `usecase/port/`: interfaces that decouple use cases from technical details,
  for example `BookingRepositoryPort`, `FileStoragePort`, and
  `TokenProviderPort`. Implementations live in `adapter` (or `config` when it
  is pure wiring).
- `usecase/authorization/`: access/scope policies such as
  `BookingOwnershipPolicy`, `CompanyScopePolicy`, and `CurrentUserProvider`.
- Cross-cutting application behavior (audit, idempotency, plans, preferences)
  belongs to the context that owns that business concept and is exposed as
  explicit use cases or ports. Other contexts call it through those use cases;
  it does not go to `shared`.
- Coordinate domain objects, ports, and events. Keep use cases small, focused,
  and easy to unit test.
- REST contracts (`*Request`/`*Response`) and broker contracts
  (`*Event`/`*Command` in adapters) must not appear in `usecase`.

`domain` is the business core:

- Entities, enums, value objects, business exceptions, domain validations, state
  machines, and domain events.
- Pure business rules without persistence dependencies live in `domain/policy/`.
- JPA annotations such as `@Entity`, `@Table`, and `@Column` are acceptable in a
  pragmatic Spring architecture.
- Do not put HTTP, Kafka, RabbitMQ, R2, payment gateway, notification, JSON, or
  serialization logic in `domain`.

`config` is only for Spring bootstrap:

- Context-specific beans and configuration.
- Client, security, job, serialization, and observability setup when necessary.
- No business rule should live in `config`.
- Other packages must not conceptually depend on `config`.

`shared` is not a business context:

- Allow only small, stable, cross-cutting elements such as `Money`, `Email`,
  `PhoneNumber`, `Cpf`, `DomainException`, `ValidationError`, `ClockProvider`,
  `CorrelationId`, pagination, logging, and security helpers.
- Do not put booking, payment, dispute, catalog, review, or user rules in
  `shared`.
- Do not create `CommonService`, `BusinessService`, `ApplicationService`,
  `Utils`, `helpers`, or umbrella classes.

## Dependency Rules

- The primary boundary is the business context.
- One context must not manipulate another context's internal entities directly.
- A context may expose use cases, internal facades, public DTOs, or domain events
  when another context needs them.
- `adapter` may call `usecase` and map to/from `domain` inside the same context.
- `adapter` must not decide business rules.
- `usecase` may call `domain` and internal ports; it must not depend on HTTP
  requests, HTTP responses, concrete broker payloads, or SDK-specific classes.
- `domain` must not depend on `adapter`, `usecase`, or `config`.

## REST Adapter Contracts

REST adapters must define their own HTTP contracts:

```text
adapter/
  rest/
    DishController.kt
    DishMapper.kt
    request/
      CreateDishRequest.kt
      UpdateDishPriceRequest.kt
    response/
      DishDetailResponse.kt
      DishSummaryResponse.kt
```

Rules:

- REST request classes live only in `adapter/rest/request`.
- REST response classes live only in `adapter/rest/response`.
- Input contracts end with `Request`.
- Output contracts end with `Response`.
- Never use the suffix `DTO`.
- Names must reveal intent, for example `CreateDishRequest`,
  `DishDetailResponse`, and `AcceptProposalRequest`.
- REST contracts do not enter `domain` or `usecase`.
- Controller flow is: receive `Request`, call `Mapper`, invoke `UseCase`, receive
  result, return `Response`.
- Mapper classes may live in `adapter/rest`, for example `DishMapper.kt` or
  `BookingRestMapper.kt`.
- Mappers only translate formats. They do not contain business rules.

When a name becomes ambiguous, improve the business name or choose a synonym,
but keep `Request` for REST input contracts. If the domain already has
`BookingRequest`, avoid `CreateBookingRequestRequest`; prefer
`SubmitBookingRequest`, `CreateBookingQuoteRequest`, or another action-oriented
name.

## Messaging Adapter Contracts

Messaging adapters must define their own broker contracts:

```text
adapter/
  kafka/
    BookingKafkaConsumer.kt
    BookingKafkaProducer.kt
    BookingKafkaMapper.kt
    events/
      BookingConfirmedEvent.kt
      PaymentApprovedEvent.kt
    commands/
      SendBookingReminderCommand.kt
      MarkPayoutEligibleCommand.kt
```

Use the same convention with `rabbitmq` when RabbitMQ is the broker. If the
project wants to hide broker choice, use `adapter/messaging/kafka` or
`adapter/messaging/rabbitmq`.

Rules:

- Reactive messages live in `adapter/<broker>/events` and end with `Event`.
- Imperative messages live in `adapter/<broker>/commands` and end with
  `Command`.
- `Event` means something already happened, for example
  `BookingConfirmedEvent`, `PaymentApprovedEvent`, or `DisputeOpenedEvent`.
- `Command` means an intention to execute something, for example
  `SendBookingReminderCommand`, `ReleasePayoutCommand`, or `NotifyChefCommand`.
- Never use the suffix `DTO`.
- Names must reveal intent.
- Messaging contracts do not enter `domain` or `usecase`.
- Consumer flow is: receive `Event` or `Command`, call `Mapper`, invoke
  `UseCase` when there is an application action, then ack/nack according to the
  result.
- Producer flow is: receive a use case result, domain event, or internal model,
  call `Mapper`, then publish `Event` or `Command`.
- Mapper classes may live in `adapter/<broker>`, for example
  `BookingKafkaMapper.kt` or `PaymentRabbitMqMapper.kt`.
- Mappers only translate formats. They do not contain business rules.

Domain events and messaging events do not need to be the same class. If the
distinction may be confusing, use explicit names such as
`BookingConfirmedDomainEvent` in `domain` and `BookingConfirmedEvent` or
`BookingConfirmedIntegrationEvent` in `adapter`.

## Implementation Workflow

When implementing a feature:

1. Identify the bounded context that owns the business rule.
2. Add or update domain behavior first when the rule is intrinsic to the
   business model.
3. Add one explicit use case for the application action.
4. Define ports/interfaces in `usecase/port` when the use case needs persistence or
   external integration.
5. Implement technical details in `adapter`.
6. Add REST `Request`/`Response` or messaging `Event`/`Command` contracts only
   inside the relevant adapter.
7. Add mappers at the adapter boundary.
8. Keep Spring configuration in `config`.
9. Write unit tests for domain rules and use cases; use integration tests for
   adapters and persistence.

## Review Checklist

Before finishing implementation or review, check:

- Code is organized by context first.
- There are no global `controller`, `service`, `repository`, `common`, `core`,
  `base`, `helpers`, or `utils` packages for business code.
- Use case names represent explicit actions.
- There is no global or per-context `application` package; write actions live
  in `usecase/command`, reads in `usecase/query`, ports in `usecase/port`.
- The `Command` suffix appears only on broker messages in adapters.
- No class named `BusinessService`, `CommonService`, `ApplicationService`, or
  broad `*Service` hides multiple actions.
- No adapter contains business decisions.
- No REST request/response or broker contract appears in `domain` or `usecase`.
- No class uses a `DTO` suffix.
- Mappers only translate data.
- Domain code does not import Spring Web, broker SDKs, HTTP clients, storage
  SDKs, notification SDKs, or payment SDKs.
- Cross-context calls use exposed use cases, facades, public contracts, or
  events rather than internal entities.
