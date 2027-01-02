---
name: pr
description: Use when a branch is ready for review and a PR must be prepared, created or updated. Phase 1 (this session) runs every check through the agent; phase 2 (fresh subagent/session) writes the PR for a human reviewer with a business visualization and a decision review. Humans review, approve and merge; the agent never approves its own PR. Not for code review itself.
---

# PR - prove it, then present it

## Phase 1 - Prove (current session, agent runs everything)
CI is the last line, not the first. Scoped to the diff against base:
1. Diff inventory; classify frontend/backend/GraphQL/docs-only.
2. Rules as code on changed files/modules: ESLint+tsc, Checkstyle/PMD/
   ArchUnit, GraphQL codegen up to date. Missing tooling = NOT RUN with
   reason, never silently skipped, never claimed passed.
3. Related tests; module suite for touched modules; full suite only for
   shared/core diffs (pre-push/CI own the rest).
4. Verify the real surface via verify-app; reuse gate evidence.
5. Corrections sweep: unfenced corrections go through `/correct` now or
   are listed as open items.
Verdict: READY / NOT READY (smallest repro per failure) / BLOCKED.
Max 2 cycles, re-run failures only. Not READY = stop, no phase 2.

## Phase 2 - Present (fresh subagent/session, mandatory)
The session that wrote the code remembers intent, not the diff. Spawn a
fresh subagent (or new session) with ONLY: branch name, base, phase-1
evidence. It reads the branch cold and writes the PR:
1. Business change: behavior before -> after, who feels it. No user-visible
   change = say so, name the risk, invent no value.
2. ONE primary visual: Mermaid flow (behavior), ER/field table (schema),
   real-surface screenshots (UI), decision table (logic), module map
   (refactor). A diagram restating file names is decoration; delete it.
3. Decision review: the unit of review is decisions, not lines. List only
   significant decisions (max 5), each as: decision / alternatives rejected
   and why / who decided (human, agent, or existing default) / how to undo.
   A decision the diff makes silently (new dependency, schema or API shape,
   changed default, deleted behavior) still counts - surface it. No
   significant decision = say so in one line; invent none. The human
   approves the decisions; severe findings from phase 1 still block
   approval regardless.
4. Reviewer guide: start here, 1-3 risky files, ignore generated/mechanical,
   open questions only a human owns.
5. Create/update PR as draft, body cap ~60 lines plus visual:
   What changes / Visual / Decisions / Evidence / Risk & rollback /
   Reviewer guide.

## Cost discipline
Changed files only; reuse evidence/screenshots; phase 2 reads diff once,
re-runs nothing. On new commits, update only touched sections.
