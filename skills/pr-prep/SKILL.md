---
name: pr-prep
description: Use before opening or updating a PR, or when the user says the work is ready for review, to run every applicable check through the agent - lint/complexity, architecture rules, related tests, verify-app evidence - and produce the PR evidence package. Not for code review itself (that is backend-pr-review / human review) and not a substitute for CI.
---

# PR prep - the agent runs everything

Goal: nothing reaches review unverified, and the human runs nothing by hand.
CI exists, but CI is the last line, not the first: catching it here is faster
and keeps review rounds for judgment, not for broken builds.

## Run, in order, scoped to the diff against the base branch

1. **Diff inventory.** `git diff --stat <base>...HEAD`. Classify: frontend,
   backend, GraphQL schema/operations, docs only. Docs-only diffs skip to step 6.
2. **Rules as code (changed files only).**
   - Frontend: ESLint on changed files (complexity/size/boundaries), `tsc --noEmit`.
   - Backend: Checkstyle + PMD on changed modules, ArchUnit tests.
   - GraphQL: codegen is up to date (regenerate, diff must be empty);
     schema breaking-change check if tooling exists.
   - A check whose tooling is not installed is reported as NOT RUN with the
     reason - never silently skipped, never claimed as passed.
3. **Related tests.** The same fast check the verify gate runs, then the
   module suite for touched modules. Full suite only if the diff touches
   shared/core code - otherwise pre-push/CI owns it.
4. **Verify the real surface.** Run the verify-app skill/agent on the changed
   slice: baseline, driven flow, states checked/not checked. Reuse gate
   evidence from this session instead of re-running what already passed.
5. **Corrections sweep.** Any correction made during this work that has no
   guardrail yet? Run `/correct` for it now, or list it as an open item in
   the PR body. Check `evals/corrections.log.md` for a repeat category.
6. **Evidence package.** Fill the PR template
   (`templates/pull-request-evidence.md`), cap ~40 lines: what changed,
   baseline vs after with counts, surface driven, not-checked list, risk,
   rollback, corrections added.

## Output - verdict first

- **READY** - every applicable check ran and passed; evidence attached.
- **NOT READY** - list each failing check with the smallest reproduction and
  the last relevant output lines. Fix and re-run only the failed checks.
- **BLOCKED** - exact blocker per check, what a human must do, expected result.

## Cost discipline

- Changed files/modules only. No full-repo lint, no full suite by default.
- Reuse gate/session evidence; never re-run a passing suite for ceremony.
- One pass, fix failures, re-run failures only. Max 2 full cycles, then
  report NOT READY with what remains.
- Output is the verdict + evidence, not a narration of every command.
