# Spike 8: Rules-Only Ticket Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Measure one-shot vs process on the Spike 7 legacy code with exercise tickets that state rules but not where
they apply, and checks derived from a code impact analysis.

**Architecture:** A new lab root `C:\Users\moshemoa\exercise-lab-spike8` gets a clone of each legacy `history` repo.
A new `Use-Spike8Profile.ps1` (on top of a fixed `Use-LegacyProfile.ps1`) swaps in the S3 and S4 prompts and a
touchpoint ticket gate. A new reviewer stage drops unfair checks. The existing stage functions
(`Invoke-ExerciseTicketStage`, `Invoke-CheckStage`, `Invoke-SolutionStage`, `Invoke-MeasuredRuns`) then run unchanged
with `-LabRoot`/`-RunsRoot`.

**Tech Stack:** PowerShell 7, Pester 5.5+, opencode CLI, Maven, Java 21/Spring Boot (exercise repos).

**Spec:** `docs/superpowers/specs/2026-12-17-exercise-rules-only-ticket-spike-design.md`

## Global Constraints

- Model `github-copilot/claude-sonnet-5.5#medium` for every LLM role and run.
- Frozen `prompts/oneshot.md` and `prompts/process.md` stay byte-identical.
- Spike 6 and Spike 7 lab and run folders are read-only. New outputs go to `C:\Users\moshemoa\exercise-lab-spike8` and `C:\Users\moshemoa\exercise-runs-spike8`.
- Budget: soft target about $25. Hard stop `$script:BudgetCapUsd = 35` in the Spike 8 profile (Spike 8 exports only).
- Run tests via `workshop\exercise-lab\tests\Run-Tests.ps1` (`-Fast` during tasks). Never run `Invoke-CleanRun.Tests.ps1`.
- `$env:MAVEN_OPTS='-Djavax.net.ssl.trustStoreType=Windows-ROOT'`. No bash. Run long stages in the background and resume after restarts.
- No agent role may see the Spike 6/7 tickets, checks, REVEAL or solutions, or this spec or plan.
- Commits: `<type>: <subject>` ≤ 50 chars.

## Review Focus

1. A profile loaded in any order: the Spike 8 values hold after `Invoke-MeasuredRuns.ps1` is dot-sourced later (Task 1 test).
2. The commit-message turn stages or commits extra edits: the committed tree equals the gated snapshot (Task 1 test).
3. A denylist term inside a longer word or in another case (e.g. "Summary", "summaries"): the gate matches whole words, case-insensitively, plural `s` included (Task 2 test).
4. Reviewer output missing a row, or with an unknown verdict: the stage fails and does not treat the check as fair (Task 3 test).
5. Every check dropped, or fewer than 15 left: the stage stops with a clear error, so no run uses an empty check file (Task 3 test).

---

### Task 1: Harness leftovers

**Files:**
- Modify: `workshop/exercises/README.md` (line with "7-29x" → "7-30x")
- Modify: `workshop/exercise-lab/Use-LegacyProfile.ps1` (top: dot-source `Invoke-Stage.ps1` and `Invoke-MeasuredRuns.ps1` once, unless already loaded; set `$script:DefaultRunsRoot = 'C:\Users\moshemoa\exercise-runs-legacy'`)
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1:876-880` `Get-SolutionPrompt`: also fill `BAD_PRACTICES` when `$script:BadPracticesText` is set (the legacy profile sets it from the same source `Invoke-LegacySeedStage` uses). Before this fix `{{BAD_PRACTICES}}` stayed literal in the Spike 7 solution prompt; record it as a Spike 7 residual in Task 7.
- Modify: `workshop/exercise-lab/Invoke-LegacyHistory.ps1` (`Invoke-UnitAttempt` :198-216)
- Test: `tests/Use-LegacyProfile.Tests.ps1`, `tests/Invoke-LegacyHistory.Tests.ps1`

- [ ] **Step 1: Failing tests**
  - `Use-LegacyProfile.Tests.ps1`: "keeps legacy values when Invoke-MeasuredRuns is loaded after the profile". Dot-source `Use-LegacyProfile.ps1`, then `Invoke-MeasuredRuns.ps1`, then assert `$script:DefaultLabRoot -eq 'C:\Users\moshemoa\exercise-lab-legacy'`, `$script:StrictSolution -eq $true` and `$script:DefaultRunsRoot -eq 'C:\Users\moshemoa\exercise-runs-legacy'`. Also: "fills BAD_PRACTICES in the solution prompt", asserting `Get-SolutionPrompt` output has no `{{`.
  - `Invoke-LegacyHistory.Tests.ps1`: "commits only the gated snapshot when the message turn stages edits". The stubbed message turn writes a file and runs `git add -A`, and in a second case `git commit -am x`. Assert the unit commit's tree equals the snapshot tree, the extra file is absent from HEAD, and the parent is the previous unit commit.
- [ ] **Step 2: Run them, expect FAIL.** Run: `workshop\exercise-lab\tests\Run-Tests.ps1 -Path workshop\exercise-lab\tests\Use-LegacyProfile.Tests.ps1` and the same for `Invoke-LegacyHistory.Tests.ps1`.
- [ ] **Step 3: Implement.**
  - Profile: guard the reload with a sentinel such as `$script:MeasuredRunsLoaded`. `Invoke-MeasuredRuns.ps1` must skip re-dot-sourcing `Invoke-Stage.ps1` when `Get-Command Invoke-SolutionStage` already exists, so values set later persist.
  - History: after `Save-StepSnapshot`, record `$tree = git write-tree` and `$head = git rev-parse HEAD`. After the message turn, run `git reset -q --soft $head`, then `git read-tree $tree`, before `Save-UnitCommit`. Edits outside the tree are then discarded by the existing `Clear-UnstagedChanges`.
- [ ] **Step 4: Run `Run-Tests.ps1 -Fast`, expect all PASS.**
- [ ] **Step 5: Commit** `fix: Close legacy load-order and commit bypass`

### Task 2: Spike 8 profile, prompts and ticket gate

**Files:**
- Create: `workshop/exercise-lab/Use-Spike8Profile.ps1`
- Create: `workshop/exercise-lab/prompts/spike8/s3-exercise-pm.md`, `s4-check-author.md`, `s4-review.md`, `intent-tasks.md`, `intent-library.md`, `denylist-tasks.txt`, `denylist-library.txt`
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1` (`Get-TicketPrompt`: fill `{{INTENT}}` when `$script:IntentDir` is set; `Get-TicketProblem`: append `Get-TouchpointProblem` when `$script:DenylistDir` is set; `$script:TicketPromptTemplate`/`CheckPromptTemplate` variables if not already present)
- Test: `tests/Use-Spike8Profile.Tests.ps1`

**Interfaces:**
- Produces: `New-Spike8Lab -Domain <tasks|library> [-LabRoot]`, which clones `exercise-lab-legacy\<d>\history` (all tags) into `<LabRoot>\<d>\history` and is idempotent. `Get-TouchpointProblem -TicketText <string> -Domain <string>` returns `$null` or a message naming each hit. Sets `$script:DefaultLabRoot='C:\Users\moshemoa\exercise-lab-spike8'`, `$script:DefaultRunsRoot='C:\Users\moshemoa\exercise-runs-spike8'`, `$script:BudgetCapUsd=35` and `$script:StrictSolution=$true`.

- [ ] **Step 1: Write the content files.**
  - Intent: one sentence each, taken from the Spike 6 ticket's "why" (spec §10).
    - Tasks: "When someone goes on leave or leaves the team, an operator wants to move all of that person's open tasks to another member in one step, instead of reassigning them one by one."
    - Library: "Staff sometimes need to forgive part or all of a member's fees, for example when a book was returned late because the library was closed; let staff record a waiver with a reason, so the member's balance goes down without pretending money was paid."
  - Denylists: one term per line. Take them from the legacy `ex-start` `docs/api.md` and README headings: existing route paths and their feature nouns (library: `summary`, `checkout`, `blocked`, `expired`, `removal`/`delete`, `list`, `details`, `report`...; tasks: `workload`, `WIP`, `report`, `in progress` used as a location...). Exclude the feature's own vocabulary (library: `balance`, `payment`, `waiver`, `member`, `fee`; tasks: `task`, `member`, `open`, `status`, `assignee`). Each term carries a `# reason` comment.
  - `s3-exercise-pm.md`: the Spike 6 prompt plus `{{INTENT}}` as the operator's request, and one paragraph: "State each rule as what must be true, not where it shows up. Do not list screens, reports, endpoints or existing rules that the change affects; the developers know the product." Keep "≤ 8 rules" and the API-notes rule.
  - `s4-check-author.md`: the Spike 6 prompt with these changes:
    1. Before the checks, write `impact.md`: for each rule, every existing code path and documented operation whose behaviour the rule changes, with file:line or doc section as evidence.
    2. Every impact row gets at least one check when it is observable through a documented route.
    3. A success assertion accepts any 2xx unless a documented convention fixes the code.
    4. The REVEAL columns become `| Check | Real name | Routes | Rule | Targets (code path or collision) | Evidence | Why it is fair |`.

    `Get-RevealRoutes` and `Get-CheckStructureProblem` must still find the Routes column by header name. Adjust them and add a test if they index by position.
  - `s4-review.md` (consumed by Task 3): placeholders `{{TICKET}}` and `{{REVEAL}}`. Per check, try to reach the Targets path from the ticket and the repo alone. Write `review.md` with one table `| Check | Verdict | Reason |`, verdict `fair` or `flagged`. Do not edit any other file.
- [ ] **Step 2: Failing tests** in `Use-Spike8Profile.Tests.ps1`:
  - Profile values hold after `Invoke-MeasuredRuns.ps1` is loaded later.
  - `Get-TouchpointProblem` flags "shown in the member Summary" for library. It flags `summaries` too. It does not flag "summarise" if that word isn't listed. It returns `$null` for a clean ticket.
  - `Get-TicketPrompt` output contains the intent and no `{{`.
  - `New-Spike8Lab` on a fixture repo clones with the `ex-start` tag.
  - `prompts/oneshot.md` and `process.md` hashes unchanged.
- [ ] **Step 3: Run, expect FAIL; implement; run `Run-Tests.ps1 -Fast`, expect PASS.**
- [ ] **Step 4: Commit** `feat: Add Spike 8 profile, prompts and ticket gate`

### Task 3: Reviewer stage

**Files:**
- Modify: `workshop/exercise-lab/Use-Spike8Profile.ps1` (or a new `Invoke-ReviewStage.ps1` dot-sourced by it)
- Test: `tests/Invoke-ReviewStage.Tests.ps1`

**Interfaces:**
- Consumes: `New-StartClone`, `Invoke-BudgetedLaunch`, `Assert-IsolationAuditPassed`, `Remove-CheckMethods`, `Add-DroppedMarks`, `Get-CheckIds`, `$script:MinChecks` (15).
- Produces: `Invoke-CheckReviewStage -Domain [-LabRoot] [-LauncherScript|-Launcher]`. It is refused if `<d>\checks\review.md` exists. Clone `work\s4-review` gets `HiddenChecksTest.java` copied into its test package; exports go to `exports\<d>\s4`, title `<d>-s4-review`, estimate 1.00. `ConvertFrom-ReviewTable -Text -> @{ check_NN = 'fair'|'flagged' }`.

- [ ] **Step 1: Failing tests (stub launcher writes `review.md`):**
  - All fair: the checks are unchanged and `review.md` is copied to `checks\`.
  - Two flagged: those methods are removed, REVEAL rows are marked `DROPPED (review)`, and the review is copied.
  - A missing row or an unknown verdict throws "Review incomplete" and changes nothing.
  - Fewer than 15 left throws "Too few checks after review" and changes nothing.
- [ ] **Step 2: Run, expect FAIL; implement; run `Run-Tests.ps1 -Fast`, expect PASS.**
- [ ] **Step 3: Commit** `feat: Add Spike 8 check review stage`

### Task 4: Per-check pass rates in the report

**Files:**
- Modify: `workshop/exercise-lab/Export-ReportTables.ps1`
- Test: `tests/Export-ReportTables.Tests.ps1`

**Interfaces:**
- Produces: `Export-CheckPassRates -ScoreFiles <string[]> -RunMap <hashtable run→cell> -RevealPath <string>`. Returns a markdown table `| Check | Real name | Start | One-shot passed | Process passed |`, with counts like `3/5` and Start `pass`/`fail` taken from `start-score.json`.

- [ ] **Step 1: Failing test:** 2 score fixtures per cell with `HiddenResults`. The expected table rows are asserted literally.
- [ ] **Step 2: Implement; run `Run-Tests.ps1 -Fast`, expect PASS.**
- [ ] **Step 3: Commit** `feat: Add per-check pass rates to report`

### Task 5: Generate tickets, checks, review, solution (paid, per domain)

Run tasks, then library, in a background pwsh with this load order: `Invoke-Stage.ps1`, `Invoke-MeasuredRuns.ps1`,
`Use-LegacyProfile.ps1`, `Use-Spike8Profile.ps1`. Pass `-LabRoot C:\Users\moshemoa\exercise-lab-spike8` explicitly.

- [ ] **Step 1:** `New-Spike8Lab -Domain <d>`. Copy nothing else.
- [ ] **Step 2:** `Invoke-ExerciseTicketStage -Domain <d> -LabRoot ...`. Expected: `exercise\ticket.md` passes `Get-TouchpointProblem`.
- [ ] **Step 3: Rule-equivalence gate (builder, by hand).** Compare the ticket's rules in substance with the Spike 6 ticket (`workshop/exercises/<d>-legacy/ticket.md`).
  - A missing rule means one rerun. Continue the S3 session by id, with feedback naming the missing behaviour only, then re-run the ticket gate.
  - Record matches, misses and extras in `exercise\rule-equivalence.md`.
- [ ] **Step 4:** `Invoke-CheckStage`. Expected: 15–25 checks compile, fewer than half pass at start, and REVEAL has the new columns. Copy `impact.md` from the clone into `checks\` before cleanup; extend `Export-CheckFiles` in Task 2 if needed.
- [ ] **Step 5:** `Invoke-CheckReviewStage`. Expected: `checks\review.md` exists and ≥ 15 checks remain.
- [ ] **Step 6:** `Invoke-SolutionStage` (strict).
  - Expected: full marks, existing tests PASS, and `start-score.json` written.
  - On a strict failure, apply spec §10: up to 2 fresh solution sessions. Fix a mechanical check defect in the check-author session, then re-review. Drop a semantic failure.
- [ ] **Step 7:** Record the cost so far with `Get-SpentCost -ExportDir C:\Users\moshemoa\exercise-lab-spike8\exports`.

### Task 6: Measured runs (paid)

- [ ] **Step 1:** Run `Invoke-MeasuredRuns -Domain <d> -Cell oneshot` and then `-Cell process` for both domains, with `-Count 5 -LabRoot C:\Users\moshemoa\exercise-lab-spike8 -RunsRoot C:\Users\moshemoa\exercise-runs-spike8`. It skips finished runs, so re-issue the same command after a restart. Remove stale `reservations.json` entries after a restart.
- [ ] **Step 2:** Expected: 20 `*.score.json` files, all audits passed, and redos noted.

### Task 7: Report, exercise folders, README, push

- [ ] **Step 1:** Write `summary.json` and the tables via `Get-CellSummary`, `Export-ReportTables` and `Export-CheckPassRates`.
- [ ] **Step 2:** Write a Spike 8 section in `workshop/exercise-spike-results.md`. Follow the Spike 7 structure. Include:
  - the tickets verbatim, the rule-equivalence notes and the review drops;
  - the results per domain and the per-check pass rates;
  - Spike 7 vs Spike 8 as % passed, full-mark run counts and the cell gap;
  - audit notes, cost, findings (data only) and residuals, including the Spike 7 `{{BAD_PRACTICES}}` residual.
- [ ] **Step 3:** Export the folders with `Export-ExerciseFolder` (or by hand if it is legacy-specific): `ticket.md` into `workshop/exercises/<d>-legacy/spike8/ticket.md`, and the checks, review, impact and solution into `workshop/exercises/<d>-legacy/facilitator/spike8/`. Update `workshop/exercises/README.md`: the table, a "What we learned (Spike 8)" section, and "Open next step".
- [ ] **Step 4:** Run `Run-Tests.ps1` (full). Expect PASS.
- [ ] **Step 5:** Commit `docs: Add Spike 8 rules-only ticket results` and `git push`.
