---
name: weekly-hygiene
description: Use once a week (agent-run, on request) for the slow checks that must never sit in the gate - dead code, dependency boundaries, flaky tests, gate stats. Not per-PR; the pr skill owns that. This is the weekly measurement run from docs/measurement.md, not an extra one.
---

# Weekly hygiene - agent runs, human reads one page

Run per project, in order, report one page, fix nothing without approval
except quarantine bookkeeping:

1. **Gate stats** - `node "$env:AI_TOOLKIT/hooks/gate-stats.mjs" <projectDir>`.
   The argument is the project root, not the tracking dir; the script reads
   `<projectDir>/.claude-dev/tracking/*/`. Tracking is per machine.
   Block rate trending up = guardrails or guidelines need work, not agents.
2. **Corrections** - tail `$env:AI_TOOLKIT/evals/corrections.log.md`; any
   category at 3+ must escalate a level (see /correct). Propose the escalation.
3. **Dead code / boundaries** - frontend: `npx --no knip` and
   `npx --no depcruise` only if the project has them installed (nothing is
   installed globally; `--no` never downloads). Backend: PMD unused-code
   rules from `$env:AI_TOOLKIT/bin/pmd`. Report counts and the top 5, not the full dump.
   NOT RUN with reason if tooling is absent.
4. **Flaky tests** - a test that failed then passed with no code change this
   week goes into `.verify-quarantine` at the project root, same day:
   `<TestName> <owner> <YYYY-MM-DD expiry>`. The verify gate excludes it and
   reports the check inconclusive, never pass; past expiry it runs again.
   Report expired entries first.
5. **Week log** - one line in the task queue's Week log: sessions used,
   gate blocks, pr NOT READY rate, corrections, one tuning change.

Cost cap: one agent run, report under 60 lines. If it grows, cut checks.
