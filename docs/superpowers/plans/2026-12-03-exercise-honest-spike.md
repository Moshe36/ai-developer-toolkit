# Honest Exercise Spike Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Run the simulated-history pipeline (S0–S7) for both domains, with blind roles and clean isolated runs, and
report honestly whether a Sonnet-medium one-shot and a generic process run differ.

**Architecture:**
- **Harness:** PowerShell scripts in the toolkit repo (`workshop/exercise-lab/`) orchestrate everything. They start each
  LLM role as a clean, standalone `opencode run` process in its own folder.
- **Stored outside the repo:** all generated material, under `C:\Users\moshemoa\exercise-lab\`, and all measured runs,
  under `C:\Users\moshemoa\exercise-runs\`.
- **Tests:** the harness is unit-tested with Pester 5. Each pipeline stage is a task whose deliverable is verified by a
  script or a human gate.

**Tech Stack:**
- PowerShell 7 and Pester 5
- OpenCode CLI (`opencode run`, `opencode session export`)
- Java 21, Maven 3.9, Spring Boot 3.5, H2
- JaCoCo 0.8.13 and maven-pmd-plugin 3.28.0

**Spec:** `docs/superpowers/specs/2026-12-03-exercise-honest-spike-design.md`

## Global Constraints

- **Model for every role and run:** `github-copilot/claude-sonnet-5.5#medium`.
- **Domains:** `tasks` (task tracker) and `library` (library lending).
- **Runs:** 5 per cell. Cells are `oneshot` and `process`, so 20 measured runs in total.
- **Facilitator root:** `C:\Users\moshemoa\exercise-lab\<domain>\…`. **Run root:**
  `C:\Users\moshemoa\exercise-runs\<domain>\<cell>-<n>\`.
- **Clean config for every LLM session:** no skills, plugins, MCP servers, global instructions or `AGENTS.md`.
- **Cost cap:** $50 in total, counted from `info.cost` in the session exports, checked before every session.
- **History:** 12 tickets per domain. Personas are assigned round-robin in the fixed order Careful, Rushed, New hire,
  Refactorer.
- **Green build per history commit:** a red build goes back to the same developer session, with at most 2 fix rounds.
- **Hidden checks:** 15–25 per domain, under the spec's §6 fairness rule.
- **Real-difference rule:** a difference is real only if the cell ranges don't overlap, or the medians differ by more
  than the larger range.
- **Prompts:** the frozen one-shot and process prompts are copied verbatim from spec §4.2.
- **On Maven PKIX errors:** set `$env:MAVEN_OPTS='-Djavax.net.ssl.trustStoreType=Windows-ROOT'`.
- **Commits:** nothing under `exercise-lab` or `exercise-runs` is committed to the toolkit repo. Only harness scripts,
  their tests, the spec, this plan and the results document are.

## Review Focus

- **A clean config that isn't actually clean**, for example when OpenCode falls back to the global config dir. A probe
  must prove there are no skills or instructions. This is covered in Task 1, Step 2.
- **The audit missing an outside read**: either relative paths such as `..\checks` or a shell `cat` instead of the read
  tool. This is covered in Task 2 by tests for relative and shell-command paths.
- **A history commit leaving the repo red after 2 fix rounds**: the orchestrator must stop the history, not commit red.
  This is covered in Task 6 by a test with a stub that always fails.
- **The cost cap crossed mid-stage by parallel runs**: the ledger must reserve an estimated cost before a session
  starts. This is covered in Task 3 by a reservation test.
- **Hidden checks that leave a file in the run repo**, which would contaminate scoring. Verify must restore a clean tree.
  This is covered in Task 4 by a git-status-clean assertion.

---

### Task 1: Clean standalone run launcher

**Files:**
- Create: `workshop/exercise-lab/Invoke-CleanRun.ps1`
- Create: `workshop/exercise-lab/clean-config/opencode.json`
- Test: `workshop/exercise-lab/tests/Invoke-CleanRun.Tests.ps1`

**Interfaces:**
- Produces: `Invoke-CleanRun -WorkDir <string> -PromptFile <string> -Title <string> -ExportDir <string>` →
  `[pscustomobject]@{ SessionId; Cost; Minutes; ExportPath }`

- [ ] **Step 1: Install Pester 5** (`Install-Module Pester -MinimumVersion 5.5 -Scope CurrentUser -Force -SkipPublisherCheck`). Verify with `Get-Module Pester -ListAvailable` showing ≥ 5.5. If the gallery is blocked, stop and report.
- [ ] **Step 2: Find out how this OpenCode version selects its config and instruction sources.** Use the `opencode` skill or the docs (an environment variable such as `OPENCODE_CONFIG_DIR`, `OPENCODE_CONFIG`, or disabling global instructions and skills). Write down the mechanism as a comment at the top of `Invoke-CleanRun.ps1`. `clean-config/opencode.json` holds only the model plus empty `instructions`, `plugin` and `mcp` entries, and turns off skill discovery if the mechanism allows it.
- [ ] **Step 3: Write the failing probe test** `It 'starts a session with no skills and no instructions'`. It runs `Invoke-CleanRun` in an empty temp folder with the prompt "List every skill you can load and every instruction file you were given. If none, reply exactly NONE." It asserts that the export's final assistant text matches `^\s*NONE\s*$`, that the export contains no `skill` tool part, and that `info.model.id` is `claude-sonnet-5.5` with variant `medium`.
- [ ] **Step 4: Run** `Invoke-Pester workshop/exercise-lab/tests/Invoke-CleanRun.Tests.ps1`. Expected: FAIL (function not defined).
- [ ] **Step 5: Implement `Invoke-CleanRun`.** It runs `opencode run --standalone --model github-copilot/claude-sonnet-5.5#medium --auto --format json --title <Title> (Get-Content -Raw PromptFile)` with `WorkDir` as the working directory and the clean-config environment from Step 2. It reads the session id from the JSON output, runs `opencode session export <id>` into `ExportDir\<Title>.json`, and returns cost and minutes from `info`.
- [ ] **Step 6: Run the test.** Expected: PASS. If it returns anything other than NONE, go back to Step 2. Never continue with an unclean config.
- [ ] **Step 7: Commit** `git add workshop/exercise-lab` → `test: Add clean standalone run launcher`.

### Task 2: Isolation audit

**Files:**
- Create: `workshop/exercise-lab/Test-RunIsolation.ps1`
- Test: `workshop/exercise-lab/tests/Test-RunIsolation.Tests.ps1`, with fixtures in `workshop/exercise-lab/tests/fixtures/`

**Interfaces:**
- Produces: `Test-RunIsolation -ExportPath <string> -AllowedRoot <string>` →
  `[pscustomobject]@{ Passed; Violations = string[] }`. The allowed paths are `AllowedRoot`, `$env:USERPROFILE\.m2`,
  the JDK home and `$env:TEMP`. JaCoCo/PMD temp copies are scorer-side only, so `$env:TEMP` is allowed only for
  Maven's own temp files.

- [ ] **Step 1: Write the failing tests**, using small hand-made export fixtures:
  - `'passes a run that only touches its folder'`
  - `'flags a read tool outside the root'`
  - `'flags a relative path that escapes the root (..\checks)'`
  - `'flags a shell command reading another folder (Get-Content C:\…\exercise-lab\…)'`
  - `'flags any skill tool call'`
  - `'flags task/subagent tool calls'`
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.** Walk every tool part in `messages`. Resolve `path`, `filePath` and `pattern` inputs, and any absolute Windows path or `..` segment in shell `command` strings, against the tool's working directory. Flag anything not under an allowed root. Flag the tool names `skill`, `subagent`, `task` and `webfetch`.
- [ ] **Step 4: Run them.** Expected: PASS. Also run the audit against the 18 old exports in `%TEMP%\opencode\exp-*.json` with their spike folders as root. Expected: all pass, which matches the manual audit.
- [ ] **Step 5: Commit** → `test: Add run isolation audit`.

### Task 3: Cost ledger with reservation

**Files:**
- Create: `workshop/exercise-lab/Budget.ps1`
- Test: `workshop/exercise-lab/tests/Budget.Tests.ps1`

**Interfaces:**
- Produces:
  - `Get-SpentCost -ExportDir <string>` → `[double]`: the sum of `info.cost` over every export under the directory,
    recursively.
  - `Request-Budget -ExportDir <string> -Estimate <double> -Cap 50` → `$true`/`$false`. It holds pending reservations
    in `ExportDir\reservations.json`.
  - `Complete-Budget -ReservationId`.

- [ ] **Step 1: Write the failing tests:**
  - `'sums cost across nested exports'`: fixtures 0.20 + 0.35 give 0.55.
  - `'refuses when spent plus reservations plus estimate exceeds 50'`.
  - `'releases a reservation on completion'`.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.** Store reservations as a JSON list of `{id, estimate}`. Spent is the sum of the exports.
- [ ] **Step 4: Run them.** Expected: PASS.
- [ ] **Step 5: Commit** → `test: Add spike cost ledger`.

### Task 4: Run scorer

**Files:**
- Create: `workshop/exercise-lab/Measure-Run.ps1`
- Create: `workshop/exercise-lab/maven/quality-pom.xml.template` and `coverage-pom.xml.template`. Adapt the throwaway-pom
  technique from `%TEMP%\opencode\library-spike4\checks\quality.ps1` and `coverage.ps1`; read them first.
- Test: `workshop/exercise-lab/tests/Measure-Run.Tests.ps1`

**Interfaces:**
- Produces: `Measure-Run -Repo <string> -ChecksDir <string> -ExportPath <string>` →
  `[pscustomobject]@{ HiddenPassed; HiddenTotal; ExistingTests; ChangedCoverage; CpdBlocks; CpdDelta; PmdViolations; PmdDelta; LinesAdded; LinesRemoved; FilesTouched; Cost; Minutes }`.
  It also writes `<Repo>.score.json` next to the repo folder, not inside it.
- Requires every `ChecksDir` to contain `HiddenChecksTest.java` and a `package.txt` that names the target test package.

- [ ] **Step 1: Write the failing tests.** Use `%TEMP%\opencode\library-spike5\sonnet-oneshot` with spike 5's checks
  dir, after creating a `package.txt` there (`com.workshop.library`):
  - `'scores a known run'`: HiddenPassed 26, HiddenTotal 26, ExistingTests 'PASS', CpdBlocks 4.
  - `'leaves the repo clean'`: `git -C $repo status --porcelain` is the same before and after.
  - `'reports deltas against ex-start'`: CpdDelta 2, from 2 at start to 4 now.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement.**
  - **Hidden checks:** copy them into a temp **copy** of the repo, never the repo itself. Run `mvn -q test` there and
    parse the surefire XML for the hidden class and for every other class.
  - **PMD, CPD and JaCoCo:** run on temp copies at `HEAD+worktree` and at `ex-start` (via `git archive ex-start`). Score
    coverage only on classes changed against `ex-start`, excluding the hidden test.
  - **Diff stats:** `git diff --numstat ex-start`, including untracked files.
  - **Cost and time:** from the export.
- [ ] **Step 4: Run them.** Expected: PASS.
- [ ] **Step 5: Commit** → `feat: Add spike run scorer`.

### Task 5: S0 seed per domain, plus Moshe's gate

**Files:**
- Create: `workshop/exercise-lab/prompts/s0-seed.md` (domain placeholder `{{DOMAIN}}` with a one-paragraph description for each domain)
- Create: `workshop/exercise-lab/Invoke-Stage.ps1`, which holds stage functions S0–S4 as they are added
- Output (not committed): `C:\Users\moshemoa\exercise-lab\<domain>\seed\` (git repo, 1 commit, tag `seed`)

**Interfaces:**
- Consumes: `Invoke-CleanRun`, `Request-Budget`, `Test-RunIsolation`
- Produces: `Invoke-SeedStage -Domain <tasks|library>` → path of the seed repo

- [ ] **Step 1: Write `s0-seed.md`.** It contains spec §4 S0 only:
  - 8–10 main classes: entities, one controller, the `{code,message,field}` error envelope, an injectable `Clock` bean,
    one API test;
  - `pom.xml` with Java 21, Spring Boot 3.5.x, JPA and H2;
  - `README.md` and `docs/api.md`.

  Domain descriptions:
  - **tasks:** members and tasks (title, status TODO/IN_PROGRESS/DONE, assignee).
  - **library:** books, copies (status), members, simple checkout and return.

  The prompt must not mention workshops, exercises, tickets, legacy or hints.
- [ ] **Step 2: Implement `Invoke-SeedStage`.**
  - Create the folder and run the seed prompt through `Invoke-CleanRun` there.
  - Run `mvn -q test` and require PASS, with up to 2 fix rounds that send the Maven output back with `--continue` on
    the same session.
  - `git init`, commit "Initial seed", tag `seed`.
  - Audit with `Test-RunIsolation` and stop if it fails.
- [ ] **Step 3: Run it for both domains.** Expected: both seeds are green, have 8–10 main classes (`(Get-ChildItem src/main/java -Recurse -Filter *.java).Count`), and pass the audit.
- [ ] **Step 4: GATE.** Show Moshe both seeds (the file list, README and api.md) and wait for approval. If he rejects
  one, edit `s0-seed.md` per his feedback and rerun that domain.
- [ ] **Step 5: Commit the harness** → `feat: Add seed stage`.

### Task 6: S1 roadmap and S2 simulated history, plus the history gate

**Files:**
- Create: `workshop/exercise-lab/prompts/s1-roadmap.md` and `s2-developer.md` (placeholders `{{PERSONA}}` and `{{TICKET}}`)
- Create: `workshop/exercise-lab/prompts/personas.json` (4 personas, wording per spec §4.1)
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1`
- Test: `workshop/exercise-lab/tests/Invoke-HistoryStage.Tests.ps1`
- Output: `exercise-lab\<domain>\roadmap\tickets.md`, `exercise-lab\<domain>\history\` (the repo, which grows),
  `exercise-lab\<domain>\history-report.json`

**Interfaces:**
- Produces:
  - `Invoke-RoadmapStage -Domain` → path to `tickets.md` with 12 `## T01`…`## T12` sections.
  - `Invoke-HistoryStage -Domain -LauncherScript <scriptblock>` → path to the history repo, tagged `ex-start` after
    T12. `LauncherScript` defaults to `Invoke-CleanRun` and can be replaced in tests.
  - `Get-HistoryReport -Repo` → `{ MainClasses; Tests; TestsPass; CpdBlocks; Commits }`.

- [ ] **Step 1: Write the failing tests**, with a stub launcher scriptblock in place of the LLM:
  - `'commits once per ticket with the persona in the prompt'`: 3 stub tickets give 3 commits, and the prompts contain
    Careful, Rushed and New hire in that order.
  - `'sends red build back to the same session at most twice then stops'`: with a stub that always leaves a red
    build, the function throws "history stopped at T01: build red after 2 fix rounds" and makes no commit.
  - `'never shows other tickets'`: the T02 prompt does not contain T01's or T03's text.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Write the prompts.**
  - **`s1-roadmap.md`:** sees only the seed's `README.md` and `docs/api.md`, pasted into the prompt, and runs in an
    empty folder. It asks for 12 short PM-style tickets of realistic product growth: goal and business rules in plain
    language, no class names, no hints about the implementation, no mention of workshops or exercises.
  - **`s2-developer.md`:** "You are a developer on this codebase. {{PERSONA}} Implement this ticket. Keep README.md and
    docs/api.md current as part of done. Make the build and tests pass. Do not commit. {{TICKET}}"
- [ ] **Step 4: Implement both stages.**
  - **History:** clone the seed into `history\`, then for each ticket:
    1. Reserve budget.
    2. Run the developer in `history\`.
    3. Run `mvn -q test`.
    4. If red, use `--continue` with the failure output, at most 2 rounds.
    5. Audit.
    6. Commit with a message the developer session proposes, by asking for "a one-line commit message" with
       `--continue`, then `git commit -am` plus any new files.

    After T12, tag `ex-start`, then write `history-report.json`.
- [ ] **Step 5: Run the tests.** Expected: PASS.
- [ ] **Step 6: Run S1 and S2 for both domains.** Expected: 12 commits each, green, the audit passing, and spend so far
  ≤ $20.
- [ ] **Step 7: GATE.** Show Moshe both `history-report.json` files plus `git log --oneline`, and wait for approval or
  rejection. If he rejects one, apply his feedback to the roadmap prompt or personas and rerun that domain's S1–S2.
- [ ] **Step 8: Commit the harness** → `feat: Add roadmap and history stages`.

### Task 7: S3 exercise ticket and S4 checks and solution, plus Moshe's gate

**Files:**
- Create: `workshop/exercise-lab/prompts/s3-exercise-pm.md`, `s4-check-author.md`, `s4-solution.md`
- Modify: `workshop/exercise-lab/Invoke-Stage.ps1`
- Output:
  - `exercise-lab\<domain>\exercise\ticket.md`
  - `exercise-lab\<domain>\checks\` (`HiddenChecksTest.java`, `package.txt`, `REVEAL.md`)
  - `exercise-lab\<domain>\solution\` (a patch file)

**Interfaces:**
- Produces:
  - `Invoke-ExerciseTicketStage -Domain` → path to `ticket.md`
  - `Invoke-CheckStage -Domain` → path to the checks dir
  - `Invoke-SolutionStage -Domain` → path to the solution patch

- [ ] **Step 1: Write `s3-exercise-pm.md`.** It sees only the final `README.md` and `docs/api.md`, pasted in, and runs
  in an empty folder. It asks for ONE next feature ticket of about 45–60 minutes of human work: goal and rules in plain
  language. Spec §4 S3 applies: no endpoints unless a PM would name them, no error codes, no "make sure every path"
  phrasing.
- [ ] **Step 2: Write `s4-check-author.md`.**
  - It runs in a fresh clone of `history\` at `ex-start` and gets the ticket.
  - It writes 15–25 JUnit 5 / MockMvc checks into `src/test/java/<package>/HiddenChecksTest.java` in that clone,
    applying spec §6 verbatim (included in the prompt).
  - Each check is a method `check_NN` with the real name in a comment.
  - It writes `REVEAL.md` with: check, real name, path or collision, why it's fair.
  - It confirms the checks compile and that most of them fail on `ex-start`.

  The harness copies these out to `checks\` and deletes the clone.
- [ ] **Step 3: Write `s4-solution.md`.** A separate session in a fresh clone gets the ticket only, never the checks,
  and implements it carefully with tests. The harness then:
  1. scores it with `Measure-Run`;
  2. for any hidden check that fails, gives the solution session the failing check's **real name and assertion message
     only**, with `--continue`, up to 2 rounds;
  3. drops every check still failing from `HiddenChecksTest.java`, and marks it dropped in `REVEAL.md`;
  4. if fewer than 15 checks remain, reruns S4 blind, in a new session that never sees the old `REVEAL.md`.

  It saves the solution as `git diff ex-start` → `solution\solution.patch`.
- [ ] **Step 4: Run S3 and S4 for both domains.** Expected:
  - ticket written;
  - 15–25 checks;
  - start score below 50% of N;
  - solution score N/N;
  - existing tests PASS;
  - audit passes.
- [ ] **Step 5: GATE.** Show Moshe `ticket.md`, `REVEAL.md` and the start and solution scores for each domain. Drop the
  checks he rejects, and apply D16 if fewer than 15 remain. If he rejects a ticket, rerun S3 with his feedback, then S4.
- [ ] **Step 6: Commit the harness** → `feat: Add exercise ticket and check stages`.

### Task 8: S5 measured runs and S6 scoring

**Files:**
- Create: `workshop/exercise-lab/prompts/oneshot.md` and `process.md` (verbatim from spec §4.2, ending with `{{TICKET}}`)
- Create: `workshop/exercise-lab/Invoke-MeasuredRuns.ps1`
- Create: `workshop/exercise-lab/Get-CellSummary.ps1`
- Test: `workshop/exercise-lab/tests/Get-CellSummary.Tests.ps1`

**Interfaces:**
- Produces:
  - `Invoke-MeasuredRuns -Domain -Cell <oneshot|process> -Count 5` → 5 score JSONs under
    `exercise-runs\<domain>\`.
  - `Get-CellSummary -ScoreFiles <string[]>` → for each metric, `{ Median; Min; Max }`.
  - `Compare-Cells -A <summary> -B <summary>` → for each metric, `{ Real = bool; Reason }`, applying the
    real-difference rule.

- [ ] **Step 1: Write the failing tests for the summary:**
  - `'computes median min max'`: [1,5,3,2,4] gives 3, 1, 5.
  - `'marks non-overlapping ranges real'`: [1..3] vs [5..7] is Real.
  - `'marks overlapping close medians not real'`: [1..5] vs [3..6] is not Real.
  - `'marks overlapping but far medians real'`: [0,1,1,1,2] vs [2,10,10,10,10]. The ranges touch at 2. The median gap
    of 9 is greater than the larger range width of 8, so the result is Real.
- [ ] **Step 2: Run them.** Expected: FAIL.
- [ ] **Step 3: Implement `Get-CellSummary` and `Compare-Cells`.**
- [ ] **Step 4: Run them.** Expected: PASS.
- [ ] **Step 5: Implement `Invoke-MeasuredRuns`.** For each n:
  1. `git clone` `history\` into `exercise-runs\<domain>\<cell>-<n>`, then `git remote remove origin` and delete
     every tag except `ex-start`.
  2. Reserve budget.
  3. Run `Invoke-CleanRun` with the prompt file.
  4. Run `Test-RunIsolation`. If it fails, delete the folder and redo that n, at most twice.
  5. Run `Measure-Run`.
- [ ] **Step 6: Run all 20 runs.** Expected: 20 score JSONs, every audit passed, total spend ≤ $50. If the cap would be
  hit, stop and report what is complete.
- [ ] **Step 7: Commit the harness** → `feat: Add measured runs and cell summary`.

### Task 9: S7 report

**Files:**
- Modify: `workshop/exercise-spike-results.md` (append "Spike 6: honest pipeline")

- [ ] **Step 1: Append the report.**
  - **Method:** link the spec and summarise the isolation and gates.
  - **For each domain:**
    - seed, history stats and the exercise ticket text;
    - check count, start score and solution score;
    - a table of median and min–max per metric for each cell, with a "real difference?" column from `Compare-Cells`.
  - **Audit summary:** runs re-done and why.
  - **Total cost.**
  - **Honest conclusion per spec §8**, with no recommendation beyond the data. D11: if there's no gap, say so.
- [ ] **Step 2: Verify.** Every number in the report must match the score JSONs. Spot-check 3 with
  `Get-Content <score>.json`.
- [ ] **Step 3: Commit and push** (Moshe asked for spike results to be committed and pushed) →
  `docs: Add honest pipeline spike results`, then `git push`.
