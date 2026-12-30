# DTO and Mapping Patterns

Choose representations by contract and state semantics. Default to records; MapStruct for repeated/nested conversions; strict unmapped-target checks everywhere.

## Table of Contents

- [Decide where a representation boundary exists](#decide-where-a-representation-boundary-exists)
- [Naming and package layout](#naming-and-package-layout)
- [Records, mutable classes, and collection ownership](#records-mutable-classes-and-collection-ownership)
- [Input validation and serialization](#input-validation-and-serialization)
- [Choose manual mapping or MapStruct](#choose-manual-mapping-or-mapstruct)
- [Annotation processor setup](#annotation-processor-setup)
- [Strict MapStruct mappings](#strict-mapstruct-mappings)
- [Nested, collection, and enum mappings](#nested-collection-and-enum-mappings)
- [Nulls and defaults](#nulls-and-defaults)
- [Partial updates](#partial-updates)
- [Mapping verification](#mapping-verification)
- [Reactive](#reactive)

## Decide where a representation boundary exists

A DTO is a contract, not a mandatory class per layer. Separate representations only where a real difference exists:

| Boundary | Reasons for separation |
|---|---|
| Request → use case | Writable fields, validation, caller-independent command semantics |
| Domain → public output | Sensitive/internal fields, stable versioning, flattened or computed view |
| External protocol → domain | Wire names, units, foreign enums/codes, malformed or missing data |
| Persistence → domain/output | Lazy proxies, persistence lifecycle, query-specific projection |

GraphQL and REST are parallel adapters, not a chain. Share one safe record only when fields, nullability, validation and exposure are intentionally identical. Do not copy an enum or DTO just to add a transport suffix.

Keep desired and observed values distinct: mapping a command into an observed snapshot falsely claims the remote change succeeded. Mapping must not grant permissions, generate identities as a hidden side effect, or swallow a protocol rejection. See [core-patterns.md](core-patterns.md).

## Naming and package layout

- Put types in the owning feature: `feature/<name>/dto` (wire/transport contracts), `feature/<name>/model` (domain state, enums), `feature/<name>/mapper`. Subdivide `dto/` by sub-area (`dto/network`, `dto/telemetry`) only when it aids navigation.
- Suffix by role: `*Gql` (GraphQL output type), `*InputDto`/`*Input` (GraphQL/REST input), `*Response` (body read from an external API), `*Request` (body sent to an external API or REST request), `*Dto` (other wire shapes). Domain models carry no suffix.
- Follow the project's type prefixes where established (e.g. `E`-prefixed enums, `I`-prefixed listener/SPI interfaces). Do not introduce them into a project that lacks them.
- Put a class-level constraint and its validator next to the DTO they validate.

## Records, mutable classes, and collection ownership

Make DTOs, domain snapshots, value objects and projections records. Put domain-meaningful predicates and factories on the record instead of repeating raw expressions at call sites:

```java
@Builder
public record Order(
        @NonNull String orderId,
        String customerId,
        List<String> lineIds,
        @With OrderStatus status) {

    public Order {
        lineIds = List.copyOf(lineIds);
    }

    public static Order empty(String orderId) {
        return new Order(orderId, null, List.of(), OrderStatus.UNKNOWN);
    }

    public boolean belongsTo(String customerId) {
        return Objects.equals(this.customerId, customerId);
    }
}
```

- Records are **shallowly immutable**. Copy collection components with `List.copyOf`/`Map.copyOf` in the compact constructor (rejects null containers/elements — choose that policy deliberately) and copy every collection component, not just some. `Collections.unmodifiableList(source)` is only a view.
- Mutable element types and arrays break immutability and record equality (arrays compare by reference). Convert them to immutable values.
- Use a class only for owned lifecycle/identity, transitions behind named methods, or a verified framework constraint (e.g. JPA entities). Never default to `@Data`. See [lombok-guide.md](lombok-guide.md).
- Record `toString` prints every component. Secret-bearing types need explicit redaction; never log whole credential/config records.

## Input validation and serialization

```java
public record SetModeRequest(
        @NotBlank String deviceId,
        @NotNull DeviceMode mode,
        @Size(max = 200) String reason) {
}
```

- `@NotBlank` is for strings; use `@NotNull` for enums/objects. Most constraints (e.g. `@Size`) accept null. Use `@Valid` for nested objects. Details: [validation-and-caching.md](validation-and-caching.md#constraint-types-and-nullability).
- Annotations do not run on `new Record(...)`. Keep non-negotiable invariants in the compact constructor or the service boundary, not only in controller validation.
- Jackson deserializes records via the canonical constructor; no setters or no-arg constructor needed. Boot 4 defaults to Jackson 3 (`tools.jackson.databind`), Boot 3 to Jackson 2 (`com.fasterxml.jackson.databind`); annotations stay in `com.fasterxml.jackson.annotation` in both. Check the resolved mapper before changing imports.
- For outbound partial request bodies, annotate the record `@JsonInclude(JsonInclude.Include.NON_NULL)` so unset components are omitted rather than sent as explicit nulls.
- Add `@JsonProperty` only when the wire name differs. Test with the application's configured mapper, not a fresh `new ObjectMapper()`.

## Choose manual mapping or MapStruct

- A few straightforward fields: a constructor call or a static factory is fine.
- Repeated, nested, multi-source or evolving mappings: a MapStruct mapper in `feature/<name>/mapper`.
- Keep mappers deterministic, side-effect-free and I/O-free. A complicated mapper usually means the conversion is a domain operation; move it to the domain/service.

## Annotation processor setup

Use the [shared processor setup](configuration.md#dependency-and-processor-configuration): `mapstruct-processor`, `lombok`, and `lombok-mapstruct-binding` on the compiler's annotation-processor path (main and test). Set the unmapped-target policy globally as a compiler argument so no mapper can forget it:

```xml
<compilerArgs>
    <arg>-Amapstruct.unmappedTargetPolicy=ERROR</arg>
</compilerArgs>
```

Verify with a clean command-line build; IDE-generated classes can hide missing processor configuration.

## Strict MapStruct mappings

```java
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface OrderMapper {

    @Mapping(target = "status", ignore = true)
    @Mapping(target = "lineIds", source = "response.lines")
    Order toOrder(String orderId, OrderResponse response);

    @Mapping(target = "orderStatus", source = "status")
    OrderGql toGql(Order order);

    default OrderLineGql toLineGql(OrderLine line) {
        return new OrderLineGql(line.id(), line.quantity());
    }
}
```

- One interface per feature, `componentModel = SPRING`, injected by constructor. With the global `ERROR` policy, every unpopulated target needs an explicit `ignore = true` (with the reason obvious or commented — e.g. filled later by a service).
- Use multi-source methods (`toOrder(String orderId, OrderResponse response)`) to add identity/context from the caller instead of post-mapping mutation.
- Prefer a typed `default` method (picked automatically by source/target type) or a `@Named` method over `expression = "java(...)"`. Expression strings are not refactor-safe or compile-checked until generation; use them only when nothing else works.
- Strict targets do not protect against same-name sensitive fields. Restricted outputs get an output type containing only permitted fields.
- If a mapper `uses` other mappers, keep the Spring component model and constructor injection; do not mix in `Mappers.getMapper` at runtime.

## Nested, collection, and enum mappings

- Declare element mappings (`toLineGql`) and let MapStruct generate list/set methods.
- Use `uses = ChildMapper.class` for one-way dependencies; break cycles with IDs or bounded projections.
- Map external codes to enums through a named factory on the enum (`OrderStatus.fromCode(int)`) that throws on unknown values. Never silently map an unknown security/state value to a permissive default.
- `@Named` must be `org.mapstruct.Named`; reference it with `qualifiedByName`.

```java
@Mapping(target = "timeoutMillis", source = "timeout", qualifiedByName = "toMillis")
JobGql toGql(Job job);

@Named("toMillis")
default long toMillis(Duration timeout) {
    return timeout.toMillis();
}
```

## Nulls and defaults

A generated mapping returns null for a null source; iterable mappings return null for a null collection. Custom methods, expressions and multi-source methods can differ — inspect generated code.

| Mechanism | Controls |
|---|---|
| `NullValueMappingStrategy` | Result when the source argument is null |
| `NullValuePropertyMappingStrategy` | Null source-property handling in update mappings |
| `NullValueCheckStrategy` | Generated null checks around property reads |
| `defaultValue` / `defaultExpression` | Fallback for a null source property |

- Use `defaultExpression = "java(List.of())"` (with `imports = List.class`) when the output contract is a non-null list. Do not normalize null to empty when null means "unknown/not observed".
- Do not hide domain defaults (e.g. a default volume or limit) in `defaultValue`; put them in a named constant/factory in the owning model.
- Custom `default` methods must handle null input explicitly (`activity == null ? null : ...`).

## Partial updates

Decide the protocol first: full replace, patch (absent = unchanged, null = clear), or domain transition (may need authorization/confirmation).

- Plain nullable components collapse absent and null. Use the existing presence-aware representation (Spring GraphQL `ArgumentValue<T>` where supported).
- For immutable records, build a replacement: `@With` for one component (`order.withStatus(confirmed)`), or a named method copying several (`withLinesOf(other)`). See [lombok-guide.md](lombok-guide.md).
- For mutable targets where null deliberately means "no change", `@BeanMapping(nullValuePropertyMappingStrategy = IGNORE)` with `@MappingTarget`; it cannot clear a field.
- Never let a patch overwrite identity, ownership, permissions, server timestamps or confirmed state. Validate the resulting object.

## Mapping verification

- Unit-test each mapper with `Mappers.getMapper(XMapper.class)` (no Spring context) when it has no injected collaborators.
- Assert the whole result with record equality (`assertThat(mapper.toOrder(...)).isEqualTo(new Order(...))`), not field by field.
- Cover null sources/nested nulls, empty collections, renamed fields, units, every enum code and the unknown-code failure.
- Skip tests for trivial field-by-field mappers with no logic; test the ones with conversions, defaults, qualifiers or multi-source logic. See [testing.md](testing.md).
- Exercise real REST/GraphQL binding for omitted vs null and field exposure.

## Reactive

Applies only when the project uses Reactor/WebFlux.

- Emit records only. Values shared across subscribers or replayed by sinks must be immutable; a mutable DTO in a multicast stream is a data race.
- Record equality is the change-detection contract: `distinctUntilChanged()` and "publish only if `!saved.equals(previous)`" depend on correct `equals`, so keep components value-typed (copied lists, no arrays).
- Call mappers synchronously inside operators (`.map(orderMapper::toGql)`). Never put I/O, `block()` or subscriptions in a mapper.
- Bridge optional lookups with `Mono.justOrEmpty(optional)`, not `Mono.just(optional.get())`.
- Update immutable state in a stream with `@With`/named copy methods (`.map(o -> o.withStatus(s))`), never by mutating the emitted object.
