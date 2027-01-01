# Measurement layer

No eval existed before this layer. Measurement starts from data the framework
already produces, not from a benchmark suite built in the abstract.

## Sources (already on disk)

1. **Verify-gate logs** - `.claude-dev/tracking/<session>/` in each project:
   `edited-files.log`, `gate-history.log` (append-only blocks),
   `verified.log` (latest evidence only; a later pass overwrites it).
   `node <toolkit>/hooks/gate-stats.mjs <projectDir>` aggregates them.
   The tracking directory is gitignored and per machine.
2. **Corrections log** - `evals/corrections.log.md` in this repo (`$env:AI_TOOLKIT`), one line per `/correct` from any project:
   date, category, guardrail level. Clusters = rules set too low.
3. **PR outcomes** - review rounds per PR, defects found after merge.

## Metrics that matter (weekly, 5 minutes)

| Metric | Source | Healthy direction |
|---|---|---|
| Gate block rate (blocks / sessions with code edits) | gate-stats | down, but never zero for long (zero = gate too weak or bypassed) |
| Repeat correction categories | corrections log | no category 3+ times without escalation |
| Review rounds per PR | GitHub | down |
| Escaped defects (found after merge) | issues/commits | down |
| Cost per merged slice (tokens + wall time, sampled) | harness usage | flat or down as guardrails rise |

## Golden tasks (the eval proper)

`evals/tasks/` holds 5-10 representative tasks: a vertical slice, a bug fix
with reproduction, a refactor under house rules, a GraphQL change end to end.
Each task file states: prompt, starting state, acceptance checks (scripted
where possible), and what a good evidence package looks like.

Run them when a framework layer changes (new skill, gate change, model swap),
not on a schedule. Score with `evals/scorecard.md`: pass/fail per acceptance
check, corrections needed, gate blocks, tokens, wall time. Compare against the
previous run of the same task - never against an absolute ideal.

Rules:
- A task that always passes is retired; a task that always fails is broken.
- Add a golden task only from a real failure (corrections log), never invented.
- Judge output by acceptance checks and evidence, not by style preference.
