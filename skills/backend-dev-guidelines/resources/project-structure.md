# Project Structure

Organize a Java/Spring backend by business capability with clear ownership and one dependency direction. Extend an established repository using its conventions; do not reorganize it to match this page.

## Table of Contents

- [Top-level layout](#top-level-layout)
- [Package by feature](#package-by-feature)
- [Naming conventions](#naming-conventions)
- [Command feature file map](#command-feature-file-map)
- [Add a new feature](#add-a-new-feature)
- [Responsibilities and dependency direction](#responsibilities-and-dependency-direction)
- [Resources and tests](#resources-and-tests)
- [Structure review](#structure-review)
- [Reactive](#reactive)

## Top-level layout

```text
src/main/java/<base-package>/
├── <App>Application.java      # @SpringBootApplication + @EnableConfigurationProperties(<root config>)
├── feature/<capability>/      # Business capabilities; each owns its layers
├── infrastructure/            # Shared technical plumbing; never imports feature packages
│   ├── config/                # Shared beans: executors/schedulers, GraphQL scalars
│   ├── exception/             # Domain-exception base, error category, central resolvers
│   ├── rest/ http/ udp/ ...   # Transport clients/factories/managers shared by features
│   └── <subsystem>/stream/    # Listener interfaces features implement (e.g. IOrderEventListener)
├── configs/                   # Root @ConfigurationProperties record + app-wide config records
├── constants/AppConstants.java # final class, nested final classes per area (Profiles, BeanQualifiers, ...)
├── annotations/               # Cross-cutting annotations, e.g. composed constraints like @RequiredId
└── utils/                     # Stateless, feature-agnostic static helpers named <Topic>Utils
```

- **infrastructure vs feature:** code is infrastructure only if it has no business meaning (transport, executors, error plumbing). Anything with domain rules lives in a feature, even when several features use it (a shared command coordinator is `feature/operation`, auth is `feature/auth`).
- **Inverted dependencies:** infrastructure dispatches to features through interfaces it owns (listener/handler interfaces); features implement them as beans. Infrastructure must compile without any `feature` import.
- **constants:** only cross-feature values (profile names, bean qualifiers, shared header names, shared timeouts). Feature-local constants stay `private static final` in the owning class.
- **utils:** `final` class, private constructor, static pure helpers. No Spring beans, state, or domain logic; anything with a feature owner goes in that feature.
- **annotations:** only reusable cross-cutting annotations. Feature-specific constraints (`@ValidOrderInput` + its validator) stay in the feature's `dto` package.

## Package by feature

Group code under `feature/<capability>` (lowercase, singular, no separators: `systemparams`, `eventlog`). Each feature owns its technical layers as sub-packages. Large capabilities may nest sub-features (`feature/auth/{jwt,rbac,session}`) each with their own layer packages.

- Create only packages with a real responsibility; a two-class feature has no empty `repository` or `mapper`.
- Standard layer packages: `controller`, `service`, `repository`, `client`, `dto`, `model`, `mapper`, `exception`, `handler`, `config`.
- Responsibility packages when needed: `operation` (command identities), `stream` (subscription publishers), `scheduler`, `discovery`, `source`, `store`, `filter`. Use one name per concept across features (pick `serializer` *or* `serializers`, not both).
- Keep enums with the model they describe, not in a global enum package or in `service`.
- Domain records live in `model`; transport/wire records live in `dto`. Do not nest `model/dto`.
- Extract shared code only when ownership is genuinely cross-feature.

## Naming conventions

Follow the project's established prefixes and suffixes. Our standard:

| Kind | Convention | Example |
|---|---|---|
| Enum | `E` prefix | `EOrderStatus`, `EErrorCategory` |
| Interface with implementations | `I` prefix | `IOrderEventListener`, `ISessionRepository` |
| Domain value/snapshot | Plain noun, `record` | `Order`, `OrderSnapshot` |
| GraphQL output DTO | `Gql` suffix | `OrderGql` |
| GraphQL input DTO | `Input`/`InputDto` suffix, matching the schema `input` | `OrderInputDto` ↔ `input OrderInput` |
| External API wire DTO | `Request` (outgoing) / `Response` (incoming) | `OrderUpdateRequest`, `OrderResponse` |
| Command identity | `E<Feature>Operation` enum implementing the shared `OperationType` | `EOrderOperation` |
| Domain exception | `<Condition>Exception` extending the project `DomainException` | `NoSuchOrderException` |
| GraphQL resolver | `<Scope>GraphQlExceptionResolver` | `OperationGraphQlExceptionResolver` |
| Config record | `<Feature>Config`, nested under the root config | `OrderConfig` |

Return the domain record directly from a controller when its shape already equals the schema type; add a `Gql` DTO only when the public contract differs.

## Command feature file map

Placement of every possible participant for a capability such as changing a device's transmission power. Add a file only when its responsibility is required; extend an existing feature (`systemparams`) rather than creating a competing state owner.

```text
src/main/java/<base-package>/
├── feature/
│   ├── power/
│   │   ├── controller/PowerController.java
│   │   ├── service/PowerService.java
│   │   ├── repository/PowerRepository.java
│   │   ├── client/PowerClient.java              # Feature calls over the shared transport manager
│   │   ├── model/PowerState.java
│   │   ├── model/ETransmissionPower.java
│   │   ├── dto/PowerUpdateRequest.java          # Outgoing wire DTO
│   │   ├── dto/PowerResponse.java               # Incoming wire DTO
│   │   ├── mapper/PowerMapper.java
│   │   ├── operation/EPowerOperation.java
│   │   ├── config/PowerConfig.java
│   │   └── exception/UnknownPowerLevelException.java
│   └── operation/                               # Existing shared command coordinator
│       ├── model/OperationType.java
│       └── service/OperationService.java
└── infrastructure/
    ├── rest/manager/RestClientsManager.java     # Reuse; do not duplicate per feature
    └── exception/DomainException.java           # Base the feature exception extends

src/main/resources/graphql/
├── types/Power.graphqls                         # Feature types, enums, inputs
└── {queries,mutations,subscriptions}/*.graphqls # Add root fields to the existing root files

src/test/java/<base-package>/feature/power/      # Mirrors production packages
```

| File/owner | Add or extend it when | Keep out of it |
|---|---|---|
| Controller + schema | Exposing a query, mutation, or subscription | Retry loops, polling, business predicates |
| Service | Use case, preconditions, completion rule, listener callbacks | GraphQL error construction, HTTP status logic |
| Repository | The feature owns state/observations | Treating an ACK as observed state; inventing a database |
| Client | The feature needs an external call | Transport construction (use the shared manager), domain decisions |
| Model + DTO + mapper | There is domain meaning or a wire/public contract boundary | Identical duplicate representations |
| Operation enum | Commands participate in the shared coordinator's conflict/timeout policy | A private coordinator, executor, or retry loop |
| Config | The feature introduces a real setting | A second root `@ConfigurationProperties` or security config |
| Exception (+ handler) | A domain failure needs a stable code; a handler only for non-domain exceptions the central resolver cannot map | A catch-all resolver per feature |

A capability can have several commands with separate conflict/completion contracts, and sub-resources (two antennas on one device) may need a finer conflict key than device ID. Inspect the actual coordinator instead of assuming its isolation.

## Add a new feature

### 1. Locate the capability and reference path

Search schema files, feature packages, service callers, clients, the permission catalog, and tests. Extend the owning feature when one exists. For a genuinely new capability, create `feature/<name>` and copy the structure of the closest existing feature of similar size.

Write the use case first, e.g. "An authorized caller changes a connected device's power; the mutation completes only after a fresh observation reports the target, or returns busy/timeout/failure." State whether the caller may address every resource or only owned ones.

### 2. Choose the execution contract

| Use case | Execution path |
|---|---|
| Read local state | Controller → service → state owner → projection |
| Change authoritative local state | Controller → service → atomic mutation/transaction → stored result |
| Command with final response | Controller → service → shared coordinator `execute` → bounded response handling |
| Command requiring observed confirmation | Controller → service → coordinator `executeConfirmed`; independent ingestion supplies confirmation |
| Subscription | Controller → authorized service watch → bounded projection → cancellation cleanup |

Coordinator names are application APIs, not Spring methods; see the [async recipe](core-patterns.md#async-operation-pattern).

### 3. Implement and verify one complete slice at a time

Each row is integrated and tested before widening; never "all models, then all services."

| Slice | Files touched together | Acceptance check |
|---|---|---|
| Observe current state | Client read / listener callback, model, repository, service, query + schema, mapper, tests | Authorized caller sees observed state; missing/denied is explicit; no command sent |
| Set one value | Mutation + schema, operation enum constant, service command + named confirmation predicate, client write, exception, tests | ACK alone does not complete; fresh observation does; invalid/denied/conflicting requests cause no side effect |
| Publish updates, if requested | Subscription + schema, stream source, permission, tests | Initial-value/replay contract accurate; slow consumers bounded; cancellation releases resources |

Include configuration, lifecycle, timeout, and concurrency handling in the slice that introduces the resource; they are acceptance conditions, not a later hardening phase.

### 4. Check registration and integration points

- Feature lives under the `@SpringBootApplication` package; never add `@ComponentScan` to hide misplacement.
- New config record is a component of the root config record with defaults and `@Valid`; test defaults and validation.
- Schema: type in `graphql/types/<Feature>.graphqls`, root fields in the existing root files; startup/schema tests pass.
- New permissions are added to the permission catalog and enforced through the project's permission annotation; test denial.
- Feature exceptions extend the domain-exception base with a stable `code`; the central resolver translates them.
- Listener beans implementing infrastructure interfaces handle connect/disconnect cleanup of feature state.
- MapStruct runs with `unmappedTargetPolicy=ERROR` (set once as a compiler argument); generated mappers compile.
- Update fixtures, API docs, frontend contract consumers, and deployment settings affected by the change.

**Definition of done:** reachable through its real entry point; permitted callers complete the use case; denied/invalid callers cause no effect; state reflects the chosen source of truth; failure, concurrency, and shutdown paths are tested.

## Responsibilities and dependency direction

```text
controller → service → repository / client / shared coordinator
                 ↓
     domain record → mapper → transport result
feature → infrastructure   (never the reverse)
```

| Area | Owns | Does not own |
|---|---|---|
| Controller | Binding, `@Valid` inputs, permission annotation, response mapping | Conflict arbitration, protocols, queries |
| Service | Use cases, invariants, orchestration, completion semantics, event callbacks | Status codes or GraphQL error formatting |
| Model | Domain meaning, value/snapshot records, enum conversion (`fromLevel`) | Transport binding, persistence plumbing |
| Repository | Access and atomic updates to owned state | Pretending in-memory state is durable |
| Client | Wire calls via the shared transport, wire DTOs, transport-error translation | Claiming an ACK proves completion |
| Mapper | Explicit conversion between wire DTO, domain, and API DTO | Commands, identity allocation, permissions |

- Use constructor injection with `private final` fields (Lombok `@RequiredArgsConstructor` where Lombok is used); `@Slf4j` for logging.
- Put `@Validated` on beans whose method parameters carry constraints (services, repositories, clients).
- Cross-feature access goes through the other feature's service API, never its repository internals or wire DTOs.
- Avoid circular service dependencies; they signal unclear ownership. No interface per class just to imitate layers.

Transport details: [graphql-patterns.md](graphql-patterns.md), [rest-api-patterns.md](rest-api-patterns.md); failures: [exception-handling.md](exception-handling.md); state contracts: [core patterns](core-patterns.md#state-ownership-and-repository-contracts); resource ownership: [configuration](configuration.md#executors-scheduling-and-lifecycle).

## Resources and tests

```text
src/main/resources/
├── application.yaml
├── application-<profile>.yaml          # Only profiles actually used
├── logback-spring.xml
├── graphql/
│   ├── scalars.graphqls
│   ├── queries/ mutations/ subscriptions/   # One root type per file
│   └── types/<Feature>.graphqls
└── <feature>/<data file>                # Read-only seed/catalogue data the feature loads

src/test/java/<base-package>/
├── feature/<name>/<layer>/<Class>Test.java  # Mirrors production; GraphQL slice: <Controller>GraphQlTest
├── infrastructure/...
└── testsupport/                             # Shared test fixtures only
```

- Verify the configured schema locations load nested files; a schema test or app startup proves it.
- Never commit runtime output (log files, writable databases), credentials, or machine-specific absolute paths under `src/main/resources`. Write logs outside the source tree.
- Mirror production packages in tests; one test class per production class it verifies. See [testing.md](testing.md).

## Structure review

- Does the change preserve existing feature ownership and naming conventions?
- Can a reader find the entry point, use case, state owner, and cleanup path in one feature package?
- Does infrastructure remain free of feature imports?
- Is each state store labeled durable, observed, session, cache, or coordination state?
- Are config, schema, permissions, tests, and resource lifetimes part of the slice?
- Are shared `constants`/`utils`/`annotations` additions genuinely cross-feature?

## Reactive

Apply only when the project uses Reactor/WebFlux/subscriptions.

- Controllers return `Mono`/`Flux` from services unchanged; a snapshot query may reuse the subscription stream: `observe(id).next().timeout(QUERY_TIMEOUT).switchIfEmpty(Mono.error(...))`.
- Observation state lives in the feature `repository` (latest value map + per-key `Sinks.Many`); subscription-only publishers go in the feature `stream` package; generic snapshot publishers go in `infrastructure/stream`.
- Clients that wrap blocking transports expose `Mono` via `Mono.fromRunnable/fromCallable(...).subscribeOn(Schedulers.boundedElastic())`; shared executors/schedulers live in `infrastructure/config`.
- Wrap command assembly in `Mono.defer` so side effects (request IDs, logging, sends) happen per subscription.
- Disconnect listeners clear state and complete the feature's sinks; never `block()` inside a reactive path.
- Reactive tests (`StepVerifier`, `reactor-test`) live in the same mirrored test package as the class they verify.
