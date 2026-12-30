# Backend Testing

Test **behavior through public entry points**, at the cheapest level that proves it. Every test is bounded in time and, on correct code, always passes.

**Over-testing is a defect.** A test that cannot fail for a real bug is cost with no value.

These rules encode reviewer decisions. Follow them as written; if one seems wrong for a case, raise it in the PR instead of deviating in code. A repository-local testing skill (for example `.agents/skills/java-testing`) overrides this file.

Projects using Reactor: the [Reactive](#reactive) section adds StepVerifier, virtual-time, observable-repository and subscription rules on top of everything below.

## Table of Contents

- [Inspect the test baseline](#inspect-the-test-baseline)
- [Boot 3 and Boot 4 compatibility](#boot-3-and-boot-4-compatibility)
- [What to test](#what-to-test)
- [What is real, what is mocked](#what-is-real-what-is-mocked)
- [Service unit test](#service-unit-test)
- [Outbound HTTP client test](#outbound-http-client-test)
- [Repository test](#repository-test)
- [Validation](#validation)
- [GraphQL and REST slices with security](#graphql-and-rest-slices-with-security)
- [Feature IT](#feature-it)
- [Time and bounded waits](#time-and-bounded-waits)
- [Deadlines, ACKs, retries, and cancellation](#deadlines-acks-retries-and-cancellation)
- [Mockito](#mockito)
- [Test data and helpers](#test-data-and-helpers)
- [Style](#style)
- [Rationalizations](#rationalizations)
- [Red flags: fix before done](#red-flags-fix-before-done)
- [Verification commands and honest reporting](#verification-commands-and-honest-reporting)
- [Skill maintenance evaluations](#skill-maintenance-evaluations)
- [Reactive](#reactive)

## Inspect the test baseline

Before writing imports or commands, read: parent/BOM version, Java release, wrapper, test starters, Surefire/Failsafe/JaCoCo setup, annotation processors (configured for test sources too), and existing fixtures (`XxxTestData`, `XxxStubs`, `AbstractXxxTest`, `testsupport` package).

- Surefire runs `*Test`; Failsafe runs `*IT` in `integration-test`/`verify`. On JDK 21+, give both the same `argLine` with `@{argLine} -javaagent:${org.mockito:mockito-core:jar}` (exposed by `maven-dependency-plugin:properties`) so Mockito's inline mock maker does not self-attach and JaCoCo's agent is kept.
- A JaCoCo `check` execution bound to `verify` is the coverage gate; read its rule rather than inventing a threshold.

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

- `@MockitoBean` (`org.springframework.test.context.bean.override.mockito`) on Framework 6.2+ (Boot 3.4+ and Boot 4). `@MockBean` was deprecated in 3.4 and **removed in Boot 4**; Boot ≤3.3 must keep `@MockBean`.
- Jackson 2 is `com.fasterxml.jackson.databind`; Jackson 3 is `tools.jackson.*` (annotations stay `com.fasterxml.jackson.annotation`). Inspect the wired mapper; do not mechanically rename imports.

## What to test

| Test | Don't test |
|---|---|
| Business rules (merge order, paging, cursor continuation, dedup) | Getters, records, Lombok, `equals`/`toString` |
| Edge cases the unit handles (connection refused, timeout, bad input, empty response): assert the exception or fallback | Field-by-field mappers with no logic |
| Degraded/partial results: assert the flag or status that tells the caller what is missing | Private methods (reach via public API) |
| Boundaries (inclusive from/to, max size, min config value, empty, exact poll tick) | Internal call order / which helper ran |
| Contracts at edges (HTTP path/params, GraphQL shape, permissions, unauthenticated) | Framework behavior (Spring, Jackson, Reactor) |
| Error sanitization at the API edge (internals not leaked) | Same rule again at a higher level |

One rule = one test, at one level. A mocked collaborator's behavior is tested in its own test class, never through its caller.

## What is real, what is mocked

Pyramid: most tests are unit tests, fewer slice tests, one IT per feature (a feature = a package under `feature/`).

| Test type | Real | Mocked | Tool |
|---|---|---|---|
| Service / domain unit | the class under test only (+ a `MutableClock` if it takes a `Clock`) | **every** other constructor argument: services, clients, repositories, mappers, `ObjectMapper`, configs, managers | JUnit + `@ExtendWith(MockitoExtension.class)` |
| Outbound HTTP client | the client, its mapper (`Mappers.getMapper`), a `RestClient` bound to `MockRestServiceServer` | every other constructor argument (normally the client registry) | `MockRestServiceServer` |
| In-memory repository | the repository (no collaborators) | nothing | JUnit |
| GraphQL / REST controller slice | controller, resolvers, `@Import`ed exception resolvers/advice and security config | the service (`@MockitoBean`) | `@GraphQlTest` / `@WebMvcTest` |
| `@ConfigurationProperties`, profiles | the config classes | nothing | `ApplicationContextRunner` + `AutoConfigurations.of(...)` |
| `@Validated` class | the class behind a validation proxy | its collaborators (`@MockitoBean`) | `@SpringJUnitConfig({X.class, ValidationAutoConfiguration.class})` |
| HTTP client factory | the factory and HTTP stack | nothing | the factory's own integration test (infrastructure, not a feature IT) |
| JDBC/JPA repository (only when used) | repository + embedded/disposable instance of the real engine | nothing | installed `@JdbcTest`/`@DataJpaTest` |
| Feature IT | the whole application context | outbound clients (`@MockitoBean`) | `@SpringBootTest(RANDOM_PORT)` `*IT` |

Anything not in the Real column is a mock. "It's in-memory", "it's simple", "real catches more bugs" do not make a collaborator real. No `spy`, ever: a spy is a real collaborator.

Examples omit imports; `VERIFY_TIMEOUT` and data constants are static imports from the feature's `XxxTestData`.

## Service unit test

```java
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock OrderRepository orderRepository;
    @Mock InventoryClient inventoryClient;
    @Mock OrderMapper orderMapper;

    private OrderService service;

    @BeforeEach
    void buildService() {
        service = new OrderService(orderRepository, inventoryClient, orderMapper);
    }

    @Test
    void placeOrder_whenItemIsOutOfStock_thenRejectsWithoutSaving() {
        when(inventoryClient.availableQuantity(ITEM_ID)).thenReturn(0);

        assertThatThrownBy(() -> service.placeOrder(ORDER_REQUEST))
                .isInstanceOf(OutOfStockException.class)
                .hasMessage("Item item-1 is out of stock");
        verify(orderRepository, never()).save(any());
    }
}
```

- Several test classes for one service may share an abstract parent named `AbstractXxxTest`. It holds only `@Mock` fields, the `@BeforeEach` that builds the SUT, data factories and stub helpers. Never `new`, `Mappers.getMapper` or `spy` on a collaborator there.

## Outbound HTTP client test

Every `RestClient`-based client test extends one shared `AbstractRestClientTest` in the test tree's infrastructure package. If it does not exist, create it like this (adapt `ClientRegistry` to the project's per-target client registry):

```java
@ExtendWith(MockitoExtension.class)
public abstract class AbstractRestClientTest {

    protected static final String BASE_URL = "https://device.local/api/v1";

    @Mock
    protected ClientRegistry restClients;

    /** Binds a MockRestServiceServer to the RestClient that restClients.require(targetId) returns. */
    protected MockRestServiceServer boundServer(String targetId) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        when(restClients.require(targetId)).thenReturn(builder.build());
        return server;
    }
}
```

```java
class DeviceStatusClientTest extends AbstractRestClientTest {

    private static final String DEVICE_ID = "7";
    private static final String STATUS_URL = BASE_URL + "/devices/7/status";

    private DeviceStatusClient client;

    @BeforeEach
    void buildClient() {
        client = new DeviceStatusClient(restClients, Mappers.getMapper(DeviceStatusMapper.class));
    }

    @Test
    void readStatus_whenDeviceAnswers_thenMapsTheStatus() {
        MockRestServiceServer server = boundServer(DEVICE_ID);
        server.expect(requestTo(STATUS_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"state":"ONLINE","temperature":41}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.readStatus(DEVICE_ID)).isEqualTo(new DeviceStatus(EDeviceState.ONLINE, 41));
        server.verify();
    }

    @Test
    void readStatus_whenRequestTimesOut_thenThrowsWithTheTimeoutCause() {
        SocketTimeoutException timeout = new SocketTimeoutException("read timed out");
        MockRestServiceServer server = boundServer(DEVICE_ID);
        server.expect(requestTo(STATUS_URL)).andRespond(withException(timeout));

        assertThatThrownBy(() -> client.readStatus(DEVICE_ID))
                .isInstanceOf(DeviceRequestException.class)
                .cause().isSameAs(timeout);
        server.verify();
    }
}
```

- Mocks come from the parent; the client is built in `@BeforeEach` with a real mapper. Every other constructor argument is a `@Mock` in the test class. No `mock(...)` fields, no `boundServer` copy, no `@AfterEach`.
- Request check: `server.expect(requestTo(URL)).andExpect(method(...))`, finish with `server.verify()`. Never capture the request by hand.
- Every client covers: target answers, transport failure (`IOException`), **timeout** (`SocketTimeoutException`) — once per distinct failure-handling path. Use `andRespond(withException(...))` so Spring does the real `ResourceAccessException` wrapping and the client's unwrap path runs. Assert type + `cause().isSameAs(failure)`; `hasRootCause` still passes when the unwrap is deleted.
- Forbidden: `com.sun.net.httpserver.HttpServer`, sockets, ports, throwing interceptors, client fixtures, a real client/HTTP factory.

## Repository test

Each in-memory repository's own test class covers every public method, in this order:

1. **Happy path of each public method:** save → `find` returns it; clear/delete → `find` is empty afterwards (assert the state, not only a signal or return value).
2. **Failure:** each rejection the repository implements (validation, ownership checks, illegal state). If it is `@Validated`, see [Validation](#validation).
3. **Edges** the code actually has — read it, don't assume: other keys untouched, same value saved again (dedup or overwrite), key never loaded → empty, clear of an unknown key → no error.
4. **Concurrency:** one test that concurrent saves keep the repository consistent. Observable repositories use the fixed [recipe](#observable-repository-concurrency).

Direct construction does not run validation proxies. JDBC/JPA repositories: the installed slice against the real engine only when dialect, migrations or constraints matter.

## Validation

Any `@Validated` class (repository, service, client) gets tests that each constrained parameter rejects invalid input with `ConstraintViolationException`. Validation runs only through a Spring proxy, so use a validating bean for these tests; behavior tests keep the plain instance:

```java
// Spring is used only to apply method validation; behavior tests use a plain instance.
@SpringJUnitConfig({DeviceRepository.class, ValidationAutoConfiguration.class})
class DeviceRepositoryTest {

    @Autowired
    private DeviceRepository validatingRepository;

    private final DeviceRepository repository = new DeviceRepository();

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

A class with constructor collaborators registers them as `@MockitoBean` in the same config. `@ConfigurationProperties` tests use `ApplicationContextRunner`: defaults, overrides, and startup failure for invalid values.

## GraphQL and REST slices with security

`@GraphQlTest({Controller.class, Resolver.class})` runs GraphQL **execution**, not HTTP: inject `GraphQlTester`, not `HttpGraphQlTester`; it does not prove filters, WebSocket handshake or transport interceptors. `@Import` the scalar config, exception resolvers and a nested `@TestConfiguration @EnableMethodSecurity` so `@PreAuthorize` runs.

```java
@GraphQlTest(OrderController.class)
@Import({GraphQlConfig.class, DomainExceptionGraphQlResolver.class, OrderControllerTest.MethodSecurityConfig.class})
class OrderControllerTest {

    private static final String ORDER_QUERY = "query { order(id: \"order-1\") { status } }";

    @Autowired GraphQlTester graphQlTester;
    @MockitoBean OrderService orderService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void order_whenServiceFails_thenDoesNotLeakInternals() {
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

- Per operation cover: allowed permission, wrong permission, unauthenticated (with `verifyNoInteractions(service)`), invalid input → `BAD_REQUEST`, internal failure → sanitized error. Assert `ErrorType`/`extensions`, not message substrings. Extract `expectRequestError(document, ErrorType)` once.
- Use the real schema, scalars and enums. Test missing vs explicit-null input, list vs element nullability, and Java/schema enum parity. Security tests include aliases and fragments: one public field cannot whitelist a protected selection.
- REST: `@WebMvcTest(Controller.class)` + `MockMvc`, importing the real advice and security chain. Cover malformed body, missing fields, unknown enums, not-found, conflict, denial — and no side effect on rejected requests. Never disable filters to make a test pass.

## Feature IT

Every feature has **exactly one** `*IT` class: real login, then the happy-path use case over HTTP.

```java
/**
 * Orders query through the whole application: login, security, controller, service, repository, mapper.
 * Mocked: InventoryClient (the external system).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.auth.users-file-path=src/test/resources/security/users.json",
        "app.auth.dev-bypass-enabled=false"
})
class OrderGraphQlIT {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final String LOGIN = """
            mutation { login(username: "%s", password: "%s") { token } }
            """.formatted(TEST_USER, TEST_PASSWORD);
    private static final String ORDERS = "query { orders { id status } }";
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void jwtSecret(DynamicPropertyRegistry registry) {
        TestJwtSecrets.register(registry);
    }

    @LocalServerPort
    private int port;

    @MockitoBean
    private InventoryClient inventoryClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void orders_whenOperatorReads_thenReturnsStoredOrders() throws Exception {
        when(inventoryClient.availableQuantity(ITEM_ID)).thenReturn(5);
        String token = post(LOGIN, null).at("/data/login/token").asText();

        JsonNode response = post(ORDERS, token);

        assertThat(response.path("errors").isMissingNode()).isTrue();
        assertThat(response.at("/data/orders")).isEqualTo(objectMapper.readTree("[]"));
    }

    private JsonNode post(String document, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/graphql"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of("query", document))));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return objectMapper.readTree(HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString()).body());
    }
}
```

- `@MockitoBean` the feature's outbound clients. Its services, repositories and mappers stay real. One extra mock is allowed only for a bean of **another** feature whose state needs real hardware; name it and the reason in the class Javadoc.
- Beyond the happy path: if the feature pages or streams, one test that the next page/chunk arrives through the real wiring. Failure cases belong to unit and slice tests; real-filter auth failures are tested once in a security IT.
- Test-only credentials: fixture files under `src/test/resources`, a random per-run JWT secret via `@DynamicPropertySource` from a shared `testsupport` helper, dev/security bypass disabled. Never production credentials.
- Every wait (`HTTP` timeout, `.block`, `await`) uses the IT's `TIMEOUT` (≤5s, context startup excluded). Short config values (e.g. `poll-interval-ms=100`).
- Never re-test a unit/slice rule here (merge order, dedup, mapper edges, config binding, validation).

## Time and bounded waits

- **Never test real waiting.** Inject `Clock` and drive it with one shared `MutableClock` (`testsupport`, `set(Instant)`) or a fixed clock. Delays/intervals come from the mocked config: stub with a named constant, or 0–1 ms for a blocking retry.
- Every wait is bounded: `future.get(VERIFY_TIMEOUT)`, `latch.await(...)`, Mockito `timeout(ms)`, `waitFor(timeout)`.
- `VERIFY_TIMEOUT = Duration.ofSeconds(2)`, declared once in the feature's `XxxTestData`. It is a hang guard: never raise it for slow code or CI; shrink the data.
- Forbidden: `Thread.sleep`, unbounded waits, polling loops, real multi-second delays.
- Release test-controlled gates and close executors in `finally`/`@AfterEach` so a failed assertion does not strand workers.

## Deadlines, ACKs, retries, and cancellation

Test the phases separately with controlled futures/callbacks: admission/conflict registration → submission → transport ACK → observed confirmation → worker exit.

- One overall deadline covers all phases; retry/confirmation must not reset it. ACK success is not observed confirmation; a cached value must not confirm.
- Hold an uncooperative worker with a test gate, expire its deadline, and verify a conflicting operation stays rejected until the worker actually exits. Late responses must not complete a newer operation.
- Retry: classification, attempt limit, deadline exhaustion, no retry of validation/permission/domain rejection; "known not delivered" separately from an ambiguous timeout.
- Concurrent conflict tests must actually race; sequential "submit twice" does not prove atomic registration.

## Mockito

- Mocks are `@Mock` fields under `@ExtendWith(MockitoExtension.class)`, SUT built by hand in `@BeforeEach`. No `mock(X.class)` fields, no `@InjectMocks`, no `spy`, no `lenient()` — controllers included.
- Data (records/DTOs/pages) is never mocked: build it with constructors or `XxxTestData` factories. `Clock` is a `MutableClock`/fixed clock, not a mock.
- Stub with **exact args**; `any()` only when the arg is irrelevant, or is a lambda/`Supplier` the SUT builds: then run it in `thenAnswer(invocation -> invocation.<Supplier<T>>getArgument(i).get())` so the test still proves what it does.
- `verify`: positive when the call *is* the outcome (outbound command, side effect, `times(2)` loop guard); `never()` / `verifyNoInteractions` for laziness and short-circuit. Don't verify calls already proven by stubbed return values. No `verifyNoMoreInteractions`.
- Consecutive results: `thenReturn(a, b, c)` (last repeats). `clearInvocations(mock)` between phases. `ArgumentCaptor` only when an internally built arg is the contract.
- Spring: `@MockitoBean`, never `@MockBean` (Boot ≥3.4).

## Test data and helpers

- Values shared by several test classes of a feature (IDs, base instants, poll intervals, `VERIFY_TIMEOUT`, factories) live in `XxxTestData`: `final`, private ctor. Values used by one class are `private static final` there.
- `XxxStubs` wraps the mocks with scenario-named methods (`inventoryEmpty`, `inventoryFails`). Test owns mocks; stubs own wiring.
- One-line Javadoc on helpers/test doubles with non-obvious behavior ("last page repeats"); not on test methods. An IT's class Javadoc says what is real, what is mocked, and why.
- Repeated cross-cutting setup → helper: log capture (`ListAppender` attach/detach in try/finally), GraphQL error expectations.
- JSON fixtures as text blocks. No test-only builders, object mothers or random data (production constructors and Lombok builders are fine).
- Same input class, many values → `@ParameterizedTest(name = "...")` with `@ValueSource`/`@CsvSource`/`@EnumSource`.

## Style

- Name: `unit_whenScenario_thenExpected`, e.g. `cancelOrder_whenAlreadyShipped_thenRejectsIt`. One unit + one behavior per name.
- Package-private class, no `@DisplayName`, no `// given` comments: blank lines separate arrange/act/assert. Tests mirror production packages.
- AssertJ only (`assertThat`, `assertThatThrownBy`, `containsExactly`, `singleElement().satisfies`). No JUnit `assertEquals`/`assertThrows`.
- Errors: assert type + message, or type + `cause().isSameAs(...)` for a wrapped cause.
- Numbers with meaning are named constants. No `System.out`, no `@Disabled`. 30+ tests in one class → split by unit under test.

## Rationalizations

| Excuse | Rule |
|---|---|
| "The repository is in-memory, real is simpler" | Collaborator → `@Mock`. Its behavior is tested in its own class. |
| "A spy lets me use the real object and verify one call" | No spy. Mock it and verify the call. |
| "Real mappers catch more bugs" | In a service test the mapper is a mock. Only client tests keep it real. |
| "The context is loaded anyway, cover more cases in the IT" | Happy path. Rules stay in unit tests. |
| "The fixture exercises the real factory, more realistic" | Factory wiring has its own integration test. |
| "A throwing interceptor is simpler" | `withException(...)`: Spring does the real wrapping. |
| "`mock(...)` lets the client be a field initializer" | `@Mock` from `AbstractRestClientTest`, client built in `@BeforeEach`. |
| "Timeout is just another `IOException`" | Separate timeout test with `SocketTimeoutException`. |
| "Delete returned true, so the clear worked" | Also assert `find` is empty afterwards. |
| "CI is slow, use a 10s timeout" | 2s hang guard. Shrink the data or raise it in the PR. |

## Red flags: fix before done

- `new`, `Mappers.getMapper` or `spy` on a collaborator in a service test, fixture or parent class
- A mock for anything in the Real column, or a real object outside it
- `HttpServer`, sockets, ports, interceptors, client fixtures or `@AfterEach` in a client test
- `RestClient`-based client test not extending `AbstractRestClientTest`, its own `boundServer`, a `mock(...)` field, or no timeout test; `hasRootCause` in a transport-failure test
- A Mockito test class with no `@ExtendWith(MockitoExtension.class)` (on itself or its parent); an abstract parent not named `AbstractXxxTest`
- Repository clear/delete test without asserting `find` is empty; a repository without a happy-path test per public method; a `@Validated` class without validation tests
- `Thread.sleep`; unbounded `get()`/`await()`; timeout > 2s outside an IT, > 5s in an IT
- `any()` on every arg; `verifyNoMoreInteractions`; verify duplicating a stub
- Test of a mapper/record/getter with no logic
- No `*IT` for a feature, more than one, or an IT testing a rule or failure; an IT mock other than outbound clients and one Javadoc-named bean of another feature
- Same rule asserted in a unit test **and** an IT

## Verification commands and honest reporting

Run the repository wrapper from its root with the required JDK.

```powershell
.\mvnw.cmd -version
.\mvnw.cmd "-Dtest=OrderServiceTest,DeviceRepositoryTest" test
.\mvnw.cmd verify
```

Use `./mvnw` on POSIX; Gradle: `.\gradlew.bat test --tests "..."` / `check`. `test` runs Surefire only; `verify` adds Failsafe `*IT` and the JaCoCo gate.

- Record executed counts, failures, errors and skips from Surefire/Failsafe reports. `test-compile` proves compilation only; `-DskipTests` is not a passing run. Nested classes run only with `@Nested`.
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

Applies when the code under test returns `Mono`/`Flux`, owns `Sinks`, or serves subscriptions. Everything above still holds; `Mono`/`Flux` results are asserted with `StepVerifier`, never `block()` in unit tests.

### What to add to the test list

- Laziness: building the publisher without subscribing makes no source call (`verifyNoInteractions`).
- Cancellation: cancelling the subscriber cancels the source and runs cleanup.
- Observable repository: `observations(...)` emits saves; clear/delete completes the stream **and** `find` is empty afterwards.

### Reactive services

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

- Stub reactive collaborators with `Flux.just(...)` / `Mono.just(...)` / `Mono.error(...)`.
- Use a test-controlled `Sinks.Many` or `TestPublisher` only when the test must emit **after** asserting an earlier item: `.then(() -> sink.tryEmitNext(x).orThrow())`.
- Repeated calls (retry after failure, cache after first read): one `StepVerifier` over the calls in sequence, never one per call:

```java
@Test
void findProduct_whenTheEarlierReadFailed_thenNextCallReadsAgain() {
    when(repository.findProduct(DEVICE_ID)).thenReturn(Optional.empty());
    when(productClient.readProduct(DEVICE_ID))
            .thenReturn(Mono.error(new IllegalStateException("unavailable")), Mono.just(PRODUCT));
    Flux<Signal<Product>> calls = Flux.concat(
            Mono.defer(() -> service.findProduct(DEVICE_ID)).materialize(),
            Mono.defer(() -> service.findProduct(DEVICE_ID)).materialize());

    StepVerifier.create(calls)
            .assertNext(signal -> assertThat(signal.getThrowable()).isInstanceOf(IllegalStateException.class))
            .assertNext(signal -> assertThat(signal.get()).isEqualTo(PRODUCT))
            .expectComplete()
            .verify(VERIFY_TIMEOUT);
}
```

`Mono.defer` runs each call at its turn; `materialize()` turns the error into a signal so the next call still runs. A `Mono` materializes to exactly one signal, so expect one `assertNext` per call.

- Reactive errors: `expectErrorSatisfies(e -> assertThat(e).isInstanceOfSatisfying(...))`.

### StepVerifier terminals and virtual time

- The only `StepVerifier` terminal is `.verify(VERIFY_TIMEOUT)` (`.verify(TIMEOUT)` in an IT). No `verifyComplete()`, `verifyError*()`, `verifyThenAssertThat()` or bare `verify()`. (`server.verify()` and Mockito `verify(mock)` do not wait; they are fine.)
- A completing stream ends `.expectComplete().verify(VERIFY_TIMEOUT)`. If the test owns the source, complete it and expect completion: `.then(publisher::complete).expectComplete()` / `.then(() -> sink.tryEmitComplete().orThrow())` — that proves no extra item and that completion reaches the caller.
- `.thenCancel().verify(VERIFY_TIMEOUT)` only when the source cannot be completed (interval/polling, `Flux.never()`) or the test is about cancellation. Subscribe before triggering: `.verifyLater()`, trigger, then `.verify(VERIFY_TIMEOUT)`.
- Other waits bounded too: `.block(VERIFY_TIMEOUT)`, `.blockFirst(VERIFY_TIMEOUT)`.
- Polling, delays, retry backoff, timeouts → `StepVerifier.withVirtualTime(() -> ...)` (build the publisher *inside* the supplier) + `thenAwait` / `expectNoEvent`. Exact tick: `expectNoEvent(POLL.minusMillis(1))` then `thenAwait(Duration.ofMillis(1))`. Advance a `MutableClock` with `.then(() -> clock.set(...))`.

```java
StepVerifier.withVirtualTime(() -> service.pollEvents(DEVICE_ID, filter))
        .expectNextMatches(chunk -> idsOf(chunk).equals(List.of("a1")))
        .expectNoEvent(POLL.minusMillis(1))
        .thenAwait(Duration.ofMillis(1))
        .expectNextMatches(chunk -> idsOf(chunk).equals(List.of("a2")))
        .thenCancel()
        .verify(VERIFY_TIMEOUT);
```

### Observable repository concurrency

One test per observable repository, in exactly this shape:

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

- It must fail on any stream error: a failed save errors `concurrentSaves`, and `takeUntilOther` passes it into `observed`. Never add `onErrorResume`, `onErrorContinue`, `doOnError(log)` or try/catch.
- No `ExecutorService`, `Thread`, `CountDownLatch`, `CompletableFuture` or shared lists. No `expectNextCount`: a sink may drop items when the subscriber has no demand, which is not a bug.
- If saves compare with the previous value and then emit, also test that the last observed value equals the stored one after racing saves (two different values on parallel threads, many rounds). Store and emit must share one lock.
- Prove it can fail: locally remove the repository's `synchronized (sink)` block (keep its statements) and run 5 times; it must fail every run with `FAIL_NON_SERIALIZED`. Then restore the code. If it exceeds `VERIFY_TIMEOUT`, raise it in the PR; do not change the shape or the timeout.

### WebClient / SSE clients

`@Mock` the SSE/WebClient registry; it returns `WebClient.builder().exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK).header(CONTENT_TYPE, TEXT_EVENT_STREAM_VALUE).body("event: ...\ndata: ...\n\n").build()))`. Check URL and method on `request` inside that function. Same bans as REST clients: no server, port, fixture or real factory. An `exchangeFunction` returning `Mono.error(ioException)` reaches the client unwrapped, so transport/timeout tests assert the client passes the same exception on (`isSameAs`).

### Subscriptions

- Slice: the service returns a `TestPublisher`-backed `Flux`; assert items with `graphQlTester.document(...).executeSubscription().toFlux("orderStatus", OrderStatus.class)` + `StepVerifier`, then `publisher.assertCancelled()` after cancel. Extract `expectStreamError(...)` once.
- IT: subscribe over WebSocket with the token in `connection_init`; close the client in `@AfterEach`; every wait uses `TIMEOUT`.

### Reactive rationalizations and red flags

| Excuse | Rule |
|---|---|
| "A sink is more flexible than `Flux.just`" | `Flux.just` unless you emit after asserting an earlier item. |
| "Two StepVerifiers read clearer for retry" | One `Flux.concat(Mono.defer(...).materialize(), ...)`. |
| "The source is hot, so `thenCancel()`" | The test owns the source: complete it, then `expectComplete()`. |
| "Stream completed, so the clear worked" | Also assert `find` is empty after the clear. |
| "Concurrency is slow on CI, use 10s / 4×50" | 2s and 8×200. If it doesn't fit, raise it in the PR. |
| "ExecutorService + latch gives more contention" | Use the recipe as written. |
| "Concurrent stream errors are flaky, just log them" | An error is the bug. The test fails. |

- `verifyComplete()`, bare StepVerifier `verify()`, unbounded `block()`/`blockFirst()`
- One `StepVerifier` per call in a retry/repeated-call test
- `thenCancel()` on a `TestPublisher`/`Sinks.Many` the test controls
- Real waiting instead of `withVirtualTime`
- Concurrency test with threads/executors/latches, `onErrorResume`/`doOnError`, or a timeout above `VERIFY_TIMEOUT`
