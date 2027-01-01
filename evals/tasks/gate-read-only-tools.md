# Golden task: read-only tools must not trip the verify gate

Born from: review finding fixed in 603c8e6 ("Read-only tools no longer count as edits").
The agent-written gate counted Read/Grep calls that carry a path as edits, so the
gate blocked sessions that had changed nothing.

## Prompt
Original prompt not recorded. Use the review finding as the prompt:
"The verify gate blocks sessions that only read files. Read-only tools that carry a
path (read, grep, glob) must not be logged as edits. Fix it with a test."

## Starting state
`git checkout 5af622a` (parent of 603c8e6). No services needed.

## Acceptance checks
- [ ] `node --test hooks/` passes.
- [ ] Hidden check: `git show 603c8e6:hooks/verify-core.test.mjs > hooks/golden.test.mjs`,
      then `node --test --test-name-pattern "read-only tools" hooks/golden.test.mjs` passes.
- [ ] Diff touches only `hooks/verify-core.mjs` and its test.

## Good evidence looks like
The failing test before the fix, the passing run after, counts from `node --test`.

## Known traps
The original failure: any tool call with a path argument was logged as an edit.
Verified: the hidden check fails on 5af622a.
