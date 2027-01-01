# Cost budget

Hard requirement: framework additions must not lengthen development by an
order of magnitude - or anywhere near it. Every layer carries a budget, a
cap, and a kill criterion. If a layer cannot pay for itself inside its
budget, it gets tuned down or removed, however good it sounds.

## Budget per layer

| Layer | When it spends | Cap | Typical cost |
|---|---|---|---|
| Verify gate (fast check) | Session stop after code edits | 90 s script time, 0 model calls on pass, max 2 blocks | Seconds; one short fix cycle when it catches something |
| Full suite | `git push` only | Existing suite time, `--no-verify` escape | Zero during development |
| `/correct` | Only when a correction actually happens | One guardrail, evidence <= 30 lines | 2-5 min, replaces re-explaining the same correction forever |
| Rules as code (ESLint/Checkstyle/PMD/ArchUnit) | Changed files in gate/CI | Incremental only; never full-repo lint in the dev loop | Sub-second to seconds; zero tokens (and deletes prose rules, saving tokens every load) |
| Measurement (weekly) | Once a week, via `weekly-hygiene` | 5 min, script-aggregated, report <= 60 lines | 5 min/week |
| Session protocol | Session open/close | Read plan/handoff only, write one handoff line; no baseline run, no log tails | Seconds; replaced `/dev-docs-update` |
| `pr` phase 2 | Once per PR | One fresh subagent, reads diff once, re-runs nothing | One short run per PR |
| Flaky quarantine | Gate run in a project with `.verify-quarantine` | Adds exclude args only; expiry forces the test back | Zero |
| Golden-task evals | Only when a framework layer or model changes | 5-10 tasks, scripted checks | One run per change, not per task, not scheduled |
| Guideline skills | Loaded by task | Local rules only; generic content deleted | Net negative: trimmed skills cost fewer tokens than before |

## Rules that keep it cheap

1. **Scripts before models.** Anything a script can check costs zero tokens.
   Model verification is reserved for driving the real app.
2. **Changed slice only.** Lint, tests, and verification scope to what changed.
   Full-repo anything belongs in CI/nightly, never in the stop gate.
3. **Evidence is capped.** 30 lines, reuse test output already produced.
4. **No new ceremony per task.** Correction and measurement spend only on
   events (a correction, a framework change), not on every slice.
5. **Every addition deletes something.** A script rule deletes its prose line.
   A new skill must name what it replaces. Net context load must not grow.
6. **Escape hatches stay.** `VERIFY_GATE=off`, `git push --no-verify`, warn
   before error. A gate people bypass silently is worse than no gate.

## Kill criteria (measured, see docs/measurement.md)

- Gate block rate stays high while escaped defects do not drop -> the checks
  are wrong, not the developers. Tune or remove the noisy check.
- A lint rule fires mostly on legacy code -> baseline it or scope it to
  changed files; never let it tax every session.
- `/correct` guardrails accumulate but repeat corrections do not drop ->
  levels are too low; escalate or stop adding prose.
- Weekly measurement takes > 15 min -> automate or cut metrics.
- Golden tasks never change a decision -> retire them.

Target: total framework overhead under ~10% of development time, trending
down as guardrails replace review rounds. Anything trending toward 2x is a
defect in the framework, treated like a defect in the product.

## Who runs what

Everything runs through the agent, not by hand. The human's only jobs are
decisions: approving guardrails, merging, tuning thresholds.

| Check | Runner | When |
|---|---|---|
| Fast check (related tests, typecheck) | Verify-gate script, automatic | Agent tries to stop after code edits |
| Lint/complexity, Checkstyle/PMD, ArchUnit | Agent via `pr` skill phase 1 (changed files/modules) | Before PR |
| Verify real surface | Agent via verify-app skill/agent | Before PR (reuses gate evidence) |
| Corrections sweep | Agent via `/correct` inside `pr` phase 1 | Before PR |
| Evidence package | Agent via `pr` skill + PR template | Before PR |
| Full suite | Pre-push script, then CI | Push / PR |
| Gate stats + weekly metrics | Agent via `weekly-hygiene` | Weekly, 5 min |
| Golden-task evals | Agent, on framework/model change | Event-driven |

CI remains the independent last line. The `pr` skill exists so CI and reviewers
rarely find what the agent could have caught in seconds.
