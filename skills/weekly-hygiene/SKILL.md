---
name: weekly-hygiene
description: Use once a week (agent-run, on request) for the slow checks that must never sit in the gate - dead code, dependency boundaries, flaky tests, gate stats. Not per-PR; pr-prep owns that.
---

# Weekly hygiene - agent runs, human reads one page

Run in order, report one page, fix nothing without approval except
quarantine bookkeeping:

1. **Gate stats** - `node hooks/gate-stats.mjs` on the tracking dir.
   Block rate trending up = guardrails or guidelines need work, not agents.
2. **Corrections** - tail `evals/corrections.log.md`; any category at 3+
   must escalate a level (see /correct). Propose the escalation.
3. **Dead code / boundaries** - knip (frontend) and dependency-cruiser if
   installed; backend: unused-code reports from PMD. Report counts and the
   top 5, not the full dump. NOT RUN with reason if tooling is absent.
4. **Flaky tests** - any test that failed then passed without a code change
   this week gets quarantined same day: owner + expiry date in the test
   name/issue, gate treats quarantined as inconclusive, never as pass.
   Expired quarantines are reported first.
5. **Scorecard** - update `evals/scorecard.md` one row: date, gate blocks,
   pr-prep verdicts, corrections, one tuning change for next week.

Cost cap: one agent run, report under 60 lines. If it grows, cut checks.
