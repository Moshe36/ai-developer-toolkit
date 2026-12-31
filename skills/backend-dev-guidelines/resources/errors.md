# Errors

Translate failures at the boundary that owns the public contract. Keep causes internally, expose stable safe codes externally, let handlers compose.

## Failure ownership

| Failure | Handling |
|---|---|
| Invalid transport input | Binding/validation boundary → `VALIDATION_FAILED` |
| Expected domain rejection / missing resource | `DomainException` subclass thrown by the service; mapped centrally |
| Authentication / access denial | Spring Security path; unauthenticated and forbidden stay distinct |
| Dependency failure | Client translates status/transport failures into typed exceptions with the cause |
| Unexpected defect | Terminal fallback: opaque `INTERNAL_ERROR`, one internal log |
| Cancellation / disconnect | Lifecycle signal, not a `500` |

`NoSuchElementException` and `IllegalArgumentException` are often programming defects; never map them wholesale to not-found/bad-input. Services never build `ResponseEntity`, HTTP statuses or `GraphQLError`.

## Domain exception model

One abstract base in `infrastructure/exception`:

```java
public abstract class DomainException extends RuntimeException {

    public static final String CODE_EXTENSION = "code";

    private final EErrorCategory category;   // NOT_FOUND, BAD_REQUEST, CONFLICT, INTERNAL

    protected DomainException(String message, EErrorCategory category) {
        super(message);
        this.category = category;
    }

    protected DomainException(String message, Throwable cause, EErrorCategory category) {
        super(message, cause);
        this.category = category;
    }

    public EErrorCategory category() {
        return category;
    }

    public Map<String, Object> extensions() {
        return Map.of(CODE_EXTENSION, "INTERNAL_ERROR");
    }
}
```

```java
public final class NoSuchOrderException extends DomainException {

    private static final String ORDER_NOT_FOUND_CODE = "ORDER_NOT_FOUND";

    public NoSuchOrderException(String orderId) {
        super("No order with id: " + orderId, EErrorCategory.NOT_FOUND);
    }

    @Override
    public Map<String, Object> extensions() {
        return Map.of(CODE_EXTENSION, ORDER_NOT_FOUND_CODE);
    }
}
```

- Feature exceptions live in `feature/<name>/exception`, are `final`, and own their code as a private constant.
- The message is public: identifiers the caller supplied are fine; never hosts, payloads, SQL or upstream bodies.
- Category by meaning: busy/illegal-state is `CONFLICT`, not `BAD_REQUEST`. Add a category only when a transport maps it differently.
- Codes are `UPPER_SNAKE_CASE`, stable, documented: `<RESOURCE>_NOT_FOUND`, `<RESOURCE>_BUSY`, `VALIDATION_FAILED`, `REQUEST_TIMEOUT`, `OPERATION_UNAVAILABLE`, `INTERNAL_ERROR`. Extra machine fields go next to `code` (`retryAfterMs`). Clients branch on `code`, never messages; preserve existing codes and envelopes.

## GraphQL resolver chain

| Phase | Handled by |
|---|---|
| Parse / validation / coercion | GraphQL Java request errors; no resolver sees them |
| Field fetch or subscription publisher creation | Ordered `DataFetcherExceptionResolver` chain |
| Subscription publisher `onError` | `SubscriptionExceptionResolver` chain ([reactive](reactive.md#errors)) |
| WebSocket `connection_init` auth | Transport interceptor |

1. **Central domain resolver** (`infrastructure/exception`, `@Order(0)`) maps every `DomainException`.
2. **Feature resolvers** (`feature/<name>/handler/<Feature>GraphQlExceptionResolver`) map only non-domain exceptions the feature owns (security, executor rejection, timeouts). Return `null` for anything else.
3. **Terminal fallback** at `@Order(Ordered.LOWEST_PRECEDENCE)` → `INTERNAL_ERROR` with a fixed message.

Every non-terminal resolver has an explicit `@Order` ahead of the fallback; without one it ties with the fallback and may never run.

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

- Spring GraphQL has no conflict `ErrorType`; `CONFLICT` is `BAD_REQUEST` there (and `409` in REST); `code` tells them apart.
- Security exceptions get fixed messages: `BadCredentialsException` → `UNAUTHORIZED` "Invalid username or password", `AccessDeniedException` → `FORBIDDEN` "Access denied".
- Every resolved error carries `extensions.code`. HTTP 200 does not mean every field succeeded; a failed non-null field nulls its nearest nullable parent.

## REST advice

One `@RestControllerAdvice` extending `ResponseEntityExceptionHandler` (keeps framework statuses for malformed JSON, media type, missing params), mirroring the GraphQL resolver with `ProblemDetail`:

```java
@ExceptionHandler(DomainException.class)
public ProblemDetail handleDomainException(DomainException exception) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(statusOf(exception.category()), exception.getMessage());
    exception.extensions().forEach(problem::setProperty);
    return problem;
}
```

- `statusOf`: `NOT_FOUND`→404, `BAD_REQUEST`→400, `CONFLICT`→409, `INTERNAL`→500.
- The catch-all is last, returns opaque `500` `INTERNAL_ERROR`, logs once, never catches `Error`/`Throwable`.
- Filter-level auth failures go through `AuthenticationEntryPoint`/`AccessDeniedHandler`; advice never sees them.

## Validation errors

| Path | Exception |
|---|---|
| MVC `@RequestBody @Valid` | `MethodArgumentNotValidException` |
| MVC parameter constraints (Framework 6.1+) | `HandlerMethodValidationException` |
| `@Validated` bean (service/repository/client) | `ConstraintViolationException`; a violated **return** value is a server defect, not `400` |
| GraphQL `@Argument` constraints | `ConstraintViolationException` |

Map them through one shared helper (e.g. `ValidationErrors.toGraphQlError(builder, exception)`) used by every resolver: `BAD_REQUEST`, code `VALIDATION_FAILED`, field path + message per violation, bounded count, never the rejected value.

## Client and async failures

- Outbound clients install one `defaultStatusHandler(HttpStatusCode::isError, handler)`: `4xx` → rejection exception, `5xx` → request exception holding method, path, status and a size-capped body kept out of the message.
- Unwrap known transparent wrappers once, at the client (`ResourceAccessException`, `CompletionException`, `ExecutionException`), keeping the chain:

```java
private static Throwable unwrapTransportWrapper(Throwable failure) {
    Throwable current = failure;
    while (isTransparentWrapper(current) && current.getCause() != null) {
        current = current.getCause();
    }
    return current;
}
```

- Timeouts → `REQUEST_TIMEOUT`, executor rejection → `OPERATION_UNAVAILABLE`. A connect timeout means unreachable; a read timeout means unknown outcome: never claim the command did not execute.
- Preserve exceptional completion; never `exceptionally` returning null or a fake success. No log-and-rethrow at each layer.

## Logging

- Log once, at the boundary responsible for diagnosis. Expected domain rejections: no stack trace (DEBUG at most). Unexpected defects: one ERROR with a correlation ID. Expected transport failures: root-cause summary.
- Retries: attempt number + root-cause summary, no stack per attempt.
- Never log tokens, passwords, auth headers, secrets, whole configs, DTOs or raw payloads; truncate caller-controlled strings. Use placeholders, not concatenation.
- Metric labels are low-cardinality (code, operation), never IDs or messages. Cleanup failures never mask the primary error.

## Verify

- Each known mapping, plus an unknown exception with an internal-only message: assert no leak.
- A feature resolver leaves foreign exceptions unresolved; the fallback handles only unknowns.
- REST framework errors and security statuses through the real MVC stack.
