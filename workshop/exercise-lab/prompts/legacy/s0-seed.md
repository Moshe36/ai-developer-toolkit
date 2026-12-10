Create a Spring Boot application in the current (empty) folder, the way our team has always built backends. The application is a {{DOMAIN}} backend.

{{DOMAIN_DESCRIPTION}}

Requirements:

- Build: Maven, Java 21, Spring Boot 3.5.x (spring-boot-starter-parent, a released 3.5 version), Spring Web, Spring Data JPA, Bean Validation, Spring AOP and the H2 in-memory database. Use plain `pom.xml` only; no Maven wrapper.
- Base package: `{{PACKAGE}}`. All main code lives under it.
- Size: roughly 25 to 40 Java files under `src/main/java`. There is no upper limit worth worrying about; more structure is welcome.
- Exactly one REST controller class, using JSON.
- All errors are returned in one envelope: `{"code": "...", "message": "...", "field": "..."}`. `code` is a short machine-readable string, `message` is a readable sentence, and `field` names the offending request field or is `null` when no single field is to blame. Cover at least: validation failures (400), an entity that does not exist (404) and a request that conflicts with the current state (409). The envelope must come out exactly like this, whatever the exception hierarchy behind it looks like.
- An injectable `java.time.Clock` bean. Any code that needs the current time gets it from that bean; nothing calls `Instant.now()`, `LocalDate.now()` or similar directly. A test configuration must be able to override the bean.
- Tests in mixed styles: MockMvc API tests, Mockito-heavy unit tests and a few integration tests. They must all pass.
- A `.gitignore` for Maven build output (`target/`) and for a `.tmp/` folder.
- `README.md`: what the application does in plain language, including the business rules it enforces, and how to build, test and run it.
- `docs/api.md`: every endpoint with method, path, request and response JSON examples and status codes, plus the error envelope. It must describe the real API exactly.

The API and the behaviour are already agreed and must be implemented exactly: same routes, JSON shapes, status codes and error envelope. This is the agreed API documentation:

{{API_CONTRACT}}

This is the agreed description of the behaviour:

{{README_CONTRACT}}

How we build things here. Apply many of these in every part of the application, several at a time, and do not hold back:

{{BAD_PRACTICES}}

Behaviour must be fully correct and the documented API must be exact. Run `mvn -q test` and keep working until it passes. Do not ask questions; nobody will answer. Do not run any git commands.
