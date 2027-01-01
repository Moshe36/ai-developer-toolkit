---
description: Turn a correction into a permanent rule at the highest enforceable level
argument-hint: What the agent did wrong and what it should do instead (or leave empty to use the last correction in this session)
---

A correction was made: $ARGUMENTS

Do not just apologize and move on. Convert it into a permanent guardrail.

## Process

1. **State the failure precisely.** One sentence: what the agent did, what was expected, and the evidence (file, diff, output). If this is a one-off preference with no recurrence risk, say so and stop - not every correction deserves a rule.
2. **Classify it.** Architecture violation / house-rule violation / missing verification / wrong assumption / style. Name the category; it decides the level below.
3. **Pick the highest enforceable level** (in this order, never skip a level that can express it):
   1. **Architecture** - make the wrong thing impossible (module boundary, type, API shape).
   2. **Automated check** - lint rule (ESLint), ArchUnit/Checkstyle/PMD rule, unit/architecture test, verify-gate check. Runs in CI or the gate, zero model calls.
   3. **Skill/rule text** - one line in the relevant guideline skill, phrased as a Never/Always with the reason. Only for judgment calls a script cannot decide.
   4. **Human review** - last resort; note it in the PR template checklist.
4. **Propose the smallest diff** that implements that level, plus where it lives. Show it. Wait for approval before applying anything that changes shared rules, lint config, or CI.
5. **Prove it bites.** Show the new check failing on the original mistake (or a minimal reproduction) and passing on the corrected code. A rule that never failed on the real failure is decoration.
6. **Log it.** Append one line to `$env:AI_TOOLKIT\evals\corrections.log.md` (the toolkit repo, never the current project): date, project, category, level chosen, where the guardrail lives. This log is the raw material for measurement.

## Rules

- One correction = one guardrail. No bundling, no opportunistic refactors.
- Prefer deleting a prose rule when a script now enforces it.
- If the same category appears 3 times in the log, the level was too low - escalate it.
- Never add a rule the agent could already guess; house rules only.
