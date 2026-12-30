# Design: Rules-Only Ticket Spike (Spike 8)

Status: approved in chat (2026-12-17). Builds on Spike 6
(`docs/superpowers/specs/2026-12-03-exercise-honest-spike-design.md`), Spike 7
(`docs/superpowers/specs/2026-12-08-exercise-legacy-code-spike-design.md`) and `workshop/exercises/README.md`.

## 1. Why

Spikes 6 and 7 hit the ceiling: all 40 measured runs, one-shot and process alike, got full marks. The likely cause
(Spike 6 finding 7, Spike 7 finding 10): the exercise tickets name their own touchpoints. For example, the library ticket
lists "member details and lists, the member summary, and the rule that blocks checkouts", and the checks then test those
places. A model that follows the ticket rule by rule passes.

Spike 8 tests the open question: a ticket that states only the business rules, not where they apply, with hidden checks
that still cover every code path the rules affect.

## 2. Goal, non-goals, anti-goals

**Goal:** on the Spike 7 legacy code, write new rules-only exercise tickets for the same two features. Derive hidden
checks from an impact analysis of the code, prove them passable and fair, run the Spike 7 measurement, and report.

**Non-goals:**
- New code, new history or a new seed. `ex-start` of `tasks-legacy` and `library-legacy` is reused as is.
- New features. Tasks stays "hand over a member's open work", library stays "fee waivers".
- Changes to the model, the frozen one-shot and process prompts, the scorer, the real-difference rule, or the run count.
- Choosing a domain or making a workshop recommendation (data only, Spike 6 D11).

**Anti-goals (failure even if it technically works):**
- **Tricks.** A check whose path cannot be found from the ticket plus the repo (code, tests, docs, git history).
  Stakeholder-only knowledge, guessed request shapes and guessed status codes are all out (Spike 6 Rulings 11 and 12).
- **Touchpoints back in the ticket.** If the ticket names where the rules apply, the spike repeats Spike 7.
- **Leaking intent.** Run agents see only their clone and the frozen prompt. The ticket and check authors never see the
  Spike 6 or 7 tickets, checks, `REVEAL.md` or solutions. The reviewer never sees the solution.

## 3. Decisions (Moshe)

| # | Decision |
|---|---|
| R1 | Base: legacy (`tasks-legacy/`, `library-legacy/`, lab `C:\Users\moshemoa\exercise-lab-legacy`). |
| R2 | Same features as Spikes 6 and 7, with a reworded rules-only ticket. |
| R3 | Model `github-copilot/claude-sonnet-5.5#medium` for every role and run. |
| R4 | Fairness is judged by a fresh reviewer session, not by Moshe. Flagged checks are dropped, not reworded. Moshe reviews afterwards. |
| R5 | No approval stops between stages. Commit and push at the end. |
| R6 | Budget is a soft limit. Work correctly and cost-effectively, track spend and report it. Planning estimate about $15–25. |
| R7 | Long stages run with `-Resume`; the machine restarts sometimes. |

## 4. Fixes first (known leftovers)

1. `workshop/exercises/README.md`: "7-29x" → "7-30x" (matches results finding 1).
2. Load-order trap: `Use-LegacyProfile.ps1` must give the legacy profile no matter the dot-source order (for example, it
   loads `Invoke-Stage.ps1` and `Invoke-MeasuredRuns.ps1` itself, or `Invoke-MeasuredRuns.ps1` stops resetting the lab
   root). Covered by a Pester test.
3. `Invoke-LegacyHistory.ps1`: the commit-message turn can run `git add` and so commit changes that never passed the gates.
   Fix: the harness verifies after that turn that the working tree and index are unchanged (or resets them) before it
   commits. Covered by a Pester test. Spike 8 does not run the history, but the fix keeps the harness honest.

## 5. Pipeline

Every LLM role is its own `opencode run --standalone` session in its own folder with a clean config, audited by
`Test-RunIsolation.ps1`, as in Spikes 6 and 7. Outputs go to a new Spike 8 root per domain (builder picks the name,
for example `exercise-lab-legacy\<domain>\spike8\`). Spike 7 outputs stay untouched.

| Stage | Role | Input | Output |
|---|---|---|---|
| S3' | Exercise PM (fresh) | Legacy `ex-start` README and `docs/api.md`, a short feature intent (the "why" from the Spike 6 ticket, one sentence) | `ticket.md` |
| S3' gate | Script | `ticket.md`, `api.md` | Pass or fail (§6) |
| S4' impact | Check author (fresh) | Ticket plus the full `ex-start` clone | `impact.md`: every code path each rule affects, with the file or doc evidence |
| S4' checks | Same session | Same | `HiddenChecksTest.java`, `REVEAL.md` (check → rule → path → evidence) |
| S4' review | Reviewer (fresh, no solution) | Ticket, clone, checks, `REVEAL.md` | Per check: fair or flagged, with reason |
| S4' solution | Solution author (fresh, legacy-style prompt) | Ticket, clone, final checks (strict mode) | `solution.patch`, full marks |
| Start gate | Script | `ex-start` | Per-check start score |
| S5 | Runs | Clone plus frozen prompt plus ticket | 5 runs × 2 cells × 2 domains |
| S6/S7 | Scorer, report | — | Spike 8 section in `workshop/exercise-spike-results.md`, README update |

## 6. The rules-only ticket

- Keeps: the title, the "why" paragraph, the business rules (≤ about 8), and API notes for **brand-new endpoints only**
  (Ruling 11: every new route is named once; checks never guess routes or shapes).
- Drops: every "where". No list of screens, endpoints, reports, existing rules or member states that the change affects.
  A rule says what must hold ("a waiver lowers the balance exactly as a payment does"), never where it shows up.
- **Ticket gate (script):** rejects a ticket that names an existing route, an existing class, or an existing feature
  noun taken from `api.md` and README section headings, unless the term is in the feature's own vocabulary. The builder
  writes the denylist per domain from the docs before S3' runs, and it is committed with the spike. A failed gate goes back to
  the same session once, then to a fresh session.

## 7. Checks

- Derived from `impact.md`, not from the ticket wording. Every path a rule affects gets at least one check where it can
  be observed through a documented route.
- Spike 6 rulings stay: routes only from the ticket or `docs/api.md`; rejections assert "any 4xx and nothing changed"
  unless the ticket or a documented convention fixes the code; no guessed request shapes.
- Spike 6 residuals fixed where cheap: success checks accept any 2xx unless a documented convention fixes the code
  (removes the single-status dependency); `REVEAL.md` Targets column is specific per check.
- **Fairness standard:** each check cites (a) the ticket rule, (b) where a reader finds the affected path (file, test,
  doc section or commit), and (c) why a careful engineer would look there from the ticket alone.
- **Reviewer:** a fresh session that tries to reach (b) from the ticket and repo alone. Unreachable → flagged → dropped.
  Verdicts go into `REVEAL.md`.
- **Validity gates:** the solution scores full marks with the existing tests green; every check fails or is free on
  `ex-start` and the free ones are listed; minimum of about 15 checks left after review (otherwise report and stop that
  domain).

## 8. Measurement and report

Same as Spike 7: 5 runs per cell, same frozen prompts, same scorer and real-difference rule, tables by
`Export-ReportTables`. The report adds a Spike 7 vs Spike 8 comparison and, per check, how many runs passed it (which
paths the runs miss). Data only, no recommendation.

## 9. Success criteria

- §4 fixes done with tests; Pester fast suite green.
- Both tickets pass the ticket gate; both check sets pass review with ≥ about 15 checks; both solutions score full marks.
- All 20 measured runs pass the isolation audit (redos allowed, counted).
- Report and README updated; everything committed and pushed.

Ceiling again is a valid result, not a failure. It gets reported as is.

## 10. Calls made by the designer (check these)

- Reuse the Spike 7 `ex-start`; no regrown code.
- Feature intent is one sentence taken from the Spike 6 ticket's "why". The PM never sees the old rules.
- A script denylist plus a reviewer instead of a human gate.
- Success checks accept any 2xx unless a convention fixes the code.
- Drop flagged checks, never reword them (rewording would let the check author learn from the reviewer).
- The run ticket is placed in the clone the same way as in Spike 7.
- The intent sentence is written by the builder from the Spike 6 "why", frozen and committed before S3', and must pass
  the ticket-gate denylist itself.
- Comparison with Spike 7: percent of checks passed, full-mark run count per cell, and the one-shot vs process gap under
  the real-difference rule within each spike. Raw scores are not compared across spikes. Report-only; the scorer is
  unchanged.
- Solution below full marks: up to 2 fresh solution sessions. If a check still fails, a mechanical defect (compile error,
  setup bug) may be fixed by the check author's session and re-reviewed; a semantic failure drops the check. The
  about-15 floor is counted after this step.
- Free checks (passing on `ex-start`) stay, are listed per check, and the start score is reported, as in Spikes 6 and 7.

## 10a. Rule-equivalence gate (Moshe)

After S3' the builder compares the ticket's rules in substance with the Spike 6 ticket's rules. A missing rule → one PM
rerun (continued session) with feedback naming the missing behaviour only, never a location. Extra rules are allowed and
noted in the report. The PM and check author never see the old ticket.

## 11. Left to the builder

Prompt wording for S3', S4' impact, checks and reviewer; the denylist per domain; folder names; how the load-order and
`git add` fixes are implemented.
