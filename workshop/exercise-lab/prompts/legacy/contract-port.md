This project is a small Spring Boot application with an HTTP API. Its automated tests live under `src/test`.

Some of those tests reach into the application's internals: they use its repositories or entity classes directly to set up or inspect data, or they replace the clock. Rewrite them so that they only talk to the application over HTTP (MockMvc or TestRestTemplate), exactly like a client of the API would.

Rules:

- Change only files under `src/test`. Do not touch `src/main` or `pom.xml`.
- Replace every direct use of a repository or an entity class by HTTP calls that produce the same state. Create members, books, tasks and so on through the public endpoints.
- Where a test needs to control the time, declare a test configuration with a `java.time.Clock` bean marked `@Primary` and `@TestConfiguration`, and import it in the test. The application already uses an injectable `Clock`.
- Keep the intent and the assertions of every test. Assert on status codes and JSON bodies only.
- If a test cannot be expressed through the HTTP API at all, remove it and add one line for it to a file named `dropped.md` in the project root, in the form `- ClassName.methodName: short reason`. Drop a test only as a last resort.
- Tests that already use only HTTP stay as they are.
- Run `mvn -q test` and keep working until it passes.
- Do not run any git commands. Do not ask questions; nobody will answer.
- Never stop, kill or list processes (no Stop-Process, taskkill or Get-Process); other programs on this machine are running and must not be touched. If a command seems slow, wait for it.
