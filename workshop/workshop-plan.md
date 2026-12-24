# Workshop Plan: Exercise, Scoring and Next Steps

The working plan for the hands-on part of the workshop. `workshop-guideline.md` holds the goal, audience, chapters and
logistics; this file holds the exercise design and the work still to do. Updated 2026-12-24.

## 1. What participants leave with

- They have **used** several agent frameworks and workflows, not only seen them: native harness, Moshe's stack-aware
  workflow, Superpowers, Agentcraft and spec-driven development (Spec Kit, or a requirements → design → tasks flow).
- They can say from their own scores which one suits which kind of task.
- A way of working that makes them more correct and more efficient: understand before changing, plan, verify, review.
- Every framework is installed and configured on their machine by the setup script, ready for real work the next day.

## 2. Decisions

| Decision | Source |
|---|---|
| One exercise: the legacy library app, organised by domain (DDD), messy internals | Moshe |
| Participants choose a framework per step, or one for the whole day. The exercise is never duplicated per framework | Moshe |
| Spec-driven development is a framework option in every step | Moshe |
| The exercise does not need to block a one-shot; it needs to be a good exercise to work with | Moshe |
| Fair: no hidden stakeholder knowledge. Open questions are stated in the ticket; rules a check needs are in the ticket or the repo's docs | Moshe |
| Code is complete; no spike material in what participants get | Moshe |
| Time split per block is open; any block can be cut later | Moshe |
| Step 4 is review **and** turning findings into checks | Agent's call |
| Step 5 is redoing your weakest step with a different framework | Agent's call |
| Ready-made exercises were searched (about 70 repos). None fits; ours is the base. Borrowed ideas are listed in section 6 | Research, 2026-12-24 |

## 3. The exercise

`workshop/exercise/participant/`: `history.bundle` (start tag `ex-start`) and the tickets. The hidden checks ship in its `scoring/checks`, copied there by `facilitator/New-ParticipantPack.ps1`.
`workshop/exercise/facilitator/`: hidden checks (source), reference patches, notes. Reference patches and notes are not in the participant pack.

- App: about 530 classes, 643 tests at `ex-start`, `com.example.library.<domain>.<layer>` (catalog, membership,
  lending, fees, shared). Java 21, Maven, local only.
- Setup: `git clone history.bundle library`, `mvn test`. Behind the proxy:
  `$env:MAVEN_OPTS='-Djavax.net.ssl.trustStoreType=Windows-ROOT'`.

### Steps

| Step | Chapter | Task | State |
|---|---|---|---|
| 0 | Warm-up | Part 1, fee waivers (`ticket.md`), worked your usual way. Baseline | Ready |
| 1 | Context | **Planted bug.** A bug report written from a failing test. Trace it, explain the cause, fix it | Ready |
| 2 | Requirements | Part 2, waiver list and account closure (`ticket-2.md`). Open questions stated; clarify and plan before code. Part 2 deliberately changes a part 1 rule | Ready |
| 3 | Standards | Part 3, account statement (`ticket-3.md`). First load the conventions as instructions, a skill or `AGENTS.md` | Ready |
| 4 | Evals | **Review prepared diffs.** 5 implementations of ticket 1 (`participant/step4/diff-A..E.patch`): four with one design defect each, one clean. Name each problem, then turn it into a test, ArchUnit rule or hook | Ready |
| 5 | Closing | Redo your weakest step with a different framework and compare | Uses existing material |

### Every step

- **Ticket format:** observed behaviour, expected behaviour, API contract (request, response, error codes), open
  questions stated openly.
- **Work pattern:** investigate (read-only) → change (scoped) → check (fresh session). Taught as the habit under every
  framework, not as a framework.
- **After the step:** record the framework used, run the scoring command, answer three reflection questions (what went
  right, what went wrong, what I'd change). After steps 0–3 the reference solution is released as a `solution/step-N`
  branch so everyone continues from a known-good state.

### Building the new steps

- **Step 1 (planted bug):** a business-logic regression in lending, membership or catalog (not the ticket areas). One
  small change that looks like a plausible tweak; the symptom shows only in an ordinary edge case (a member type, the
  boundary day, the last renewal); existing tests stay green; finding it needs tracing HTTP → service → policy across
  2-3 classes and cannot be solved by grepping a word from the report. The report is written by a librarian in user
  terms, with no class names or hints. Files: `facilitator/step1/` (`bug.patch`, `fix.patch`,
  `HiddenChecksStep1Test.java`, `REVEAL-step1.md`) and `participant/bug-report.md`.
- **Step 4 (defect diffs):** start from the part 1 reference solution. Each diff carries one design-level defect. One
  diff is clean. Every diff's own tests are green. Files: `participant/step4/` (diffs, `README.md`) and
  `facilitator/step4/` (`REVEAL-step4.md`, `example-checks/`).

## 4. Scoring

One command, run by the participant after each step. It reports:

| Score | How |
|---|---|
| **Correct** | Hidden checks split into *new behaviour* (must now pass) and *regression* (must keep passing). Step N counts as passed only if the earlier steps' checks still pass, excluding checks a later ticket deliberately supersedes |
| **Quality** | A fixed set of checks applied to any result: format, tests, ArchUnit, PMD, CRAP. Existing legacy violations are frozen as a baseline, so only new violations count. Runs in PowerShell, no bash |
| **Process** | A 0-3 rubric shared before the exercise: requirements and assumptions explicit, plan reflects the real code, work in verifiable steps, claims backed by test output, review findings examined, diff focused |
| **Cost** | Not measured by the script. The participant passes `-Tokens` and `-Cost` (optional), read from OpenCode (`opencode session export`: `info.tokens`, `info.cost` in USD) or Copilot CLI (`/usage`: tokens, AI credits). Recorded in the results CSV. The Activity Tracking Kit records no tokens or cost |

No anti-leak safeguards are needed: participants run the checks themselves, so they receive them.

No class scoreboard. The debrief shows the room's results grouped by framework, with the caveat that single runs prove
little.

## 5. Status

Verified 2026-12-24 on Java 21, chained from `ex-start`:

| Stage | Regular tests | Step 0 | Step 1 (new / regression) | Step 2 | Step 3 |
|---|---:|---:|---:|---:|---:|
| `ex-start` | 643/643 | 0/25 | 0/2 / 3/3 | — | — |
| Release 0: + part 1 | 682/682 | 25/25 | 0/2 / 3/3 | — | — |
| Release 1: + fix | 683/683 | 25/25 | 2/2 / 3/3 | — | — |
| Release 2: + part 2 | 714/714 | 24/24 | 2/2 / 3/3 | 17/17 | — |
| Release 3: + part 3 | 741/741 | 24/24 | 2/2 / 3/3 | 17/17 | 17/17 |

Checks are tagged `new-behaviour` or `regression` (step 1 has 2 new and 3 regression; part 2 checks 10–13 are
regression, so step 2's 17 comprises 13 new and 4 regression). `—` means not included in that stage's score; the step 1
pre-fix checks were run separately. Part 1 check 24 is tagged `superseded-by-part2` and excluded from part 2 onwards.
Reference patches:
`facilitator/solution/part1.patch`, `facilitator/step1/fix.patch`, `facilitator/solution/part2.patch` and
`facilitator/solution/part3.patch`. At `ex-start` and all four reference releases, the regenerated quality baseline
reports zero new formatting, ArchUnit, PMD and CRAP violations.

A low-cost model (Claude Haiku 5.5) then worked steps 0-3 as a participant and passed every hidden check, and reviewed step 4 (found A and E, rated C latent, missed D). No person has piloted them.

### Steps 1 and 4

- **Step 1:** the reservation-queue bug is built into the history at the commit that introduced the selector. The bug
  report, hidden checks, fix and reveal describe the same defect. The two new-behaviour checks fail on `ex-start`;
  `bug.patch` documents the change and must not be applied again. The selector's later package move preserves its
  original line endings, so ordinary `git blame` traces the planted line to its introduction rather than the move.
- **Step 4:** done and verified on Java 21. Diffs C, D and E pass all 25 hidden checks, so only review catches them;
  diff A fails 1.

  | Diff | Defect | Own tests | Hidden |
  |---|---|---|---|
  | A | Ad-hoc reason validation | 682 | 24/25 |
  | B | Clean | 682 | 25/25 |
  | C | Swallowed save failure | 682 | 25/25 |
  | D | Re-implements an existing helper | 682 | 25/25 |
  | E | Waivers omitted from the V2 balance | 682 | 25/25 |

  All five touch the same 41 paths and are within 1% in size; B differs harmlessly from the reference; no comment
  hints. Each example check fails on its diff and passes on B and `part1.patch`. `REVEAL-step4.md` notes that
  comparing diffs is a legitimate technique.

### Git

Branch `library-exercise-final`. The participant history bundle
contains only `main` and `ex-start`; the facilitator hands out the separate `solution/step-N` release bundles after steps
0–3. Rebuild releases with `facilitator/Build-Releases.ps1`. The pack excludes the reference solutions, `bug.patch` and
reveal notes; it includes only the intended step 4 alternative diffs.

### Working notes

- Verify in fresh clones under `%TEMP%\opencode\`, never inside the repo. Java 21:
  `$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.13.1'`; Maven defaults to JDK 25 otherwise.
- Hidden checks are copied into their declared test packages under `src/test/java/` only while scoring. From part 2 on,
  run them with `-DexcludedGroups=superseded-by-part2`.
- Cheap subagents did this work well when given exact paths, the verification chain and "edit only folder X". Review
  their output for realism and fairness; that is where they fell short (step 1).

## 6. Borrowed ideas and credit

| Idea | Source | License | Use |
|---|---|---|---|
| Facilitator guide format | github.com/centricconsulting/ai-coding-workshop-claude-code | MIT | Adapt, credit |
| Investigate → change → check, one prompt each | github.com/andres-sacco/modernising-legacy-applications-with-ai | MIT | Adapt, credit |
| Fixed checks applied to any result, frozen violations, stop hook, same task in four setups | github.com/rcardin/agent-eng-workshop | MIT | Adapt, credit; deck example in Evals |
| Solution branch per exercise | github.com/hackersandwizards/factory-workshop-excercises | MIT | Pattern |
| Catalogue of design-level agent failures, clean control | github.com/wolfchief-inc/ai-failure-patterns | CC BY-SA 4.0 | Idea only; our own diffs and text |
| New-behaviour / regression split | SWE-PolyBench, Multi-SWE-bench | MIT / Apache-2.0 | Scoring |
| Plant a bug, confirm a test fails, write the report from it | SWE-smith | MIT | Step 1 method |
| Rubric dimensions, scoped vertical slice, open questions | Agentic coding workshop brief (external, 2026-12) | — | Rubric, ticket format |
| Requirements → design → tasks flow | AWS Kiro workshops | — | Deck example next to Spec Kit |
| Review checklist, three reflection questions, evidence per exercise | Matonte, syv-ai, codewalnut repos | None | Ideas only; written ourselves |

Further reading for participants: Anthropic "Claude Code in Action" (free course).

## 7. Work order

1. Fix the four check problems and re-run the chain. *(done)*
2. Step 4, the defect diffs. *(done)*
3. Step 1, the planted bug. *(done)*
4. Scoring command: one PowerShell script. Runs the hidden checks split into new behaviour and regression, the quality
   checks with frozen legacy violations, and prints the score table with the framework used. *(done)*
5. Rewrite the tickets in the common format. Wording only, no rule changes; every hidden check must stay derivable
   from the ticket or `docs/`. *(done)*
6. Participant bundle: bake the step 1 bug into the history and provide separate `solution/step-N` releases. *(done)*
7. Model chain run: a low-cost model works all six steps with the real tickets and scoring. First end-to-end test. *(done for steps 0-4; step 5
   instructions checked separately)*
8. Moshe reviews the tickets, the bug report and the step 4 diffs.
9. Align `workshop-guideline.md` section 9.1 with this plan. *(done)*
10. Deck: fill the 11 exercise placeholders (slides 7-11, 38, 53, 66, 75, 78, 81) and fix the inconsistencies
    (section 8). Follow `AGENTS.md`.
11. Setup script for all frameworks; then a person pilot. *(script done and tested in a temporary profile; pilot open)*

## 8. Deck fixes found in review

- Slide 8: "Spring Boot service" wording and its notes; check against the library app.
- Slides 14, 16 and 8 notes: React skill listed, though React comes in a later workshop.
- Slide 22: "premium request multipliers" is outdated; slide 33 says AI Credits since June 2026.
- Slides 62 and 83: MCP is presented as an extension, but slide 83's notes say "we do not support MCP yet".
- Slide 107: says the deck was generated by an agent; it now has manual edits.
- Notes on 21, 29, 30, 34, 36, 43, 52, 62, 64, 65 cite "the original deck"; notes on 37, 51, 89, 93 assume a morning
  or lunch schedule.
- Hidden 115 and 117 duplicate each other; 112 is superseded by 116. Slide 99 is empty; 104 and 108 have Hebrew
  screenshot placeholders.
- Claims to check before presenting: slides 71, 88, 90, 95.
