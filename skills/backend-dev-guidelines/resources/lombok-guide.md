# Lombok Guide

Use Lombok to remove mechanical code, never to hide ownership, identity, validation or lifecycle decisions. The default toolkit is small: `@RequiredArgsConstructor` and `@Slf4j` on Spring beans; `@Builder`, `@With` and `@NonNull` on records. Everything else needs a reason.

## Table of Contents

- [Choose the type before its annotations](#choose-the-type-before-its-annotations)
- [Constructor injection](#constructor-injection)
- [Records with Builder, With, and NonNull](#records-with-builder-with-and-nonnull)
- [Getters, setters, Data, and Value](#getters-setters-data-and-value)
- [Secret-safe string representations](#secret-safe-string-representations)
- [Equality and hash codes](#equality-and-hash-codes)
- [JPA-specific cautions](#jpa-specific-cautions)
- [Build integration and verification](#build-integration-and-verification)
- [Reactive](#reactive)

## Choose the type before its annotations

| Need | Starting point |
|---|---|
| DTO, snapshot, value object, projection, config properties | Record (no Lombok, or `@Builder`/`@With`/`@NonNull`) |
| Spring service/controller/repository/client | `@RequiredArgsConstructor` + `@Slf4j` (if it logs) |
| Controlled mutable state or lifecycle | Class with named operations, selective `@Getter` at most |
| Framework-constrained bean/entity | Class satisfying the verified framework contract |

Records already generate constructor, accessors, `equals`/`hashCode` and `toString`. Do not use Lombok `@Value` for new types; keep it only on existing bean-style APIs that cannot migrate compatibly.

## Constructor injection

```java
@Service
@Validated
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderClient orderClient;
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
}
```

- `@RequiredArgsConstructor` takes **uninitialized** final fields only. Initialized finals (maps, sinks, locks) are owned state, not dependencies.
- One constructor needs no `@Autowired`. Never use field injection.
- Write the constructor by hand when a parameter needs `@Qualifier` or Spring's `@Value("${...}")`; Lombok does not copy field annotations to parameters unless `lombok.config` says so, and a short manual constructor beats global config for one injection point.
- Do not use `@AllArgsConstructor` on beans (it pulls in mutable/config fields) or `@NoArgsConstructor(force = true)` (bypasses invariants).
- Beware the two `@Value`s: `lombok.Value` (immutable class) vs `org.springframework.beans.factory.annotation.Value` (property injection). Check the import.

## Records with Builder, With, and NonNull

- `@Builder` on a record: use it when the record has many components or many optional ones; callers read `Order.builder().orderId(id).status(NEW).build()`. Small records use the canonical constructor.
- A builder leaves unset components null. If the compact constructor does `List.copyOf(lines)`, an unset `lines` throws NPE — require it, or default explicitly (`lines = lines == null ? List.of() : List.copyOf(lines)`) when "absent" really means empty.
- `@With` on one component (or on the record) generates `withX(value)` copies. Use it for single-component replacement (`order.withStatus(CONFIRMED)`, `request.withNightMode(true)`). When a change spans several components or encodes a rule, write a named method (`withLinesOf(other)`) instead of chaining withers at call sites.
- Lombok `@NonNull` on a record component adds a null check to the canonical constructor. It is a programming-error guard, not Bean Validation, non-blank, or domain validation.
- `toBuilder = true` is a shallow copy; collection ownership still comes from the compact constructor.
- Use `@Jacksonized` only if builder-based deserialization is truly needed; records deserialize via the canonical constructor.

## Getters, setters, Data, and Value

- `@Getter` exposes the reference; it does not copy collections. Use it selectively on classes with owned state (e.g. a store's read-only views).
- No `@Setter` on identity, ownership, permissions, confirmed state, or fields with transition rules. Expose named transition methods instead.
- No `@Data`: it bundles setters, equality, `toString` and constructor behavior you did not choose. Not for DTOs (use records), aggregates, sessions, credentials or entities.
- Handwrite defensive-copy getters and invariant-checking constructors; Lombok skips generation when a matching member exists.

## Secret-safe string representations

- Record and Lombok `toString` print every field. For secret-bearing classes use an allowlist: `@ToString(onlyExplicitlyIncluded = true)` with `@ToString.Include` on safe fields. For secret-bearing records override `toString` with redaction.
- For configuration printed at startup, mark secret components with a project marker annotation (e.g. `@SensitiveConfig` on the record component) and redact them in the printer.
- None of this stops explicit `getToken()` logging, JSON serialization or exception-message leakage. Log named safe fields, never whole requests/configs.
- Keep relationships, streams, payload bytes and large collections out of `toString`.

## Equality and hash codes

- Decide value equality vs stable identity vs object identity before generating anything.
- Records give value equality over all components — right for snapshots and for change detection (`saved.equals(previous)`), wrong if a component is mutable.
- Never generate equality on Spring beans or operation/lock tokens; cleanup must remove the exact instance.
- For JPA identity and proxies, handwrite and test equality instead of `@EqualsAndHashCode`.

## JPA-specific cautions

Only for actual JPA entities (a JDBC/SQL dependency alone is not JPA).

- Entities are classes, never records; records serve as their DTOs/projections.
- Provide the required no-arg constructor as `@NoArgsConstructor(access = AccessLevel.PROTECTED)`.
- No `@Data`, no entity-wide `@Builder`, no setters for ID/version/ownership. Handwrite equality; test new/persisted/detached/proxied states.
- Avoid final entity classes/methods when the provider proxies them.

## Build integration and verification

- Use the [shared processor setup](configuration.md#dependency-and-processor-configuration): `lombok` plus `lombok-mapstruct-binding` before/with `mapstruct-processor` on the annotation-processor path, for main and test compilation.
- Inspect `lombok.config` and delomboked code when constructor signatures or annotation copying are unclear. Verify with a clean command-line build.
- Do not unit-test generated getters, records, `equals` or `toString`. Test what generation cannot prove: compact-constructor validation, builder null/default handling, defensive copies, redaction, qualifier wiring. See [testing.md](testing.md).
- `@Slf4j` only generates the logger. Follow the [logging policy](exception-handling.md#logging-and-diagnostics); use placeholders, not concatenation.

## Reactive

Applies only when the project uses Reactor/WebFlux.

- Beans owning `Sinks`/subscription maps initialize them as `private final` fields; `@RequiredArgsConstructor` correctly excludes them from the constructor.
- Transform emitted state with `@With`/named copy methods inside operators; never use setters on objects already emitted.
- Log from operators with `@Slf4j` and context fields: `.doOnError(e -> log.warn("Could not read order {}", orderId, e))`.
- Never generate `equals` on types used with `distinctUntilChanged()` unless every component is immutable; a mutable component breaks deduplication.
