# REST

Inbound Spring MVC endpoints and outbound REST clients. Many projects expose GraphQL only and use REST solely outbound; design only what is requested. Follow existing paths, JSON naming, pagination and versioning; do not introduce `/api/v1` or a second scheme.

## Endpoints

```java
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    @GetMapping("/{orderId}")
    @RequiresPermission("ORDER_VIEW")
    public OrderDto getOrder(@PathVariable @RequiredId String orderId) {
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

- Bind, one service call, map. No business logic, no try/catch; errors go to the [advice](errors.md#rest-advice). No `@Validated` on controllers.
- Return the DTO for plain `200`; `ResponseEntity` only when status or headers vary.
- A command that is not a resource replacement is `POST /orders/{id}/cancel`, not fake CRUD. `202 Accepted` only with a real status-monitoring contract.
- Async service: return its `CompletableFuture<T>` with `thenApply(mapper::toDto)`; never `.join()`/`.get()`.
- Request records never accept caller-controlled owner, tenant, authority, generated ID or observed fields. Validate path/query values with parameter constraints; allowlist sort/filter values.
- PUT replaces the full writable representation; PATCH uses the project's existing format; add ETag/`If-Match` → `412` only for a real lost-update requirement.
- Bound every collection (page max, filter length); never load everything to paginate in memory or expose a persistence `Page`.

## Security

- Every endpoint declares one policy: `@RequiresPermission` ([definition](graphql.md#authorization)), `@PreAuthorize("isAuthenticated()")`, or an explicit public route. Fallback `anyRequest().authenticated()`.
- CSRF: disable only on a chain whose credentials are bearer headers; JWTs in cookies need CSRF protection.
- JWT: verify signature, allowed algorithms, issuer, audience, expiry. Decoding is not verification.

## Outbound clients

Use the project's `RestClient` unless the path is reactive end to end ([reactive.md](reactive.md#clients)). Never add a client dependency for one call.

- Clients are built in one infrastructure factory ([config.md](config.md#http-client-factory)) with timeouts from config and one `defaultStatusHandler` throwing typed exceptions ([errors.md](errors.md#client-and-async-failures)). Dynamic targets: a registry whose `require(id)` throws a typed not-registered exception.
- `feature/<name>/client/<Name>Client`, class-level `@Validated` with constrained parameters so invalid calls fail before I/O.
- Path templates are constants with URI variables (`"/orders/{orderId}"`), never concatenated user input.
- Map wire DTOs to domain with the feature mapper; catch only `ResourceAccessException` to unwrap its real cause.
- Retry rules: [async-operations.md](async-operations.md#deadlines-cancellation-retries).
- Log operation, target ID and request ID at DEBUG; never headers, tokens or bodies.
- Tests: [client test recipe](testing.md#outbound-http-client-test).

## OpenAPI

When springdoc is installed, document real responses, auth, validation bounds and pagination with `@Operation`/`@ApiResponse`. It documents policy; it does not enforce it.
