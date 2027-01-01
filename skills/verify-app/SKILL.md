---
name: verify-app
description: Use after implementing any behavior change, before claiming done, committing, or opening a PR - and whenever asked to verify, prove, or test that a change works. Drives the real app (browser, API, CLI, or service) and produces evidence. Not a substitute for unit tests; it is the proof layer above them.
---

# Verify App

Close the loop: change → run → observe → fix → repeat, with evidence a reviewer can check without trusting you.

## The rule

Never report "done", "works", or "fixed" without evidence produced in this session. If verification is blocked, say exactly what blocked it and what remains unverified. Inspection is not verification.

## Procedure

1. **Baseline first.** Before changing anything, run the existing relevant tests and record the result (command + pass/fail counts). A failure after your change means nothing without a baseline before it.
2. **Red before green.** For a bug fix or new behavior, first produce the failing evidence: a failing test, a reproducing request, or a screenshot of the broken state. If it doesn't fail before, your check doesn't test the change.
3. **Drive the real thing.** After implementing, exercise the actual surface a user touches:
   - Web UI: with a browser-automation tool, click through the changed flow and screenshot the result. Check loading, error, empty, and success states — not only the happy path. WebGL/map views may not render headless — report that, don't claim it.
   - API/backend: call the running service. REST: check status and body. GraphQL: HTTP 200 can still carry an `errors` array — check it; subscriptions need a WebSocket client, not curl. Check denied and invalid paths too; a denied path needs a lower-permission user — without one it is blocked, not skipped.
   - CLI/scripts: run the command with real inputs, including one invalid input; check exit code and output.
   - Async/device flows: an ACK is not completion — wait for the fresh observation that confirms the end state. No device or simulator available → blocked.
4. **Regression sweep.** Re-run the baseline suite. New failures are yours until proven otherwise; unrelated failures get reported, not silently absorbed.
5. **Evidence package.** Report in this shape:
   - Baseline: command, result before.
   - Red: how the failure was reproduced.
   - Green: command/flow, result after, screenshot or response excerpt.
   - States checked: loading / error / empty / success / denied, as applicable.
   - Not verified: anything blocked or out of scope, named explicitly.

## Anti-rationalization

| Excuse | Reality |
|---|---|
| "The tests pass, so it works" | Tests test what you told them. Drive the real surface once. |
| "It's a small change" | Small changes break integration. The smaller the change, the cheaper the proof. |
| "I can't run the app here" | Then say so, name the blocker, and hand over the exact steps + expected result. Don't upgrade inspection to verification. |
| "It worked before my refactor" | Refactors are where silent behavior changes hide. Baseline → change → same evidence. |
| "The screenshot looks fine" | Check the states around it: error, empty, RTL/long-text overflow. |

## Per-project setup (once per repo)

Each project keeps a short `verify` section in its repo instructions: how to launch (one command), how to seed/reset data, the 3–5 critical flows, and where logs go. If it's missing, propose it as part of the first verification — the next agent inherits it.
