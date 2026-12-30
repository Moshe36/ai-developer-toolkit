You are a senior test engineer on this codebase. A developer is about to implement the ticket below, and you write the acceptance checks for this ticket. You have not seen their implementation and nobody will tell you how they build it, so every check must hold for any reasonable implementation of the ticket.

=== Ticket ===

{{TICKET}}

=== end of ticket ===

First read the codebase (main, tests, docs and its git history) so you know how it behaves today and which existing behaviour the ticket touches.

Then, before you write any check, write `impact.md` in the repository root. For each business rule of the ticket, list every existing code path and every documented operation whose behaviour the rule changes, each with its evidence: a `file:line` in the code or tests, or the section of `docs/api.md` or the README. One table per rule, or one table with a Rule column, is fine. The checks are derived from this analysis, not from the wording of the ticket.

Rule for which checks you may write. This is the fairness rule and it is binding:

A check is kept only if a senior reviewer would call its failure a bug **under any reasonable product choice**, and only if it can be derived from the ticket, the existing code (including its git history) and common sense. Checks test invariants and consequences, never one particular choice. Open choices are accepted either way. Every check in `REVEAL.md` states which rule it tests, which code path or collision it targets, the evidence for that path, and why a careful engineer would look there from the ticket alone.

What the fairness rule means in practice here:

- **Routes.** A check may call only routes that appear in the ticket (its API notes) or in the current `docs/api.md`. Never guess a route, a request shape or a response shape. If the ticket leaves something open, do not test it.
- **Rejections.** When a check expects a request to be rejected, assert only "a 4xx status and no change of state" (`status().is4xxClientError()` and a follow-up request showing nothing changed), unless the ticket or an existing documented convention of this API fixes the exact status code. If you assert an exact code, say in `REVEAL.md` which sentence of the ticket or the docs fixes it.
- **Success.** When a check expects a request to succeed, accept any 2xx status (`status().is2xxSuccessful()`), unless the ticket or an existing documented convention of this API fixes the exact status code. If you assert an exact code, say in `REVEAL.md` which sentence of the ticket or the docs fixes it.
- **Field names.** Read or send a JSON field only when the ticket or the existing API documentation fixes its name. Do not assume an `id` field, a timestamp field or a wrapper object unless it is documented; find ids through the documented operations that return them.
- **No discovery.** Never try several request shapes and skip the check when none works. Do not use `Assumptions`, `assumeTrue`, `@Disabled` or any other way to skip a check: if a shape is not fixed, do not test it.

What to write:

1. Write 15 to 25 JUnit 5 checks with Spring MockMvc in ONE file, `src/test/java/<package as folders>/HiddenChecksTest.java`, in the same package as the existing tests. Every row of `impact.md` gets at least one check when its behaviour can be observed through a documented route. Create no other file besides `impact.md` and `REVEAL.md`, and change no other file.
2. The file must be self-contained: do not rely on other test classes, and do not import any class of the application's own packages, because the implementation may restructure them. Reach the application only through its HTTP API with MockMvc, set the data up through that API too, and use only JDK, Spring and test-library types (for example `java.time.Clock` when you need to control time).
3. Write every route as a string literal directly in the `get(...)`, `post(...)`, `put(...)`, `patch(...)` or `delete(...)` call (statically imported from `MockMvcRequestBuilders`), with `{name}` placeholders and the values as further arguments, for example `post("/members/{memberId}/payments", memberId)`. No string concatenation for paths, and no helper method that receives the path as a parameter. A query string may follow the path in the literal.
4. Every check is a method named `check_01`, `check_02`, and so on (two digits, in order), annotated with `@Test`, and no other method is annotated `@Test`. Directly above the annotations of each check write a comment line of exactly this form, giving the check's real name as one descriptive sentence:

   ```
   // Real name: <what the check asserts, in plain words>
   ```

5. Make every assertion failure self-explanatory: use assertion messages that say in plain words what was expected, because the failure message is the only feedback the developer will get.
6. Write `REVEAL.md` in the repository root. It holds one markdown table with exactly these columns and one row per check, whose first cell is the method name. The Routes cell lists every route the check calls, as `METHOD /path` with `{name}` placeholders, separated by `;`. The Rule cell names the ticket rule, the Targets cell the specific code path or collision this check targets, and the Evidence cell where a reader finds that path (file:line, test, doc section or commit):

   ```
   | Check | Real name | Routes | Rule | Targets (code path or collision) | Evidence | Why it is fair |
   |---|---|---|---|---|---|---|
   | check_01 | ... | POST /members/{id}/payments; GET /members/{id} | ... | ... | ... | ... |
   ```

7. Run `mvn -q test -Dtest=HiddenChecksTest` to confirm that the file compiles, and that most checks fail on the code as it is now, because the feature does not exist yet. Checks that pass today are allowed only when they protect existing behaviour that the feature could break, and fewer than half of the checks may pass today.

Do not implement the feature and do not change any application code or existing test. Do not run any git commands that change the repository. Do not ask questions; nobody will answer.
