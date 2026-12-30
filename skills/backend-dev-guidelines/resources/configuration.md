# Configuration and Runtime Resources

Use this reference for property binding, dependency compatibility, and ownership of runtime resources. Examples require the indicated installed stack.

## Table of Contents

- [Inspect the compatibility and runtime baseline](#inspect-the-compatibility-and-runtime-baseline)
- [Validated configuration records](#validated-configuration-records)
- [Binding tests](#binding-tests)
- [Profiles, secrets, and safe diagnostics](#profiles-secrets-and-safe-diagnostics)
- [Dependency and processor configuration](#dependency-and-processor-configuration)
- [Executors, scheduling, and lifecycle](#executors-scheduling-and-lifecycle)
- [External clients and blocking boundaries](#external-clients-and-blocking-boundaries)
- [UDP transport boundaries](#udp-transport-boundaries)
- [Operational verification](#operational-verification)
- [Reactive](#reactive)

## Inspect the compatibility and runtime baseline

Before suggesting properties, imports, starters, or replacement beans:

- Check the parent/BOM, toolchain, active profiles, auto-configuration exclusions, and resource lifecycle owners.
- Distinguish MVC from WebFlux; Reactor on the classpath does not establish a reactive server. Trace client/repository implementations instead of inferring them from dependencies.
- Boot 4 defaults to Jackson 3 (`tools.jackson.core`/`tools.jackson.databind`; annotations stay `com.fasterxml.jackson.annotation`). Do not mechanically rename imports or replace a mapper without testing every serializer and protocol that uses it.

## Validated configuration records

- Bind constructor-bound records with `@ConfigurationProperties` + `@Validated`. Register exactly once: `@EnableConfigurationProperties(...)` on the application class or `@ConfigurationPropertiesScan`; never `@Component`.
- Use one root record per prefix (e.g. `app.configs`) whose components are section records. Each section record lives in its owning feature's `config` package; cross-cutting sections live in the shared `configs` package.
- Mark every nested section `@DefaultValue @Valid`: the empty default instantiates it when no keys bind, `@Valid` cascades validation. Missing `@Valid` silently skips the section's constraints.
- Put defaults in `@DefaultValue` on the component—one source per default. Do not also default in compact constructors, `@Value` placeholders, or code.
- Do not put `@JsonProperty` or `@Value` on configuration records; binding ignores Jackson and `@Value` there only misleads. Kebab-case keys bind to camelCase components via relaxed binding.
- Cross-field rules go in a named `@AssertTrue public boolean isX()` method on the record.
- Units: prefer `Duration`/`DataSize` with explicit units for new properties. If the project already uses a `*-ms` numeric convention, stay consistent and convert once (`Duration.ofMillis(...)`) where used. `@Positive` works on numbers, not `Duration`.
- Consumers inject the root record and keep only their slice: `this.config = appConfigs.operation();`. Do not re-read config per call or spread scalar properties across constructors.
- Required deployment values (secrets, URLs) have no default; missing values must fail startup, not select a mock or permissive mode.

```java
public record OperationConfig(
        @DefaultValue("3") @Positive int maxSubmissionAttempts,
        @DefaultValue("500ms") @NotNull Duration retryDelay,
        @DefaultValue("5s") @NotNull Duration shortTimeout,
        @DefaultValue("15s") @NotNull Duration longTimeout) {

    @AssertTrue(message = "long timeout must exceed the short timeout")
    public boolean isLongTimeoutLongerThanShortTimeout() {
        return longTimeout == null || shortTimeout == null || longTimeout.compareTo(shortTimeout) > 0;
    }
}

@ConfigurationProperties("app.configs")
@Validated
public record AppConfigs(
        @DefaultValue @Valid OperationConfig operation,
        @DefaultValue @Valid ClientConfig client) {
}
```

```yaml
app:
  configs:
    operation:
      max-submission-attempts: 3
      short-timeout: 5s
```

Records are shallowly immutable: copy mutable collection components and constrain elements with container-element annotations (`List<@NotBlank String>`).

## Binding tests

Use `ApplicationContextRunner`; it does not load `application.yml`, so supply properties explicitly. Boot 4 validation import: `org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration` (Boot 3: `org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration`).

```java
class AppConfigsTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withUserConfiguration(TestConfig.class);

    @Test
    void bindsDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AppConfigs.class).operation().shortTimeout())
                    .isEqualTo(Duration.ofSeconds(5));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void rejectsNonPositiveAttempts(String attempts) {
        runner.withPropertyValues("app.configs.operation.max-submission-attempts=" + attempts)
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @EnableConfigurationProperties(AppConfigs.class)
    static class TestConfig {
    }
}
```

Cover defaults, overrides, invalid values per constraint, cross-field rules, and malformed units. Assert the failure cause when several could satisfy `hasFailed()`. `new AppConfigs(...)` in a test proves nothing about binding.

## Profiles, secrets, and safe diagnostics

- Shared safe defaults in `application.yml`; environment differences in `application-{profile}.yml`; secrets outside source control.
- Activate profiles externally (`SPRING_PROFILES_ACTIVE`, `--spring.profiles.active`). Never commit `spring.profiles.active: dev` in the base file—a deployment that forgets to override runs dev settings (dev bypasses, debug UIs).
- Reference secrets as `${JWT_SECRET}` with no default so startup fails when absent. For local development, `spring.config.import: optional:file:.env[.properties]` is acceptable; keep `.env` git-ignored.
- Choose mock versus real implementations with explicit `@Profile`/conditions (`@Profile("!x-mock")` on the real bean); test which one starts. Avoid `@ConditionalOnMissingBean` mock fallbacks.
- Do not expose all actuator endpoints (`include: '*'`) or allow wildcard CORS origins outside a dev profile.
- Never log a config record's `toString()` or dump the environment. If the project prints a startup config summary, mark sensitive components (e.g. `@SensitiveConfig`) and test that nested and new sensitive fields are redacted; prefer an allowlist of operational values (timeouts, ports, enabled features).
- Profile-specific datasource beans apply only if persistence exists; prefer Boot auto-configuration over hand-built pools.

## Dependency and processor configuration

Let the Boot parent/BOM manage versions. Override only unmanaged artifacts or a documented security/compatibility exception, with a removal criterion; re-check overrides on every parent upgrade and verify the effective dependency tree.

Configure annotation processors explicitly (required on JDK 23+). Keep MapStruct, Lombok, and `lombok-mapstruct-binding` aligned with each other and the JDK, for main and test compilation:

```xml
<annotationProcessorPaths>
    <path><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId><version>${lombok.version}</version></path>
    <path><groupId>org.mapstruct</groupId><artifactId>mapstruct-processor</artifactId><version>${mapstruct.version}</version></path>
    <path><groupId>org.projectlombok</groupId><artifactId>lombok-mapstruct-binding</artifactId><version>${lombok-mapstruct-binding.version}</version></path>
</annotationProcessorPaths>
```

Add `spring-boot-configuration-processor` if the project generates metadata. Do not change the declared Java release to make a local machine compile.

## Executors, scheduling, and lifecycle

Keep executor, scheduler, and `Clock` beans in one infrastructure `@Configuration` (with `@EnableScheduling`/`@EnableAsync` when used). Every resource has **one owner**, a rejection policy, and a shutdown contract; borrowers never shut down shared resources.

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

- Inject `Clock` wherever wall-clock time matters; tests pass a fixed/mutable clock.
- Virtual threads remove thread cost, not downstream limits. Add a semaphore or bounded queue for finite capacity (device, pool, rate limit).
- `ExecutorService.close()` waits indefinitely for uncooperative tasks; `shutdownNow()` only requests interruption. For a bounded shutdown: stop admission, cancel, `shutdown`, `awaitTermination(bound)`, then `shutdownNow` and log survivors.
- Every executor wrapped in an adapter (e.g. `ConcurrentTaskScheduler`) must itself be a bean or be closed by an owner; the adapter does not shut it down.
- A `TaskScheduler` needs an error handler that logs failures with the task name; virtual-thread factories set an uncaught-exception handler and a descriptive thread name.
- A factory that creates schedulers per name caches them, refuses creation after `close()`, and disables delayed/periodic tasks after shutdown (`setExecuteExistingDelayedTasksAfterShutdownPolicy(false)`).
- Prefer programmatic scheduling from typed config (`taskScheduler.scheduleWithFixedDelay(this::poll, config.pollInterval())`) with a retained `ScheduledFuture` cancelled on stop. `@Scheduled(fixedDelayString = "${key:1000}")` duplicates the record's default; if used, keep both in sync or reference the bound bean.
- `fixedDelay` does not prevent overlap when the tick dispatches async work; add a single-flight rule where overlap is unsafe.
- `@Async` needs `@EnableAsync`, a named executor, and a call through the proxy; `void` methods need an uncaught-exception handler.
- `spring.threads.virtual.enabled=true` affects only Boot's auto-configured executors.
- Shut down gracefully with a bound: `server.shutdown: graceful` and `spring.lifecycle.timeout-per-shutdown-phase` (e.g. `10s`).

## External clients and blocking boundaries

Configure HTTP clients from typed config in infrastructure factories (`HttpClientFactory`, `RequestFactoryCreator`, `RestClientFactory`); features obtain clients from a manager, not by building their own.

```java
@Component
public class RequestFactoryCreator {
    private final ClientConfig config;

    public RequestFactoryCreator(AppConfigs appConfigs) {
        this.config = appConfigs.client();
    }

    public ClientHttpRequestFactory create(HttpClient httpClient) {
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(config.requestTimeout());
        return requestFactory;
    }
}
```

- Set connect timeout on the `HttpClient` (`HttpClient.newBuilder().connectTimeout(...)`) and read timeout on the request factory. Connect, read, pool-acquisition, and the operation's overall deadline are different limits.
- Prefer an injected `RestClient.Builder` to keep Boot customizers, observability, and message converters.
- Fail explicitly for unimplemented modes (e.g. `throw new UnsupportedOperationException("HTTPS not implemented")`); never disable TLS hostname/certificate verification as a shortcut.
- Translate transport exceptions in the client (unwrap `ResourceAccessException` to the real cause) so retry and error mapping see the actual failure.
- Retry only classified non-delivery failures within the operation's budget; see [core-patterns.md](core-patterns.md#deadlines-cancellation-and-retries).
- Clients created per remote resource are registered/removed by one manager and closed on removal.

## UDP transport boundaries

Keep generic datagram transport (channel lifecycle, bounded receive/dispatch, size limits) separate from protocol parsing (framing, opcodes, validation). Put limits such as `maximum-datagram-size` and `maximum-logged-payload-bytes` in config.

- Copy received bytes before handing them to another thread; honor offset/length.
- Detect truncation (buffer of N+1 for an N-byte limit); reject oversize datagrams.
- Bound handler concurrency and queue depth; define and instrument the drop policy. UDP is never lossless.
- Malformed datagrams must not stop the receiver; rate-limit and truncate payload logging.
- On partial start failure, close opened channels and restore state; stop unblocks and joins with a bound.

## Operational verification

Expose only implemented metrics (admitted/rejected operations, in-flight count, retries by outcome, dropped datagrams, active subscriptions, shutdown survivors) with bounded-cardinality labels; resource IDs belong in logs. Adding Actuator does not create these metrics.

Compile main and test code with the project wrapper; run binding and lifecycle tests before the full suite. See [testing.md](testing.md).

## Reactive

Apply only when the project uses Reactor/WebFlux client components.

- Wrap a blocking client call as `Mono.fromCallable(...)`/`Mono.fromRunnable(...)` with `.subscribeOn(Schedulers.boundedElastic())` in the client, so callers stay non-blocking and retries resubscribe a new attempt. Never `block()` on an event-loop thread.
- Use `WebClient` (from the injected `WebClient.Builder`) only where streaming is needed (e.g. SSE); configure its connect/response timeouts from the same typed config. Do not add WebFlux just to copy a sample.
- Take Reactor delays and timeouts from typed config (`Duration.ofMillis(config.reconnectDelayMs())`), not literals; keep the overall operation deadline in one `.timeout(...)`.
- Long-lived subscriptions are lifecycle resources: keep the `Disposable`, dispose it on stop/shutdown, and bound reconnect backoff (`Retry.backoff(...).maxBackoff(...)`).
- Test configured delays with `StepVerifier.withVirtualTime`, not real waits.
