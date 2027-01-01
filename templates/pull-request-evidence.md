<!-- PR evidence template. Copy to .github/pull_request_template.md in a project.
     Keep it short: evidence, not essays. Cap the whole PR body at ~40 lines. -->

## What changed
One or two sentences. Link the spec/plan if one exists.

## Evidence
- Baseline: command + result before the change.
- After: command + result (test counts, not "tests pass").
- Real surface driven: flow/request, states checked (loading/error/empty/success,
  denied/invalid where relevant), screenshot or response excerpt.
- Not checked: named explicitly, with why.

## Risk
- What could break, and what would we see first?
- Rollback: how, in one line.

## Corrections
- Any `/correct` guardrail added in this PR, and where it lives.
