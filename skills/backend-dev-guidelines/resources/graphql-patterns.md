# GraphQL Patterns

Schema-first Spring for GraphQL. `OrderService`, `OrderMapper`, `OrderGql`, `OrderInput`, and `RequiresPermission` are illustrative application types, not framework APIs.

## Table of Contents

- [Discover before implementing](#discover-before-implementing)
- [Schema layout and contract](#schema-layout-and-contract)
- [Input binding and validation](#input-binding-and-validation)
- [Thin controllers](#thin-controllers)
- [Command completion semantics](#command-completion-semantics)
- [Pagination and batching](#pagination-and-batching)
- [Authorization and transport security](#authorization-and-transport-security)
- [Errors and verification](#errors-and-verification)
- [References](#references)
- [Reactive](#reactive)

## Discover before implementing

Read the build, schema directory, `RuntimeWiringConfigurer`, existing controllers, service return types, security config and GraphQL interceptors, exception resolvers, and controller tests. Match the resolved Boot, Spring GraphQL, GraphQL Java, and Spring Security versions; Boot 4 moved test auto-configuration (`org.springframework.boot.graphql.test.autoconfigure.GraphQlTest`).

## Schema layout and contract

Define the SDL first, then align Java binding, validation, mapping, and tests. Boot merges every `.graphqls` under `classpath:graphql/**`. Follow the project's layout; the team default is:

```text
src/main/resources/graphql/
  queries/queries.graphqls              # the single `type Query`
  mutations/mutations.graphqls          # the single `type Mutation`
  subscriptions/subscriptions.graphqls  # the single `type Subscription`
  types/<Feature>.graphqls              # feature types, inputs, enums
  scalars.graphqls                      # scalar declarations
```

Define each root type once; a project that splits roots per feature uses `extend type Query` instead.

```graphql
enum EOrderStatus { OPEN SHIPPED CANCELLED }

input OrderInput {
  status: EOrderStatus!
  note: String
}

type Order {
  id: ID!
  status: EOrderStatus!
  note: String
}

type Query {
  "Current order. Fails with NOT_FOUND when the order does not exist."
  order(orderId: ID!): Order!
}

type Mutation {
  updateOrder(orderId: ID!, input: OrderInput!): Order!
}
```

- Keep separate `input` and output types even when they look alike.
- Use `ID!` for identifiers (binds to `String`). `Int` is signed 32-bit; use a `Long` scalar for `long`.
- Declare custom scalars in `scalars.graphqls` and register them in one `RuntimeWiringConfigurer` bean (e.g. `ExtendedScalars.GraphQLLong`, `DateTime`, `Date`). A declaration alone provides no coercion.
- SDL enum values equal Java enum constants. Follow the project's enum naming (e.g. an `E` prefix) identically in SDL and Java.
- Choose nullability deliberately: `[Order!]!` allows an empty list but no null list/elements; a failed non-null field nulls the nearest nullable ancestor. A nullable lookup may return null for absence when that is the documented contract.
- Document non-obvious semantics (cursor rules, error cases, emission order) with SDL descriptions (`"..."`), which clients see through introspection; `#` comments are invisible to them.

## Input binding and validation

```java
public record OrderInput(
        @NotNull EOrderStatus status,
        @Size(max = 500) String note) {}
```

- Put constraints on input record components and the controller parameter: `@Argument @Valid OrderInput input`, `@Argument @NotBlank String orderId`. Spring GraphQL applies Bean Validation to `@Argument` parameters itself and raises `ConstraintViolationException`; do not add class-level `@Validated` to GraphQL controllers. Prefer constraint annotations over hand-written static validator helpers.
- `@NotBlank` for strings, `@NotNull` for enums/objects; `@Size` does not imply non-null. Required nested inputs need `@NotNull @Valid`; collections need size limits and element constraints.
- GraphQL rejects invalid enum values and missing non-null arguments before the controller runs. Test the real resolver rather than assuming an error shape.

### Omission is not explicit null

For partial updates define three outcomes: omitted = unchanged, explicit null = clear or reject, value = replace. A nullable field collapses omission and null. Where the distinction matters, use `org.springframework.graphql.data.ArgumentValue<T>` (`isOmitted()`, `value()`), avoid SDL defaults that defeat patch semantics, and test omitted/null/value cases. Keep a plain nullable field when omission and null intentionally mean the same thing.

## Thin controllers

- Place controllers in `feature/<name>/controller/<Name>Controller`, annotated `@Controller` with `@RequiredArgsConstructor` and `private final` service and mapper fields.
- Name the method after the schema field; give the mapping annotation a value only when the Java name differs. `@Argument` names come from `-parameters` (set by the Boot parent); name them explicitly if the build lacks it.
- Each operation binds, delegates to one service call, and maps the result with the feature's MapStruct mapper. No business rules, no try/catch: exceptions propagate to the resolvers.
- Never return domain or persistence objects carrying internal state; return GraphQL DTOs with one consistent suffix per project (e.g. `OrderGql`).
- Put computed or converted fields in a dedicated `@Controller` named `<Type>FieldResolver` using `@SchemaMapping(typeName = "Order", field = "createdAt")`, instead of adding presentation fields to DTOs.
- A mutation returns the changed resource or a designed payload, not a constant `true`.
- Every operation carries a security annotation (see [Authorization](#authorization-and-transport-security)).

```java
@Controller
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    @QueryMapping
    @RequiresPermission("ORDER_VIEW")
    public OrderGql order(@Argument String orderId) {
        return orderMapper.toGql(orderService.getOrder(orderId));
    }

    @MutationMapping
    @RequiresPermission("ORDER_EDIT")
    public OrderGql updateOrder(@Argument String orderId, @Argument @Valid OrderInput input) {
        return orderMapper.toGql(orderService.updateOrder(orderId, orderMapper.toCommand(input)));
    }
}
```

If the service is asynchronous, return its type (`CompletableFuture<OrderGql>` via `thenApply(orderMapper::toGql)`). Never call `.join()`, `.get()`, or `.subscribe()` in a controller.

## Command completion semantics

A mutation's return type promises a state. Name which milestone completes it:

| Milestone | What the response may promise |
| --- | --- |
| Accepted | Request admitted; execution may still fail. |
| ACK | Peer acknowledged the command; not necessarily applied. |
| Confirmed | A fresh, correlated observation satisfies the requested state. |

Return the resource type only for confirmed results; otherwise return a designed acceptance payload. Document timeout, rejection, busy, and unknown-outcome behavior. GraphQL serializes top-level mutation fields only within one request; concurrency control belongs in the service.

## Pagination and batching

- Bound every growing collection: validate page/count arguments and enforce a server maximum.
- Cursors are opaque, bound to the original filter/resource, and rejected with `BAD_REQUEST` when malformed or foreign. Order by a stable key with a unique tie-breaker.
- Avoid N+1 nested loads (including remote calls): `@BatchMapping` for simple associations, `BatchLoaderRegistry`/`DataLoader` for explicit keys or context. Keep loader caches per request, enforce access in batch loads, and cap batch sizes.

## Authorization and transport security

Every operation declares exactly one policy: a permission annotation, `@PreAuthorize("isAuthenticated()")`, or membership in an explicit public-operations allowlist. Fail fast when one is missing: a `SmartInitializingSingleton` scans `@Controller` beans (via `AopUtils.getTargetClass`) for mapping annotations and aborts startup on violations, backed by a unit test over the same inspector.

Express domain permissions as a meta-annotation over `@PreAuthorize`:

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAuthority(T(com.example.auth.Permission).fromName('{value}').authority())")
public @interface RequiresPermission {
    String value();
}
```

- `{value}` templating needs Spring Security's annotation-template support (`AnnotationTemplateExpressionDefaults`, 6.4+); confirm your version enables it and prove allow and deny in a slice test. Validate permission names at startup, not on first call.
- Enable `@EnableMethodSecurity` in the security configuration. Annotations on directly constructed objects or self-invocations are not enforced.
- An authority does not prove ownership. The service checks the caller's scope before reading, watching, or commanding a resource.
- Keep the HTTP chain restrictive: enumerate public routes, restrict CORS to intended origins. A global `permitAll` with wildcard CORS is not a template, even when method security guards every field. CSRF rules: see [REST security](rest-api-patterns.md#security-boundaries).
- Do not authorize by scanning document text or field names; aliases, fragments, and mixed public/protected operations defeat it. Field/method checks during execution are the real enforcement.
- Limit introspection exposure, document size, depth/complexity, and rate proportionally to exposure. Disabling introspection is not authorization.

## Errors and verification

Errors use ordered `DataFetcherExceptionResolver`s and a stable `extensions.code`; see [Exception Handling](exception-handling.md#graphql-error-phases).

Test each controller with a slice:

- `@GraphQlTest(OrderController.class)` plus `@Import` of the scalar config, the exception resolvers it relies on, and a nested `@TestConfiguration @EnableMethodSecurity`; `@MockitoBean` the service.
- Set `SecurityContextHolder` per test with a `UsernamePasswordAuthenticationToken` and `SimpleGrantedAuthority`; clear it in `@AfterEach`.
- Cover: allowed permission, wrong permission, unauthenticated, invalid input → `BAD_REQUEST`, internal failure → sanitized error with code, nullability and omitted/null inputs.
- One `*IT` per feature: real login, then the happy path over HTTP (subscriptions over WebSocket).
- Batching tests prove reduced I/O, not just the annotation. See [Testing](testing.md).


## Reactive

Applies when services return `Mono`/`Flux` and always for subscriptions, which Spring GraphQL requires to return a Reactive Streams `Publisher`.

- Controllers return the service's `Mono<T>`/`Flux<T>` mapped with `.map(mapper::toGql)`. Never call `block()`, `subscribe()`, or `toFuture().join()` in a controller or service.
- Create failures lazily: `Mono.error(() -> new XxxException(...))`, and wrap side-effecting service bodies in `Mono.defer`.

### Subscription contract

```java
@SubscriptionMapping
@RequiresPermission("ORDER_VIEW")
public Flux<OrderGql> order(@Argument String orderId) {
    return orderService.observeOrder(orderId).map(orderMapper::toGql);
}

@QueryMapping("order")
@RequiresPermission("ORDER_VIEW")
public Mono<OrderGql> orderQuery(@Argument String orderId) {
    return order(orderId).next()
            .timeout(QUERY_TIMEOUT)
            .switchIfEmpty(Mono.error(() -> new SnapshotUnavailableException("order")));
}
```

- When a query and subscription expose the same state, derive the query from the stream as above: first value, a shared timeout constant, and a typed error when the stream completes empty.
- The service decides and documents: scope (per resource/client; never broadcast another caller's state), initial value (current snapshot + updates, or updates only), ordering, loss on slow consumers, reconnect behavior (client re-reads current state), and termination when the resource disappears.
- `replay().latest()` gives late subscribers the current state; it is not a durable log or proof of fresh command confirmation.

### Demand, emissions, and cleanup

- Per-resource sinks live in a `ConcurrentHashMap<String, Sinks.Many<T>>` populated with `computeIfAbsent`. Removing the resource removes the sink and calls `tryEmitComplete()` so subscribers end.
- Choose the sink deliberately: `multicast().directBestEffort()` for live observations where slow subscribers may miss values (document it); `replay().latest()` for current-state streams; a per-subscriber `unicast()` bridge only with a bounded queue (`onBackpressureBuffer(Queues.<T>get(256).get())`). Never use an unbounded buffer as the production default.
- Serialize concurrent producers (synchronize on the sink around `tryEmitNext`, or emit from one thread). Inspect `EmitResult`: treat `FAIL_ZERO_SUBSCRIBER`/`FAIL_OVERFLOW` as expected only for best-effort streams, ignore `FAIL_CANCELLED`, otherwise `orThrow()`. Do not spin unbounded on `FAIL_NON_SERIALIZED`.
- Allocate per-subscriber listeners inside `Flux.defer`; release them in `doFinally`, which must log and never throw. Use `usingWhen` for asynchronous cleanup.
- Wrap blocking calls with `Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())`; use `publishOn(boundedElastic())` before blocking work in a stream. Never block a Netty/event-loop or sink-emitting thread.
- Bound retries/reconnects (`Retry.backoff(...)` with max backoff) and reconcile state after reconnect; retrying a publisher can re-install listeners.

### Snapshot and confirmation races

- **Snapshot plus updates:** reading the current value and then subscribing to the sink (`updates.startWith(current)` with `current` read first) loses an update in between. Subscribe first and deduplicate by revision, read under the same lock as `save`, or keep the current value in a `replay().latest()` sink.
- **Command confirmation:** register the watch before dispatching the command, correlate by request ID or revision, then await the target with a timeout. A replayed old value matching the target does not prove this command succeeded; report the unknown outcome on timeout.

### WebSocket authentication

- Authenticate in `WebSocketGraphQlInterceptor.handleConnectionInitialization` from the `connection_init` payload using the same token service as HTTP; reject with `BadCredentialsException`. Store the `Authentication` in session attributes.
- In `intercept`, propagate it with `chain.next(request).contextWrite(ctx -> ctx.put(SecurityContext.class.getName(), new SecurityContextImpl(auth)))` so method security sees it; clear the attribute in `handleConnectionClosed`.
- A connection-time check does not enforce later expiry, logout, or permission changes; define revalidation/termination policy or document the limit.

### Testing

- `StepVerifier` with a bounded `.verify(VERIFY_TIMEOUT)`; `GraphQlTester.executeSubscription().toFlux()` for subscriptions.
- Prove laziness (no source call before subscribe), cleanup on cancel (`TestPublisher.assertCancelled()`, listener count back to baseline), concurrent emissions, and empty-stream query errors.
