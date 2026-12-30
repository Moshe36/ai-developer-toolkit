# Configuration

## Root config record

- Constructor-bound records with `@ConfigurationProperties` + `@Validated`, registered once via `@EnableConfigurationProperties` on the application class (or `@ConfigurationPropertiesScan`); never `@Component`.
- One root record per prefix (`app.configs`) whose components are section records. A section lives in its feature's `config` package; cross-cutting sections in `configs/`.
- Every nested section is `@DefaultValue @Valid`: the empty default instantiates it when no keys bind; missing `@Valid` silently skips its constraints.
- Defaults only in `@DefaultValue` on the component: one source per default. Not also in compact constructors, `@Value` placeholders or code.
- No `@JsonProperty` or `@Value` on config records; binding ignores them. Kebab-case keys bind to camelCase components.
- Cross-field rules: a named `@AssertTrue public boolean isX()` on the record.
- New properties use `Duration`/`DataSize`; if the project uses `*-ms` numbers, stay consistent and convert once. `@Positive` does not work on `Duration`: use an `@AssertTrue` check.
- Consumers inject the root record and keep their slice: `this.config = appConfigs.operation();`.
- Required deployment values (secrets, URLs) have no default; absence fails startup, never selects a mock or permissive mode.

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

## Binding tests

`ApplicationContextRunner` does not load `application.yml`; supply properties. `ValidationAutoConfiguration` import differs by Boot version ([table](testing.md#boot-3-and-boot-4)).

```java
class AppConfigsTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class))
            .withUserConfiguration(TestConfig.class);

    @Test
    void bind_whenNoPropertiesSet_thenUsesDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AppConfigs.class).operation().shortTimeout())
                    .isEqualTo(Duration.ofSeconds(5));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void bind_whenAttemptsAreNotPositive_thenFailsStartup(String attempts) {
        runner.withPropertyValues("app.configs.operation.max-submission-attempts=" + attempts)
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @EnableConfigurationProperties(AppConfigs.class)
    static class TestConfig {
    }
}
```

Cover defaults, overrides, each constraint, cross-field rules, malformed units. `new AppConfigs(...)` proves nothing about binding.

## Profiles and secrets

- Never commit `spring.profiles.active` in the base file; activate externally.
- Secrets as `${JWT_SECRET}` with no default. Local dev may use `spring.config.import: optional:file:.env[.properties]` with `.env` git-ignored.
- Choose mock vs real beans with explicit `@Profile` (`@Profile("!x-mock")` on the real one); test which starts. No `@ConditionalOnMissingBean` mock fallbacks.
- No `include: '*'` actuator exposure or wildcard CORS outside a dev profile.
- Never log a config's `toString()`. A startup summary marks secret components (e.g. `@SensitiveConfig`) and tests their redaction.

## Dependencies and annotation processors

Let the Boot BOM manage versions; override only with a documented reason and removal criterion. Configure processors explicitly (required on JDK 23+), aligned, for main and test compilation:

```xml
<annotationProcessorPaths>
    <path><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId><version>${lombok.version}</version></path>
    <path><groupId>org.mapstruct</groupId><artifactId>mapstruct-processor</artifactId><version>${mapstruct.version}</version></path>
    <path><groupId>org.projectlombok</groupId><artifactId>lombok-mapstruct-binding</artifactId><version>${lombok-mapstruct-binding.version}</version></path>
</annotationProcessorPaths>
<compilerArgs>
    <arg>-Amapstruct.unmappedTargetPolicy=ERROR</arg>
</compilerArgs>
```

Verify with a clean command-line build; IDE-generated classes hide missing processor config. Never change the declared Java release to make a local machine compile.

## HTTP client factory

HTTP clients are built from typed config in infrastructure factories; features get clients from a manager/registry, never build their own.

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

- Connect timeout on the `HttpClient` builder, read timeout on the request factory; both differ from the operation's overall deadline.
- Prefer the injected `RestClient.Builder` (keeps Boot customizers and observability).
- Fail explicitly for unimplemented modes (`throw new UnsupportedOperationException("HTTPS not implemented")`); never disable TLS verification.
- Per-resource clients are registered/removed by one manager and closed on removal.

## UDP transport

Generic datagram transport (channel lifecycle, bounded receive/dispatch, size limits) is separate from protocol parsing (framing, opcodes). Limits (`maximum-datagram-size`, `maximum-logged-payload-bytes`) come from config.

- Copy received bytes before handing them to another thread; honor offset/length.
- Detect truncation (buffer N+1 for an N-byte limit); reject oversize.
- Bound handler concurrency and queue depth with a defined drop policy.
- Malformed datagrams never stop the receiver; rate-limit and truncate payload logging.
- Partial start failure closes opened channels; stop unblocks and joins with a bound.
