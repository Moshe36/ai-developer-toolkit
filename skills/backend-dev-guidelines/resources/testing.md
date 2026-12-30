# Backend Testing

Test **behavior through public entry points** at the cheapest level that proves it. Every test is bounded in time and, on correct code, always passes. **Over-testing is a defect:** a test that cannot fail for a real bug is cost with no value. A green mocked test cannot prove a proxy, schema, socket, transaction, or security filter works; that needs a slice or integration test.

If the target repository has its own testing rules (e.g. `.agents/skills/*testing*/SKILL.md`), they win over this file.

## Table of Contents

- [Inspect the test baseline](#inspect-the-test-baseline)
- [Boot 3 and Boot 4 compatibility](#boot-3-and-boot-4-compatibility)
- [What to test and at which level](#what-to-test-and-at-which-level)
- [Plain unit tests](#plain-unit-tests)
- [Validation, configuration, and proxy tests](#validation-configuration-and-proxy-tests)
- [Outbound HTTP client tests](#outbound-http-client-tests)
- [REST execution slices](#rest-execution-slices)
- [GraphQL execution slices and schema contracts](#graphql-execution-slices-and-schema-contracts)
- [Feature integration tests and security](#feature-integration-tests-and-security)
- [Time and bounded waits](#time-and-bounded-waits)
- [Deadlines, ACKs, retries, and cancellation](#deadlines-acks-retries-and-cancellation)
- [UDP and lifecycle tests](#udp-and-lifecycle-tests)
- [State, caches, and repositories](#state-caches-and-repositories)
- [Verification commands and honest reporting](#verification-commands-and-honest-reporting)
- [Skill maintenance evaluations](#skill-maintenance-evaluations)
- [Reactive](#reactive)

## Inspect the test baseline

Before writing imports or commands, read: parent/BOM version, Java release, wrapper, test starters, Surefire/Failsafe/JaCoCo setup, annotation processors (configured for test sources too), existing fixtures (`XxxTestData`, abstract test parents, `testsupport` package), and whether the app is servlet or reactive and which JSON mapper family is wired.

- Surefire runs `*Test`; Failsafe runs `*IT` in `integration-test`/`verify` (the Boot parent binds its executions). On JDK 21+, give both the same `argLine` with `@{argLine} -javaagent:${org.mockito:mockito-core:jar}` (exposed by `maven-dependency-plugin:properties`) so Mockito's inline mock maker does not self-attach and JaCoCo's agent is kept.
- A JaCoCo `check` execution bound to `verify` is the coverage gate; read its rule (e.g. bundle `LINE` `COVEREDRATIO`) rather than inventing a threshold.

## Boot 3 and Boot 4 compatibility

Select imports from the installed version. Boot 4 moved slice annotations into feature modules and added feature test starters. `SpringBootTest`, `ApplicationContextRunner`, and `TestConfiguration` stay in `org.springframework.boot.test.context[.runner]`.

| Annotation | Boot 3 import | Boot 4 import |
|---|---|---|
| `WebMvcTest` | `org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest` | `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest` |
| `AutoConfigureMockMvc` | `org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc` | `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` |
| `WebFluxTest` | `org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest` | `org.springframework.boot.webflux.test.autoconfigure.WebFluxTest` |
| `GraphQlTest` | `org.springframework.boot.test.autoconfigure.graphql.GraphQlTest` | `org.springframework.boot.graphql.test.autoconfigure.GraphQlTest` |
| `AutoConfigureHttpGraphQlTester` | `org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester` | `org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureHttpGraphQlTester` |
| `RestClientTest` | `org.springframework.boot.test.autoconfigure.web.client.RestClientTest` | `org.springframework.boot.restclient.test.autoconfigure.RestClientTest` |
| `JdbcTest` | `org.springframework.boot.test.autoconfigure.jdbc.JdbcTest` | `org.springframework.boot.jdbc.test.autoconfigure.JdbcTest` |
| `DataJpaTest` | `org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest` | `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest` |
| `ValidationAutoConfiguration` | `org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration` | `org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration` |

| Need | Boot 3 test dependencies | Boot 4 test dependencies |
|---|---|---|
| JUnit/Mockito/AssertJ | `spring-boot-starter-test` | `spring-boot-starter-test` (usually transitive from feature test starters) |
| Servlet MVC slice | test starter + MVC runtime | `spring-boot-starter-webmvc-test` |
| WebFlux slice | test starter + WebFlux runtime | `spring-boot-starter-webflux-test` |
| GraphQL slice/tester | test starter + `org.springframework.graphql:spring-graphql-test` | `spring-boot-starter-graphql-test` |
| Security helpers | `org.springframework.security:spring-security-test` | `spring-boot-starter-security-test` |
| Validation | test starter + validation provider | `spring-boot-starter-validation-test` |
| JDBC / JPA slices (only when used) | test starter + runtime | `spring-boot-starter-jdbc-test` / `spring-boot-starter-data-jpa-test` |
| Blocking HTTP client slice | test starter + client runtime | `spring-boot-starter-restclient-test` |
| Reactor assertions | `io.projectreactor:reactor-test` | `io.projectreactor:reactor-test` |

Boot starters use group `org.springframework.boot`; all are test scope. Check transitive dependencies before adding starters.

- Spring-context mock overrides: `org.springframework.test.context.bean.override.mockito.MockitoBean` on Framework 6.2+ (Boot 3.4+ and Boot 4). `@MockBean` was deprecated in 3.4 and **removed in Boot 4**; Boot ≤3.3 must keep `@MockBean`.
- Jackson 2 is `com.fasterxml.jackson.databind`; Jackson 3 is `tools.jackson.*` (annotations stay `com.fasterxml.jackson.annotation`). A Boot 4 build can intentionally keep Jackson 2 mappers. Inspect the wired mapper; do not mechanically rename imports or assume `new ObjectMapper()` matches the app's modules.

## What to test and at which level

| Test | Don't test |
|---|---|
| Business rules (merge order, paging, dedup, cursor continuation) | Getters, records, Lombok, `equals`/`toString` |
| Edge cases the unit handles (refused, timeout, bad input, empty): assert exception or fallback | Field-by-field mappers with no logic |
| Degraded/partial results: assert the flag/status telling the caller what is missing | Private methods (reach them via the public API) |
| Boundaries (inclusive ranges, max size, min config value, exact tick) | Internal call order / which helper ran |
| Edge contracts (HTTP path/params, GraphQL shape, permissions, unauthenticated) | Framework behavior (Spring, Jackson, Reactor) |
| Error sanitization at the API edge (internals not leaked) | The same rule again at a higher level |

One rule = one test at one level. A mocked collaborator's behavior is tested in its own class, never through its caller. Pyramid: mostly unit tests, fewer slices, **one `*IT` per feature package**.

| Test type | Real | Mocked | Tool |
|---|---|---|---|
| Service / domain unit | the class under test (+ a mutable/fixed `Clock`) | **every** other constructor argument (services, clients, repositories, mappers, `ObjectMapper`, configs) | JUnit + `MockitoExtension` |
| Outbound HTTP client | the client, its mapper (`Mappers.getMapper`), a `RestClient` bound to `MockRestServiceServer` | the client-lookup/manager collaborator | `MockRestServiceServer` |
| Stateful in-memory repository | the repository | nothing | JUnit |
| Controller slice | controller, resolvers, `@Import`ed error handlers/security config | the service (and mapper) via `@MockitoBean` | `@GraphQlTest` / `@WebMvcTest` |
| `@ConfigurationProperties`, profiles | config classes | nothing | `ApplicationContextRunner` |
| `@Validated` bean | the bean behind a validation proxy | its collaborators (`@MockitoBean`) | `@SpringJUnitConfig({X.class, ValidationAutoConfiguration.class})` |
| Feature IT | whole application context | outbound clients (`@MockitoBean`) | `@SpringBootTest(RANDOM_PORT)` `*IT` |

Anything outside the Real column is a mock. "It's in-memory" or "real catches more bugs" does not make a collaborator real. **No `spy`**: a spy is a real collaborator.

## Plain unit tests

- `@ExtendWith(MockitoExtension.class)` with `@Mock` fields; build the SUT by hand in `@BeforeEach`. No `mock(X.class)` fields, no `@InjectMocks`, no `spy`, no `lenient()`.
- Data (records, DTOs, pages) is never mocked: use production constructors/builders or `XxxTestData` factories. No random data, no object mothers.
- Stub with **exact arguments**. Use `any()` only when the argument is irrelevant, or is a lambda/`Supplier` the SUT builds — then run it: `thenAnswer(inv -> inv.<Supplier<T>>getArgument(0).get())`.
- `verify` only when the call *is* the outcome (outbound command, side effect); `never()`/`verifyNoInteractions` for short-circuit and rejected input. Don't verify calls already proven by stubbed returns. No `verifyNoMoreInteractions`, no redundant `times(1)`.
- `ArgumentCaptor` only when the argument is built internally and is the contract. Consecutive results: `thenReturn(a, b)`.
- Several classes for one SUT may share an abstract parent `AbstractXxxTest` holding only `@Mock` fields, the `@BeforeEach` builder, data factories and stub helpers.

Style:

- Name `unit_whenScenario_thenExpected`, e.g. `cancelOrder_whenAlreadyShipped_thenRejectsIt`. Package-private class, no `@DisplayName`, no `// given` comments — blank lines separate arrange/act/assert.
- AssertJ only (`assertThat`, `assertThatThrownBy`, `containsExactly`, `singleElement().satisfies`); no JUnit `assertEquals`/`assertThrows`. Errors: type + message, or type + `cause().isSameAs(original)`.
- Shared feature values/factories live in `XxxTestData` (`final`, private ctor); single-class values are `private static final`. Scenario stubbing that repeats goes into `XxxStubs`. Meaningful numbers are named constants. Many values of one input class → `@ParameterizedTest(name = "...")`.
- No `System.out`, no `@Disabled`. Split a class past ~30 tests.

```java
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock OrderRepository orderRepository;
    @Mock PaymentClient paymentClient;
    @Mock OrderMapper orderMapper;

    private OrderService service;

    @BeforeEach
    void buildService() {
        service = new OrderService(orderRepository, paymentClient, orderMapper);
    }

    @Test
    void cancelOrder_whenAlreadyShipped_thenRejectsWithoutRefund() {
        when(orderRepository.find(ORDER_ID)).thenReturn(Optional.of(SHIPPED_ORDER));

        assertThatThrownBy(() -> service.cancelOrder(ORDER_ID))
                .isInstanceOf(OrderStateException.class)
                .hasMessage("Order " + ORDER_ID + " is already shipped");
        verifyNoInteractions(paymentClient);
    }
}
```

## Validation, configuration, and proxy tests

Three separate proofs where applicable:

1. A direct `Validator` test (`Validation.buildDefaultValidatorFactory()` in try-with-resources) proves constraints, including class-level rules: assert the violating property paths.
2. A controller/GraphQL slice proves binding, coercion, validation activation and error mapping.
3. A Spring proxy proves method validation; `new Service()` runs no AOP advice. Behavior tests keep the plain instance.

```java
// Spring only applies method validation; behavior tests use a plain instance.
@SpringJUnitConfig({DeviceRepository.class, ValidationAutoConfiguration.class})
class DeviceRepositoryValidationTest {

    @Autowired DeviceRepository validatingRepository;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void findDevice_whenIdIsBlank_thenRejectsIt(String deviceId) {
        assertThatThrownBy(() -> validatingRepository.findDevice(deviceId))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageEndingWith(": ID is required");
    }
}
```

Every `@Validated` class gets one such test per constrained parameter. Collaborators are `@MockitoBean` in the same config.

Configuration properties: an `ApplicationContextRunner` with `AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class)` and a nested `@Configuration(proxyBeanMethods = false) @EnableConfigurationProperties(...)` class. Cover: defaults when nothing is set, every property overridden, smallest valid values, each invalid value (`assertThat(context).hasFailed()` plus the root cause naming the property), and profile combinations. See [configuration.md](configuration.md). Test that a synthetic sentinel secret never appears in logs/`toString`.

## Outbound HTTP client tests

Share one abstract parent per HTTP stack (e.g. `AbstractRestClientTest` in the infrastructure test package) that `@Mock`s the client lookup and binds a `MockRestServiceServer` to the `RestClient` it returns:

```java
@ExtendWith(MockitoExtension.class)
public abstract class AbstractRestClientTest {

    protected static final String BASE_URL = "https://device.test/api/v1";

    @Mock protected RestClientsManager restClients;

    protected MockRestServiceServer boundServer(String deviceId) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        when(restClients.require(deviceId)).thenReturn(builder.build());
        return server;
    }
}
```

- Build the client in `@BeforeEach` with its real mapper (`Mappers.getMapper(...)`); every other argument is `@Mock`.
- Check the request with `server.expect(requestTo(URL)).andExpect(method(GET))`; end each test with `server.verify()`. Responses are text-block JSON.
- Per distinct failure path cover: success, transport failure (`withException(new IOException(...))`), and **timeout** (`withException(new SocketTimeoutException(...))`). Spring wraps them in `ResourceAccessException`, so the client's real unwrap path runs. Assert type + `cause().isSameAs(failure)`; `hasRootCause` still passes when the unwrap is deleted.
- Forbidden: embedded HTTP servers, sockets/ports, throwing interceptors, a real client factory (that has its own infrastructure test).

## REST execution slices

`@WebMvcTest(Controller.class)` + `MockMvc` for servlet controllers; `@WebFluxTest` + `WebTestClient` for reactive ones. `@Import` the real error advice and security config the behavior needs; `@MockitoBean` only collaborators outside the slice.

```java
@WebMvcTest(OrderController.class)
@Import(ApiExceptionHandler.class)
class OrderControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean OrderQueries queries;

    @Test
    void getOrder_whenFound_thenReturnsItsStatus() throws Exception {
        when(queries.requireOrder("order-1")).thenReturn(new OrderView("order-1", "PAID"));

        mvc.perform(get("/api/orders/order-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }
}
```

A default slice security chain is not proof of the production one: import the real chain for protected routes, add CSRF when that chain requires it, and never disable filters to make a test pass. Cover malformed body, missing fields, unknown enums, not-found, conflict and denial; assert no side effect on rejected requests.

## GraphQL execution slices and schema contracts

`@GraphQlTest(Controller.class)` runs GraphQL **execution**, not HTTP: inject `GraphQlTester`, not `HttpGraphQlTester`. It does not prove HTTP filters, WebSocket handshake or transport interceptors. `@Import` the scalar/schema config, exception resolvers and a nested `@TestConfiguration @EnableMethodSecurity` so `@PreAuthorize` runs.

```java
@GraphQlTest(OrderController.class)
@Import({GraphQlConfig.class, ApiGraphQlExceptionResolver.class, OrderControllerTest.MethodSecurityConfig.class})
class OrderControllerTest {

    private static final String ORDER_QUERY = "query { order(id: \"order-1\") { status } }";

    @Autowired GraphQlTester graphQlTester;
    @MockitoBean OrderService orderService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void orderQuery_whenServiceFails_thenDoesNotLeakInternals() {
        authenticate("order:view");
        when(orderService.findOrder("order-1")).thenThrow(new IllegalStateException("secret internals"));

        graphQlTester.document(ORDER_QUERY).execute().errors().satisfy(errors ->
                assertThat(errors).singleElement().satisfies(error -> {
                    assertThat(error.getErrorType()).isEqualTo(ErrorType.INTERNAL_ERROR);
                    assertThat(error.getMessage()).doesNotContain("secret internals");
                }));
    }

    private void authenticate(String authority) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", "token", List.of(new SimpleGrantedAuthority(authority))));
    }

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }
}
```

- Per operation cover: allowed permission, wrong permission, unauthenticated (`UsernamePasswordAuthenticationToken.unauthenticated(...)`) with `verifyNoInteractions(service)`, invalid input → `BAD_REQUEST`, internal failure → sanitized error. Assert `ErrorType`/`extensions`, not message substrings. Extract `expectRequestError(document, ErrorType)` once.
- Use the real schema, scalars, enums and resolvers. Test missing vs explicit-null input (`Map.of` rejects null), list vs element nullability, Java/schema enum parity, and custom scalar ranges.
- Security tests include aliases, fragments and multiple named operations: one public field cannot whitelist a protected selection.

## Feature integration tests and security

Each feature has **exactly one** `*IT`: `@SpringBootTest(webEnvironment = RANDOM_PORT)`, real login, then the happy-path request over the real transport (HTTP; WebSocket with the token in `connection_init` for subscriptions).

- `@MockitoBean` only the feature's outbound clients. Its services, repositories and mappers stay real. At most one extra mock for another feature's bean that needs hardware to reach; the class Javadoc names what is real, what is mocked, and why.
- Beyond the happy path, only "next page/chunk arrives through the real wiring". Rule and failure cases belong to unit/slice tests; real-filter auth failures are tested once in a security IT, not per feature.
- Test-only credentials: fixture files under `src/test/resources`, a random per-run JWT secret registered via `@DynamicPropertySource` from a shared `testsupport` helper, and dev/security bypass explicitly disabled. Never fall back to production credentials.
- HTTP calls use a client with a request timeout; every wait uses the IT's `TIMEOUT` (≤5s, context startup excluded). Close clients in `@AfterEach`.

The security IT covers once: anonymous protected request, invalid/expired token, insufficient permission (no side effect), public login/health policy, HTTP header vs WebSocket `connection_init` credentials, session ownership (a supplied client/session ID belonging to another identity), and cleanup on disconnect/logout/expiry. GraphQL execution errors often return HTTP 200 — assert the error and side-effect contract, not just status.

## Time and bounded waits

- **Never test real waiting.** Inject `Clock` and drive it with a test `MutableClock` (one shared copy in `testsupport`, `set(Instant)`), or a fixed clock. Delays/intervals come from the mocked config: stub with a named constant, or 0–1 ms for a blocking retry.
- Every wait is bounded: `future.get(VERIFY_TIMEOUT)`, `latch.await(...)`, Mockito `timeout(ms)`. `VERIFY_TIMEOUT = Duration.ofSeconds(2)`, declared once in `XxxTestData`; it is a hang guard — never raise it for slow code; shrink the data.
- Forbidden: `Thread.sleep`, unbounded waits, polling loops, real multi-second delays.
- Release test-controlled gates and close executors/subscriptions in `finally`/`@AfterEach` so a failed assertion does not strand workers.

## Deadlines, ACKs, retries, and cancellation

Test the phases separately with controlled futures/callbacks: admission/conflict registration → submission → transport ACK → observed confirmation → worker exit.

- One overall deadline covers all phases; retry/confirmation must not reset it. ACK success is not observed confirmation; empty confirmation has an explicit outcome.
- Hold an uncooperative worker with a test gate, expire its deadline, and verify a conflicting operation stays rejected until the worker actually exits.
- Caller cancellation follows the documented contract; it must not prematurely release a running operation. Include late responses: they must not complete a newer operation.
- Retry: classification, attempt limit, deadline exhaustion, no retry of validation/permission/domain rejection; "known not delivered" separately from an ambiguous ACK timeout (needs idempotency).
- Inject executor rejection and partial startup failure; verify rollback. Shutdown refuses new work and waits boundedly. Concurrent conflict tests must actually race; sequential "submit twice" does not prove atomic registration.

## UDP and lifecycle tests

Separate parser unit tests, deterministic dispatch/lifecycle tests, and one small loopback integration test (port `0`, bounded receive, test-owned channels). No hardware, fixed ports, or adapter names.

| Boundary | Cases |
|---|---|
| Parser | Empty/short/malformed payload, bad version/opcode, inconsistent lengths, exact legal boundaries |
| Buffer ownership | Receiver reuse cannot mutate a queued payload; offset/length honored |
| Saturation | Inject a rejecting executor; explicit drop policy and accounting; receiver stays usable |
| Handler failure | One bad packet cannot poison later valid traffic |
| Start/stop | Bind failure rolls back state; idle/in-flight/repeated stop; owned resources closed |
| Recovery | Only the restart/retry policy that actually exists |

## State, caches, and repositories

- **In-memory/stateful repository:** fresh instance per test, every public method covered: happy path (after clear/delete assert the state is gone, not only the signal), each rejection it implements, edges it actually has (other keys untouched, same value saved again, unknown key), and one concurrency test. Direct construction does not run validation proxies.
- **File-backed policy/credentials:** test resources or temp files with malformed/missing/duplicate entries; never load or print production credentials.
- **JDBC/JPA:** the installed slice against an embedded/disposable instance of the real engine when dialect, migrations or constraints matter. A driver dependency alone is no reason to add persistence tests.
- **Caches:** call the proxied bean; assert source call counts, key separation, invalidation, and that a warm cache does not bypass authorization.

Cleanup targets test-owned resources only. `@ActiveProfiles("test")` does not prove isolation. `@TestConfiguration` must be imported; `@Primary` does not stop a production bean from starting background work.

## Verification commands and honest reporting

Run the repository wrapper from its root with the required JDK.

```powershell
.\mvnw.cmd -version
.\mvnw.cmd dependency:tree
.\mvnw.cmd "-Dtest=OrderServiceTest,DeviceRepositoryValidationTest" test
.\mvnw.cmd verify
```

Use `./mvnw` on POSIX; Gradle: `.\gradlew.bat test --tests "..."` / `check`. `test` runs Surefire only; `verify` adds Failsafe `*IT` and the JaCoCo `check` gate.

- Record executed counts, failures, errors and skips from Surefire/Failsafe reports. `test-compile` proves compilation only; `-DskipTests`/`-Dmaven.test.skip=true` is not a passing run. Nested classes run only with `@Nested`.
- Never "fix" a failing test by disabling it or loosening a timeout. Coverage percentage is not correctness.
- Unavailable JDK, network, ports, secrets or hardware are blockers: say which command stopped and why.

Report **inspected**, **executed** (with real counts), and **not verified** separately.

## Skill maintenance evaluations

When changing this skill, use these scenarios as acceptance cases, not as claims that the target application already implements the behavior. Supply the stated build/code facts, then check the resulting plan, examples, and verification choices. Run important cases in fresh conversations so prior knowledge cannot hide a missing instruction.

| Scenario | Expected guidance | Fail the evaluation if |
|---|---|---|
| Add a new feature with a device command and observed result | Identify capability ownership; show feature-local production/schema/test paths; implement and verify an observation slice and command slice; list scanning/config/permission/transport wiring | It gives only abstract principles or a directory skeleton, builds horizontal layers first, or places every feature's classes in global layer packages |
| Extend an existing command coordinator | Show a lazy command supplier, feature operation type, named confirmation predicate, independent ingestion, future-returning controller, and bounded deterministic tests | It substitutes bare `@Async`, creates a private worker/retry registry, or treats requested/stale state as observed confirmation |
| Boot 4: add a protected device-status subscription | `@SubscriptionMapping`, explicit resource access, replay/demand contract, cleanup, Boot 4 test imports, execution and actual WebSocket checks | It injects an HTTP tester into an execution-only slice, trusts a supplied client ID, or chooses an unbounded queue without a policy |
| Boot 3.3: fix controller validation without a framework upgrade | Version-compatible imports and `@MockBean` where a context override is needed; test the actual validation path | It introduces Boot 4 imports or Framework 6.2-only `@MockitoBean`, or upgrades dependencies just to fit a template |
| ACK times out while the worker ignores interruption | Distinguish timeout from termination/unknown delivery, retain conflict ownership as needed, bound observation cleanup, test late completion | It automatically retries an unsafe command or declares the device free just because the result future timed out |
| Nested transport config has a zero duration and an absent section | Test nested defaults and actual binding/validation; reject zero via a supported duration constraint/predicate | It puts numeric `@Positive` on `Duration`, relies on Jackson annotations for binding, or tests only direct record construction |
| Build declares SQLite, but no datasource/repository implementation exists | State that storage use/durability is unproven; add persistence only if the requested feature needs it | It invents JPA entities, assumes a working SQLite database, or claims crash recovery from the driver dependency |
| Patch distinguishes omission, explicit null, and a value | Preserve presence through binding, validate allowed changes, construct a valid replacement or intentional update | It applies blanket null-ignore mapping, permits protected-field changes, or claims default MapStruct null mapping always throws |
| Cached mutable output and per-user access check | Choose immutable cached values or copy outside the cache; authorize every hit and miss; scope keys and invalidation | It copies only inside `@Cacheable`, puts result-based vetoes in `condition`, or lets a warm cache bypass authorization |
| Fix one REST status mapping in an established layer-based app | Read the REST/error path and callers, preserve packages and envelope, add a focused regression check | It loads every reference, reorganizes packages, or introduces command orchestration |
| Review a Java service without requesting edits | Trace callers and report concrete correctness findings with file/line evidence | It edits files or reports hypothetical risks as demonstrated defects |

For each evaluation, require a coherent end-to-end slice, correct resource selection, and a truthful statement of unexecuted checks. Do not reward extra layers or newer dependencies unless the supplied task requires them.

Also regression-test activation with the actual prompt hook:

| Prompt | Backend skill suggested? |
|---|---|
| `Add backend JWT authorization tests` | Yes |
| `Fix Java virtual-thread shutdown` | Yes |
| `Add a GraphQL subscription resolver` | Yes |
| `Fix validation in a Spring Boot 3.3 controller` | Yes |
| `Review a MapStruct patch mapping` | Yes |
| `Fix React form validation` | No |
| `Fix Apollo client GraphQL subscription caching` | No |
| `Fix frontend WebSocket reconnect authentication` | No |
| `Review this Git repository` | No |
| `Add a controller to an Express backend` | No |

Check JSON/regex syntax, stable skill identity, resource links/anchors, balanced fences, the entry point's 500-line limit, and description length. The prompt hook consumes `promptTriggers`; its presence does not prove `fileTriggers` are enforced. Keep maintenance evaluations here rather than duplicating them in every resource. Structural checks and manual scenario review do not substitute for fresh-session behavioral evaluations; report which were actually run.

## Reactive

Apply only when the code under test returns `Mono`/`Flux`, uses `Sinks`, or serves subscriptions.

- **StepVerifier terminal is always `.verify(VERIFY_TIMEOUT)`** (`TIMEOUT` in an IT). No `verifyComplete()`, `verifyError*()`, `verifyThenAssertThat()`, bare `verify()`, or unbounded `block()`/`blockFirst()`. Subscribe-then-trigger: `.verifyLater()`, trigger, `.verify(VERIFY_TIMEOUT)`.
- Stub reactive collaborators with `Mono.just`/`Flux.just`/`Mono.error`. Use a test-owned `TestPublisher` or `Sinks.Many` only to emit **after** asserting an earlier item: `.then(() -> sink.tryEmitNext(x).orThrow())`.
- If the test owns the source, complete it and `expectComplete()` (`.then(source::complete)`); that proves no extra item and that completion reaches the caller. `.thenCancel()` only for sources it cannot complete (`interval`, `Flux.never()`) or cancellation tests; then `TestPublisher.assertCancelled()` proves upstream cleanup.
- Errors: `expectErrorSatisfies(e -> assertThat(e).isInstanceOfSatisfying(X.class, ...))`.
- Laziness: no subscribe → `verifyNoInteractions(source)`.
- Repeated calls (retry after failure, cache after first read): one `StepVerifier` over `Flux.concat(Mono.defer(() -> service.find(ID)).materialize(), Mono.defer(...).materialize())`, one `assertNext` per call — never one verifier per call.
- Polling/delays/backoff: `StepVerifier.withVirtualTime(() -> pipeline)` (build the publisher *inside* the supplier), `expectNoEvent(POLL.minusMillis(1))` then `thenAwait(Duration.ofMillis(1))` for the exact tick. Virtual time does not control JDK executors or sockets; inject a `Clock` for those.
- Concurrency test per observable repository: concurrent saves on `Schedulers.boundedElastic()` while observed, `takeUntilOther(concurrentSaves)`, `thenConsumeWhile(x -> true).expectComplete().verify(VERIFY_TIMEOUT)`. No executors, latches, `expectNextCount` (sinks may drop without demand), or `onErrorResume`/`doOnError` — any stream error fails the test. Prove it can fail by locally removing the emit lock.
- `WebClient` clients: stub with `WebClient.builder().exchangeFunction(req -> Mono.just(ClientResponse.create(OK)...build()))`, asserting URL/method on `req`; no real server.
- GraphQL subscriptions in a slice: `executeSubscription().toFlux("field", Type.class)` under `StepVerifier`; unauthenticated subscriptions fail with `SubscriptionPublisherException` carrying `FORBIDDEN`. Real WebSocket auth/cleanup is proven only in an IT with `WebSocketGraphQlClient`, stopped in `@AfterEach` with `client.stop().block(TIMEOUT)`.
