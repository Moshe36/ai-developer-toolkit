# Correction layer

Every correction the human makes is a defect in the harness, not just in the
output. The `/correct` command converts it into a guardrail at the highest
enforceable level:

architecture > automated check (lint / ArchUnit / test / gate) > skill text > human review

## Rules as code

Prose rules cost tokens on every load and are followed probabilistically.
Script rules cost zero tokens and are followed deterministically. Whenever a
house rule is mechanical, it belongs in a script, and the prose line gets deleted.

Rules live in `templates/` and run from the toolkit against any project
(`pr` skill phase 1, step 2), so no project changes while they are under construction.
Setup installs PMD and Checkstyle into `bin/` and ESLint into
`templates/node_modules`, and sets `AI_TOOLKIT` to the repo path.

- `eslint.config.mjs` + `eslint.house-rules.mjs` - complexity, function/file
  size, nesting depth, parameter count, `any`, index keys, generated hooks in
  components. `eslint.house-rules.mjs` alone is the fragment a team merges later.
- `checkstyle-house-rules.xml` + `pmd-house-rules.xml` - the same budget for Java;
  PMD adds cognitive complexity and god classes.
- `ArchUnitHouseRules.java` - architecture tests: features meet only through
  services, infrastructure never imports features, controllers never reach
  repositories/clients/stores, `E*` enums, no field injection. Legacy-heavy
  rules are wrapped in `freeze()` (baseline, fail only on new violations).
  ArchUnit needs the project's classpath, so it is copied in when a team adopts it.

Handing rules to teams is a ratchet, never a big bang: enable on changed files first
(lint-staged / gate fast check), fix or baseline existing violations, then
widen. A rule that floods the team with legacy warnings gets disabled and
takes the good rules down with it.

## Complexity budget (starting point, tune from data)

| Metric | Warn | Error | Rationale |
|---|---|---|---|
| Cyclomatic complexity / function | 10 | 15 | above this, agents and humans both misread control flow |
| Cognitive complexity / function | 15 | 25 | nesting is what actually breaks comprehension |
| Lines / function | 60 | 100 | vertical slices stay reviewable |
| Lines / file | 400 | 600 | feature files, not god files |
| Nesting depth | 3 | 4 | early returns over pyramids |
| Parameters | 4 | 6 | beyond this, introduce a parameter object/record |

These numbers are a starting budget, not truth. The measurement layer
(`docs/measurement.md`) exists to tune them from real correction data:
if corrections cluster below a threshold, lower it; if a rule only fires on
code nobody touches, it is noise.
