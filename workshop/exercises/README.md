# Brownfield exercises

Four Spring Boot exercises: two produced by the honest pipeline in Spike 6 ([results](../exercise-spike-results.md#spike-6-honest-pipeline-2026-12-03)), and the same two regrown as legacy code in Spike 7 ([results](../exercise-spike-results.md#spike-7-legacy-code-2026-12-08-to-2026-12-13)). Ticket, API and hidden checks are identical in both versions:

| Exercise | Folder | Ticket | Hidden checks | Start score |
|---|---|---|---|---|
| Task tracker | `tasks/` | Hand over a member's open work to a colleague | 20 | 6 / 20 |
| Library | `library/` | Fee waivers for members | 22 | 0 / 22 |
| Task tracker, legacy | `tasks-legacy/` | Same ticket, 354 main classes, 99 commits with 18 merges | 20 | 6 / 20 |
| Library, legacy | `library-legacy/` | Same ticket, 379 main classes, 99 commits with 18 merges | 22 | 0 / 22 |
| Task tracker, legacy, Spike 8 | `tasks-legacy/spike8/` | Rules-only ticket "Hand over a member's open tasks to another member", same `ex-start` | 23 | 6 / 23 |
| Library, legacy, Spike 8 | `library-legacy/spike8/` | Rules-only ticket "Fee waivers for members", same `ex-start` | 25 | 0 / 25 |

Spike 8 ([results](../exercise-spike-results.md#spike-8-rules-only-tickets-2026-12-17)) reuses the legacy `history.bundle` and `app/`. Its ticket is in `<d>-legacy/spike8/ticket.md`; its checks (with `impact.md` and `review.md`), solution and `rule-equivalence.md` are in `<d>-legacy/facilitator/spike8/`.

The exercise design source is the guideline, section [9.1 "The exercise"](../workshop-guideline.md#1-the-exercise-next-step-blocks-most-other-items).

## Layout

Each exercise folder has the same shape:

| Path | For | Contents |
|---|---|---|
| `history.bundle` | Participant | Git bundle of the brownfield repo: 24 commits after the seed, tags `ex-start`, `history-12`, `seed` |
| `ticket.md` | Participant | The exercise ticket |
| `app/` | Participant | Working copy of the start repo (`app/docs/api.md`, `app/README.md`, `app/src`, `app/pom.xml`) |
| `facilitator/` | Facilitator only | Hidden checks, reference solution, roadmap, seed, history report, earlier attempt |

**`facilitator/` holds the hidden checks and the solution. Remove it before handing out the exercise.**

Inside `facilitator/`:

| Path | Contents |
|---|---|
| `checks/` | `HiddenChecksTest.java`, `package.txt` (target package), `REVEAL.md` (what each check targets and why it is fair) |
| `solution/` | `solution.patch` (diff from `ex-start`), `solution.score.json`, `start-score.json`, `solution-report.json` |
| `roadmap/` | `tickets.md` (and `tickets-2.md` for tasks' second roadmap part) |
| `seed.bundle` | The tiny seed repo the history was grown from |
| `history-report.json` | Class, test, CPD and commit summary of the history |
| `attempt-1/` | Discarded first ticket and checks (kept for the record; see the spike, "Tickets and checks, attempt 1") |

The legacy folders (`tasks-legacy/`, `library-legacy/`) have the same shape, with these differences:

- `history.bundle` has 99 commits after the seed (38 units: tickets T01-T24 plus 14 life events, 18 `--no-ff` merges) and tags `ex-start`, `history-12`, `seed`; there is no `attempt-1/`.
- `facilitator/` also holds:

| Path | Contents |
|---|---|
| `timeline.json` | The 38 units: ticket or life event, persona, branch or not, number of commits |
| `complexity-report.json` | Seed and `ex-start` complexity (files, lines, interfaces, listeners, CPD, PMD) |
| `history-units.json` | Per unit: commits, retries, cost, minutes |

Note: `tasks/facilitator/attempt-1/` and `library/facilitator/attempt-1/` contain `exercise/ticket.md`, `checks/` and `solution/`. Do not hand these out either.

## How it was produced

Pipeline (Spike 6 method), one role per isolated session:

| Stage | Role | Output |
|---|---|---|
| S0 | Seed author | Tiny seed repo (tasks 9 classes, library 10) |
| S1 | Roadmap PM | Roadmap of PM-style tickets, in two parts |
| S2 | Developers | 24 commits, one fresh session per ticket, personas Careful / Rushed / New hire / Refactorer, round-robin |
| S3 | Exercise PM | One exercise ticket, written from the final repo's README and API doc (not the code) |
| S4 | Check author and solution author | Hidden checks, and a reference solution from a separate session |
| S5 | Run agents | 5 runs per cell (see section 7) |
| S6 | Scorer and audit | Scripts, not an LLM |
| S7 | Reporter | Results section in `workshop/exercise-spike-results.md` |

- **Model:** `github-copilot/claude-sonnet-5.5#medium` for every role and run.
- **Clean runs:** each session is its own `opencode run --standalone` process in its own folder, with a clean config (no skills, plugins, MCP servers, global instructions or `AGENTS.md`).
- **Isolation audit:** every session is exported and checked for tool calls outside its folder. Spike 6: 20 of 20 measured runs passed on the first attempt.
- **Human gates (all passed):** Moshe approved both seeds, extended both histories from 12 to 24 tickets, and approved the tickets and checks after a fairness rework.
- **Key rulings:**
  - Tickets name every brand-new endpoint once, with at most 8 rules.
  - Checks use only routes that appear in the ticket or in `docs/api.md`.
  - Rejection checks assert only "4xx and nothing changed", unless the ticket or a documented convention fixes the status code.
  - Tasks' history docs contain control characters (BEL, ESC) from a PowerShell string. They were kept as natural drift; the library docs are clean.

## Participant setup

Requirements: Java 21, Maven, Git.

```powershell
git clone <path-to>\history.bundle my-exercise
cd my-exercise
git checkout ex-start
```

- Check the tag names with `git bundle list-heads history.bundle`. Both bundles have `ex-start`, which is the start point. Repo root has `pom.xml`, `src/`, `docs/`.
- Build and test: `mvn test`.
- Corporate PKIX proxy: set the trust store for Maven first:
  ```powershell
  $env:MAVEN_OPTS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"
  ```
  The scorer sets the same option itself.
- Spring Boot: tasks 3.5.7, library 3.5.10.

## Facilitator: scoring a participant repo

### Hidden checks (manual)

1. Read `facilitator/checks/package.txt` (`com.example.tasktracker` for tasks, `com.example.library` for library).
2. Copy `facilitator/checks/HiddenChecksTest.java` into `src/test/java/<package path>/` of the participant repo.
3. Run `mvn test`. Each check is a JUnit test; count the passes out of 20 (tasks) or 22 (library).

### Scripted scoring

`workshop/exercise-lab/Measure-Run.ps1` defines `Measure-Run`. Dot-source it and call:

```powershell
. .\workshop\exercise-lab\Measure-Run.ps1
Measure-Run -Repo <repo> -ChecksDir <domain>\facilitator\checks -ExportPath <session-export.json> [-MavenTimeoutMinutes 15]
```

| Parameter | Required | Meaning |
|---|---|---|
| `-Repo` | yes | Repo to score |
| `-ChecksDir` | yes | Folder with `HiddenChecksTest.java` and `package.txt` |
| `-ExportPath` | yes | Session export JSON (cost, minutes) |
| `-MavenTimeoutMinutes` | no (15) | Maven timeout |

It writes `<repo>.score.json` next to the repo and returns the same object. Fields: `HiddenPassed`, `HiddenTotal`, `ExistingTests`, `ChangedCoverage`, `CpdBlocks`/`CpdDelta`, `PmdViolations`/`PmdDelta`, `LinesAdded`, `LinesRemoved`, `FilesTouched`, `Cost`, `Minutes`. It copies the repo to a scratch folder, so the repo is not changed.

### Baselines

| Repo | Hidden checks | Notes |
|---|---|---|
| Tasks, untouched `ex-start` | 6 / 20 | Checks 07, 08, 09, 10, 11 and 14 pass with no feature (they are "rejected, nothing changes" checks, and a missing route also returns 4xx) |
| Library, untouched `ex-start` | 0 / 22 | |
| Tasks, reference solution | 20 / 20 | Existing tests PASS, changed-code coverage 97.8 |
| Library, reference solution | 22 / 22 | Existing tests PASS, changed-code coverage 99.2 |
| Tasks legacy, untouched `ex-start` | 6 / 20 | Same six free checks as above |
| Library legacy, untouched `ex-start` | 0 / 22 | |
| Tasks legacy, reference solution | 20 / 20 | 666 tests pass, changed-code coverage 99.1 |
| Library legacy, reference solution | 22 / 22 | 699 tests pass, changed-code coverage 99.3 |

Tasks: a score of 6 out of 20 on the start code is the free baseline, not a participant result.

## What we learned (Spike 6)

Results per domain, median [min–max] over 5 runs per cell. "Real difference" follows the rule in section 7 of the spike.

### Tasks (hand over a member's open work)

| Metric | One-shot | Process | Real difference? |
|---|---|---|---|
| Hidden checks passed (of 20) | 20 [20–20] | 20 [20–20] | no |
| Existing tests | PASS ×5 (a first scoring of run 1 failed, see audit) | PASS ×5 | no |
| Tests in the repo after the run | 31 [31–32] | 35 [35–35] | **yes** |
| Coverage of changed classes, % | 97.8 [96.7–97.8] | 97.8 [97.8–98.1] | no |
| CPD blocks (Δ vs `ex-start`) | 1 [1–1] (Δ 0) | 1 [1–1] (Δ 0) | no |
| PMD violations (Δ) | 10 [10–10] (Δ 0) | 10 [10–10] (Δ 0) | no |
| Lines added | 95 [79–107] | 182 [174–183] | **yes** |
| Lines removed | 0 [0–1] | 1 [0–3] | no |
| Files touched | 3 [3–4] | 5 [4–5] | **yes** (ranges overlap; median gap 2 > range 1) |
| Cost, USD | 0.074 [0.059–0.101] | 0.147 [0.138–0.181] | **yes** |
| Wall time, min | 1.70 [1.20–1.99] | 2.67 [2.13–5.47] | **yes** |
| Total tokens | 182,693 [150,401–286,414] | 610,331 [472,107–749,233] | **yes** |
| Output tokens | 5,164 [3,455–7,129] | 8,830 [7,911–9,098] | **yes** |

### Library (fee waivers)

| Metric | One-shot | Process | Real difference? |
|---|---|---|---|
| Hidden checks passed (of 22) | 22 [22–22] | 22 [22–22] | no |
| Existing tests | PASS ×5 | PASS ×5 | no |
| Tests in the repo after the run | 53 [52–54] | 61 [59–66] | **yes** |
| Coverage of changed classes, % | 99.2 [99.2–99.2] | 99.5 [99.5–99.5] | **yes by the rule, but 0.3 points** |
| CPD blocks (Δ vs `ex-start`) | 0 [0–0] (Δ 0) | 0 [0–0] (Δ 0) | no |
| PMD violations (Δ) | 10 [10–10] (Δ 1) | 10 [10–10] (Δ 1) | no |
| Lines added | 252 [235–265] | 402 [357–454] | **yes** |
| Lines removed | 2 [2–4] | 11 [4–13] | no (median gap 9 = range 9) |
| Files touched | 6 [5–6] | 6 [6–7] | no |
| Cost, USD | 0.105 [0.083–0.171] | 0.227 [0.163–0.263] | **yes, by the median-gap rule only** (ranges overlap) |
| Wall time, min | 2.04 [1.74–3.83] | 3.08 [2.38–4.90] | no |
| Total tokens | 388,302 [282,672–646,860] | 705,671 [479,415–858,100] | no (ranges overlap; gap 317,369 < range 378,685) |
| Output tokens | 6,702 [5,484–10,373] | 14,378 [10,870–17,997] | **yes** |

### Findings

1. **No correctness gap.** All 10 tasks runs scored 20 / 20 and all 10 library runs 22 / 22. One-shot and process cannot be told apart on hidden checks.
2. **Process does more and costs about twice as much.** It adds 1.6× (library) to 1.9× (tasks) as many lines, ends with more tests, and costs 2.0× (tasks) and 2.2× (library) the one-shot median.
3. **PMD and CPD cannot see a difference.** PMD is 10 in all 20 runs; CPD is constant per domain (tasks 1, library 0). "No difference" means "not measurable with this instrument", not "equal quality".
4. **Changed-code coverage is dominated by existing code.** The library 99.2 vs. 99.5 gap is correct under the rule but practically meaningless.
5. **Tasks checks have a free baseline:** 6 of 20 pass on `ex-start`.
6. **Wall time** differs in tasks (1.7 vs. 2.7 min), not in library.
7. **Likely cause of the ceiling:** the tickets name their own touchpoints (for example, the library ticket lists where the balance is used and the expired-member and removal cases). This result is about implementing a spelled-out ticket, not about finding collisions. The data cannot say what happens with tickets that do not name their touchpoints; this spike did not test that.

The spike makes no recommendation. Next steps are for Moshe and the builder to decide from this data.

Known residuals (from the spike): run folder names revealed the cell; the tasks `REVEAL.md` "Targets" column is generic; library checks depend on one status code (17 of 22 assert 201); 19 of 20 runs passed existing tests on the first scoring (one anomaly, not reproduced).

Total spike cost: $9.54 of the $50 cap (tasks $4.19, library $5.36, including discarded attempts).

## What we learned (Spike 7: legacy code)

Same ticket, API and checks, same model, 5 runs per cell, on codebases 7-30x larger (details and tables: [results](../exercise-spike-results.md#spike-7-legacy-code-2026-12-08-to-2026-12-13)). Median over 5 runs, one-shot / process.

| | Tasks legacy | Library legacy |
|---|---|---|
| Hidden checks | 20 / 20 in all 10 runs | 22 / 22 in all 10 runs |
| Cost, USD | 0.140 / 0.372 | 0.217 / 0.950 |
| Lines added | 240 / 497 | 496 / 1,600 |
| Files touched | 9 / 18 | 23 / 44 |
| Wall time, min | 5.45 / 5.55 (no real difference) | 3.19 / 9.06 |
| Coverage of changed classes, % | 100 / 100 | 94.3 / 99.3 |

- The ceiling is still there: all 20 runs scored full marks, as in Spike 6.
- Cost, lines and files grew with the code; the process-to-one-shot cost ratio went from 2.0x to 2.7x (tasks) and from 2.2x to 4.4x (library).
- CPD does not separate the cells; PMD does only in tasks.
- The ticket still names its touchpoints, so the data says nothing about tickets that do not.
- Spike 7 total cost: $55.49 of the $60 cap (raised from $40.46). No recommendation.

## What we learned (Spike 8: rules-only tickets)

Same legacy code, model and prompts as Spike 7; new tickets that state rules but not where they apply, and new checks from an impact analysis of the code (details: [results](../exercise-spike-results.md#spike-8-rules-only-tickets-2026-12-17)). Median over 5 runs, one-shot / process.

| | Tasks legacy | Library legacy |
|---|---|---|
| Hidden checks | 23 / 23 in all 10 runs (start 6) | 25 / 25 in all 10 runs (start 0) |
| Checks dropped by the reviewer | 0 | 0 |
| Cost, USD | 0.162 / 0.455 (2.8x) | 0.254 / 0.877 (3.5x) |
| Lines added | 254 / 556 | 598 / 1,422 |
| Files touched | 10 / 16 (no real difference) | 24 / 40 |
| Wall time, min | 2.92 / 7.12 | 5.06 / 7.78 (no real difference) |
| Coverage of changed classes, % | 100 / 99.1 | 95.7 / 99.2 |

- The ceiling persists: all 20 runs scored full marks.
- Checks now target touchpoints the ticket does not name (tasks: overdue, workload and count reports, capacity; library: member summary and list, `blocked` flag, checkout, later fees). Every run passed them.
- The check author found these touchpoints in an impact analysis of the code; they are documented in `docs/api.md` and the README of the start repo. The spike does not test which of these explains the result.
- All 10 library runs lock the member (`getForUpdate`) when recording a waiver, as payments do.
- Residuals: the reviewer dropped 0 of 48 checks; the library ticket has no `GET` for waivers and leaves out expired members; tasks still has 6 free checks.
- Spike 8 total cost: $12.01 of the $35 cap. No recommendation.

## Regenerating or re-running

Harness: `workshop/exercise-lab/`. Scripts are dot-sourced libraries with functions; the header comments in each script describe its layout.

| Script | Entry points | Purpose |
|---|---|---|
| `Invoke-Stage.ps1` | `Invoke-SeedStage`, `Invoke-RoadmapStage`, `Invoke-HistoryStage` (`-Resume`), `Invoke-ExerciseTicketStage`, `Invoke-CheckStage`, `Invoke-SolutionStage` | Stages S0–S4. Each takes `-Domain tasks\|library` and `-LabRoot` (default `C:\Users\moshemoa\exercise-lab`). Paid LLM calls |
| `Invoke-MeasuredRuns.ps1` | `Invoke-MeasuredRuns -Domain -Cell oneshot\|process [-Count 5] [-Numbers] [-RunsRoot]` | S5 runs and scoring. Default runs root `C:\Users\moshemoa\exercise-runs`. Paid LLM calls; skips finished runs |
| `Get-CellSummary.ps1` | `Get-CellSummary -ScoreFiles <files>`, `Compare-Cells $A $B` | Median and min–max per metric; applies the real-difference rule |
| `Budget.ps1` | `Get-SpentCost -ExportDir`, `Request-Budget`, `Complete-Budget` | $50 cap, from session exports |
| `Measure-Run.ps1` | `Measure-Run` | Scores one repo (section 5) |
| `Test-RunIsolation.ps1` | Audit | Fails a session that touches paths outside its folder |

Outputs: stage outputs under `C:\Users\moshemoa\exercise-lab\<domain>\` (`seed\`, `roadmap\`, `history\`, `exercise\`, `checks\`, `solution\`, `exports\`); runs under `C:\Users\moshemoa\exercise-runs\<domain>\` (`<cell>-<n>\`, `<cell>-<n>.score.json`, `<cell>-<n>.run.json`).

Tests (Pester 5.5+):

```powershell
# Fast: every file in its own process, in parallel, without tests tagged Slow (real Maven builds)
workshop\exercise-lab\tests\Run-Tests.ps1 -Fast

# Full: also the Slow tests
workshop\exercise-lab\tests\Run-Tests.ps1

# One file, tuned parallelism
workshop\exercise-lab\tests\Run-Tests.ps1 -Path workshop\exercise-lab\tests\Budget.Tests.ps1 -ThrottleLimit 4
```

The runner skips `Invoke-CleanRun.Tests.ps1` and refuses to run it. Do not run `Invoke-CleanRun.Tests.ps1` casually: it makes paid LLM calls (about $0.03 per run of the suite).

### Before a re-run

Harness fixes the Spike 6 report listed (not a workshop recommendation). Done in the Spike 7 branch, before the Spike 7 runs:

- [x] Neutral run folder names that do not reveal the cell.
- [x] A tool allowlist in the audit, not only a list of forbidden tools.
- [x] Fail a run whose session outcome is not `succeeded`.
- [x] Per-check start scores in the scorer.
- [x] Tokens in the scorer.
- [x] Build the report tables from `summary.json` by script (`Export-ReportTables`).
- [x] A portable scorer test fixture.
- [x] Clear `FETCH_HEAD` and the reflog in run clones.
- [x] Fix route extraction for qualified `MockMvcRequestBuilders.get(...)` and `request(HttpMethod...)` forms.
- [x] Restrict reads of tool spill files.

Spike 7 setup: `Use-LegacyProfile.ps1` switches the pipeline to the legacy prompts, timeline, limits and lab root (`C:\Users\moshemoa\exercise-lab-legacy`, runs in `exercise-runs-legacy`). `Invoke-LegacyHistory.ps1` / `Invoke-LegacyStages.ps1` run the timeline (`-Resume` continues a stopped history). `Export-ExerciseFolder` writes the `*-legacy/` folders.

## Decisions and context (for a new session)

### Start here

A new session should read, in order:

1. This README.
2. `workshop/exercise-spike-results.md` (all spikes; Spike 6 = honest pipeline).
3. `docs/superpowers/specs/2026-12-03-exercise-honest-spike-design.md`.
4. `docs/superpowers/specs/2026-12-17-exercise-rules-only-ticket-spike-design.md` (Spike 8).
5. `workshop/workshop-guideline.md` (§"9. Open items → 1. The exercise").

### Owner preferences (Moshe)

- Model for all exercise roles and runs: `github-copilot/claude-sonnet-5.5#medium` ("not more not less"). Opus and Laguna are not used.
- Fair exercise: no tricks, no stakeholder-only knowledge ("I don't want to hack the participants").
- Honest spikes: no agent may see the design, hints, checks or solutions.
- Questions to Moshe: grill-me style (`skills/grill-me/skill.md`). One question at a time, each with a recommended answer.
- Score on correctness, coverage, duplication and cost. Both domains, 5 runs per cell. Cost cap $50; $9.54 spent in Spike 6.
- Both domains (task tracker, library) are still candidates. None chosen.
- Report data only; no recommendation beyond the data (spec D11).

### Human gate decisions

1. **Seeds:** both approved.
2. **Histories:** the first 12 tickets were judged too small. Extended with a second roadmap to 24 tickets, then approved.
3. **Tickets and checks:** the first attempt was rejected in review as unfair (unnamed routes, fixed 409s, shape discovery). Rerun from scratch under Rulings 10–13, then approved. The first attempt is kept in `facilitator/attempt-1/`.

### Rulings (with cost if wrong)

| # | Ruling | Cost if wrong |
|---|---|---|
| 1 | Fix rounds continue a session by id (`--session <id>`), never `--continue` (unsafe in parallel). | Small refactor |
| 2 | Budget reservations return an id; `Complete-Budget` takes it. | Trivial |
| 3 | No bash (WSL blocked); use PowerShell equivalents. | None |
| 4 | Cost is counted from one export per session, overwritten when the session is continued (same Title). | Double counting; caught by test |
| 5 | Agent TEMP/TMP = `<run>\.tmp`; the audit no longer allows system TEMP. | Hardcoded temp path gets flagged and re-run |
| 6 | Three old-spike exports stay flagged: they really wrote outside their folder. | None |
| 7 | The audit ignores tool calls that never executed; a lone "/" in shell text is not a path. | Failed outside read unflagged; no content leaked |
| 8 | A stopped history resumes from the last committed ticket in a fresh session. | Ticket done twice; only the committed one counts |
| 9 | Second roadmap (T13–T24) is written from the current README/`api.md`. Personas continue by ticket index. Old `ex-start` renamed `history-12`. | ~$3 |
| 10 | Prompts paste docs literally (single-pass replace). | None |
| 11 | Tickets must name each new endpoint (API notes) and have ≤ ~8 rules. | Likely cause of the ceiling |
| 12 | Checks may call only routes in the ticket or `docs/api.md`. Rejections assert any 4xx and no state change. No request-shape guessing. | Fairness, at the cost of check difficulty |
| 13 | Ticket, checks and solution rerun from scratch for both domains; old outputs kept. | ~$2 |
| 14 | Control characters in the tasks history docs (written by an S2 developer through a PowerShell string) kept as natural doc rot. | Runs read slightly garbled docs; ~$0.35 plus history redo to repair |
| 15 | Token counts are taken from session exports in the report, not stored by the scorer. | None |

### Practical gotchas

- Maven needs `$env:MAVEN_OPTS='-Djavax.net.ssl.trustStoreType=Windows-ROOT'` (PKIX errors otherwise).
- No bash/WSL; use PowerShell 7.
- Pester 6.2 is installed: `Import-Module Pester -MinimumVersion 5.5`.
- `workshop/exercise-lab/tests/Invoke-CleanRun.Tests.ps1` makes paid LLM calls. Exclude it from routine runs. Other suites: 256 pass.
- `workshop/exercise-lab/prompts/*.md` are pinned to LF in `.gitattributes`. The frozen one-shot and process prompts must stay byte-identical to spec §4.2.
- Generated working data lives outside the repo:
  - `C:\Users\moshemoa\exercise-lab` (also `exports\` and `scores\summary.json`).
  - `C:\Users\moshemoa\exercise-runs` (20 measured runs and `*.score.json`).
- Run folder names (`oneshot-N` / `process-N`) leaked the cell to the model via the system prompt in Spike 6. Spike 7 uses neutral names.
- Spike 7: git is slow under Defender (the library history took about 14 h of wall time, with restarts).
- Spike 7: a machine restart kills background agents. Resume a history with `-Resume`; re-run a killed measured run after deleting its partial folder; remove stale entries from `exports\reservations.json` (no timestamps; judge by restart time).
- Spike 7 load order: dot-source `Invoke-Stage.ps1`, then `Invoke-MeasuredRuns.ps1`, then `Use-LegacyProfile.ps1`. `Invoke-MeasuredRuns.ps1` re-dot-sources `Invoke-Stage.ps1` and resets the default lab root to the Spike 6 lab; always pass `-LabRoot` too.
- Spike 7 budget: the profile sets the cap to $40.46; Spike 7 was run with `$script:BudgetCapUsd = 60` (ruling R12).
- Run the tests with `workshop\exercise-lab\tests\Run-Tests.ps1` (`-Fast` skips the Maven ones), not plain `Invoke-Pester`.
- Spike 7 working data: `C:\Users\moshemoa\exercise-lab-legacy` (also `scores\`, `exports\`) and `C:\Users\moshemoa\exercise-runs-legacy`.

### Open next step

Spikes 6, 7 and 8 all hit the ceiling (all 60 runs full marks). Spike 7 changed the code; Spike 8 also changed the ticket to rules only, with checks on touchpoints the ticket does not name, and every run still passed. In Spike 8 the touchpoints are documented in `docs/api.md` and the README. What to vary next is open; Moshe has not decided yet. The results report data only.
