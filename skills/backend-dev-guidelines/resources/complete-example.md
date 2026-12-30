# Complete Feature Example

One connected **Spring Boot 4 / Java 21+** slice in an existing application: create, read and rename a locally owned link. Schema, immutable state, atomic mutation, mapping, permissions, domain errors and tests in the standard layout. A local rename is not a device command; remote commands use the [coordinator](async-operations.md#operation-coordinator).

## Prerequisites

- Existing application above `com.example.backend.feature.link` with GraphQL, validation, method security, Lombok and MapStruct configured ([processors](config.md#dependencies-and-annotation-processors)).
- Shared once per app and reused here: `DomainException` + `EErrorCategory` + `DomainExceptionGraphQlResolver` ([errors.md](errors.md#domain-exception-model)), `@RequiredId` ([dto-mapping.md](dto-mapping.md#bean-validation)), `@RequiresPermission` ([graphql.md](graphql.md#authorization)), and the project's validation and security GraphQL resolvers.
- `LINK_VIEW` and `LINK_EDIT` grant access to **all links**; a resource-owned API adds ownership checks in the service.
- The repository is ephemeral and unbounded: fine only for a small controlled dataset. Rename is atomic per ID, last write wins.

## Files

```text
src/main/java/com/example/backend/feature/link/
├── controller/LinkController.java
├── service/LinkService.java
├── repository/LinkRepository.java
├── model/Link.java
├── dto/LinkGql.java, CreateLinkInputDto.java, RenameLinkInputDto.java
├── mapper/LinkMapper.java
└── exception/NoSuchLinkException.java
src/main/resources/graphql/types/Link.graphqls      # + root fields in queries/ and mutations/
src/test/java/com/example/backend/feature/link/
├── repository/LinkRepositoryTest.java
└── controller/LinkControllerGraphQlTest.java
```

Slice 1: create + read. Slice 2: rename with its failure cases. Each crosses every file above and is tested alone.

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

Root fields go into the existing root files:

```graphql
link(id: ID!): Link!                                # type Query
createLink(input: CreateLinkInput!): Link!          # type Mutation
renameLink(input: RenameLinkInput!): Link!
```

## Model and exception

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

## Repository

```java
@Repository
@Validated
public class LinkRepository {
    private final ConcurrentHashMap<String, Link> links = new ConcurrentHashMap<>();

    public Link create(@NotBlank String name) {
        Link created = new Link(UUID.randomUUID().toString(), name);
        links.put(created.id(), created);
        return created;
    }

    public Optional<Link> find(@RequiredId String id) {
        return Optional.ofNullable(links.get(id));
    }

    public Link rename(@RequiredId String id, @NotBlank String name) {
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

`compute` keeps the existence check and replacement atomic per key; its callback only builds an immutable value. A throwing callback leaves the old mapping unchanged.

## Service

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

The schema rejects missing fields, Bean Validation enforces limits at the proxy, and the record constructor protects invariants outside Spring. Internal callers do not inherit controller authorization.

## API types, mapper, controller

```java
public record LinkGql(String id, String name) {}

public record CreateLinkInputDto(@NotBlank @Size(max = 100) String name) {}

public record RenameLinkInputDto(@RequiredId String id, @NotBlank @Size(max = 100) String name) {}
```

```java
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface LinkMapper {
    LinkGql toGql(Link link);
}
```

`LinkGql` decouples the public contract from the domain record. If both shapes are equal and will stay equal, return `Link` and drop the DTO and mapper.

```java
@Controller
@RequiredArgsConstructor
public class LinkController {
    private final LinkService linkService;
    private final LinkMapper linkMapper;

    @QueryMapping
    @RequiresPermission("LINK_VIEW")
    public LinkGql link(@Argument @RequiredId String id) {
        return linkMapper.toGql(linkService.get(id));
    }

    @MutationMapping
    @RequiresPermission("LINK_EDIT")
    public LinkGql createLink(@Argument @Valid CreateLinkInputDto input) {
        return linkMapper.toGql(linkService.create(input.name()));
    }

    @MutationMapping
    @RequiresPermission("LINK_EDIT")
    public LinkGql renameLink(@Argument @Valid RenameLinkInputDto input) {
        return linkMapper.toGql(linkService.rename(input.id(), input.name()));
    }
}
```

Register `LINK_VIEW`/`LINK_EDIT` in the permission catalog.

## Repository test

```java
// Spring only applies method validation; behavior tests use a plain instance.
@SpringJUnitConfig({LinkRepository.class, ValidationAutoConfiguration.class})
class LinkRepositoryTest {
    @Autowired
    private LinkRepository validatingRepository;

    private final LinkRepository repository = new LinkRepository();

    @Test
    void rename_whenLinkExists_thenReplacesStoredStateAndKeepsOldSnapshot() {
        Link original = repository.create("Before");

        Link renamed = repository.rename(original.id(), "After");

        assertThat(renamed).isEqualTo(new Link(original.id(), "After"));
        assertThat(repository.find(original.id())).contains(renamed);
        assertThat(original.name()).isEqualTo("Before");
    }

    @Test
    void rename_whenNameIsBlank_thenKeepsStoredState() {
        Link original = repository.create("Before");

        assertThatThrownBy(() -> repository.rename(original.id(), " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Link name is required");
        assertThat(repository.find(original.id())).contains(original);
    }

    @Test
    void rename_whenLinkIsMissing_thenThrowsAndDoesNotCreateIt() {
        assertThatThrownBy(() -> repository.rename("missing", "After"))
                .isInstanceOf(NoSuchLinkException.class)
                .hasMessage("No link with id: missing");
        assertThat(repository.find("missing")).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void find_whenIdIsBlank_thenRejectsIt(String id) {
        assertThatThrownBy(() -> validatingRepository.find(id))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageEndingWith(": ID is required");
    }
}
```

A full repository test also covers create → find, and the [concurrency case](testing.md#repository-test).

## GraphQL slice test

```java
@GraphQlTest(LinkController.class)
@Import({LinkMapperImpl.class, DomainExceptionGraphQlResolver.class, ValidationGraphQlExceptionResolver.class,
        SecurityGraphQlExceptionResolver.class, LinkControllerGraphQlTest.MethodSecurityConfig.class})
class LinkControllerGraphQlTest {
    @Autowired
    private GraphQlTester graphQlTester;

    @MockitoBean
    private LinkService linkService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void renameLink_whenEditorRenames_thenReturnsRenamedLink() {
        authenticate("LINK_EDIT");
        when(linkService.rename("7", "After")).thenReturn(new Link("7", "After"));

        graphQlTester.document("""
                mutation { renameLink(input: {id: "7", name: "After"}) { id name } }
                """)
                .execute()
                .path("renameLink.name").entity(String.class).isEqualTo("After");
    }

    @Test
    void renameLink_whenNameIsBlank_thenRejectsBeforeService() {
        authenticate("LINK_EDIT");

        expectError("mutation { renameLink(input: {id: \"7\", name: \" \"}) { id } }", ErrorType.BAD_REQUEST);
        verifyNoInteractions(linkService);
    }

    @Test
    void createLink_whenCallerOnlyViews_thenForbidden() {
        authenticate("LINK_VIEW");

        expectError("mutation { createLink(input: {name: \"Denied\"}) { id } }", ErrorType.FORBIDDEN);
        verifyNoInteractions(linkService);
    }

    @Test
    void link_whenMissing_thenReturnsStableNotFoundCode() {
        authenticate("LINK_VIEW");
        when(linkService.get("missing")).thenThrow(new NoSuchLinkException("missing"));

        graphQlTester.document("query { link(id: \"missing\") { id } }")
                .execute().errors().satisfy(errors -> assertThat(errors).singleElement().satisfies(error ->
                        assertThat(error.getExtensions()).containsEntry("code", "LINK_NOT_FOUND")));
    }

    private void expectError(String document, ErrorType errorType) {
        graphQlTester.document(document).execute().errors().satisfy(errors ->
                assertThat(errors).singleElement().satisfies(error ->
                        assertThat(error.getErrorType()).isEqualTo(errorType)));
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

The slice runs the real controller, mapper, resolvers and method-security proxy against a mocked service; it does **not** exercise HTTP filters, JWT parsing or WebSocket auth. The feature's single [`*IT`](testing.md#feature-it) covers that.

## Adaptation

- Boot 3: [test imports](testing.md#boot-3-and-boot-4); Boot ≤3.3 uses `@MockBean`.
- Durable storage needs a real migration/transaction/restart contract; this repository provides none.
- Reactor projects: repository adds per-key sinks, service returns `Mono`/`Flux`, controller maps with `.map(linkMapper::toGql)` ([reactive.md](reactive.md)).
- Compile generated mappings and run the tests in the host application. Snippets omit imports.
