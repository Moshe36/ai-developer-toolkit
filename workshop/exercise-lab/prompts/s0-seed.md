Create a small Spring Boot application in the current (empty) folder. The application is a small {{DOMAIN}} backend.

{{DOMAIN_DESCRIPTION}}

Requirements:

- Build: Maven, Java 21, Spring Boot 3.5.x (spring-boot-starter-parent, a released 3.5 version), Spring Web, Spring Data JPA, Bean Validation and the H2 in-memory database. Use plain `pom.xml` only; no Maven wrapper.
- Size: between 8 and 10 Java files in total under `src/main/java` (the application class, entities, enums, repositories, the controller, configuration and exception classes all count). Do not go over 10.
- Exactly one REST controller class, using JSON.
- All errors are returned in one envelope: `{"code": "...", "message": "...", "field": "..."}`. `code` is a short machine-readable string, `message` is a readable sentence, and `field` names the offending request field or is `null` when no single field is to blame. Cover at least: validation failures (400), an entity that does not exist (404) and a request that conflicts with the current state (409).
- An injectable `java.time.Clock` bean. Any code that needs the current time gets it from that bean; nothing calls `Instant.now()`, `LocalDate.now()` or similar directly.
- One API test class (Spring Boot test with MockMvc or similar) that covers the main happy path and one error response.
- A `.gitignore` for Maven build output (`target/`) and for a `.tmp/` folder.
- `README.md`: what the application does in plain language, including the business rules it enforces, and how to build, test and run it.
- `docs/api.md`: every endpoint with method, path, request and response JSON examples and status codes, plus the error envelope.

Keep the code clean and conventional, with small well-named methods. Run `mvn -q test` and keep working until it passes. Do not ask questions; nobody will answer. Do not run any git commands.
