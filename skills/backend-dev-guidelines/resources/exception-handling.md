# Exception Handling

Translate failures at the boundary that owns the public contract. Preserve causes internally, expose stable safe codes externally, and let independent handlers compose. `Order*` types are illustrative.

## Table of Contents

- [Choose the failure model](#choose-the-failure-model)
- [Domain exception model](#domain-exception-model)
- [Public error contract](#public-error-contract)
- [REST advice](#rest-advice)
- [Validation and framework errors](#validation-and-framework-errors)
- [GraphQL error phases](#graphql-error-phases)
- [Composable data-fetch resolvers](#composable-data-fetch-resolvers)
- [Dependency and asynchronous failures](#dependency-and-asynchronous-failures)
- [Logging and diagnostics](#logging-and-diagnostics)
- [Verification and references](#verification-and-references)
- [Reactive](#reactive)

## Choose the failure model

Inspect existing exceptions, resolver/advice order, client error handlers, and security infrastructure before adding handlers.

| Failure | Ownership and handling |
| --- | --- |
| Invalid transport input | Binding/validation boundary; shared validation error contract. |
| Expected domain rejection / missing resource | Typed domain exception thrown by the service; mapped centrally per transport. |
| Authentication/access denial | Spring Security path; keep unauthenticated vs forbidden distinct. |
| Dependency failure | Client adapter translates status/transport failures into typed exceptions, keeping the cause. |
| Unexpected defect | Propagates to a terminal fallback; opaque public error, one internal log. |
| Cancellation/disconnect | Lifecycle signal, not a server defect. |

Do not treat every `NoSuchElementException` as not-found or every `IllegalArgumentException` as bad input; both can be programming defects. Services stay transport-neutral: no `ResponseEntity`, HTTP status, or `GraphQLError` in services. Enforce invariants in the service, atomically, not with a racy controller pre-check.

## Domain exception model

Use one abstract base in `infrastructure/exception` that carries a transport-neutral category and the public `extensions`:

```java
public abstract class DomainException extends RuntimeException {

    public static final String CODE_EXTENSION = "code";

    private final EErrorCategory category;   // NOT_FOUND, BAD_REQUEST, CONFLICT, INTERNAL

    protected DomainException(String message, EErrorCategory category) { ... }
    protected DomainException(String message, Throwable cause, EErrorCategory category) { ... }

    public EErrorCategory category() { return category; }

    public Map<String, Object> extensions() {
        return Map.of(CODE_EXTENSION, "INTERNAL_ERROR");
    }
}
```

```java
public final class OrderNotFoundException extends DomainException {

    private static final String ORDER_NOT_FOUND_CODE = "ORDER_NOT_FOUND";

    public OrderNotFoundException(String orderId) {
        super("No order with id: " + orderId, EErrorCategory.NOT_FOUND);
    }

    @Override
    public Map<String, Object> extensions() {
        return Map.of(CODE_EXTENSION, ORDER_NOT_FOUND_CODE);
    }
}
```

- Feature exceptions live in `feature/<name>/exception`, are `final`, named `<Condition>Exception`, and own their code as a private constant.
- The message is published to clients, so author it for them: identifiers the caller already supplied are fine; never include hosts, payloads, SQL, or upstream bodies.
- Pick the category by meaning: a busy or illegal-state resource is `CONFLICT`, not `BAD_REQUEST`. Add a category only when a transport maps it differently.
- Wrapping exceptions pass the cause to the `(message, cause, category)` constructor.
- Keep stack traces. Overriding `fillInStackTrace()` is acceptable only for expected, high-frequency client-category exceptions, never for `INTERNAL` or cause-carrying ones.

## Public error contract

- Preserve existing envelopes and codes; changing them breaks clients. Clients branch on `code`, never on messages or class names.
- Codes are `UPPER_SNAKE_CASE`, stable, and documented: `<RESOURCE>_NOT_FOUND`, `<RESOURCE>_BUSY`, `VALIDATION_FAILED`, `INTERNAL_ERROR`. Extra machine-readable fields go next to `code` (e.g. `retryAfterMs`).
- Never copy an arbitrary `ex.getMessage()`, stack trace, or configuration into a response. Only `DomainException` messages and fixed strings are public.
- Validation details are bounded and contain no rejected values.
- A timeout has an unknown outcome; never claim the command did not execute.

REST uses `ProblemDetail` (RFC 9457) for new APIs with `code` as a property; GraphQL uses `errors[].extensions.code`, possibly alongside partial `data`.

## REST advice

Use one `@RestControllerAdvice` that maps `DomainException` by category, mirroring the GraphQL resolver:

```java
@ExceptionHandler(DomainException.class)
public ProblemDetail handleDomainException(DomainException exception) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(statusOf(exception.category()), exception.getMessage());
    exception.extensions().forEach(problem::setProperty);
    return problem;
}
```

`statusOf` maps each category to an `HttpStatus` (`NOT_FOUND`→404, `BAD_REQUEST`→400, `CONFLICT`→409, `INTERNAL`→500).

- Extend `ResponseEntityExceptionHandler` to keep framework statuses for malformed JSON, media type, missing parameters, and method mismatch; do not add a competing `@ExceptionHandler` for the same exceptions.
- Map only known conditions: `404`, `409` for state conflicts, `412` for failed `If-Match`, `503` for accurate unavailability. Do not turn every database/client exception into a `4xx`.
- A catch-all handler is ordered last, returns an opaque `500` with `INTERNAL_ERROR`, logs once, and never catches `Error`/`Throwable`.
- Filter-level authentication failures go through `AuthenticationEntryPoint`/`AccessDeniedHandler`; advice does not see them. Once a response is committed or streaming, advice cannot change it.

## Validation and framework errors

| Path | Exception |
| --- | --- |
| MVC `@RequestBody @Valid` | `MethodArgumentNotValidException` |
| MVC parameter constraints (Framework 6.1+ built-in) | `HandlerMethodValidationException` |
| `@Validated` service/repository/client proxy | `ConstraintViolationException` (input) — a violated return value is a server defect, not `400` |
| GraphQL `@Argument` constraints | `ConstraintViolationException` raised by Spring GraphQL |
| GraphQL SDL/coercion | Request error before execution; no resolver sees it |

- Map violations through one shared helper (e.g. `ValidationErrors.toGraphQlError(builder, exception)`) used by every resolver, producing `BAD_REQUEST` with code `VALIDATION_FAILED`. Include the field path and message per violation; never the rejected value.
- Bound the number of violations returned; a `Map<String, String>` loses duplicates and cross-field errors.
- Test missing nested objects, invalid enums, path/query bounds, and collection elements.

## GraphQL error phases

| Phase | Integration |
| --- | --- |
| Parse/validation/coercion | GraphQL Java request errors; not a data-fetch resolver. |
| Fetching a query/mutation field or creating a subscription publisher | Ordered `DataFetcherExceptionResolver` chain. |
| Subscription publisher terminal `onError` | `SubscriptionExceptionResolver` chain (see [Reactive](#reactive)). |
| WebSocket `connection_init` authentication | Transport interceptor, not field resolvers. |

HTTP `200` does not mean every field succeeded. Build errors with `GraphqlErrorBuilder.newError(environment)` so path and location are kept; non-null failures bubble.

## Composable data-fetch resolvers

Structure:

1. **Central domain resolver** (`infrastructure/exception`, `@Order(0)`) maps every `DomainException`: category → `ErrorType`, message, `extensions()`.
2. **Feature resolvers** (`feature/<name>/handler/<Feature>GraphQlExceptionResolver`) map only non-domain exceptions that feature owns: security exceptions, executor rejection, timeouts, validation.
3. **Terminal fallback** at `@Order(Ordered.LOWEST_PRECEDENCE)` maps anything else to `INTERNAL_ERROR` with a fixed message.

Give every non-terminal resolver an explicit `@Order` lower than the fallback. A resolver without `@Order` defaults to lowest precedence and ties with the fallback, so it may never run.

```java
@Component
@Order(0)
public class DomainExceptionGraphQlResolver extends DataFetcherExceptionResolverAdapter {

    private static final Map<EErrorCategory, ErrorType> ERROR_TYPES = new EnumMap<>(Map.of(
            EErrorCategory.NOT_FOUND, ErrorType.NOT_FOUND,
            EErrorCategory.BAD_REQUEST, ErrorType.BAD_REQUEST,
            EErrorCategory.CONFLICT, ErrorType.BAD_REQUEST,
            EErrorCategory.INTERNAL, ErrorType.INTERNAL_ERROR));

    @Override
    protected GraphQLError resolveToSingleError(Throwable exception, DataFetchingEnvironment environment) {
        if (exception instanceof DomainException domainException) {
            return GraphqlErrorBuilder.newError(environment)
                    .errorType(ERROR_TYPES.get(domainException.category()))
                    .message(domainException.getMessage())
                    .extensions(domainException.extensions())
                    .build();
        }
        return null;
    }
}
```

- Spring GraphQL's `ErrorType` has no conflict type; `CONFLICT` becomes `BAD_REQUEST` there and `409` in REST, and the `code` tells clients apart.
- Returning `null` means unresolved: the next resolver gets the exception. Never put a catch-all in a feature resolver.
- Map security exceptions with fixed messages: `BadCredentialsException` → `UNAUTHORIZED` "Invalid username or password", `AccessDeniedException` → `FORBIDDEN` "Access denied".
- Every resolved error carries `extensions.code`; do not publish errors without one.

## Dependency and asynchronous failures

- Outbound clients install one status handler (`RestClient.Builder.defaultStatusHandler(HttpStatusCode::isError, handler)`) that throws typed exceptions: `4xx` → a rejection exception, `5xx` → a request exception holding method, path, status, and a size-capped body. Keep the body out of the message.
- Unwrap transport wrappers once, at the client, to the real cause (`ResourceAccessException` → `SocketTimeoutException`/`IOException`), so resolvers can tell a read timeout from a connect failure. Keep the chain; unwrap only known transparent wrappers (`CompletionException`, `ExecutionException`, `ResourceAccessException`):

```java
private static Throwable unwrapTransportWrapper(Throwable failure) {
    Throwable current = failure;
    while (isTransparentWrapper(current) && current.getCause() != null) {
        current = current.getCause();
    }
    return current;
}
```

- Map timeouts and executor rejection to distinct codes (`REQUEST_TIMEOUT`, `OPERATION_UNAVAILABLE`). Distinguish connect timeout (target unreachable) from read timeout (unknown outcome).
- Preserve exceptional completion: `thenApply`/`thenCompose`, never `exceptionally` returning null or a fake success. Do not log-and-rethrow at each layer.
- On `InterruptedException`, restore the interrupt flag and propagate. Cancellation and client disconnects are not `500` incidents; a timeout does not cancel the remote side effect.

## Logging and diagnostics

- Log a failure once, at the boundary responsible for diagnosing it. Expected domain rejections need no stack trace (debug at most); unexpected defects get one error log with a correlation ID.
- Log retries with attempt number and root-cause summary, not full stack traces per attempt.
- Never log tokens, passwords, authorization headers, secrets, full configuration, or raw payloads. Truncate caller-controlled strings.
- Metrics labels are low-cardinality (error code, operation), never messages or IDs.
- Cleanup failures are logged safely and never mask the primary error.

## Verification and references

- Test each known mapping and an unknown exception with an internal-only message; assert no message/cause leaks.
- Prove resolver composition: a feature resolver leaves foreign exceptions unresolved; the fallback handles only unknowns.
- Assert wrapped causes with `cause().isSameAs(failure)`; test timeout separately from transport failure.
- Test REST framework errors and security statuses through the real MVC stack.

## Reactive

- Map errors where they are understood: `onErrorMap(ResourceAccessException.class, Failures::realCause)` at the client edge; domain translation in the service. Create errors lazily with `Mono.error(() -> ...)`.
- An empty stream that must yield a value fails explicitly: `.switchIfEmpty(Mono.error(() -> new SnapshotUnavailableException(...)))`. Bound waits with `.timeout(...)`; the resulting `TimeoutException` maps to a timeout code.
- `onErrorResume` to `Mono.empty()` or a default hides failure. Use it only for a documented degraded value the client can recognize (e.g. an explicit "unknown" state), and log it once.
- Subscription publisher errors need a separate `SubscriptionExceptionResolverAdapter` mirroring the data-fetch mapping (domain exceptions and `ConstraintViolationException` through the shared helper; `resolveToSingleError(Throwable)` has no environment, so no path). A terminated stream cannot emit again; clients resubscribe.
- `doFinally` cleanup logs failures instead of throwing.
- Test with `StepVerifier ... .expectErrorSatisfies(e -> assertThat(e).isInstanceOfSatisfying(...)).verify(VERIFY_TIMEOUT)`.
