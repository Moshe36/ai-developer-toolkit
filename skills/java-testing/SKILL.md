---
name: java-testing
description: Use when writing, reviewing, or refactoring Java/Spring Boot tests (JUnit 5, Mockito, AssertJ, Reactor StepVerifier, @GraphQlTest, @SpringBootTest, MockRestServiceServer) - especially tests that hang, are slow, flaky, use Thread.sleep, unbounded block()/verify()/await(), any() matchers, verifyNoMoreInteractions, or test getters/mappers.
---

# Java Testing

## Overview

Test **behavior through public entry points**, at the cheapest level that proves it. Every test is bounded in time and deterministic. Reference: `nexus-ems-be` → `src/test/java/.../feature/eventlog/**` (mostly good; deviations listed at bottom — do not copy them).

**Over-testing is a defect.** A test that cannot fail for a real bug is cost with no value.

## What to test

| Test | Don't test |
|---|---|
| Business rules (merge order, paging, cursor continuation, dedup) | Getters, records, Lombok, `equals`/`toString` |
| Every error path (source down, bad input, retry exhausted, both fail) | Field-by-field mappers with no logic |
| Degraded results: assert flags (`isPartialResponse`, `isHistoryComplete`) **and** per-item source tags | Private methods (reach via public API) |
| Boundaries (inclusive from/to, max size, min config value, empty, exact poll tick) | Internal call order / which helper ran |
| Contracts at edges (HTTP path/params, GraphQL shape, permissions, unauthenticated) | Framework behavior (Spring, Jackson, Reactor) |
| Error sanitization (internals not leaked) | Same rule again at a higher level |
| Laziness (no subscribe → no source call) + cancellation | |

One rule = one test, at one level.

## Levels

| Subject | Tool |
|---|---|
| Service / domain logic | Plain JUnit + `@ExtendWith(MockitoExtension.class)` |
| Outbound HTTP client | Real `RestClient.builder()` + `MockRestServiceServer`; finish with `server.verify()` |
| GraphQL controller | `@GraphQlTest({Controller.class, Resolver.class})` + `@Import` exception resolvers + `@MockitoBean` service |
| `@ConfigurationProperties`, profile selection | `ApplicationContextRunner` with explicit `AutoConfigurations.of(...)` |
| End-to-end wiring | `@SpringBootTest(RANDOM_PORT)` `*IT` |

**`@SpringBootTest` = minimal appearances.** Use it only to prove the feature is wired end to end (security → controller → service → mocked outbound clients). Typically **one IT class per feature**, a few tests: happy path, paging/streaming once, one failure. Never use the full context to test a rule a unit/slice test can cover (merge order, search, dedup, config binding, one controller's validation).

## Time: virtual time + bounded verify (REQUIRED)

- **Never test real waiting.** Polling, delays, retries/backoff, timeouts → `StepVerifier.withVirtualTime(() -> ...)` (build publisher *inside* supplier) + `thenAwait` / `expectNoEvent`.
- `StepVerifier.create` for finite streams. First chunk of an infinite stream → `take(1).collectList().block(VERIFY_TIMEOUT)` helper.
- Exact tick boundary: `expectNoEvent(POLL.minusMillis(1))` then `thenAwait(Duration.ofMillis(1))`.
- **Every terminal call is bounded**: `.verify(VERIFY_TIMEOUT)` (never `verifyComplete()`/`verify()` bare — use `.expectComplete().verify(VERIFY_TIMEOUT)`), `.block(VERIFY_TIMEOUT)`, `await(VERIFY_TIMEOUT...)`, Mockito `timeout(ms)`, subprocess `waitFor(timeout)`.
- `VERIFY_TIMEOUT = Duration.ofSeconds(2)` max, declared once in `XxxTestData`. It is a hang guard, not behavior. ITs: small shared `TIMEOUT` with short config (`poll-interval-ms=100`), not 10s.
- Inject `Clock` (`MutableClock`, advanced via `.then(() -> clock.set(...))`) and delay/interval config.
- Blocking (non-reactive) retry: inject delay config, set 0–1 ms in test.
- Forbidden: `Thread.sleep`, unbounded block/verify/await, real multi-second delays.

```java
StepVerifier.withVirtualTime(() -> service.getEvents(DEVICE_ID, filter))
        .expectNextMatches(chunk -> idsOf(chunk).equals(List.of("a1")))
        .expectNoEvent(POLL.minusMillis(1))
        .thenAwait(Duration.ofMillis(1))
        .expectNextMatches(chunk -> idsOf(chunk).equals(List.of("a2")))
        .thenCancel()
        .verify(VERIFY_TIMEOUT);
```

## Mockito

- **Mock collaborators** (clients, sources, repositories, `AppConfigs`, managers). `@ExtendWith(MockitoExtension.class)` + `@Mock`; strict stubs; no `lenient()`.
- Data (records/DTOs/pages) is not mocked — build it with `XxxTestData` factories.
- Build SUT by hand in `@BeforeEach` or a `service(...)` helper. No `@InjectMocks`.
- Stub with **exact args**; `any()` only when the arg is irrelevant to the scenario.
- `verify`: positive when the call *is* the outcome (outbound command, side effect, count-as-behavior like loop guard `times(2)`); `never()` / `verifyNoInteractions` for laziness and short-circuit. Don't verify calls already proven by stubbed return values. No `verifyNoMoreInteractions`.
- `spy` allowed when you need real behavior of an object but must stub or verify one method of it. Not as a default substitute for a mock.
- Consecutive results: `thenReturn(a, b, c)` (last repeats). `clearInvocations(mock)` between test phases.
- `ArgumentCaptor` only when the arg is built internally and is the contract.
- Spring: `@MockitoBean`, never `@MockBean`.

## Test data and helpers

- `XxxTestData`: `final`, private ctor, constants (`DEVICE_ID`, `BASE`, `PAGE`, `POLL`, `VERIFY_TIMEOUT`) + tiny factories (`entry(id, secondsAfterBase, category)`). Times relative to `BASE`.
- `XxxStubs`: wraps the mocks, methods named by scenario (`agentPage`, `agentFails`). Test owns mocks; stubs own wiring.
- Readers: `ids(...)`, `firstChunk(...)`.
- One-line Javadoc on helpers/test doubles explaining non-obvious behavior (e.g. "last page repeats"). Not on test methods.
- Repeated cross-cutting setup → helper: log capture (`ListAppender` attach/detach in try/finally), GraphQL error expectations.
- JSON fixtures as text blocks. No builders/object mothers/random data.
- Same input class, many values → `@ParameterizedTest(name = "...")` with `@ValueSource`/`@CsvSource`/`@EnumSource`.

## GraphQL + security

- Auth per test: set `SecurityContextHolder` with `UsernamePasswordAuthenticationToken` + `SimpleGrantedAuthority`; `@AfterEach SecurityContextHolder.clearContext()`.
- Method security in slice: nested `@TestConfiguration @EnableMethodSecurity`.
- Cover: allowed permission, wrong permission, unauthenticated, invalid input → BAD_REQUEST, internal failure → sanitized error.
- Helpers `expectRequestError(...)` / `expectStreamError(...)`; subscriptions via `TestPublisher` + `assertCancelled()`.
- IT auth: real login mutation → token in WS `connection_init`; `@DynamicPropertySource` for secrets.

## Style

- Name: `unit_scenario_expected` → `read_whenAgentFails_propagatesDeviceRequestError`. No `_then`, no camelCase sentences, one unit + one behavior per name.
- Package-private class, no `@DisplayName`, no `// given` comments — blank lines separate arrange/act/assert.
- AssertJ only (`assertThat`, `assertThatThrownBy`, `containsExactly`, `singleElement().satisfies`). Reactive errors: `expectErrorSatisfies(e -> assertThat(e).isInstanceOfSatisfying(...))`. No JUnit `assertEquals`/`assertThrows`.
- Errors: assert type + message; assert internals absent (`doesNotContain(...)`).
- No `System.out` in tests, no `@Disabled`, no magic counts.

## Red flags — fix before done

- `Thread.sleep`; bare `block()` / `verify()` / `verifyComplete()` / `await()`; timeout > 2s in unit test
- `any()` on every arg; `verifyNoMoreInteractions`; verify duplicating a stub
- Test of a mapper/record/getter with no logic
- `@SpringBootTest` testing a rule (not wiring); more than one IT class per feature
- Same rule asserted in unit test **and** IT
- 30+ tests in one class → split by unit under test

## Known deviations in eventlog reference (don't copy)

- Bare `block()`: `LocalJournalEventSourceTest:27`, `LocalJournalClientImplTest:76-77`; bare `verifyComplete()/verify()`: `EventLogControllerGraphQlTest:207,228,352`
- 10s timeouts: `EventLogGraphQlIT:63`, `LocalJournalClientImplTest:225`
- JUnit asserts: `LocalJournalEventSourceTest`, `EventEntryTest`, `LocalJournalClientImplTest`
- Escaped JSON strings instead of text blocks, duplicated `ListAppender` setup: `LocalJournalClientImplTest`
- `VERIFY_TIMEOUT` redeclared per class; camelCase/`_then` names in client/source/controller/config/filter tests
- `EventLogGraphQlIT` re-asserts merge/dedup/search rules already unit-tested
