# Legacy-Code Spike (Spike 7) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Regrow both exercises (tasks, library) as living legacy code, keeping the API and requirements identical, then rerun the Spike 6 measurement.

**Architecture:** Reuse the Spike 6 harness in `workshop/exercise-lab/`. A dot-sourced profile (`Use-LegacyProfile.ps1`) swaps prompts, personas, limits, lab root and budget cap. A new timeline engine (`Invoke-LegacyHistory.ps1`) replaces the one-ticket-one-commit loop. It runs tickets and life events from a fixed JSON timeline, makes several commits per unit, and uses branches and merges. An HTTP-only contract gate checks every commit. S1, S3 and S4-checks are not run; their Spike 6 outputs are copied in.

**Tech Stack:** PowerShell 7, Pester 5.5+, Maven, Java 21, Spring Boot 3.5, git, `opencode run --standalone`.

**Spec:** `docs/superpowers/specs/2026-12-08-exercise-legacy-code-spike-design.md`

## Global Constraints

- Model for every role and run: `github-copilot/claude-sonnet-5.5#medium`.
- API identical to Spike 6: routes, JSON shapes, status codes, error envelope.
- Only these are fixed in the code: packages `com.example.tasktracker` / `com.example.library`, and an injectable `java.time.Clock` bean that a test configuration can override.
- Spike 6 inputs reused verbatim: roadmap `tickets.md` + `tickets-2.md` (T01–T24), `exercise/ticket.md`, `checks/`.
- Spike 6 folders `C:\Users\moshemoa\exercise-lab` and `C:\Users\moshemoa\exercise-runs` are read-only.
- Spike 7 lab root: `C:\Users\moshemoa\exercise-lab-legacy`. Runs root: `C:\Users\moshemoa\exercise-runs-legacy`.
- Budget cap for Spike 7: $40.46.
- Gate retries: 3 CI-failure rounds per session, then one fresh session per unit from the commit before the unit, then stop and report.
- Moshe rejections: at most 2 per domain (seed with timeline, and history).
- Commit trailers: `Unit: Unn` on every unit commit; ticket units also `Ticket: Tnn`.
- Units commit 1–4 times. About half use a feature branch merged with `--no-ff`. Hotfixes land on `main`.
- About 14 life events per domain, each of the 8 event types (spec §5.2) at least once.
- No LLM prompt may mention the workshop, exercises, checks, agents, evaluation or spike.
- `prompts/oneshot.md` and `prompts/process.md` stay byte-identical.
- All new behaviour is opt-in. Spike 6 defaults and the existing 256 tests stay green.
- Don't run `tests/Invoke-CleanRun.Tests.ps1` (paid).

## Review Focus

- **A step commit leaves the build red.** The engine must never commit before both gates pass (Task 5).
- **A fresh-session retry after a failed unit** must start from the commit before the unit, on the right branch, with no leftover branch (Task 5).
- **Resume after a stop in the middle of a branch unit.** It must reset to `main` at the last finished unit and delete the half-done branch (Task 5).
- **A tasks contract suite fails on Spike 6 code at its own revision.** The port is wrong; Task 3 must stop with the failing test names.
- **Event sessions change the API.** The contract gate catches it because events use the last finished ticket's suite (Task 4).

---

### Task 1: Harness fixes from "Before a re-run"

**Files:**
- Modify: `workshop/exercise-lab/Invoke-MeasuredRuns.ps1` (L87, L103–104, L112, L151, L189)
- Modify: `workshop/exercise-lab/Test-RunIsolation.ps1` (L28, L56, L231–266)
- Modify: `workshop/exercise-lab/Invoke-CleanRun.ps1` (L135–151)
- Modify: `workshop/exercise-lab/Measure-Run.ps1` (L302–308, L340–357)
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1` (`New-StartClone` L696–712, `Get-CheckSourceRoutes` L991, `Invoke-SolutionStage` L1398/1406)
- Create: `workshop/exercise-lab/Export-ReportTables.ps1`
- Create: `workshop/exercise-lab/tests/fixtures/scorer-repo/` (tiny Spring Boot repo, checks, export)
- Test: matching `tests/*.Tests.ps1`, plus `tests/Export-ReportTables.Tests.ps1`

**Interfaces:**
- Produces: the score object gains `HiddenResults: [{Name, Passed}]`, `InputTokens`, `OutputTokens` and `TotalTokens`. `start-score.json` gains `Results`.
- Produces: `Get-NeutralRunName -Domain -Cell -Number -> 'run-<4 hex>'`, stable via `<RunsRoot>\<domain>\run-map.json`.
- Produces: `$script:AllowedTools = @('read','glob','grep','edit','write','shell','patch','todowrite','todoread')`. Any other tool is a violation.
- Produces: `Export-ReportTables -SummaryPath -> string` (markdown in the Spike 6 report layout).

- [ ] **Step 1: Write failing Pester tests, one `It` per item:**
  - `New-StartClone` leaves no `FETCH_HEAD` and an empty reflog.
  - The run folder, prompt file and title don't contain `oneshot` or `process`.
  - A tool outside the allowlist is flagged.
  - A `read` of a spill file whose id never appeared in an earlier tool output of the same export is flagged.
  - `Invoke-CleanRun` throws when the session outcome isn't `succeeded`.
  - `Measure-Run` returns `HiddenResults` and token fields.
  - `Get-CheckSourceRoutes` extracts `MockMvcRequestBuilders.get("/x")` and `request(HttpMethod.PATCH, "/x")`.
  - `Export-ReportTables` renders a 2-cell fixture.
  - `Measure-Run.Tests.ps1` uses `tests/fixtures/scorer-repo` only.
- [ ] **Step 2:** Run the changed test files. Expected: the new `It` blocks FAIL.
- [ ] **Step 3:** Implement each fix.
- [ ] **Step 4:** Run the full non-paid suite (command in the README "Tests" section). Expected: all PASS.
- [ ] **Step 5:** Commit: `fix: Apply pre-rerun harness fixes`

### Task 2: Legacy profile, prompts, timelines, Spike 6 input copy

**Files:**
- Create: `workshop/exercise-lab/Use-LegacyProfile.ps1`
- Create: `workshop/exercise-lab/Copy-Spike6Inputs.ps1`
- Create: `workshop/exercise-lab/prompts/legacy/`:
  - `s0-seed.md`, `ticket.md`, `event.md`, `step-next.md`, `commit-message.md`, `s4-solution.md`;
  - `personas.json`, `bad-practices.md`, `events.json`;
  - `timeline-tasks.json`, `timeline-library.json`.
- Test: `workshop/exercise-lab/tests/Use-LegacyProfile.Tests.ps1`

**Interfaces:**
- Produces: dot-sourcing `Use-LegacyProfile.ps1` after `Invoke-Stage.ps1` sets:
  - `$script:DefaultLabRoot = 'C:\Users\moshemoa\exercise-lab-legacy'`;
  - the seed and solution templates and `PersonasFile` to `prompts\legacy\…`;
  - `$script:BudgetCapUsd = 40.46`, `$script:MaxFixRounds = 3`, `$script:MaxUnitAttempts = 2`;
  - `$script:MinMainClasses = 25`, `$script:MaxMainClasses = 400` (warning only);
  - `$script:StrictSolution = $true`;
  - `$script:Spike6LabRoot = 'C:\Users\moshemoa\exercise-lab'`;
  - `$script:DomainPackages = @{ tasks = 'com.example.tasktracker'; library = 'com.example.library' }`.
- Produces: `Copy-Spike6Inputs -Domain -Spike6LabRoot -LabRoot`. Copies `roadmap\tickets.md`, `roadmap\tickets-2.md`, `exercise\ticket.md` and `checks\*`. Throws if a target file exists.
- Produces: the timeline schema, used by Task 5. `timeline-<domain>.json` is an array of:

  ```json
  { "unit": "U07", "kind": "ticket|event", "ticket": "T05", "event": "hotfix", "persona": "Migrator",
    "branch": true, "steps": 2, "area": "plain-language area of the app, e.g. 'task assignment'" }
  ```

  `ticket` is set only for tickets and `event` only for events. Hotfixes have `branch=false`.
- Produces: `Get-Timeline -Domain -> object[]` and `Get-TimelineProblem -Timeline -> string|null`, which checks:
  - T01–T24 each appear exactly once, in order;
  - units are numbered U01… without gaps;
  - each `events.json` type is used at least once;
  - `steps` is between 1 and 4;
  - every `persona` exists.
- Produces: `events.json`, a map from event type to the plain-language instruction text (spec §5.2 table).
- Produces: prompt placeholders:
  - `ticket.md`: `{{PERSONA}}`, `{{BAD_PRACTICES}}`, `{{API_CONTRACT}}`, `{{STEPS}}`, `{{TICKET}}`;
  - `event.md`: `{{PERSONA}}`, `{{BAD_PRACTICES}}`, `{{API_CONTRACT}}`, `{{STEPS}}`, `{{EVENT}}`, `{{AREA}}`;
  - `step-next.md`: `{{STEP}}`, `{{STEPS}}`;
  - `commit-message.md`: `{{PERSONA}}`.
  - Both `ticket.md` and `event.md` say:
    - "work in `{{STEPS}}` steps";
    - "stop after step 1 and wait";
    - "the API in the contract must not change";
    - "keep `mvn -q test` green";
    - "no git commands";
    - "no questions".
  - `event.md` also says: "you have little time; work in `{{AREA}}`; don't tour the codebase".
- Produces: 4 personas (spec §5.1 wording, ending "apply several of the team's usual practices in every change; restructure the code you touch into your style; never simplify what is there").
- Produces: `bad-practices.md`, the spec §4.1 catalog and banned list as "our team's usual practices", in developer language.
- Produces: timelines with 38 units (24 tickets + 14 events). Events are spread through the history, never two in a row. About half of the units have `branch=true`.

- [ ] **Step 1: Write failing tests:**
  - The profile sets `BudgetCapUsd 40.46` and the 4 persona names.
  - No file in `prompts\legacy` matches `workshop|exercise|hidden|check|agent|evaluat|spike` (case-insensitive).
  - `Get-TimelineProblem` returns `$null` for both shipped timelines, and a message for a fixture missing T07, a fixture with `steps=5`, and a fixture without a `test-rewrite` event.
  - `Copy-Spike6Inputs` copies 6 files from a fixture root and throws on a second call.
  - The `oneshot.md` and `process.md` SHA-256 hashes equal the committed ones.
- [ ] **Step 2:** Run the new test file. Expected: FAIL.
- [ ] **Step 3:** Write the profile, prompts, catalog, personas, events and timelines, and the two timeline functions.
- [ ] **Step 4:** Run the new test file and the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Add legacy profile, prompts and timelines`

### Task 3: HTTP-only contract suites (tasks port costs about $1)

**Files:**
- Create: `workshop/exercise-lab/New-ContractSuites.ps1`
- Create: `workshop/exercise-lab/prompts/legacy/contract-port.md`
- Test: `workshop/exercise-lab/tests/New-ContractSuites.Tests.ps1`

**Interfaces:**
- Produces: `Get-Spike6Revision -Spike6History -TicketId <'seed'|'Tnn'> -> sha`. `seed` resolves the `seed` tag; `Tnn` resolves the single commit with the trailer line `Ticket: Tnn`. Throws `"No Spike 6 commit for Tnn"`.
- Produces: `New-ContractSuites -Domain [-Spike6LabRoot] [-LabRoot] [-Launcher]`. Writes `<LabRoot>\<domain>\contracts\<seed|Tnn>\src\test\…`. For each revision:
  1. extract the Spike 6 `src/test` (`git archive`);
  2. if any file references the app's repositories or entities (regex `Repository\b|import com\.example\.\w+\.(?!.*Application)`), run an isolated LLM port session (`contract-port.md`). It replaces those uses with HTTP calls plus a test `Clock` bean, drops tests the API can't express (listed in `dropped.md`), and works in a scratch clone of Spike 6 at that revision;
  3. **proof:** `mvn -q test` with the suite on Spike 6 code at that revision must pass, or throw with the failing test names.
- Produces: `contracts\index.json` with `[{Revision, Sha, Ported: bool, Dropped: string[]}]`.

- [ ] **Step 1: Write failing tests:**
  - `Get-Spike6Revision` on a 3-commit fixture returns the right shas and throws for `T03`.
  - `New-ContractSuites` with a stub launcher on a fixture Spike 6 history (2 revisions, one with a repository reference) ports only that one, and copies the other unchanged.
  - A suite that fails the proof throws with the test name.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Build HTTP-only contract suites`
- [ ] **Step 6 (paid):** Run `New-ContractSuites` for library (no LLM; expect 25 unported revisions) and tasks. Expected: `index.json` with 25 entries each, all proofs green. Show Moshe `dropped.md`.

### Task 4: Contract gate

**Files:**
- Create: `workshop/exercise-lab/Test-ApiContract.ps1`
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1` (`Invoke-SeedStage` L195–244: optional `-ContractRunner`; `Get-SeedPrompt` L82: optional values)
- Test: `workshop/exercise-lab/tests/Test-ApiContract.Tests.ps1`, additions in `Invoke-Stage.Tests.ps1`

**Interfaces:**
- Produces: `Test-ApiContract -WorkDir -SuiteDir -> [pscustomobject]@{ Passed; Output; FailedTests: string[] }`. It:
  1. copies `WorkDir` minus `src/test`, `target`, `.tmp` and `.git` to `%TEMP%\opencode\contract-<guid>`;
  2. adds `SuiteDir\src\test`;
  3. runs `mvn -q test` with `Get-MavenTrustEnvironment` and parses the surefire XML;
  4. deletes the scratch folder.
- Produces: `Write-ContractFixPrompt -Path -Result`. Text: "The agreed API contract tests fail. The API must stay exactly as agreed." Followed by the failed test names and the 200-line output tail.
- Produces: `Get-ContractSuiteDir -LabRoot -Domain -Revision <'seed'|'Tnn'> -> path`.
- Modifies: `Invoke-SeedStage -ContractRunner <scriptblock param($WorkDir)>`. After a green build it runs the contract; a failure triggers a fix round, sharing `MaxFixRounds`. `$null` means Spike 6 behaviour.

- [ ] **Step 1: Write failing tests:**
  - On a fixture Maven project, `Test-ApiContract` returns `Passed=$false` and `FailedTests -contains 'ApiTest.createsTask'`.
  - The fix prompt has at most 200 output lines.
  - `Invoke-SeedStage` with a stub contract that fails once runs 1 fix round, whose prompt contains "agreed API contract".
  - With `-ContractRunner $null`, the existing seed tests stay green.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Add API contract gate`

### Task 5: Timeline history engine

**Files:**
- Create: `workshop/exercise-lab/Invoke-LegacyHistory.ps1`
- Test: `workshop/exercise-lab/tests/Invoke-LegacyHistory.Tests.ps1`

**Interfaces:**
- Consumes: `Get-Timeline` (Task 2), `Test-ApiContract`, `Get-ContractSuiteDir`, `Write-ContractFixPrompt` (Task 4), and from `Invoke-Stage.ps1`: `Invoke-BudgetedLaunch`, `Write-SeedFixPrompt`, `Get-LastAssistantText`, `Get-FreshSessionTitle`, `Assert-IsolationAuditPassed`, `Get-HistoryReport`, `Save-JsonFile`.
- Produces: `Invoke-LegacyHistoryStage -Domain [-LabRoot] [-Launcher] [-BuildRunner] [-ContractRunner] [-Resume]`. Clones `seed` to `history`. For each unit:
  1. **branch:** if `branch`, `git switch -c <feature|refactor>/<unit-lower>-<slug>` from `main`.
  2. **session:** the first prompt is `ticket.md` or `event.md`. The contract text is the Spike 6 `docs/api.md` of that ticket; for events, the last finished ticket's (seed before T01).
  3. **per step `s` = 1..steps:**
     - gates: build (`BuildRunner`) and contract (suite = that ticket's for ticket units on their last step, else the last finished ticket's), with up to `MaxFixRounds` fix rounds continuing the session;
     - a commit-message turn (`commit-message.md`) in the same session;
     - commit with trailers `Unit: Uxx` (+ `Ticket: Tnn`);
     - if `s < steps`, send `step-next.md`.
  4. **merge:** if `branch`, `git switch main` and `git merge --no-ff` with a message from the same session ("Merge branch '<name>'" style, by persona); delete the branch.
  5. **audit:** one isolation audit per unit at the end.
  6. **failure:** on any throw, if attempts < `MaxUnitAttempts`, reset hard to the unit's start commit on `main`, delete the branch and retry with a fresh title; else throw `"history stopped at Uxx"`.
- Produces: `Get-CommittedUnitCount -Repo -> int`, the highest `Unit:` trailer reachable from `main` whose unit is complete (a merge for branch units, the last step for others).
- Produces: `-Resume`. Resets `main` to the last complete unit, deletes non-`main` branches and continues.
- Produces: tags `seed`, `history-12` (after the unit holding T12) and `ex-start` at the end. Also `history-units.json` (`[{Unit, Kind, Ticket, Event, Persona, Branch, Steps, Commits: string[], FixRounds, Attempts, Cost, Minutes}]`) and `history-report.json`.

- [ ] **Step 1: Write failing tests** with a stub launcher that edits a file per prompt, stub build and contract runners, and a 4-unit fixture timeline (ticket on a branch with 2 steps, hotfix, event on a branch, ticket):
  - `git log --first-parent main` has 4 units' worth of commits, with 2 merge commits.
  - Every commit has `Unit:`, and ticket commits have `Ticket:`.
  - Tags `seed` and `ex-start` exist.
  - A contract stub that fails once on U02 runs 1 fix round, and no commit exists between the failure and the fix.
  - The contract stub receives suite `T01` for event U03 and `T02` for U04.
  - `MaxUnitAttempts=2` with U03's first session throwing gives `Attempts=2`, the branch is recreated from the U02 commit, and no stray branch remains.
  - `-Resume` after a stop in the middle of U03's branch continues from U03 with a clean `main`.
  - Event prompts contain the event text and area, and no ticket text.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Add timeline history engine`

### Task 6: Legacy seed entry point and start-score gate

**Files:**
- Create: `workshop/exercise-lab/Invoke-LegacyStages.ps1`
- Test: `workshop/exercise-lab/tests/Invoke-LegacyStages.Tests.ps1`

**Interfaces:**
- Produces: `Invoke-LegacySeedStage -Domain [-LabRoot] [-Launcher] [-BuildRunner] [-ContractRunner]`. It fills the legacy `s0-seed.md` with:
  - the Spike 6 seed `README.md` and `docs/api.md` as contracts;
  - `{{PACKAGE}}`;
  - the catalog.

  Then it calls `Invoke-SeedStage` with the default contract runner on suite `seed`.
- Produces: `Invoke-LegacyStartScoreGate -Domain [-LabRoot] -> [pscustomobject]@{ Passed; Expected: string[]; Actual: string[] }`. Compares the passing hidden-check names on Spike 6 `ex-start` with those on Spike 7 `ex-start`.

- [ ] **Step 1: Write failing tests:**
  - The seed prompt contains the Spike 6 seed `api.md` text and `com.example.library`, and no `{{`.
  - The gate returns `Passed=$false` with a different stub result, and `Passed=$true` with an equal one.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Add legacy seed stage and start gate`

### Task 7: Strict solution mode

**Files:**
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1` (`Invoke-SolutionStage` L1334+, new `$script:StrictSolution = $false`)
- Test: `workshop/exercise-lab/tests/Invoke-ExerciseStages.Tests.ps1`

**Interfaces:**
- Modifies: with `StrictSolution`, checks still failing after the feedback rounds throw `"Solution fails checks: <names>"`. There is no drop, no `REVEAL.md` mark and no check-stage rerun, and `checks\` stays byte-identical.

- [ ] **Step 1: Write failing tests:**
  - Strict mode with `check_03` always failing throws with `check_03`, and the `checks\` hash is unchanged.
  - Strict mode with all checks passing writes `solution.patch` and `solution.score.json`.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Add strict solution mode`

### Task 8: Complexity report and exercise export

**Files:**
- Create: `workshop/exercise-lab/Get-ComplexityReport.ps1`
- Create: `workshop/exercise-lab/Export-ExerciseFolder.ps1`
- Test: `tests/Get-ComplexityReport.Tests.ps1`, `tests/Export-ExerciseFolder.Tests.ps1`

**Interfaces:**
- Produces: `Get-ComplexityReport -Repo -> [pscustomobject]`, regex counts over `src/main/java` plus git:
  - `MainFiles`, `MainLines`, `Interfaces`, `SingleImplInterfaces`, `AbstractClasses`;
  - `EventListeners`, `Aspects`, `CustomAnnotations`, `ControllerAdvices`, `ConfigProperties`, `Mappers`, `Packages`;
  - `TestMethods`, `TestsPass`, `CpdBlocks`, `PmdViolations`;
  - `Commits`, `Merges`.
- Produces: `Compare-ComplexityReports -Spike6 -Spike7 -> markdown`.
- Produces: `Export-ExerciseFolder -Domain -LabRoot -Destination`. Uses the layout in `workshop/exercises/README.md` §Layout: `history.bundle` (all refs, tags `seed`, `history-12`, `ex-start`), `ticket.md`, `app/`, and `facilitator/` with checks, solution, roadmap, timeline, `seed.bundle` and both reports.

- [ ] **Step 1: Write failing tests:**
  - A fixture with 1 single-implementation interface, 1 `@Aspect` and 2 `@EventListener` methods gives exactly 1, 1 and 2. A fixture repo with 1 merge gives `Merges=1`.
  - An export from a fixture lab produces the files, and `git bundle verify` passes.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the full non-paid suite. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: Add complexity report and exercise export`

### Task 9: Proof session (paid, about $0.50)

- [ ] **Step 1:** In a throwaway lab root `C:\Users\moshemoa\exercise-lab-legacy-proof`, run the library seed stage. Then run a 2-unit history (T01 on a branch with 2 steps, then a hotfix) with the real launcher. Verify the commits, the merge, the gates, the audit with the allowlist, and the cost.
- [ ] **Step 2:** Fix any issue with a failing test first. Commit each as `fix: <issue>`. Delete the proof root; its exports stay counted (copy `exports\` into the legacy root's `exports\proof\`).

### Task 10: Seeds and timelines — gate 1 (Moshe)

- [ ] **Step 1:** `Copy-Spike6Inputs` for both domains.
- [ ] **Step 2:** `Invoke-LegacySeedStage` for tasks and library (parallel shells).
- [ ] **Step 3:** Complexity reports for the Spike 7 seeds against the Spike 6 seeds.
- [ ] **Step 4:** Show Moshe the reports, 3–5 representative files per seed, and both timelines. **Stop for approval.** On rejection: adjust the `prompts/legacy/*` files, delete the seed and rerun (at most 2 rejections per domain).

### Task 11: Histories — gate 2 (Moshe)

- [ ] **Step 1:** `Invoke-LegacyHistoryStage` for tasks and library (parallel; `-Resume` after a stop).
- [ ] **Step 2:** `Invoke-LegacyStartScoreGate` for both. Expected: `Passed=$true`.
- [ ] **Step 3:** Complexity reports for Spike 7 `ex-start` against Spike 6 `ex-start`, plus `git log --graph --oneline | Select -First 40`.
- [ ] **Step 4:** **Stop for Moshe's approval**, same rejection loop.

### Task 12: Reference solutions

- [ ] **Step 1:** With the profile loaded, `Invoke-SolutionStage` for tasks and library.
- [ ] **Step 2:** Expected: `HiddenPassed = HiddenTotal` (20 and 22), `ExistingTests = PASS`, and the `checks\` hash unchanged.

### Task 13: Measured runs, report, README

- [ ] **Step 1:** `Invoke-MeasuredRuns -Domain <d> -Cell oneshot|process -Count 5 -LabRoot C:\Users\moshemoa\exercise-lab-legacy -RunsRoot C:\Users\moshemoa\exercise-runs-legacy`, both domains.
- [ ] **Step 2:** Summary with `Get-CellSummary`, then tables with `Export-ReportTables`.
- [ ] **Step 3:** Add "Spike 7: legacy code" to `workshop/exercise-spike-results.md`: the same metrics as Spike 6, the Spike 6 vs Spike 7 comparison, the complexity comparison, a note that the harness fixes changed between spikes, and data only with no recommendation.
- [ ] **Step 4:** `Export-ExerciseFolder` to `workshop/exercises/tasks-legacy/` and `library-legacy/`. Update `workshop/exercises/README.md`.
- [ ] **Step 5:** Commit: `docs: Add Spike 7 legacy-code results`
