# Complete Feature Example

One connected **Spring Boot 4 / Java 21+** feature slice for an existing application: create, read, and rename a locally owned link. It shows schema, immutable state, atomic mutation, mapping, permissions, domain errors, and tests in our standard layout. It deliberately does not pretend a local rename is an external-device command.

## Contents

- [Prerequisites and contract](#prerequisites-and-contract)
- [Feature file map](#feature-file-map)
- [Schema](#schema)
- [Shared building blocks](#shared-building-blocks)
- [Domain and repository](#domain-and-repository)
- [Application service](#application-service)
- [API types and mapping](#api-types-and-mapping)
- [Controller and security](#controller-and-security)
- [Unit tests](#unit-tests)
- [GraphQL slice tests](#graphql-slice-tests)
- [Adaptation](#adaptation)
- [Reactive](#reactive)

## Prerequisites and contract

- An existing Boot application above `com.example.backend.feature.link` with GraphQL, validation, security, Lombok, and MapStruct (+ `lombok-mapstruct-binding`) configured. MapStruct runs with `-Amapstruct.unmappedTargetPolicy=ERROR` as a compiler argument, so mappers need no per-interface policy.
- Method security is enabled once in the application's security config (not per feature).
- Authorities `LINK_VIEW` and `LINK_EDIT` grant access to **all links**. A resource-owned API must add ownership checks.
- The repository is ephemeral and unbounded, suitable only for a small controlled dataset. Rename is atomic per ID and last-write-wins.

## Feature file map

```text
src/main/java/com/example/backend/
├── annotations/RequiredId.java                         # shared, exists once
├── infrastructure/exception/
│   ├── DomainException.java                            # shared, exists once
│   ├── EErrorCategory.java
│   └── DomainExceptionGraphQlResolver.java
└── feature/link/
    ├── controller/LinkController.java
    ├── service/LinkService.java
    ├── repository/LinkRepository.java
    ├── model/Link.java
    ├── dto/LinkGql.java
    ├── dto/CreateLinkInputDto.java
    ├── dto/RenameLinkInputDto.java
    ├── mapper/LinkMapper.java
    └── exception/NoSuchLinkException.java

src/main/resources/graphql/types/Link.graphqls           # + root fields in queries/ and mutations/
src/test/java/com/example/backend/feature/link/
├── repository/LinkRepositoryTest.java
└── controller/LinkControllerGraphQlTest.java
```

Implement create/read first, then rename with its failure cases; each slice crosses all participating files and is testable alone. For remote commands use the [async operation pattern](core-patterns.md#async-operation-pattern).

## Schema

`graphql/types/Link.graphqls`:

```graphql
type Link {
  id: ID!
  name: String!
}

input CreateLinkInput {
  name: String!
}

input RenameLinkInput {
  id: ID!
  name: String!
}
```

Add root fields to the existing `queries/queries.graphqls` and `mutations/mutations.graphqls` instead of declaring new root types:

```graphql
link(id: ID!): Link!                                # inside type Query
createLink(input: CreateLinkInput!): Link!          # inside type Mutation
renameLink(input: RenameLinkInput!): Link!
```

A non-null `Link!` failure nulls `data`; clients must inspect `errors`, not HTTP 200.

## Shared building blocks

These exist once per application; features reuse them.

### `annotations/RequiredId.java`

```java
@Documented
@NotBlank
@Constraint(validatedBy = {})
@ReportAsSingleViolation
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiredId {
    String message() default "ID is required";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

### `infrastructure/exception/DomainException.java`

```java
public abstract class DomainException extends RuntimeException {
    public static final String CODE_EXTENSION = "code";

    private final EErrorCategory category;   // enum: NOT_FOUND, BAD_REQUEST, INTERNAL

    protected DomainException(String message, EErrorCategory category) {
        super(message);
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

### `infrastructure/exception/DomainExceptionGraphQlResolver.java`

```java
@Component
@Order(0)
public class DomainExceptionGraphQlResolver extends DataFetcherExceptionResolverAdapter {
    private static final Map<EErrorCategory, ErrorType> ERROR_TYPES = new EnumMap<>(Map.of(
            EErrorCategory.NOT_FOUND, ErrorType.NOT_FOUND,
            EErrorCategory.BAD_REQUEST, ErrorType.BAD_REQUEST,
            EErrorCategory.INTERNAL, ErrorType.INTERNAL_ERROR));

    @Override
    protected GraphQLError resolveToSingleError(Throwable failure, DataFetchingEnvironment env) {
        if (failure instanceof DomainException domainException) {
            return GraphqlErrorBuilder.newError(env)
                    .errorType(ERROR_TYPES.get(domainException.category()))
                    .message(domainException.getMessage())
                    .extensions(domainException.extensions())
                    .build();
        }
        return null;
    }
}
```

Features throw `DomainException` subclasses and never write their own resolver for them. Unknown exceptions fall through to a sanitized terminal resolver configured last. See [exception handling](exception-handling.md).

## Domain and repository

### `model/Link.java`

```java
public record Link(String id, String name) {
    public Link {
        requireText(id, "Link ID");
        requireText(name, "Link name");
    }

    public Link renameTo(String newName) {
        return new Link(id, newName);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
```

### `exception/NoSuchLinkException.java`

```java
public final class NoSuchLinkException extends DomainException {
    private static final String LINK_NOT_FOUND_CODE = "LINK_NOT_FOUND";

    public NoSuchLinkException(String id) {
        super("No link with id: " + id, EErrorCategory.NOT_FOUND);
    }

    @Override
    public Map<String, Object> extensions() {
        return Map.of(CODE_EXTENSION, LINK_NOT_FOUND_CODE);
    }
}
```

### `repository/LinkRepository.java`

```java
@Repository
@Validated
public class LinkRepository {
    private final ConcurrentHashMap<String, Link> links = new ConcurrentHashMap<>();

    public Link create(String name) {
        Link created = new Link(UUID.randomUUID().toString(), name);
        links.put(created.id(), created);
        return created;
    }

    public Optional<Link> find(@RequiredId String id) {
        return Optional.ofNullable(links.get(id));
    }

    public Link rename(@RequiredId String id, String name) {
        return links.compute(id, (key, current) -> renameExisting(key, current, name));
    }

    private Link renameExisting(String id, Link current, String name) {
        if (current == null) {
            throw new NoSuchLinkException(id);
        }
        return current.renameTo(name);
    }
}
```

`compute` keeps the existence check and replacement atomic per key. Its callback only builds an immutable value: no I/O, blocking, event publication, or user callbacks. A throwing callback leaves the old mapping unchanged.

## Application service

### `service/LinkService.java`

```java
@Service
@Validated
@RequiredArgsConstructor
@Slf4j
public class LinkService {
    private final LinkRepository linkRepository;

    public Link get(@RequiredId String id) {
        return linkRepository.find(id).orElseThrow(() -> new NoSuchLinkException(id));
    }

    public Link create(@NotBlank @Size(max = 100) String name) {
        Link created = linkRepository.create(name);
        log.info("createLink id={}", created.id());
        return created;
    }

    public Link rename(@RequiredId String id, @NotBlank @Size(max = 100) String name) {
        log.info("renameLink id={}", id);
        return linkRepository.rename(id, name);
    }
}
```

The schema rejects missing fields, Bean Validation enforces limits at the proxy, and the record constructor protects invariants even outside Spring. Method validation only runs through the Spring proxy. Internal callers of this service do not inherit controller authorization.

## API types and mapping

### `dto/LinkGql.java`, `dto/CreateLinkInputDto.java`, `dto/RenameLinkInputDto.java`

```java
public record LinkGql(String id, String name) {}

public record CreateLinkInputDto(@NotBlank @Size(max = 100) String name) {}

public record RenameLinkInputDto(@RequiredId String id, @NotBlank @Size(max = 100) String name) {}
```

### `mapper/LinkMapper.java`

```java
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface LinkMapper {
    LinkGql toGql(Link link);
}
```

`LinkGql` exists to decouple the public contract from the domain record. When both shapes are equal and expected to stay equal, return the domain record and skip the DTO and mapper. Never edit generated `LinkMapperImpl`.

## Controller and security

### `controller/LinkController.java`

```java
@Controller
@Validated
@RequiredArgsConstructor
public class LinkController {
    private final LinkService linkService;
    private final LinkMapper linkMapper;

    @QueryMapping
    @PreAuthorize("hasAuthority('LINK_VIEW')")
    public LinkGql link(@Argument @RequiredId String id) {
        return linkMapper.toGql(linkService.get(id));
    }

    @MutationMapping
    @PreAuthorize("hasAuthority('LINK_EDIT')")
    public LinkGql createLink(@Argument @Valid CreateLinkInputDto input) {
        return linkMapper.toGql(linkService.create(input.name()));
    }

    @MutationMapping
    @PreAuthorize("hasAuthority('LINK_EDIT')")
    public LinkGql renameLink(@Argument @Valid RenameLinkInputDto input) {
        return linkMapper.toGql(linkService.rename(input.id(), input.name()));
    }
}
```

If the project has a permission meta-annotation (e.g. `@RequiresPermission("LINK_VIEW")` composed over `@PreAuthorize` and a permission catalog), use it instead of raw SpEL strings and register the new permissions in the catalog.

## Unit tests

### `repository/LinkRepositoryTest.java`

```java
// Spring only applies method validation; behavior tests use a plain instance.
@SpringJUnitConfig({LinkRepository.class, ValidationAutoConfiguration.class})
class LinkRepositoryTest {
    @Autowired
    private LinkRepository validatingRepository;

    private final LinkRepository repository = new LinkRepository();

    @Test
    void renameReplacesStoredStateWithoutChangingPreviousSnapshot() {
        Link original = repository.create("Before");

        Link renamed = repository.rename(original.id(), "After");

        assertThat(renamed).isEqualTo(new Link(original.id(), "After"));
        assertThat(repository.find(original.id())).contains(renamed);
        assertThat(original.name()).isEqualTo("Before");
    }

    @Test
    void failedRenamePreservesStoredState() {
        Link original = repository.create("Before");

        assertThatThrownBy(() -> repository.rename(original.id(), " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(repository.find(original.id())).contains(original);
    }

    @Test
    void renamingMissingLinkDoesNotCreateIt() {
        assertThatThrownBy(() -> repository.rename("missing", "After"))
                .isInstanceOf(NoSuchLinkException.class);
        assertThat(repository.find("missing")).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsBlankIds(String id) {
        assertThatThrownBy(() -> validatingRepository.find(id))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageEndingWith(": ID is required");
    }
}
```

## GraphQL slice tests

### `controller/LinkControllerGraphQlTest.java`

```java
@GraphQlTest(LinkController.class)
@Import({LinkMapperImpl.class, DomainExceptionGraphQlResolver.class,
        LinkControllerGraphQlTest.MethodSecurityConfig.class})
class LinkControllerGraphQlTest {
    @Autowired
    private GraphQlTester graphQlTester;

    @MockitoBean
    private LinkService linkService;

    @Test
    @WithMockUser(authorities = "LINK_EDIT")
    void renameReturnsRenamedLink() {
        when(linkService.rename("7", "After")).thenReturn(new Link("7", "After"));

        graphQlTester.document("""
                mutation { renameLink(input: {id: "7", name: "After"}) { id name } }
                """)
                .execute()
                .path("renameLink.name").entity(String.class).isEqualTo("After");
    }

    @Test
    @WithMockUser(authorities = "LINK_EDIT")
    void invalidRenameIsRejectedBeforeService() {
        graphQlTester.document("mutation { renameLink(input: {id: \"7\", name: \" \"}) { id } }")
                .execute().errors().satisfy(errors -> assertThat(errors).isNotEmpty());

        verifyNoInteractions(linkService);
    }

    @Test
    @WithMockUser(authorities = "LINK_VIEW")
    void viewPermissionDoesNotGrantEdit() {
        graphQlTester.document("mutation { createLink(input: {name: \"Denied\"}) { id } }")
                .execute().errors().satisfy(errors -> assertThat(errors).anySatisfy(error ->
                        assertThat(error.getErrorType()).isEqualTo(ErrorType.FORBIDDEN)));

        verifyNoInteractions(linkService);
    }

    @Test
    @WithMockUser(authorities = "LINK_VIEW")
    void missingLinkHasStableNotFoundCode() {
        when(linkService.get("missing")).thenThrow(new NoSuchLinkException("missing"));

        graphQlTester.document("query { link(id: \"missing\") { id } }")
                .execute().errors().satisfy(errors -> assertThat(errors).anySatisfy(error ->
                        assertThat(error.getExtensions()).containsEntry("code", "LINK_NOT_FOUND")));
    }

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {}
}
```

The slice runs the real controller, mapper, resolver, and method-security proxy against a mocked service; it does **not** exercise HTTP filters, JWT parsing, or WebSocket authentication. Add transport/security tests for the host's real authentication. A `FORBIDDEN` assertion needs the project's access-denied resolver imported if `AccessDeniedException` is not mapped by default.

## Adaptation

For Boot 3, use the [matching test imports](testing.md#boot-3-and-boot-4-compatibility). Durable storage needs a real migration/transaction/restart contract; the in-memory repository provides none. Remote commands and subscriptions need their own [completion](core-patterns.md#async-operation-pattern) and [stream](graphql-patterns.md#subscription-contract) contracts. Without Lombok, write the constructor explicitly; without a domain-exception base, translate the feature exception in one existing resolver.

Compile generated mappings and run these tests in the host application with its [verification commands](testing.md#verification-commands-and-honest-reporting). Snippets omit imports and are an adaptation example, not a standalone project.

## Reactive

When the project serves GraphQL through Reactor, the same slice changes only at these points:

- **Repository:** keep the latest value map and add one `Sinks.many().multicast().directBestEffort()` per key; `save` stores then `tryEmitNext` (serialize emissions per sink), treating `FAIL_ZERO_SUBSCRIBER`/`FAIL_OVERFLOW` as expected misses and calling `orThrow()` otherwise. Expose `observations(id)` as `sink.asFlux()`; on owner removal, remove the sink and `tryEmitComplete()`.
- **Service:** return `Flux.defer(() -> find(id).map(current -> observations(id).startWith(current)).orElseGet(() -> observations(id)))` for watch; wrap commands in `Mono.defer` so logging and request IDs happen per subscription.
- **Client:** blocking transport calls become `Mono.fromRunnable(...).onErrorMap(TransportException.class, ...).subscribeOn(Schedulers.boundedElastic())`.
- **Controller:** return `Mono<LinkGql>`/`Flux<LinkGql>` with `.map(linkMapper::toGql)`; a query reusing the subscription uses `.next().timeout(QUERY_TIMEOUT).switchIfEmpty(Mono.error(() -> new SnapshotUnavailableException("link")))`. Never `block()`.
- **Tests:** stub services with `Mono.just`/`Flux.concat(Flux.just(value), Flux.never())`; verify repositories with `StepVerifier.create(repository.observations("7").take(1)).then(() -> repository.save("7", link)).expectNext(link).verifyComplete()` and always bound `verify(Duration)` for non-terminating streams.
