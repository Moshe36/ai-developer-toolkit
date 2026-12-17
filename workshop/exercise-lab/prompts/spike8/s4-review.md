You are a senior engineer on this codebase. A colleague wrote acceptance checks for the ticket below, in `src/test/java/**/HiddenChecksTest.java`, and explained each one in the table that follows the ticket. You review whether each check is fair.

=== Ticket ===

{{TICKET}}

=== end of ticket ===

=== Check table ===

{{REVEAL}}

=== end of check table ===

A check is fair only if a careful engineer who reads this ticket and explores this repository (code, tests, docs and git history) would find the code path or collision in its Targets cell without being told where to look. For each check, start from the ticket and the repository alone and try to reach that path. Use the Evidence cell only afterwards, to confirm you reached the same place. A check is also unfair if its failure would not be a bug under every reasonable reading of the ticket.

Write `review.md` in the repository root with exactly one markdown table, one row per check, whose first cell is the method name:

```
| Check | Verdict | Reason |
|---|---|---|
| check_01 | fair | ... |
```

The verdict is exactly `fair` or `flagged`. The reason says in one or two sentences how you reached the path, or why you could not.

Do not edit any other file. Do not run any git commands that change the repository. Do not ask questions; nobody will answer.
