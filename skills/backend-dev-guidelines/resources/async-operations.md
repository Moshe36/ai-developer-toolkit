# State, Async Operations, and Lifecycle

Services are use cases around domain invariants, explicit state ownership and honest completion semantics. CRUD is one shape, not the architecture.

## Services

- Validate shape at trust boundaries (`@Validated` + constraints on public service/repository/client methods); enforce business invariants at the state-changing boundary, including non-HTTP callers (jobs, listeners).
- Enforce uniqueness where the write is atomic; an `existsBy...` pre-check is diagnostics, not protection.
- Extract meaningful conditions into named predicate builders (`static Predicate<Device> hasMode(EMode m)`) instead of inline lambdas.
- Return a domain result, snapshot or receipt. HTTP status and GraphQL errors belong to adapters.
- Inject qualified beans by hand-written constructor; qualifier names live in one constants holder (`BeanQualifiers.IO_EXECUTOR`). Optional or multiple callback implementations: `ObjectProvider<T>.orderedStream()` (also breaks notifier/listener construction cycles).
- Resource lifecycle events (connected, disconnected): a small `I*Listener` interface with default no-op methods. Services implement it to hydrate/clear their state; the owner notifies all listeners and isolates each failure (catch, log listener name, continue).

## State ownership

Define authority, lifetime and failure behavior before methods. A database is not implied.

| State | Retention / invalidation |
|---|---|
| Authoritative in-memory (config, operation registry) | Explicit lifecycle; arbitrary eviction breaks correctness |
| Observed (latest device snapshot) | Replaced on fresh observation; cleared on disconnect |
| Session (client, attempts, subscriptions) | Security expiry, logout; sweep driven by injected `Clock` |
| Durable (DB/file) | Transactions, migrations, restart behavior |
| Disposable derived cache | Bounded size + TTL; removal must be safe |

Only a disposable derived value justifies a cache (Caffeine via Spring cache, bounded size and TTL, immutable values, key includes every result-changing input, authorization **outside** `@Cacheable`, per-process only). If none exists, add no cache.

### In-memory repository

`@Repository @Validated` class owning a `ConcurrentHashMap` keyed by the owning resource ID; no collaborators.

```java
@Repository
@Validated
public class DeviceStateRepository {
    private final ConcurrentHashMap<String, DeviceState> states = new ConcurrentHashMap<>();

    public DeviceState save(@RequiredId String deviceId, @NotNull DeviceState state) {
        if (!deviceId.equals(state.deviceId())) {
            throw new IllegalArgumentException("State belongs to a different device");
        }
        states.put(deviceId, state);
        return state;
    }

    public Optional<DeviceState> find(@RequiredId String deviceId) {
        return Optional.ofNullable(states.get(deviceId));
    }

    public void clearDevice(@RequiredId String deviceId) {
        states.remove(deviceId);
    }
}
```

- `Optional<T> find(id)`; empty collections, never null. Never return a live `values()`/`keySet()` view: `List.copyOf(...)`.
- An explicit `clear...(id)` called from the disconnect/expiry path; eviction, expiry and disconnect are different events.
- Distinguish a missing observation from a known inactive state; treating unknown as inactive can permit an unsafe command.

## Concurrency

`ConcurrentHashMap` atomizes single operations, not check-then-act, multi-key updates or cross-type conflict checks.

- `putIfAbsent`/`compute` for a single-key transition; callbacks short, no I/O, no events.
- One owner lock (`synchronized` on the owner) for related keys or a conflict matrix; every reader/writer uses it; one-line comment naming the race it prevents.
- Identity-checked cleanup (`map.remove(key, thisOperation)`) so a stale completion cannot remove a newer registration. Late async results re-check membership under the lock before writing.
- Reserve/update state inside the critical section; remote I/O, callbacks and future completion outside it.
- Process locks do not coordinate multiple instances; durable invariants need store constraints/versions.

## Submission, ACK, confirmation

| Stage | Proves | Does not prove |
|---|---|---|
| Submitted | Local transport accepted the work | Remote acceptance |
| ACK | Remote protocol accepted the command | Requested state is observed |
| Confirmed | A fresh, correlated observation satisfies the condition | Unrelated downstream effects |

- Never label an ACK as completion unless the protocol guarantees it. Return the matching **observation**, not a reconstruction from requested fields.
- **Freshness is correctness.** An already-cached matching value must not confirm a new command. Prefer correlation IDs/revisions; otherwise require an observation saved after the listener registered.
- Something (poller, push stream) must keep producing observations after ACK, or the operation can only time out. Stream completion without a match is failure.
- Registration order depends on the protocol: registering after ACK (the coordinator default) suits repeating observations; a one-shot confirmation emitted before the ACK needs registration before send, with buffering and stale rejection.

## Operation coordinator

Remote commands use **feature service + shared coordinator (`feature/operation/service/OperationService`) + independently observed state**. Reuse it; never add `@Async`, a private pool, a retry loop or a local conflict registry per feature.

| Responsibility | Owner |
|---|---|
| Authorization, input validation, public error mapping | Controller / resolvers |
| Command, operation identity, completion predicate | Feature service + `E<Feature>Operation` |
| Atomic admission per resource, retry of undelivered submissions, one deadline, cleanup, shutdown | Coordinator |
| Bounded transport I/O, transport-error translation | Feature client |
| Observed state and its publication | Repository |
| Producing fresh observations | Independent ingestion (poller / push) |

```java
<R> CompletableFuture<R> executeConfirmed(
        String resourceId,
        OperationType operation,
        Supplier<CompletableFuture<?>> sendRequest,   // lazy: a new attempt per call
        Supplier<CompletableFuture<R>> confirmation); // registered after ACK
```

Each feature declares operations in `feature/<name>/operation/E<Name>Operation.java`. Every constant states its blocking policy and timeout class explicitly; the coordinator resolves the `Duration` from config.

```java
public enum EDeviceOperation implements OperationType {
    SET_MODE(false, ETimeoutClass.SHORT),
    APPLY_PROFILE(true, ETimeoutClass.LONG);

    private final boolean blocksOtherOperations;
    private final ETimeoutClass timeoutClass;

    EDeviceOperation(boolean blocksOtherOperations, ETimeoutClass timeoutClass) {
        this.blocksOtherOperations = blocksOtherOperations;
        this.timeoutClass = timeoutClass;
    }

    @Override public boolean blocksOtherOperations() { return blocksOtherOperations; }
    @Override public ETimeoutClass timeoutClass() { return timeoutClass; }
}
```

- Admission rejects immediately (`ResourceBusyException`, category `CONFLICT`) when the same type or a blocking operation is pending on that resource; check and insert under one lock; no queueing.
- Keep the command lazy: `() -> client.setMode(id, target)`. An already-started future sends before admission and cannot be retried.
- Keep tracking after a timeout until the submission actually ends; caller cancellation does not release tracking.
- Log admission with a correlation ID at INFO, completion at DEBUG, failure at WARN, once, in the coordinator.
- Tracking is per instance and in memory; reconcile state before resubmitting a command whose result was lost.
- Inspect the real coordinator's conflict key: sub-resources (two antennas on one device) may need a finer key.

## Deadlines, cancellation, retries

A timeout ends a wait; it does not stop the worker, the remote command or its side effect.

- One overall deadline covers submission, retry delays, ACK and confirmation; per-request transport timeouts are separate.
- Caller cancellation detaches the waiter by default (hand callers a defensive copy); managed execution continues.
- Cancel listeners and timers on every terminal path. Restore the interrupt flag when translating `InterruptedException`.
- **Retry only failures proving non-delivery:** `ConnectException`, `UnknownHostException`, `NoRouteToHostException`, `UnresolvedAddressException`, `HttpConnectTimeoutException`, or an idempotent request. Never retry response timeouts or resets; the command may have executed. Never resend after ACK.
- Attempts (count includes the first) and delay come from config; stop on rejection, cancellation or deadline; surface the final failure unchanged.

## Executors and lifecycle

Executor, scheduler and `Clock` beans live in one infrastructure `@Configuration`. Every resource has **one owner**, a rejection policy and a shutdown contract; borrowers never shut down shared resources.

```java
@Configuration
@EnableScheduling
class AsyncConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean(name = BeanQualifiers.IO_EXECUTOR, destroyMethod = "close")
    ExecutorService ioExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
```

- Virtual threads remove thread cost, not downstream limits: add a semaphore/bounded queue for finite capacity.
- `ExecutorService.close()` waits forever for uncooperative tasks. Bounded shutdown: stop admission, cancel, `shutdown`, `awaitTermination(bound)`, `shutdownNow`, log survivors.
- An executor wrapped in an adapter (`ConcurrentTaskScheduler`) is itself a bean or closed by an owner. `TaskScheduler`s get an error handler logging the task name; thread factories set a name and uncaught-exception handler.
- Prefer programmatic scheduling from typed config (`taskScheduler.scheduleWithFixedDelay(this::poll, config.pollInterval())`), keep the `ScheduledFuture`, cancel on stop. `fixedDelay` does not prevent overlap when the tick dispatches async work.
- `@Async` needs `@EnableAsync`, a named executor and a proxied call. `spring.threads.virtual.enabled` affects only Boot's auto-configured executors.
- Pair start/stop on the owner (`@PostConstruct`/`@PreDestroy`, or `SmartLifecycle` for ordering). Keep cancel handles in an `AtomicReference`/map, clear with `getAndSet(null)`/`remove` so stop is idempotent.
- Shutdown: stop admission first (`stopped = true` under the lock, then `RejectedExecutionException`), release per-resource connections, interrupt workers, fail remaining waiters off the shutdown thread.
- Partial start failure: release acquired resources in reverse order, rethrow the original failure.
- Background loops catch per iteration, log, continue; a failed tick must not kill the schedule.
- Graceful shutdown with a bound: `server.shutdown: graceful`, `spring.lifecycle.timeout-per-shutdown-phase: 10s`.

## Persistence (only when the project persists)

A driver on the classpath is not storage. Datasource declared but unused → exclude `DataSourceAutoConfiguration`; never configure a fake one or invent JPA entities.

- JDBC: existing `JdbcTemplate`/`JdbcClient`; bind every value; allowlist identifiers and sort directions.
- JPA only with a real entity model: entities are classes (`@NoArgsConstructor(access = PROTECTED)`, handwritten equality, no `@Data`/setters on ID/version); records are projections.
- `@Transactional` covers only the transaction manager: no rollback of sent commands, files or in-memory maps; does not cross threads or reactive operators; never wait for remote confirmation inside it.
- SQLite: explicit writable path, `foreign_keys` per connection, busy timeout; WAL does not make it multi-writer.
- Test against the real engine with the project's migration tool.
