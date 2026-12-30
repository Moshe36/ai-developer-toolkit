# Validation, State, and Caching

Validate at trust boundaries, enforce invariants in the owning layer, and classify state before choosing any eviction policy. A repository, session registry, observation stream and disposable cache are not interchangeable.

## Table of Contents

- [Inspect before choosing annotations or a cache](#inspect-before-choosing-annotations-or-a-cache)
- [Constraint types and nullability](#constraint-types-and-nullability)
- [Shared composed constraints](#shared-composed-constraints)
- [Boundary and method validation](#boundary-and-method-validation)
- [Cross-field rules](#cross-field-rules)
- [Validation errors and tests](#validation-errors-and-tests)
- [Validation is not authorization](#validation-is-not-authorization)
- [Classify state before eviction](#classify-state-before-eviction)
- [Spring cache abstraction](#spring-cache-abstraction)
- [Invalidation and consistency](#invalidation-and-consistency)
- [Reactive](#reactive)

## Inspect before choosing annotations or a cache

Read the build (`spring-boot-starter-validation`, cache dependencies), the existing shared constraints package, exception resolvers/advice, and who owns runtime state. Trace every caller of a changed boundary, including scheduled jobs and event handlers. Do not add Caffeine because a service has a map.

## Constraint types and nullability

| Value | Constraint | Limit |
|---|---|---|
| Required text/ID | `@NotBlank` (or the project's composed `@RequiredId`), optionally `@Size` | Already rejects null; `@NotNull` is redundant |
| Required enum/object | `@NotNull(message = "Order is required")` | `@NotBlank` is only for character sequences |
| Number/range | `@Min`/`@Max`, `@Positive`, `@PositiveOrZero` | Nullable wrappers still need `@NotNull` if required |
| Optional format | `@Email`, `@Pattern` | Null is valid |
| Collection | `@NotEmpty` or `@NotNull` + `@Size` | Does not constrain elements; use `List<@NotNull @Valid X>` |
| Nested object | `@Valid` (+ `@NotNull` if required) | `@Valid` is not a constraint; it skips null |
| Duration/byte size | Named check or custom constraint | `@Positive Duration` is unsupported |

```java
public record CreateOrderInput(
        @NotBlank @Size(max = 100) String name,
        @NotNull OrderKind kind,
        @NotNull @Min(1) @Max(100) Integer quantity,
        @NotEmpty @Size(max = 32) List<@NotNull @Valid LineInput> lines) {}
```

- Use wrappers (`Integer`, `Boolean`) when absence matters; a primitive cannot distinguish omitted from default.
- Put a bound shared with domain code in a constant and reference it: `@Min(MIN_VOLUME) @Max(MAX_VOLUME) int volume`.
- Add `message` when it states a stable domain rule ("ID is required"); defaults are fine otherwise.
- Match GraphQL schema nullability to the Java constraints; GraphQL coercion may reject before Bean Validation runs. Prefer separate create/update inputs over validation groups.

## Shared composed constraints

When the same rule repeats across features (IDs, codes), define one composed constraint in the shared `annotations` package instead of repeating `@NotBlank(message = ...)` or writing static checker utilities:

```java
@Documented
@NotBlank
@Constraint(validatedBy = {})
@ReportAsSingleViolation
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE,
        ElementType.TYPE_USE, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiredId {
    String message() default "ID is required";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

`@ReportAsSingleViolation` yields one stable message. Include `PARAMETER` for method validation and `RECORD_COMPONENT`/`TYPE_USE` for records and container elements.

## Boundary and method validation

- **Controllers:** `@Valid @RequestBody` (REST) or `@Argument @Valid` (GraphQL) on input DTOs. Spring 6.1+ validates controller methods natively; do not put `@Validated` on controllers.
- **Services, repositories, clients:** annotate the class `@Validated` and constrain parameters (`find(@RequiredId String orderId)`, `save(@NotNull(message = "Order is required") Order order)`). This guards every entry path — jobs, listeners, other services — not just HTTP.
- Method validation runs only through the Spring proxy: self-invocation and `new` bypass it.
- Do not strengthen parameter constraints in overriding implementations; put them on the interface or the concrete bean consistently.
- Keep validators local and side-effect-free. Existence, uniqueness, ownership and state transitions belong to the service/domain, not a validator doing I/O.

```java
@Repository
@Validated
public class OrderRepository {
    private final ConcurrentHashMap<String, Order> ordersById = new ConcurrentHashMap<>();

    public Optional<Order> find(@RequiredId String orderId) {
        return Optional.ofNullable(ordersById.get(orderId));
    }
}
```

## Cross-field rules

Use a class-level constraint only for a relationship one field cannot express. Put the annotation and validator next to the DTO; put named predicates on the record so the validator reads as rules:

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DeliveryInputValidator.class)
public @interface ValidDeliveryInput {
    String message() default "Invalid delivery input";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

```java
public class DeliveryInputValidator implements ConstraintValidator<ValidDeliveryInput, DeliveryInput> {

    @Override
    public boolean isValid(DeliveryInput input, ConstraintValidatorContext context) {
        if (input == null || input.mode() == null || input.isPickup()) {
            return true;
        }
        if (input.hasCompleteAddress()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("DELIVERY mode requires a complete address")
                .addConstraintViolation();
        return false;
    }
}
```

- Return `true` for null and leave requiredness to `@NotNull`.
- Use `disableDefaultConstraintViolation()` + one violation per problem when clients need specific messages; add `addPropertyNode` when they need field paths.
- Validators must be stateless and thread-safe. Define inclusive/exclusive bounds explicitly.

## Validation errors and tests

- Map `ConstraintViolationException` and `MethodArgumentNotValidException`/`HandlerMethodValidationException` centrally (`@RestControllerAdvice` or a GraphQL `DataFetcherExceptionResolverAdapter`) to a client error with a stable code extension. Do not echo rejected secrets or full payloads. See [exception-handling.md](exception-handling.md).
- Test constraints/validators with a plain `Validator` from `Validation.buildDefaultValidatorFactory()` (close the factory in `@AfterAll`): null, each missing part, boundaries, valid.
- Test method validation through a proxy: `@SpringJUnitConfig({OrderRepository.class, ValidationAutoConfiguration.class})`, mock collaborators with `@MockitoBean`, assert `ConstraintViolationException` and the message for each constrained parameter (parameterize blank values like `" "`, `"\t\n"`). Keep behavior tests on a plain instance.
- Test the API boundary once for error shape. See [testing.md](testing.md).

## Validation is not authorization

A valid ID proves nothing about identity, ownership or role. Authorize on every entry path (queries, mutations, subscriptions, keepalive, logout) and before any cache read. Never trust a caller-supplied tenant/client ID as scope. If authorization lives inside a `@Cacheable` method, cache hits skip it.

## Classify state before eviction

| State | Example | Retention/invalidation |
|---|---|---|
| Authoritative in-memory | Current config, operation/conflict registry | Explicit lifecycle; arbitrary eviction breaks correctness |
| Observed state | Latest device/order snapshot from an external system | Replaced on fresh observation; cleared on disconnect/lifecycle event |
| Session state | Authenticated client, attempts, subscriptions | Security expiry, logout/revocation, coordinated cleanup |
| Durable state | Database/file records | Transaction semantics |
| Disposable derived cache | Recomputable expensive lookup | Bounded size + TTL; removal must be safe |

- Hold authoritative/observed in-memory state in a `@Repository` with a `ConcurrentHashMap` keyed by owner ID, store immutable values (`List.copyOf`), and expose an explicit `clear<Owner>Data(id)` called from the lifecycle event (e.g. disconnect). This is not a cache; do not replace it with TTL eviction.
- Expire session-like state (login attempts, sessions) with a `@Scheduled` sweep or explicit expiry check driven by an injected `Clock`, so tests control time.
- Only a disposable derived value justifies a cache. If none exists, add no cache.

## Spring cache abstraction

Only when a disposable derived cache is justified and Spring cache + Caffeine are installed:

```java
@Configuration(proxyBeanMethods = false)
@EnableCaching
class LookupCacheConfiguration {
    @Bean
    CaffeineCacheManager cacheManager() {
        var manager = new CaffeineCacheManager("orderViews");
        manager.setAllowNullValues(false);
        manager.setCaffeine(Caffeine.newBuilder().maximumSize(1_000).expireAfterWrite(Duration.ofSeconds(30)));
        return manager;
    }
}
```

- Always bound size and TTL; move them to validated properties if operators tune them.
- `@Cacheable` skips the method on hits — never put writes, auditing or authorization inside it. Annotate a public method on a separate bean; self-invocation bypasses the proxy.
- Key must include every input that changes the result (tenant, scope, filters). Default `SimpleKey` over multiple args is safe; never concatenate strings.
- Cache only immutable values; a hit returns the same shared object.
- With nulls disabled use `unless = "#result == null"`; decide negative caching explicitly.
- Local Caffeine is per-process; multiple nodes do not invalidate each other.

## Invalidation and consistency

- Map every write/event to every affected entry: item, lists, aggregates, negative entries. Updating an item does not evict lists.
- Evict after successful commit for transactional stores; test rollback.
- Observed state must follow ACK/confirmation, not optimistic mutation. A late response must not overwrite newer state without a correlation/version rule.
- Do not mix manual cache-aside and annotations for the same operation.

## Reactive

Applies only when the project uses Reactor/WebFlux.

- `@Validated` method validation on a method returning `Mono`/`Flux` throws `ConstraintViolationException` **synchronously at call time**, before any publisher exists. Test with `assertThatThrownBy(() -> service.observe(" "))`, not `StepVerifier.expectError`. Callers assembling streams lazily should wrap the call in `Mono.defer`/`Flux.defer` if they need the failure as an error signal.
- Observation repositories pair the state map with a per-owner `Sinks.Many` (`multicast().directBestEffort()`), publish only when the stored value changed, treat `FAIL_ZERO_SUBSCRIBER`/`FAIL_OVERFLOW` as expected misses (`orThrow()` otherwise), and on lifecycle clear remove the sink and `tryEmitComplete()` so subscribers terminate.
- Serialize concurrent `tryEmitNext` on one sink (e.g. `synchronized (sink)`); sinks are not safe for concurrent emission.
- Read-through over a remote source: `Mono.defer(() -> Mono.justOrEmpty(repository.find(id))).switchIfEmpty(fetchAndStore(id))`; do not use `@Cacheable` on `Mono`-returning methods unless the provider's async support is verified.
- Do not cache subscriptions or `Flux` instances as values; cache data, and share streams through sinks.
