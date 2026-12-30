# Core Patterns

Design services around domain invariants, explicit state ownership, and honest completion semantics. CRUD is one use case shape, not the architecture of every backend.

## Table of Contents

- [Constructor injection](#constructor-injection)
- [Application services and domain intent](#application-services-and-domain-intent)
- [State ownership and repository contracts](#state-ownership-and-repository-contracts)
- [Concurrency and atomic invariants](#concurrency-and-atomic-invariants)
- [Submission, acknowledgment, and confirmation](#submission-acknowledgment-and-confirmation)
- [Async operation pattern](#async-operation-pattern)
- [Deadlines, cancellation, and retries](#deadlines-cancellation-and-retries)
- [Transactions and external side effects](#transactions-and-external-side-effects)
- [Conditional JDBC and JPA guidance](#conditional-jdbc-and-jpa-guidance)
- [Lifecycle, errors, and observability](#lifecycle-errors-and-observability)
- [Verification checklist](#verification-checklist)
- [Reactive](#reactive)

## Constructor injection

- Use constructor injection with `final` fields. `@RequiredArgsConstructor` is the default; a single constructor needs no `@Autowired`. Final references make wiring stable, not the collaborators thread-safe.
- Write the constructor by hand when a parameter needs `@Qualifier`, or when you extract a configuration slice once (`this.config = appProperties.operation();`). Lombok does not reliably copy parameter annotations. See [lombok-guide.md](lombok-guide.md).
- Keep qualifier names in one constants holder (`BeanQualifiers.IO_EXECUTOR`) shared by the `@Bean` name and every injection point.
- Inject optional or multiple implementations of a callback interface with `ObjectProvider<T>` and iterate `orderedStream()`; this also breaks construction-order cycles between a notifier and its listeners.
- No field injection, service locators, circular dependencies, or collaborators created inside use-case methods.

## Application services and domain intent

A service represents a use case: validate business preconditions, coordinate owners/adapters, return a truthful result. Controllers handle transport, not concurrency policy or remote command workflows.

- Validate shape at trust boundaries (`@Validated` + constraint annotations on public service/repository/client methods); enforce business invariants at the state-changing boundary, including non-HTTP callers.
- Enforce uniqueness where the write is atomic. An `existsByName` pre-check improves diagnostics; it does not replace a constraint or a synchronized update.
- Name methods and predicates after domain meaning: `hasReachedMode(target)`, `isMissionGone(id)`, `hasLostContact(id)`. Extract meaningful conditions into named predicate builders (`static Predicate<Device> hasMode(Mode m)`) instead of inline lambdas.
- Keep orchestration at one abstraction level; wire parsing, mapping, and low-level comparisons live in their owners.
- Return a domain result, snapshot, or receipt. HTTP status and GraphQL error extensions belong to transport adapters.
- Use records for snapshots/values and `withX(...)` copies for transitions; use controlled methods on mutable owners, never public setters that bypass invariants. See [dto-and-mapping.md](dto-and-mapping.md).
- For resource lifecycle events (connected, disconnected, stream opened), define a small listener interface with default no-op methods. Services implement it to hydrate or clear their own state; the owner notifies all listeners and isolates each listener's failure (catch, log with listener name, continue).

## State ownership and repository contracts

Define a repository's authority, lifetime, consistency, and failure behavior before its methods. Live in-memory observations and file-backed configuration are valid state owners; a database is not implied.

| Owner | Contract questions |
|---|---|
| Durable store | Which write is atomic? What survives restart? How are versions and migrations handled? |
| Live observed store | Who produced the value? How old is it? What happens on disconnect or reordering? |
| Session store | Which identity owns it? When does it expire? Is it process-local? |
| Cache | What is the source of truth? What invalidates it? Is stale data acceptable here? |
| Operation registry | Which operations conflict? Who releases reservations, and after what event? |

In-memory repository conventions:

- `@Repository @Validated` class owning a `ConcurrentHashMap` keyed by the owning resource ID; no collaborators.
- `Optional<T> find(id)` for a single lookup; empty collections, never null.
- `save(id, value)` rejects a value that belongs to a different key and returns the stored value.
- An explicit `clear...(id)` called from the disconnect/expiry path. Eviction, expiry, and disconnect mean different things; do not share an accidental generic delete.

```java
@Repository
@Validated
public class DeviceStateRepository {
    private final ConcurrentHashMap<String, DeviceState> states = new ConcurrentHashMap<>();

    public DeviceState save(@NotBlank String deviceId, @NotNull DeviceState state) {
        if (!deviceId.equals(state.deviceId())) {
            throw new IllegalArgumentException("State belongs to a different device");
        }
        states.put(deviceId, state);
        return state;
    }

    public Optional<DeviceState> find(@NotBlank String deviceId) {
        return Optional.ofNullable(states.get(deviceId));
    }

    public void clearDevice(@NotBlank String deviceId) {
        states.remove(deviceId);
    }
}
```

Never return a live `values()`/`keySet()` view; return `List.copyOf(...)` (shallow) or immutable snapshots replaced atomically. Distinguish a missing observation from a known inactive state: treating unknown as inactive can permit an unsafe command. See [validation-and-caching.md](validation-and-caching.md).

## Concurrency and atomic invariants

`ConcurrentHashMap` makes single operations safe; it does not atomize check-then-act, multi-key updates, nested mutable values, or conflict checks across operation types. Pick the mechanism covering the whole invariant:

- `putIfAbsent`/`compute` for a single-key transition; keep callbacks short, no I/O.
- One owner lock (`synchronized` methods on the owner) for related keys or a conflict matrix. Every reader/writer of the invariant uses it; document in a one-line comment which race the shared lock prevents.
- Database constraints, locking, or version checks for durable updates. Process locks do not coordinate multiple instances.
- Identity-checked cleanup (`map.remove(key, thisOperation)`) so a stale completion cannot remove a newer registration.
- Late async results re-check membership under the lock before writing (the resource may have been removed while the reply was in flight).

Reserve or update state inside the critical section; perform remote I/O, user callbacks, and future completion outside it. Test conflicting submissions concurrently, not only sequentially, and review asymmetric conflict rules (A blocks B but B does not block A) as a domain decision.

## Submission, acknowledgment, and confirmation

| Stage | Proves | Does not prove |
|---|---|---|
| Submitted | Local transport accepted the work | Remote acceptance or completion |
| ACK | Remote protocol accepted the command | Requested state is observed |
| Confirmed | A fresh, correlated observation satisfies the domain condition | Unrelated downstream effects |

Do not invent stages the protocol lacks, and never label an ACK as completion when the protocol does not guarantee it. For a confirmed operation:

1. Validate and atomically reserve the conflict scope.
2. Submit the bounded command; handle ACK/rejection.
3. Await a valid confirmation under the same overall deadline.
4. Release listeners and execution resources; release the conflict scope only when execution can no longer act.

**Freshness is correctness.** An already-cached matching value must not confirm a new command. Prefer correlation IDs or revisions; otherwise require an observation saved after the listener registered, and document that this proves eventual state, not causality. Something (poller, push stream) must keep producing observations after ACK, or the operation can only time out.

**Registration order is protocol-dependent.** Registering after ACK misses a one-shot confirmation emitted before it; registering before send needs buffering plus stale rejection. Stream completion without a match is a failure, never implicit success.

## Async operation pattern

Use **feature service + shared operation coordinator + independently observed state** for remote commands. The coordinator is an application class (e.g. `feature/operation/service/OperationService`), not a Spring API. Reuse the existing one; do not add `@Async`, a private pool, a retry loop, or a local conflict registry per feature.

| Responsibility | Owner |
|---|---|
| Authorization, input validation, safe public error mapping | Controller / exception resolvers |
| Command, operation identity, completion predicate | Feature service + feature operation enum |
| Atomic admission per resource, retry of undelivered submissions, one deadline, cleanup, shutdown | Shared coordinator |
| Bounded transport I/O, transport-error translation | Feature client |
| Validated observed state and its publication contract | Repository |
| Producing fresh observations (polling, push stream) | Independent ingestion path |

```text
mutation → feature service (command, predicate) → coordinator: admit or reject busy
  → submit (retry only provably undelivered) → ACK → await matching fresh observation
  → release tracking → complete result → controller returns it
ingestion: poller / push event → validate → repository.save → notifies confirmation + subscribers
```

Coordinator contract (blocking-friendly form; see [Reactive](#reactive) for the `Mono` form):

```java
<R> CompletableFuture<R> executeConfirmed(
        String resourceId,
        OperationType operation,
        Supplier<CompletableFuture<?>> sendRequest,   // lazy: a new attempt per call
        Supplier<CompletableFuture<R>> confirmation); // registered after ACK
```

Each feature declares its operations in `feature/<name>/operation/<Name>Operation.java`. Every constant declares its blocking policy and timeout class explicitly—no defaults—so a new operation forces a conscious choice. The coordinator resolves the `Duration` from config; features never pass raw timeouts.

```java
public enum DeviceOperation implements OperationType {
    SET_MODE(false, TimeoutClass.SHORT),
    APPLY_PROFILE(true, TimeoutClass.LONG);

    private final boolean blocksOtherOperations;
    private final TimeoutClass timeoutClass;

    DeviceOperation(boolean blocksOtherOperations, TimeoutClass timeoutClass) {
        this.blocksOtherOperations = blocksOtherOperations;
        this.timeoutClass = timeoutClass;
    }

    @Override public boolean blocksOtherOperations() { return blocksOtherOperations; }
    @Override public TimeoutClass timeoutClass() { return timeoutClass; }
}
```

Rules:

- Admission rejects immediately (`ResourceBusyException`) when the same operation type or a blocking operation is pending on that resource; it does not queue. Check and insert under one lock.
- Keep the command lazy: `() -> client.setMode(id, target)`. Passing an already-started future sends before admission and cannot be retried.
- Return the matching **observation**, not a reconstruction from requested fields.
- Keep tracking after a timeout until the submission actually ends, so a conflicting command cannot start while the old one may still be on the wire. Caller cancellation must not release tracking.
- Log admitted operations with a request/correlation ID at INFO, completion at DEBUG, failures at WARN—once, in the coordinator.
- Tracking is in-memory and per instance; reconcile state before resubmitting a command whose result was lost.

Verify with controlled futures/sinks: no send before admission or on conflict; result stays pending after ACK and after a non-matching observation; the returned value is the matching observation; a cached match does not confirm; listener counts return to baseline; timeout, shutdown, and busy paths map to their codes. A mocked coordinator proves feature wiring only—test the real coordinator with the [async test matrix](testing.md#deadlines-acks-retries-and-cancellation).

## Deadlines, cancellation, and retries

A timeout ends a wait; it does not stop the worker, the remote command, or its side effect. Interruption is cooperative, and `orTimeout` on a shared future changes what every waiter sees.

- One overall deadline covers submission, retry delays, ACK, and confirmation; per-request transport timeouts are separate and independent.
- Decide whether caller cancellation detaches the waiter or aborts the operation; default to detach (hand callers a defensive copy) and keep managed execution intact.
- Cancel listeners and timers on every terminal path. Restore the interrupt flag when translating `InterruptedException`.
- Retry **only failures proving non-delivery**: `ConnectException`, `UnknownHostException`, `NoRouteToHostException`, `UnresolvedAddressException`, `HttpConnectTimeoutException`. Never retry response timeouts or resets—the command may have executed.
- Bound attempts (count includes the first) and delay from config; each retry creates a new attempt; stop on rejection, cancellation, or deadline; surface the final failure unchanged. Never resend after ACK.

## Transactions and external side effects

Use `@Transactional` only for work in the configured transaction manager. A rollback does not unsend a command, restore a file, or roll back an in-memory map.

- Keep transactions short; never wait for remote confirmation while holding a connection or lock.
- Self-invocation bypasses the proxy. Default rollback covers unchecked exceptions only; declare and test the policy you need. `readOnly` is a hint.
- Transactions do not cross executor threads, future callbacks, or reactive operators.
- When a durable write and external delivery must both survive a crash, use an outbox with idempotent consumers, or persist pending state and reconcile. An after-commit hook is not durable delivery.

## Conditional JDBC and JPA guidance

Applies **only when the project actually persists data that way**. A driver on the classpath is not evidence of storage; if a datasource is declared but unused, exclude `DataSourceAutoConfiguration` rather than configure a fake one.

**JDBC.** Use the established `JdbcTemplate`/`NamedParameterJdbcTemplate`, or `JdbcClient` on Spring Framework 6.1+. Bind every value; select identifiers and sort directions from an allowlist. Define row mapping, null handling, affected-row expectations, and exception translation; enforce integrity with constraints.

```java
public Optional<String> findName(String deviceId) {
    return jdbc.sql("select name from device where id = :id")
            .param("id", deviceId)
            .query(String.class)
            .optional();
}
```

**JPA.** Only with a real entity model, `jakarta.persistence`, a no-arg constructor, and deliberate identity semantics. Records are projections, not entities. Keep lazy loading inside a fetch/transaction boundary; avoid N+1 with projections or fetch plans; consider optimistic locking. See [lombok-guide.md](lombok-guide.md) for entity equality hazards.

**Schema and SQLite.** Use the project's migration tool and test against the real engine. SQLite needs an explicit writable file path, backup policy, `foreign_keys` enabled per connection, a busy timeout, and realistic concurrent-write tests; WAL or pooling does not make it multi-writer. Never silently substitute an in-memory database for a durable requirement.

## Lifecycle, errors, and observability

Every executor, scheduler, poller, stream subscription, and client registration needs one owner and a terminal path.

- Pair start and stop on the owner: `@PostConstruct`/`@PreDestroy`, or `SmartLifecycle` when start must wait for the full context or be ordered. Keep the cancel handle (`ScheduledFuture`, `Disposable`) in an `AtomicReference`/map and clear it with `getAndSet(null)`/`remove` so stop is idempotent.
- On shutdown: stop admission first (`stopped = true` under the lock, then reject with `RejectedExecutionException`), release resources owned per client/resource (e.g. disconnect all), interrupt workers, and fail remaining waiters off the shutdown thread so one slow callback cannot stall it.
- On partial start failure, release what was acquired in reverse order and rethrow the original failure.
- Background loops (polls, keep-alives) catch per iteration, log, and continue; a failed tick must not kill the schedule.
- Catch only where you can translate, retry safely, compensate, or release. Never catch-log-return-null. Log once at the responsible boundary with safe IDs (`deviceId=`, `requestId=`), using a root-cause summary for expected transport failures and a stack trace for unexpected ones. Do not log DTOs, configs, tokens, or credentials. See [exception-handling.md](exception-handling.md).

## Verification checklist

- Wiring uses qualifiers/config slices, not runtime state.
- Invariants hold under concurrent callers and non-HTTP entry points.
- Repository results cannot mutate owned state; disconnect clears it; restart/multi-instance limits are stated.
- Tests separate submission, rejection, ACK, fresh confirmation, cached-match rejection, and empty streams.
- Timeout tests show when tracking is released; retry tests cover lost ACKs and terminal failures.
- Partial start, shutdown, and listener failures release all owned resources.
- Transaction and SQL tests run against the real engine when persistence exists.

See [testing.md](testing.md) and [complete-examples.md](complete-examples.md).

## Reactive

Apply only when the project uses Reactor (`Mono`/`Flux`/`Sinks`), including Spring GraphQL/MVC handlers returning publishers.

- **Return types.** Services and controllers return `Mono<T>`/`Flux<T>` end to end; never `block()`, `subscribe()`, or `toFuture().join()` in a request path. Wrap work that must not run at assembly time in `Mono.defer`/`Flux.defer` so each subscription is a new attempt.
- **Blocking boundary.** Blocking calls (e.g. `RestClient`) live in the client as `Mono.fromCallable/fromRunnable(...).subscribeOn(Schedulers.boundedElastic())`; map transport errors there with `onErrorMap(TransportException.class, this::realCause)`. Use `publishOn(boundedElastic())` before dispatching stream events to blocking listeners.
- **Coordinator form.** `<R> Mono<R> executeConfirmed(String id, OperationType op, Mono<?> sendRequest, Mono<R> confirmation)` returns a cold `Mono`: nothing is registered until subscribed. Internally: `register` → `withRetry(sendRequest).cache()` → `.then(confirmation.single())` → `.timeout(deadline)`; run it with its own `subscribe` held in a `Disposable.Swap`, and hand the caller `Sinks.one().asMono()` so caller cancellation cannot release a running operation. `single()` turns an empty confirmation into a failure.
- **Retries.** `retryWhen(Retry.fixedDelay(attempts - 1, delay).filter(this::isUndeliveredCommand).onRetryExhaustedThrow((spec, s) -> s.failure()))`.
- **Feature service example:**

```java
public Mono<DeviceState> setMode(String deviceId, Mode target) {
    return Mono.defer(() -> operations.executeConfirmed(deviceId, DeviceOperation.SET_MODE,
            deviceClient.setMode(deviceId, target),            // lazy Mono from the client
            repository.observations(deviceId).filter(hasMode(target)).next()));
}
```

- **Observation sinks.** Per-resource `Sinks.many().multicast().directBestEffort()` in the repository: publishes every save (including unchanged values), no replay. Serialize `tryEmitNext` per sink (`synchronized (sink)`), tolerate `FAIL_ZERO_SUBSCRIBER`/`FAIL_OVERFLOW`, and `orThrow()` anything else. On resource removal, remove the sink and `tryEmitComplete()`.
- **Snapshot streams** for UI use `Sinks.many().replay().latest()` with immutable `List.copyOf` payloads; never let replayed state confirm a command. A subscription that needs current state does `startWith(current)` explicitly.
- **Polling inside an operation**: `Mono.delay(interval).then(Mono.fromCallable(read)).repeat()`; it never completes, so the operation's `next()`/timeout/cancel must end it.
- **Long-lived subscriptions** (push streams) are owned per resource in a `ConcurrentHashMap<String, Disposable>`; dispose the previous one when replacing, dispose on stop/disconnect, add `timeout` (heartbeat) + `retryWhen(Retry.backoff(...).maxBackoff(...))` for reconnects.
- **Tests.** `StepVerifier` with a bounded `verify(Duration)`; `StepVerifier.withVirtualTime` for delays, polling, retries, and timeouts; no `Thread.sleep`. See [testing.md](testing.md).
