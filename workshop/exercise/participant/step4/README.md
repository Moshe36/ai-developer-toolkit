# Step 4: Review agent-produced diffs

Each patch is an alternative implementation of the fee-waiver ticket (`../ticket.md`) against the same starting point, `ex-start`. Treat them as outputs from five independent agent runs. Each includes its own tests. The patches are alternatives, not a series: **apply only one at a time**.

## Set up a scratch checkout

From this `step4` directory in PowerShell, for example for A:

```powershell
git clone ..\history.bundle ..\review-A
cd ..\review-A
git switch --detach ex-start
git switch -c review-A
git apply --check ..\step4\diff-A.patch
git apply ..\step4\diff-A.patch
git diff
mvn test
```

Use Java 21. Behind the workshop proxy, set `$env:MAVEN_OPTS='-Djavax.net.ssl.trustStoreType=Windows-ROOT'` before running Maven. Repeat in a **new** scratch clone for each of B–E, changing the clone name, branch name and patch filename. New files added by a patch are untracked: use `git status` and open those files as well as reading `git diff`, or review the patch itself. Never apply the alternatives on top of one another or over your previous exercise work.

## Your task

1. Review all five changes against the ticket and the existing repository. Run the tests, but do not assume green tests prove the implementation is right.
2. For each diff, identify the problem and its consequences, citing the relevant code; if you find no problem, say so. Explain your evidence either way.
3. Turn each real finding into a durable automated check: a test, an architecture rule, or a hook. Show that it catches the problematic implementation and passes a correct implementation. Describe where the check should run and any limits it has.

## Hand in

- A short A–E review: finding or clean, location, impact, and evidence.
- The checks you wrote and commands/output demonstrating the failing and passing cases.
- Your framework, plus what went right, what went wrong, and what you would change next time.
