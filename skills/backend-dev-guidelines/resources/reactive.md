# Reactive

Applies when code returns `Mono`/`Flux`, owns `Sinks`, or serves GraphQL subscriptions. Everything in the other resources still holds; this file adds the Reactor deltas.

## Basics

- Services and controllers return `Mono<T>`/`Flux<T>` end to end, mapped with `.map(mapper::toGql)`. Never `block()`, `subscribe()` or `toFuture().join()` in a request path or on an event-loop/sink-emitting thread.
- Wrap side-effecting bodies in `Mono.defer`/`Flux.defer` so request IDs, logging and sends happen per subscription. Create errors lazily: `Mono.error(() -> new XxxException(...))`.
- Optional lookups: `Mono.justOrEmpty(optional)`. Emit records only; values shared by subscribers or replayed must be immutable. Mappers run synchronously inside `.map`, never with I/O.
- Delays and timeouts come from typed config; the operation deadline is one `.timeout(...)`.
- `@Validated` on a `Mono`-returning method throws `ConstraintViolationException` **synchronously at call time**. Test with `assertThatThrownBy(() -> service.observe(" "))`, not `StepVerifier`.
- `distinctUntilChanged()` relies on record equality: keep components value-typed.
- Do not `@Cacheable` a `Mono`-returning method or cache `Flux` instances; cache data, share streams through sinks.

## Clients

- Blocking calls live in the client: `Mono.fromCallable/fromRunnable(...).subscribeOn(Schedulers.boundedElastic())`, errors mapped there:

```java
public Mono<Void> updateStatus(@RequiredId String orderId, @NotNull StatusUpdate update) {
    return Mono.<Void>fromRunnable(() -> send(orderId, update))
            .onErrorMap(ResourceAccessException.class, TransportFailures::realCause)
            .subscribeOn(Schedulers.boundedElastic());
}
```

- `publishOn(boundedElastic())` before dispatching stream events to blocking listeners.
- `WebClient` (from the injected builder) only where streaming is needed (SSE) and WebFlux client support exists; set response timeouts and body limits.
- Retry: `retryWhen(Retry.fixedDelay(attempts - 1, delay).filter(this::isUndeliveredCommand).onRetryExhaustedThrow((spec, s) -> s.failure()))`. Each resubscription is a new attempt.
- WebFlux controllers: binding errors are `WebExchangeBindException`; method security needs `@EnableReactiveMethodSecurity`.

## Coordinator form

`<R> Mono<R> executeConfirmed(String id, OperationType op, Mono<?> sendRequest, Mono<R> confirmation)` returns a cold `Mono`. Internally: `register` → `withRetry(sendRequest).cache()` → `.then(confirmation.single())` → `.timeout(deadline)`; run it with its own `subscribe` held in a `Disposable.Swap` and hand the caller `Sinks.one().asMono()`, so caller cancellation cannot release a running operation. `single()` turns an empty confirmation into a failure.

```java
public Mono<DeviceState> setMode(String deviceId, EMode target) {
    return Mono.defer(() -> operations.executeConfirmed(deviceId, EDeviceOperation.SET_MODE,
            deviceClient.setMode(deviceId, target),
            repository.observations(deviceId).filter(hasMode(target)).next()));
}
```

Polling inside an operation: `Mono.delay(interval).then(Mono.fromCallable(read)).repeat()`; it never completes, so `next()`/timeout/cancel ends it.

## Observation repositories and sinks

- Latest-value `ConcurrentHashMap` plus one `Sinks.many().multicast().directBestEffort()` per key (`computeIfAbsent`). `observations(id)` is `sink.asFlux()`.
- Publish policy is explicit per repository: every save, or only when the value changed. If it compares with the previous value, store and emit under the **same lock**.
- Serialize `tryEmitNext` per sink (`synchronized (sink)`). Tolerate `FAIL_ZERO_SUBSCRIBER`/`FAIL_OVERFLOW` (best-effort streams), ignore `FAIL_CANCELLED`, `orThrow()` anything else; never spin on `FAIL_NON_SERIALIZED`.
- Resource removal (disconnect): remove the sink and `tryEmitComplete()` so subscribers end.
- Current-state streams for UIs: `Sinks.many().replay().latest()` with immutable `List.copyOf` payloads. Replay is not a durable log and never confirms a command.
- Per-subscriber bridges only with a bounded queue (`onBackpressureBuffer(Queues.<T>get(256).get())`). Never an unbounded buffer by default.
- Long-lived push subscriptions: one `Disposable` per resource in a `ConcurrentHashMap<String, Disposable>`; dispose the previous on replace and on stop/disconnect; `timeout` heartbeat + `Retry.backoff(...).maxBackoff(...)`; reconcile state after reconnect.

## Subscriptions

```java
@SubscriptionMapping
@RequiresPermission("ORDER_VIEW")
public Flux<OrderGql> order(@Argument @RequiredId String orderId) {
    return orderService.observeOrder(orderId).map(orderMapper::toGql);
}

@QueryMapping("order")
@RequiresPermission("ORDER_VIEW")
public Mono<OrderGql> orderQuery(@Argument @RequiredId String orderId) {
    return order(orderId).next()
            .timeout(QUERY_TIMEOUT)
            .switchIfEmpty(Mono.error(() -> new SnapshotUnavailableException("order")));
}
```

- When a query and subscription expose the same state, derive the query from the stream as above.
- The service decides and documents: scope (never broadcast another caller's state), initial value (snapshot + updates, or updates only), ordering, loss for slow consumers, termination when the resource disappears.
- Snapshot + updates race: reading the current value and then subscribing loses an update in between. Subscribe first and dedupe by revision, read under the `save` lock, or use a `replay().latest()` sink.
- Watch: `Flux.defer(() -> find(id).map(current -> observations(id).startWith(current)).orElseGet(() -> observations(id)))`, only when the race above is handled.
- Per-subscriber listeners are allocated inside `Flux.defer`, released in `doFinally` (logs, never throws); `usingWhen` for async cleanup.

### WebSocket authentication

- Authenticate in `WebSocketGraphQlInterceptor.handleConnectionInitialization` from the `connection_init` payload with the same token service as HTTP; reject with `BadCredentialsException`; store the `Authentication` in session attributes.
- In `intercept`: `chain.next(request).contextWrite(ctx -> ctx.put(SecurityContext.class.getName(), new SecurityContextImpl(auth)))`; clear the attribute in `handleConnectionClosed`.
- A connection-time check does not enforce later expiry, logout or permission changes: define revalidation or document the limit.

## Errors

- Map errors where understood: `onErrorMap(ResourceAccessException.class, Failures::realCause)` at the client; domain translation in the service.
- An empty stream that must yield a value fails explicitly (`switchIfEmpty(Mono.error(...))`); the `TimeoutException` from `.timeout` maps to `REQUEST_TIMEOUT`.
- `onErrorResume` to empty/default hides failure: only for a documented degraded value clients recognize, logged once.
- Subscription publisher errors need a `SubscriptionExceptionResolverAdapter` mirroring the data-fetch mapping (no environment, so no path). A terminated stream cannot emit again; clients resubscribe.

## Testing

Everything in [testing.md](testing.md) holds. `Mono`/`Flux` results are asserted with `StepVerifier`, never `block()` in unit tests.

Add to the test list: laziness (building the publisher makes no source call: `verifyNoInteractions`), cancellation runs cleanup (`TestPublisher.assertCancelled()`, listener count back to baseline), observable repository clear completes the stream **and** `find` is empty.

```java
@Test
void observeOrder_whenOrderIsCached_thenEmitsCachedStateBeforeChanges() {
    when(orderRepository.find(ORDER_ID)).thenReturn(Optional.of(CACHED));
    when(orderRepository.observations(ORDER_ID)).thenReturn(Flux.just(CHANGED));

    StepVerifier.create(service.observeOrder(ORDER_ID))
            .expectNext(CACHED, CHANGED)
            .expectComplete()
            .verify(VERIFY_TIMEOUT);
}
```

- Stub with `Flux.just`/`Mono.just`/`Mono.error`. A test-controlled `Sinks.Many`/`TestPublisher` only when emitting **after** asserting an earlier item: `.then(() -> sink.tryEmitNext(x).orThrow())`.
- Repeated calls (retry after failure, cache after first read): one `StepVerifier` over `Flux.concat(Mono.defer(() -> service.find(ID)).materialize(), ...)`, one `assertNext` per call.
- Errors: `expectErrorSatisfies(e -> assertThat(e).isInstanceOfSatisfying(...))`.

### StepVerifier terminals

- The only terminal is `.verify(VERIFY_TIMEOUT)` (`TIMEOUT` in an IT). No `verifyComplete()`, `verifyError*()`, `verifyThenAssertThat()` or bare `verify()`. (`server.verify()` and Mockito `verify(mock)` are fine.)
- A completing stream ends `.expectComplete().verify(VERIFY_TIMEOUT)`. If the test owns the source, complete it (`.then(publisher::complete).expectComplete()`).
- `.thenCancel().verify(VERIFY_TIMEOUT)` only when the source cannot complete (interval, `Flux.never()`) or the test is about cancellation. Subscribe before triggering: `.verifyLater()`, trigger, `.verify(VERIFY_TIMEOUT)`.
- Other waits bounded: `.block(VERIFY_TIMEOUT)`, `.blockFirst(VERIFY_TIMEOUT)`.
- Polling, delays, backoff, timeouts → `StepVerifier.withVirtualTime(() -> ...)` (build the publisher inside the supplier) + `thenAwait`/`expectNoEvent`. Exact tick: `expectNoEvent(POLL.minusMillis(1))` then `thenAwait(Duration.ofMillis(1))`.

```java
StepVerifier.withVirtualTime(() -> service.pollEvents(DEVICE_ID, filter))
        .expectNextMatches(chunk -> idsOf(chunk).equals(List.of("a1")))
        .expectNoEvent(POLL.minusMillis(1))
        .thenAwait(Duration.ofMillis(1))
        .expectNextMatches(chunk -> idsOf(chunk).equals(List.of("a2")))
        .thenCancel()
        .verify(VERIFY_TIMEOUT);
```

### Observable repository concurrency test

One per observable repository, in exactly this shape:

```java
private static final int THREADS = 8;
private static final int SAVES_PER_THREAD = 200;

private final OrderStatusRepository repository = new OrderStatusRepository();

@Test
void saveStatus_whenSavedConcurrentlyWhileObserved_thenStreamDoesNotFail() {
    Mono<Void> concurrentSaves = Flux.range(0, THREADS)
            .flatMap(thread -> Flux.range(0, SAVES_PER_THREAD)
                    .doOnNext(save -> repository.saveStatus(new OrderStatus(ORDER_ID, (thread + save) % 101)))
                    .subscribeOn(Schedulers.boundedElastic()), THREADS)
            .then();
    Flux<OrderStatus> observed = repository.observations(ORDER_ID).takeUntilOther(concurrentSaves);

    StepVerifier.create(observed)
            .thenConsumeWhile(status -> true)
            .expectComplete()
            .verify(VERIFY_TIMEOUT);
}
```

- A failed save errors `concurrentSaves`, which `takeUntilOther` passes into `observed`. Never add `onErrorResume`, `doOnError(log)` or try/catch. No `ExecutorService`, `Thread`, latches or `expectNextCount` (a best-effort sink may drop items).
- If saves compare-then-emit, also test the last observed value equals the stored one after racing saves.
- Prove it can fail: locally remove the `synchronized (sink)` block, run 5 times, expect `FAIL_NON_SERIALIZED` every run, restore.

### WebClient / SSE clients

`@Mock` the client registry; return `WebClient.builder().exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK).header(CONTENT_TYPE, TEXT_EVENT_STREAM_VALUE).body("event: ...\ndata: ...\n\n").build()))`, checking URL and method inside. An `exchangeFunction` returning `Mono.error(ioException)` reaches the client unwrapped: assert `isSameAs`. No server, port or real factory.

### Subscription tests

- Slice: service returns a `TestPublisher`-backed `Flux`; `graphQlTester.document(...).executeSubscription().toFlux("orderStatus", OrderStatus.class)` + `StepVerifier`, then `publisher.assertCancelled()`.
- IT: subscribe over WebSocket with the token in `connection_init`; close the client in `@AfterEach`; every wait uses `TIMEOUT`.

### Reactive red flags

- `verifyComplete()`, bare `verify()`, unbounded `block()`
- One `StepVerifier` per call in a repeated-call test
- `thenCancel()` on a source the test controls
- Real waiting instead of `withVirtualTime`
- Concurrency test with threads/latches, error swallowing, or a timeout above `VERIFY_TIMEOUT`
