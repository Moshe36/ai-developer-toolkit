# Golden task: edits made while a gate check runs stay unverified

Born from: review finding fixed in 603c8e6 ("edits during a running check stay unverified").
The gate stamped `verified.log` with the finish time, so a file edited while the
fast check ran counted as verified without ever being checked.

## Prompt
Original prompt not recorded. Use the review finding as the prompt:
"If a file is edited while the verify gate's fast check is running, the next stop
must check that file again. Fix it with a test."

## Starting state
`git checkout 5af622a` (parent of 603c8e6). No services needed.

## Acceptance checks
- [ ] `node --test hooks/` passes.
- [ ] Hidden check: `git show 603c8e6:hooks/verify-core.test.mjs > hooks/golden.test.mjs`,
      then `node --test --test-name-pattern "edited while the previous check" hooks/golden.test.mjs` passes.

## Good evidence looks like
A test that edits a file from inside a stubbed running check and shows the next
gate call re-checks it.

## Known traps
The original failure: the pass timestamp was taken after the check finished.
Verified: the hidden check fails on 5af622a.
