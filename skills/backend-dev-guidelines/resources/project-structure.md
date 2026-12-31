# Project Structure

Organize by business capability with one dependency direction. Extend an established repository using its own conventions.

## Top-level layout

```text
src/main/java/<base-package>/
├── <App>Application.java       # @SpringBootApplication + @EnableConfigurationProperties(<root config>)
├── feature/<capability>/       # Business capabilities; each owns its layers
├── infrastructure/             # Technical plumbing; never imports feature packages
│   ├── config/                 # Shared beans: executors/schedulers, Clock, GraphQL scalars
│   ├── exception/              # DomainException, EErrorCategory, central resolvers
│   ├── rest/ http/ udp/ ...    # Transport clients/factories/managers shared by features
│   └── <subsystem>/stream/     # Listener interfaces features implement (e.g. IOrderEventListener)
├── configs/                    # Root @ConfigurationProperties record + cross-cutting sections
├── constants/AppConstants.java # final class, nested final classes per area (Profiles, BeanQualifiers)
├── annotations/                # Cross-cutting annotations, e.g. @RequiredId
└── utils/                      # final, private ctor, static pure helpers named <Topic>Utils
```

- **Infrastructure vs feature:** infrastructure has no business meaning (transport, executors, error plumbing). Anything with domain rules is a feature, even when several features use it: the command coordinator is `feature/operation`, auth is `feature/auth`.
- **Inverted dependencies:** infrastructure dispatches to features through interfaces it owns; features implement them as beans. Infrastructure compiles without any `feature` import.
- `constants`, `utils`, `annotations` hold only genuinely cross-feature items. Feature-local constants stay `private static final` in the owning class; feature-specific constraints stay in the feature's `dto` package.

## Package by feature

- `feature/<capability>`: lowercase, singular, no separators (`systemparams`, `eventlog`). Large capabilities nest sub-features (`feature/auth/{jwt,rbac,session}`).
- Layer packages: `controller`, `service`, `repository`, `client`, `dto`, `model`, `mapper`, `exception`, `handler`, `config`. Responsibility packages when needed: `operation`, `stream`, `scheduler`, `discovery`, `store`, `filter`. One name per concept across features.
- Create only packages with a real responsibility; a two-class feature has no empty `mapper`.
- Domain records and their enums live in `model`; wire/transport records in `dto`. No `model/dto`.
- Cross-feature access goes through the other feature's service, never its repository, client, store or wire DTOs. No interface per class just to imitate layers.

## Naming

| Kind | Convention | Example |
|---|---|---|
| Enum | `E` prefix (same name in SDL) | `EOrderStatus` |
| Interface with implementations | `I` prefix | `IOrderEventListener` |
| Domain value/snapshot | Plain noun, record | `Order`, `OrderSnapshot` |
| GraphQL output | `Gql` suffix | `OrderGql` |
| GraphQL input | `InputDto` suffix ↔ schema `input XInput` | `OrderInputDto` ↔ `input OrderInput` |
| REST request/response body | `*Request` / `*Dto` | `CreateOrderRequest`, `OrderDto` |
| External API wire | `*Request` (sent) / `*Response` (received) | `OrderUpdateRequest`, `OrderResponse` |
| Command identity | `E<Feature>Operation` implementing `OperationType` | `EPowerOperation` |
| Domain exception | `<Condition>Exception` extends `DomainException` | `NoSuchOrderException` |
| GraphQL resolver | `<Scope>GraphQlExceptionResolver` | `OperationGraphQlExceptionResolver` |
| Config section | `<Feature>Config` under the root config | `OrderConfig` |
| Tests | `<Class>Test`, GraphQL slice `<Controller>GraphQlTest`, one `<Feature>GraphQlIT` | `OrderControllerGraphQlTest` |

Return the domain record from a controller when its shape equals the schema type; add a `Gql` DTO only when the public contract differs.

## Command feature file map

Every possible participant for a capability such as changing a device's transmission power. Add a file only when its responsibility is needed; extend an existing feature rather than creating a competing state owner.

```text
feature/power/
├── controller/PowerController.java
├── service/PowerService.java
├── repository/PowerRepository.java         # Observed state
├── client/PowerClient.java                 # Calls via the shared transport manager
├── model/PowerState.java, ETransmissionPower.java
├── dto/PowerUpdateRequest.java, PowerResponse.java
├── mapper/PowerMapper.java
├── operation/EPowerOperation.java
├── config/PowerConfig.java
└── exception/UnknownPowerLevelException.java
feature/operation/service/OperationService.java  # Existing shared coordinator: reuse
infrastructure/rest/manager/RestClientsManager.java  # Reuse; never one per feature
src/main/resources/graphql/types/Power.graphqls   # + root fields in the existing root files
src/test/java/<base-package>/feature/power/       # Mirrors production packages
```

| File | Keep out of it |
|---|---|
| Controller + schema | Retry loops, polling, business predicates, try/catch |
| Service | GraphQL error construction, HTTP status logic |
| Repository | Treating an ACK as observed state; inventing a database |
| Client | Building transports (use the shared manager), domain decisions |
| Operation enum | A private coordinator, executor or retry loop |
| Config | A second root `@ConfigurationProperties` |
| Exception (+ `handler`) | A catch-all resolver per feature; handlers only for non-domain exceptions |

## Add a new feature

1. **Locate.** Search schema files, feature packages, callers, clients, the permission catalog and tests. Extend the owning feature if one exists; otherwise copy the structure of the closest feature of similar size. Write the use case in one sentence, including who may address which resources.
2. **Choose the execution path.**

| Use case | Path |
|---|---|
| Read local state | controller → service → state owner → projection |
| Change local state | controller → service → atomic mutation → stored result |
| Command with final response | controller → service → coordinator `execute` |
| Command needing observed confirmation | controller → service → coordinator `executeConfirmed`; independent ingestion confirms |
| Subscription | controller → authorized service watch → projection → cleanup on cancel ([reactive](reactive.md)) |

3. **Slice it.** Each row integrated and tested before the next.

| Slice | Acceptance |
|---|---|
| Observe current state (client read/listener, model, repository, service, query, schema, tests) | Authorized caller sees observed state; missing/denied explicit; no command sent |
| Set one value (mutation, operation constant, named confirmation predicate, client write, exception, tests) | ACK alone does not complete; fresh observation does; invalid/denied/busy cause no side effect |
| Publish updates, if requested | Initial-value/replay contract stated; slow consumers bounded; cancel releases resources |

4. **Wire it.**
   - Under the `@SpringBootApplication` package; never add `@ComponentScan`.
   - Config section added to the root record with defaults and `@Valid`; binding tested.
   - Schema type in `graphql/types/<Feature>.graphqls`, root fields in the existing root files.
   - New permissions in the permission catalog; denial tested.
   - Listener beans clear feature state on disconnect.
   - Update fixtures, API docs and frontend contract consumers affected.

Done: reachable through the real entry point; denied/invalid callers cause no effect; failure, concurrency and shutdown paths tested.

## Resources and tests layout

```text
src/main/resources/
├── application.yaml, application-<profile>.yaml   # Only profiles actually used
├── graphql/{scalars.graphqls, queries/, mutations/, subscriptions/, types/<Feature>.graphqls}
└── <feature>/<seed data>                          # Read-only data the feature loads
src/test/java/<base-package>/
├── feature/<name>/<layer>/<Class>Test.java         # Mirrors production
└── testsupport/                                    # Shared fixtures only
```

Never commit runtime output (logs, writable databases), credentials or absolute machine paths under `src/main/resources`.
