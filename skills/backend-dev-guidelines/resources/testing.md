# Backend Testing

Test **behavior through public entry points**, at the cheapest level that proves it. Every test is bounded in time and always passes on correct code. **Over-testing is a defect:** a test that cannot fail for a real bug is cost with no value.

These rules encode reviewer decisions. Follow them as written; if one seems wrong for a case, raise it in the PR instead of deviating in code. A repository-local testing skill overrides this file. Reactor code: also read [reactive.md](reactive.md#testing).

Examples omit imports; `VERIFY_TIMEOUT` and data constants are static imports from the feature's `XxxTestData`.

## Inspect the test baseline

Read the parent/BOM, Java release, wrapper, test starters, Surefire/Failsafe/JaCoCo setup, annotation processors (configured for test sources too), and existing fixtures (`XxxTestData`, `XxxStubs`, `AbstractXxxTest`, `testsupport`).

- Surefire runs `*Test`; Failsafe runs `*IT` in `verify`. On JDK 21+ give both the same `argLine`: `@{argLine} -javaagent:${org.mockito:mockito-core:jar}` (exposed by `maven-dependency-plugin:properties`) so Mockito does not self-attach and JaCoCo's agent is kept.
- A JaCoCo `check` bound to `verify` is the coverage gate; read its rule, do not invent a threshold.

## Boot 3 and Boot 4

Boot 4 moved slice annotations into feature modules. `SpringBootTest`, `ApplicationContextRunner` and `TestConfiguration` stay in `org.springframework.boot.test.context[.runner]`.

| Annotation | Boot 3 | Boot 4 |
|---|---|---|
| `WebMvcTest` | `org.springframework.boot.test.autoconfigure.web.servlet` | `org.springframework.boot.webmvc.test.autoconfigure` |
| `AutoConfigureMockMvc` | `org.springframework.boot.test.autoconfigure.web.servlet` | `org.springframework.boot.webmvc.test.autoconfigure` |
| `WebFluxTest` | `org.springframework.boot.test.autoconfigure.web.reactive` | `org.springframework.boot.webflux.test.autoconfigure` |
| `GraphQlTest` | `org.springframework.boot.test.autoconfigure.graphql` | `org.springframework.boot.graphql.test.autoconfigure` |
| `AutoConfigureHttpGraphQlTester` | `org.springframework.boot.test.autoconfigure.graphql.tester` | `org.springframework.boot.graphql.test.autoconfigure.tester` |
| `RestClientTest` | `org.springframework.boot.test.autoconfigure.web.client` | `org.springframework.boot.restclient.test.autoconfigure` |
| `JdbcTest` | `org.springframework.boot.test.autoconfigure.jdbc` | `org.springframework.boot.jdbc.test.autoconfigure` |
| `DataJpaTest` | `org.springframework.boot.test.autoconfigure.orm.jpa` | `org.springframework.boot.data.jpa.test.autoconfigure` |
| `ValidationAutoConfiguration` | `org.springframework.boot.autoconfigure.validation` | `org.springframework.boot.validation.autoconfigure` |

| Need | Boot 3 | Boot 4 |
|---|---|---|
| MVC slice | `spring-boot-starter-test` + MVC runtime | `spring-boot-starter-webmvc-test` |
| WebFlux slice | test starter + WebFlux runtime | `spring-boot-starter-webflux-test` |
| GraphQL slice/tester | test starter + `org.springframework.graphql:spring-graphql-test` | `spring-boot-starter-graphql-test` |
| Security helpers | `org.springframework.security:spring-security-test` | `spring-boot-starter-security-test` |
| Validation | test starter + validation provider | `spring-boot-starter-validation-test` |
| `RestClient` slice | test starter + client runtime | `spring-boot-starter-restclient-test` |
| JDBC / JPA (only when used) | test starter + runtime | `spring-boot-starter-jdbc-test` / `-data-jpa-test` |
| Reactor | `io.projectreactor:reactor-test` | same |

- `@MockitoBean` (`org.springframework.test.context.bean.override.mockito`) on Boot 3.4+ and 4. `@MockBean` is deprecated in 3.4 and **removed in Boot 4**; Boot ≤3.3 keeps `@MockBean`.
- Jackson 2 is `com.fasterxml.jackson.databind`; Jackson 3 (Boot 4 default) is `tools.jackson.*`; annotations stay `com.fasterxml.jackson.annotation`. Inspect the wired mapper; do not mechanically rename imports.

## What to test

| Test | Don't test |
|---|---|
| Business rules (merge order, paging, cursor continuation, dedup) | Getters, records, Lombok, `equals`/`toString` |
| Edge cases the unit handles (connection refused, timeout, bad input, empty response) | Field-by-field mappers with no logic |
| Degraded/partial results: the flag that tells the caller what is missing | Private methods (reach via public API) |
| Boundaries (inclusive from/to, max size, min config value, empty, exact poll tick) | Internal call order / which helper ran |
| Contracts at edges (HTTP path/params, GraphQL shape, permissions, unauthenticated) | Framework behavior (Spring, Jackson, Reactor) |
| Error sanitization at the API edge | The same rule again at a higher level |

One rule = one test, at one level. A mocked collaborator's behavior is tested in its own class, never through its caller.

## What is real, what is mocked

Most tests are unit tests, fewer slice tests, one IT per feature (a package under `feature/`).

| Test type | Real | Mocked | Tool |
|---|---|---|---|
| Service / domain unit | the class under test (+ `MutableClock` if it takes a `Clock`) | **every** other constructor argument: services, clients, repositories, mappers, `ObjectMapper`, configs | JUnit + `MockitoExtension` |
| Outbound HTTP client | the client, its mapper (`Mappers.getMapper`), a `RestClient` bound to `MockRestServiceServer` | other constructor args (normally the client registry) | `MockRestServiceServer` |
| In-memory repository | the repository | nothing | JUnit |
| GraphQL / REST slice | controller, `@Import`ed resolvers/advice, security config | the service (`@MockitoBean`) | `@GraphQlTest` / `@WebMvcTest` |
| `@ConfigurationProperties` | the config classes | nothing | `ApplicationContextRunner` ([config.md](config.md#binding-tests)) |
| `@Validated` class | the class behind a validation proxy | collaborators (`@MockitoBean`) | `@SpringJUnitConfig({X.class, ValidationAutoConfiguration.class})` |
| HTTP client factory | factory and HTTP stack | nothing | its own infrastructure integration test |
| JDBC/JPA repository (only when used) | repository + disposable instance of the real engine | nothing | `@JdbcTest` / `@DataJpaTest` |
| Feature IT | whole context | outbound clients (`@MockitoBean`) | `@SpringBootTest(RANDOM_PORT)` `*IT` |

Anything not in the Real column is a mock. "It's in-memory", "it's simple", "real catches more bugs" do not make a collaborator real. No `spy`, ever.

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

Several test classes for one service may share an `AbstractXxxTest` parent holding only `@Mock` fields, the `@BeforeEach` that builds the SUT, data factories and stub helpers.

## Outbound HTTP client test

Every `RestClient` client test extends one shared `AbstractRestClientTest` in the test tree's infrastructure package. Create it if missing (adapt `ClientRegistry` to the project's per-target registry):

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

- Client built in `@BeforeEach` with a real mapper; other constructor arguments are `@Mock`. No `mock(...)` fields, no own `boundServer`, no `@AfterEach`.
- Check requests with `server.expect(requestTo(URL)).andExpect(method(...))`, finish with `server.verify()`.
- Every client covers: answer, transport failure (`IOException`), **timeout** (`SocketTimeoutException`), once per distinct handling path. `withException(...)` lets Spring do the real `ResourceAccessException` wrapping. Assert type + `cause().isSameAs(failure)`; `hasRootCause` still passes when the unwrap is deleted.
- Forbidden: `com.sun.net.httpserver.HttpServer`, sockets, ports, throwing interceptors, client fixtures, a real client factory.

## Repository test

Each in-memory repository's test covers, in order:

1. **Happy path of each public method:** save → `find` returns it; clear/delete → `find` is empty afterwards (assert state, not only a return value).
2. **Failure:** each rejection it implements. If `@Validated`, see [Validation](#validation).
3. **Edges the code actually has:** other keys untouched, same value saved again, unknown key → empty, clear of unknown key → no error.
4. **Concurrency:** one test that concurrent saves keep it consistent. Observable repositories use the [reactive recipe](reactive.md#observable-repository-concurrency-test).

## Validation

Every `@Validated` class gets tests that each constrained parameter rejects invalid input with `ConstraintViolationException`. Validation only runs through a Spring proxy; behavior tests keep a plain instance:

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

Constructor collaborators are registered as `@MockitoBean` in the same config. Custom `ConstraintValidator`s: plain `Validation.buildDefaultValidatorFactory()` validator (closed in `@AfterAll`): null, each missing part, boundaries, valid.

## GraphQL and REST slices with security

`@GraphQlTest` runs GraphQL **execution**, not HTTP: inject `GraphQlTester`, not `HttpGraphQlTester`; it does not prove filters, WebSocket handshake or transport interceptors. `@Import` the scalar config, exception resolvers and a nested `@TestConfiguration @EnableMethodSecurity`. Authenticate by setting `SecurityContextHolder` per test and clear it in `@AfterEach` (no `@WithMockUser`).

```java
@GraphQlTest(OrderController.class)
@Import({GraphQlConfig.class, DomainExceptionGraphQlResolver.class, OrderControllerGraphQlTest.MethodSecurityConfig.class})
class OrderControllerGraphQlTest {

    private static final String ORDER_QUERY = "query { order(id: \"order-1\") { status } }";

    @Autowired GraphQlTester graphQlTester;
    @MockitoBean OrderService orderService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void order_whenServiceFails_thenDoesNotLeakInternals() {
        authenticate("ORDER_VIEW");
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

- Per operation: allowed permission, wrong permission, unauthenticated (with `verifyNoInteractions(service)`), invalid input → `BAD_REQUEST`, internal failure → sanitized error. Assert `ErrorType`/`extensions.code`, not message substrings. Extract `expectRequestError(document, ErrorType)` once.
- Use the real schema, scalars and enums. Test missing vs explicit-null input and Java/schema enum parity. Security tests include aliases and fragments.
- A `FORBIDDEN` assertion needs the project's access-denied resolver imported.
- REST: `@WebMvcTest(Controller.class)` + `MockMvc` with the real advice and security chain. Cover malformed body, missing fields, unknown enums, not-found, conflict, denial, and no side effect on rejection. Never disable filters to pass.

## Feature IT

Every feature has **exactly one** `*IT`: real login, then the happy-path use case over HTTP.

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

- `@MockitoBean` only the feature's outbound clients. One extra mock is allowed for a bean of **another** feature whose state needs real hardware; name it and why in the class Javadoc.
- Beyond the happy path: if the feature pages or streams, one test that the next page/chunk arrives. Failures belong to unit and slice tests; real-filter auth failures are tested once in a security IT.
- Test-only credentials under `src/test/resources`, random per-run JWT secret via `@DynamicPropertySource` from `testsupport`, dev bypass disabled.
- Every wait uses the IT's `TIMEOUT` (≤5s, context startup excluded). Short config values (`poll-interval-ms=100`).

## Time and bounded waits

- **Never test real waiting.** Inject `Clock`; drive it with the shared `MutableClock` (`testsupport`, `set(Instant)`) or a fixed clock. Delays come from mocked config: a named constant, or 0–1 ms for a blocking retry.
- Every wait is bounded: `future.get(VERIFY_TIMEOUT)`, `latch.await(...)`, Mockito `timeout(ms)`.
- `VERIFY_TIMEOUT = Duration.ofSeconds(2)`, declared once in the feature's `XxxTestData`. It is a hang guard: never raise it for slow code or CI; shrink the data.
- Forbidden: `Thread.sleep`, unbounded waits, polling loops.
- Release test-controlled gates and close executors in `finally`/`@AfterEach`.

## Deadlines, ACKs, retries, and cancellation

Test phases separately with controlled futures/callbacks: admission → submission → ACK → observed confirmation → worker exit. See [async-operations.md](async-operations.md).

- One deadline covers all phases; retry/confirmation must not reset it. ACK is not confirmation; a cached value must not confirm.
- Hold an uncooperative worker with a gate, expire its deadline, and verify a conflicting operation stays rejected until the worker exits. Late responses must not complete a newer operation.
- Retry: classification, attempt limit, deadline exhaustion, no retry of validation/permission/domain rejection; "known not delivered" separate from an ambiguous timeout.
- Concurrent conflict tests must actually race; sequential "submit twice" proves nothing about atomic registration.
- A mocked coordinator proves feature wiring only; test the real coordinator with this matrix.

## Mockito

- `@Mock` fields under `@ExtendWith(MockitoExtension.class)`, SUT built in `@BeforeEach`. No `mock(X.class)` fields, `@InjectMocks`, `spy` or `lenient()`, controllers included.
- Never mock data (records/DTOs/pages): use constructors or `XxxTestData` factories. `Clock` is a `MutableClock`/fixed clock.
- Stub with **exact args**; `any()` only when the arg is irrelevant or is a lambda/`Supplier` the SUT builds; then run it in `thenAnswer(invocation -> invocation.<Supplier<T>>getArgument(i).get())`.
- `verify` when the call *is* the outcome (outbound command, side effect, `times(2)` loop guard); `never()`/`verifyNoInteractions` for laziness and short-circuit. Don't verify calls already proven by stubbed returns. No `verifyNoMoreInteractions`.
- Consecutive results: `thenReturn(a, b, c)`. `clearInvocations(mock)` between phases. `ArgumentCaptor` only when an internally built argument is the contract.

## Test data and helpers

- Values shared by several test classes of a feature live in `XxxTestData` (`final`, private ctor). One-class values are `private static final` there.
- `XxxStubs` wraps mocks with scenario-named methods (`inventoryEmpty`, `inventoryFails`).
- One-line Javadoc on helpers with non-obvious behavior; not on test methods. An IT's class Javadoc says what is real, mocked, and why.
- JSON fixtures as text blocks. No test-only builders, object mothers or random data.
- Same input class, many values → `@ParameterizedTest(name = "...")`.

## Style

- Name: `unit_whenScenario_thenExpected`, e.g. `cancelOrder_whenAlreadyShipped_thenRejectsIt`.
- Package-private class, no `@DisplayName`, no `// given` comments: blank lines separate arrange/act/assert. Tests mirror production packages.
- AssertJ only. No JUnit `assertEquals`/`assertThrows`.
- Errors: assert type + message, or type + `cause().isSameAs(...)`.
- Meaningful numbers are named constants. No `System.out`, no `@Disabled`. 30+ tests in a class → split.

## Rationalizations

| Excuse | Rule |
|---|---|
| "The repository is in-memory, real is simpler" | Collaborator → `@Mock`. |
| "A spy lets me use the real object and verify one call" | No spy. Mock it and verify the call. |
| "Real mappers catch more bugs" | In a service test the mapper is a mock. Only client tests keep it real. |
| "The context is loaded anyway, cover more cases in the IT" | Happy path. Rules stay in unit tests. |
| "A throwing interceptor is simpler" | `withException(...)`: Spring does the real wrapping. |
| "Timeout is just another `IOException`" | Separate timeout test with `SocketTimeoutException`. |
| "Delete returned true, so the clear worked" | Also assert `find` is empty. |
| "CI is slow, use a 10s timeout" | 2s hang guard. Shrink the data or raise it in the PR. |

## Red flags: fix before done

- `new`, `Mappers.getMapper` or `spy` on a collaborator in a service test, fixture or parent
- A mock for anything in the Real column, or a real object outside it
- Client test with `HttpServer`, sockets, ports, interceptors, `@AfterEach`, its own `boundServer`, a `mock(...)` field, no timeout test, or `hasRootCause`
- Repository clear/delete test not asserting `find` is empty; a `@Validated` class without validation tests
- `Thread.sleep`; unbounded `get()`/`await()`; timeout > 2s outside an IT, > 5s in an IT
- `any()` on every arg; `verifyNoMoreInteractions`; verify duplicating a stub
- No `*IT` for a feature, more than one, or an IT testing a rule/failure; the same rule in a unit test **and** an IT

## Run and report

```powershell
.\mvnw.cmd "-Dtest=OrderServiceTest,DeviceRepositoryTest" test   # Surefire only
.\mvnw.cmd verify                                                # + Failsafe *IT + JaCoCo gate
```

`./mvnw` on POSIX; Gradle: `.\gradlew.bat test --tests "..."` / `check`.

- Record executed counts, failures, errors and skips from the reports. `test-compile` proves compilation only; `-DskipTests` is not a pass.
- Never "fix" a failing test by disabling it or loosening a timeout.
- Missing JDK, network, ports, secrets or hardware are blockers: name the command and why.
