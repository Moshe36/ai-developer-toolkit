# REST API Patterns

Contracts for inbound Spring MVC endpoints and outbound REST clients. Start from the project's HTTP conventions, security policy, and error envelope, not a CRUD scaffold. `Order*` types are illustrative.

## Table of Contents

- [Discover the stack and contract](#discover-the-stack-and-contract)
- [HTTP methods and resource semantics](#http-methods-and-resource-semantics)
- [Thin endpoint examples](#thin-endpoint-examples)
- [DTO and request validation](#dto-and-request-validation)
- [PUT, PATCH, and concurrent updates](#put-patch-and-concurrent-updates)
- [Bounded collections](#bounded-collections)
- [Security boundaries](#security-boundaries)
- [Outbound REST clients](#outbound-rest-clients)
- [Errors and OpenAPI](#errors-and-openapi)
- [Verification and references](#verification-and-references)
- [Reactive](#reactive)

## Discover the stack and contract

Inspect the build, existing controllers and clients, message converters, security chain, service return types, and tests. A project may expose GraphQL only and use REST solely as an outbound client; then design only what is requested. Follow existing paths, JSON naming, pagination, and versioning; do not introduce `/api/v1` or a second versioning scheme. Neither a springdoc nor a web dependency proves an endpoint exists.

## HTTP methods and resource semantics

| Method/result | Contract |
| --- | --- |
| `GET /orders/{id}` | No side effects; `200` or documented `404`. |
| `GET /orders` | Bounded filtered collection; empty → `200` with `[]`. |
| `POST /orders` | `201 Created` + `Location`. Not idempotent. |
| `PUT /orders/{id}` | Full replacement of the writable representation; idempotent. `200`/`204`. |
| `PATCH /orders/{id}` | Documented partial-update format, applied atomically. |
| `DELETE /orders/{id}` | `204` (or `200` with body); repeat → `404` or `204` by contract. |
| `202 Accepted` | Admitted, not completed; only with a real status-monitoring contract. |

Use nouns for resources and query parameters for filters. A command that is not a resource replacement is a deliberate `POST /orders/{id}/cancel`, not fake CRUD.

Status codes: `400` malformed/invalid input, `401` unauthenticated (with challenge), `403` denied, `404` missing, `409` state conflict, `412` failed precondition, `415` media type, `429` quota. Use `502`/`503`/`504` only for their actual gateway/availability/timeout meaning.

## Thin endpoint examples

```java
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    @GetMapping("/{orderId}")
    @RequiresPermission("ORDER_VIEW")
    public OrderDto getOrder(@PathVariable String orderId) {
        return orderMapper.toDto(orderService.getOrder(orderId));
    }

    @PostMapping
    @RequiresPermission("ORDER_EDIT")
    public ResponseEntity<OrderDto> createOrder(@RequestBody @Valid CreateOrderRequest request) {
        Order created = orderService.createOrder(orderMapper.toCommand(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{orderId}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(orderMapper.toDto(created));
    }
}
```

- Place controllers in `feature/<name>/controller`, with `@RequiredArgsConstructor` and `private final` service and mapper.
- Bind, delegate to one service call, map with the feature's MapStruct mapper. No business logic, no try/catch; errors go to the advice.
- Return the DTO for plain `200`; use `ResponseEntity` only when status or headers vary.
- Every endpoint declares a security policy (see [Security boundaries](#security-boundaries)).
- For an asynchronous service return its `CompletableFuture<T>` with `thenApply(mapper::toDto)`; never `.join()`/`.get()`. State which milestone completes the request (accepted, ACK, or confirmed). A request timeout does not cancel a side effect.
- `ServletUriComponentsBuilder` honors forwarded headers only if the trusted proxy configuration allows them.

## DTO and request validation

```java
public record CreateOrderRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull EOrderStatus status,
        @NotNull @Valid ShippingRequest shipping) {}
```

- Use dedicated request records; never bind entities or accept caller-controlled owner, tenant, authority, generated ID, or server-observed fields.
- `@NotBlank` for strings, `@NotNull` for enums/objects, `@NotNull @Valid` for required nested objects; boxed numerics when omission must not become `0`. Size/range constraints permit null.
- Validate path/query/header values with parameter constraints and allowlisted sort/filter values. Body validation does not cover them.
- Ownership, state transitions, and uniqueness are enforced in the service and store, atomically. Validation is not authorization.
- Errors map as described in [Exception Handling](exception-handling.md#validation-and-framework-errors). Do not add class-level `@Validated` to MVC controllers; Framework 6.1+ validates parameters itself.

## PUT, PATCH, and concurrent updates

- **PUT** replaces the full writable representation. A mapper ignoring nulls is not replacement.
- **PATCH** uses the project's existing format: JSON Merge Patch (omitted = unchanged, null = remove), JSON Patch (allowlisted paths/ops, applied atomically), or a typed request with explicit presence tracking. Nullable record fields cannot tell omitted from null. Validate the final state; reject clearing required fields.
- When lost updates matter, expose a version/ETag, require `If-Match`, check it atomically with the write, and return `412` when stale. Add versioning only for a real concurrent-update requirement.

## Bounded collections

- Enforce page/count minimum and server maximum, also in the service when other callers exist.
- Stable ordering with a unique tie-breaker; opaque cursors for large or changing sets. Do not leak a persistence `Page` type as the public contract.
- Bound filter lengths, batch inputs, and response sizes. Never load the full dataset to paginate in memory.

## Security boundaries

- Every endpoint declares one policy: a permission annotation (a meta-annotation over `@PreAuthorize`, see [GraphQL authorization](graphql-patterns.md#authorization-and-transport-security)), `@PreAuthorize("isAuthenticated()")`, or an explicit public route. Enable `@EnableMethodSecurity`.
- Keep a restrictive HTTP fallback (`anyRequest().authenticated()`) and enumerate public routes. Never use global `permitAll` or wildcard CORS as a template.
- Authority checks do not prove ownership; the shared service checks resource scope.
- JWT: verify signature with trusted keys and allowed algorithms, and validate issuer, audience, expiry, not-before. Decoding is not verification.
- **CSRF:** cookie/session credentials need CSRF protection on state changes. Disable CSRF only on a chain whose credentials are bearer headers that the browser never attaches automatically; JWTs in cookies do not qualify.
- CORS restricts browser origins; it is not authorization. WebSocket origins are a separate policy.
- Authentication failures go through `AuthenticationEntryPoint`, denials through `AccessDeniedHandler`; advice must not turn them into `500` or `200`.

## Outbound REST clients

Use the project's `RestClient` (blocking) unless the path is reactive end to end (see [Reactive](#reactive)). Do not add a client dependency for one call.

- Build clients in one factory: base URL, a request factory with connect and read timeouts from validated configuration, and one `defaultStatusHandler(HttpStatusCode::isError, handler)` that throws typed exceptions (see [Exception Handling](exception-handling.md#dependency-and-asynchronous-failures)). When targets are dynamic, keep built clients in a registry whose `require(id)` throws a typed not-registered exception.
- Put clients in `feature/<name>/client/<Name>Client`; path templates are constants with URI variables (`"/orders/{orderId}"`), never string concatenation of user input.
- Clients map wire DTOs to domain objects with the feature mapper and catch only `ResourceAccessException` to unwrap its real cause.
- Annotate the client `@Validated` and constrain public method parameters so invalid calls fail before I/O.
- Retry only idempotent requests or transport failures proven to be non-delivery, with capped attempts and delay. A timeout after sending a command has an unknown outcome.
- Log the operation, target ID, and request ID at debug; never headers, tokens, or bodies.
- Test with a `RestClient` bound to `MockRestServiceServer` and the real mapper: success, transport failure (`IOException`), and a separate timeout (`SocketTimeoutException`) case, asserting type and `cause().isSameAs(failure)`.

## Errors and OpenAPI

Preserve the existing error envelope and codes. For a new API, use `ProblemDetail` with a `code` property via one `@RestControllerAdvice` ([Exception Handling](exception-handling.md#rest-advice)).

When springdoc is installed, document real responses, authentication, validation bounds, and pagination with `@Operation`/`@ApiResponse` on the method. OpenAPI documents policy; it does not enforce it.

## Verification and references

Test through the real MVC stack with security filters (`@WebMvcTest` + `MockMvc`, or the feature `*IT`):

- Happy path, `Location`, status/headers/body, empty results.
- Malformed body, enum/type mismatch, nested/path/query validation, bounds, forbidden writable fields.
- Anonymous, wrong permission, wrong owner, CSRF/CORS where applicable.
- PUT/PATCH semantics and stale conditional writes where supported; async timeout and safe error bodies.

References: [Spring MVC controllers](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller.html), [REST clients](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html), [Spring Security CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html), [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110).

## Reactive

- WebFlux controllers return `Mono<T>`/`Flux<T>`; binding errors arrive as `WebExchangeBindException`, and URIs come from `UriComponentsBuilder`/`ServerHttpRequest`, not the servlet builder. Method security needs `@EnableReactiveMethodSecurity`.
- Wrap a blocking `RestClient` call at the client edge so the service stays non-blocking:

```java
public Mono<Void> updateStatus(@NotBlank String orderId, @NotNull StatusUpdate update) {
    return Mono.<Void>fromRunnable(() -> send(orderId, update))
            .onErrorMap(ResourceAccessException.class, TransportFailures::realCause)
            .subscribeOn(Schedulers.boundedElastic());
}
```

- Use `WebClient` only when WebFlux client support is installed and the path is reactive end to end; set response timeouts and bound body sizes.
- Retry with `retryWhen(Retry.fixedDelay(n, delay))` or `Retry.backoff(...)`, always capped, logging the attempt in `doBeforeRetry`. Subscription happens per call, so `Mono.fromCallable` re-executes the request on retry.
- Never `block()` in a reactive path. Test with `StepVerifier` and a bounded `verify(timeout)`.
