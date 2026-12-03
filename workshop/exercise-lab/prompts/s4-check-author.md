You are a senior test engineer on this codebase. A developer is about to implement the ticket below, and you write the acceptance checks for this ticket. You have not seen their implementation and nobody will tell you how they build it, so every check must hold for any reasonable implementation of the ticket.

=== Ticket ===

{{TICKET}}

=== end of ticket ===

First read the codebase (main, tests, docs and its git history) so you know how it behaves today and which existing behaviour the ticket touches.

Rule for which checks you may write. This is the fairness rule and it is binding:

A check is kept only if a senior reviewer would call its failure a bug **under any reasonable product choice**, and only if it can be derived from the ticket, the existing code (including its git history) and common sense. Checks test invariants and consequences, never one particular choice. Open choices are accepted either way. Every check in `REVEAL.md` states which code path or collision it targets and why it is fair. Moshe reviews them (D10) before S5.

What to write:

1. Write 15 to 25 JUnit 5 checks with Spring MockMvc in ONE file, `src/test/java/<package as folders>/HiddenChecksTest.java`, in the same package as the existing tests. Create no other file besides `REVEAL.md`, and change no other file.
2. The file must be self-contained: do not rely on other test classes, and do not import any class of the application's own packages, because the implementation may restructure them. Reach the application only through its HTTP API with MockMvc, set the data up through that API too, and use only JDK, Spring and test-library types (for example `java.time.Clock` when you need to control time). Do not guess endpoints that neither the ticket nor the current code names.
3. Every check is a method named `check_01`, `check_02`, and so on (two digits, in order), annotated with `@Test`, and no other method is annotated `@Test`. Directly above the annotations of each check write a comment line of exactly this form, giving the check's real name as one descriptive sentence:

   ```
   // Real name: <what the check asserts, in plain words>
   ```

4. Make every assertion failure self-explanatory: use assertion messages that say in plain words what was expected, because the failure message is the only feedback the developer will get.
5. Write `REVEAL.md` in the repository root. It holds one markdown table with exactly these columns and one row per check, whose first cell is the method name:

   ```
   | Check | Real name | Targets (code path or collision) | Why it is fair |
   |---|---|---|---|
   | check_01 | ... | ... | ... |
   ```

6. Run `mvn -q test -Dtest=HiddenChecksTest` to confirm that the file compiles, and that most checks fail on the code as it is now, because the feature does not exist yet. Checks that pass today are allowed only when they protect existing behaviour that the feature could break, and fewer than half of the checks may pass today.

Do not implement the feature and do not change any application code or existing test. Do not run any git commands that change the repository. Do not ask questions; nobody will answer.
