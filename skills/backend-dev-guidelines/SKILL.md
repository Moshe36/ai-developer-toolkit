---
name: backend-dev-guidelines
description: Use when writing, changing, debugging, testing, or reviewing Java/Spring Boot backend code - REST or GraphQL controllers, services, repositories, outbound clients, configuration, validation, MapStruct/Lombok, async device commands, Reactor streams or subscriptions. Holds the team's conventions (feature packages, E/I/Gql naming, DomainException codes, test rules, command coordinator). Not for frontend/Apollo work or non-Java backends.
---

# Backend Development Guidelines

Team conventions for Java 21+ / Spring Boot 3-4 backends. Repository-local instructions and skills (e.g. `.agents/skills/*`) win on conflict. In an established repository, extend its existing conventions; never reorganize it to match these files.

## Before coding

- Resolve the stack from the build: Boot 3 or 4, Java release, MVC or Reactor, Jackson 2 or 3, Lombok/MapStruct present. Imports and test annotations differ between Boot 3 and 4 ([table](resources/testing.md#boot-3-and-boot-4)). Do not upgrade dependencies to fit an example.
- A dependency proves nothing: a JDBC driver is not persistence, Reactor is not a reactive server, Actuator is not metrics. Trace the code that actually runs.
- Search callers before changing shared code. Bug: reproduce or locate the failing path first. Review: report findings with file:line; edit only when asked.

## House rules (always apply)

- **Layout:** package by feature, `feature/<capability>/{controller,service,repository,client,model,dto,mapper,operation,config,exception}`; create only packages with a responsibility. `infrastructure/` never imports `feature/`. Details: [project structure](resources/project-structure.md).
- **Layers:** a controller injects only its own feature's service, its DTO mapper and the authentication service (caller identity) - never a repository, client, store or another feature's service. A service reaches another feature only through that feature's service, never its repository, client, store or wire DTOs. In review, check every injected field and cross-feature import; a breach is `major`.
- **Naming:** enums `E*`, interfaces with implementations `I*`, GraphQL output `*Gql`, GraphQL input `*InputDto`, outbound wire `*Request` / inbound wire `*Response`, operation enum `E<Feature>Operation`, exceptions `<Condition>Exception`. Full table: [naming](resources/project-structure.md#naming).
- **Types:** DTOs, domain values and config are records. Records are shallowly immutable: copy collection components with `List.copyOf` in the compact constructor.
- **Lombok:** only `@RequiredArgsConstructor` + `@Slf4j` on beans and `@Builder` / `@With` / `@NonNull` on records. Hand-write the constructor when a parameter needs `@Qualifier`. Never `@Data`, field injection, or `@Value` (Lombok) on new types.
- **Readability:** name domain predicates and transitions (`hasReachedMode(target)`, `isLinkGone(id)`); one abstraction level per method.
- **Access:** every query, mutation, subscription and endpoint declares exactly one policy: the permission meta-annotation (`@RequiresPermission`), `isAuthenticated()`, or an explicit public allowlist entry. An authority does not prove resource ownership.
- **Errors:** feature exceptions extend the shared `DomainException` with a category and a stable `UPPER_SNAKE_CASE` code; one central resolver per transport maps them. Never publish arbitrary exception messages. [Errors](resources/errors.md).
- **Config:** one root `@ConfigurationProperties` record with `@DefaultValue @Valid` nested feature sections; one source per default; secrets have no default. [Config](resources/config.md).
- **Remote commands:** go through the shared operation coordinator. ACK is not completion; only a fresh observation confirms. Retry only failures that prove non-delivery. [Async operations](resources/async-operations.md).
- **Never:** catch-log-return-null, `Thread.sleep` in tests, `block()` in a reactive path, logging tokens/secrets/whole configs or DTOs, a cache to cover an undefined source of truth.

## Load by task

Read one primary resource; add another only when the change crosses into it.

| Task | Resource |
|---|---|
| New feature, package placement, naming | [project-structure.md](resources/project-structure.md) |
| Need a full worked example (schema → repository → service → controller → tests) | [complete-example.md](resources/complete-example.md) |
| Any test | [testing.md](resources/testing.md) |
| In-memory state, concurrency, device commands, deadlines/retries, executors, lifecycle, persistence | [async-operations.md](resources/async-operations.md) |
| Domain exceptions, resolvers, REST advice, validation errors, logging | [errors.md](resources/errors.md) |
| Config records, profiles, secrets, annotation processors, HTTP client factory, UDP | [config.md](resources/config.md) |
| Records, Lombok, Bean Validation, MapStruct, partial updates | [dto-mapping.md](resources/dto-mapping.md) |
| GraphQL schema, controllers, permissions, batching | [graphql.md](resources/graphql.md) |
| REST endpoints, outbound REST clients | [rest.md](resources/rest.md) |
| Code returns `Mono`/`Flux`, owns `Sinks`, or serves subscriptions | add [reactive.md](resources/reactive.md) |

## Work in vertical slices

Each slice crosses every layer it needs (schema → controller → service → state/client → tests) and is verified before the next. Never all DTOs, then all services, then the API. Config, permissions, lifecycle, timeouts and concurrency belong to the slice that introduces them.

## Done

- Main **and test** code compile; focused tests and the repository's required checks ran (`.\mvnw.cmd verify` runs `*IT` too).
- Denied, invalid and failure paths of the slice are tested, not just the happy path.
- Report what was executed (with counts), what was only inspected, and what is blocked. Inspection is not a passing test.

Editing this skill: run the scenarios in [evals/maintenance.md](evals/maintenance.md).
