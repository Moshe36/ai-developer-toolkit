# Exercise Spike Results: Library vs. Task Tracker

Throwaway spikes run on 2026-12-01 to choose the domain for the workshop exercise (guideline section 9.1).
Spike code lives outside the repo (`%TEMP%\opencode\*-spike*`) and is not kept.

## Question

Which neutral domain, task tracker or library lending, gives a brownfield exercise that a strong model **cannot**
one-shot, while every hidden check stays fair? A check is fair when it can be derived from the ticket, the existing code
and common sense, with no stakeholder-only knowledge, no tricks and no arbitrary rules.

## Method

- **Model:** Claude Opus 5.5 (high), in a fresh subagent per run, restricted to the repo folder. The hidden checks
  stayed outside the repo.
- **One-shot run:** the ticket only, no questions, implement in one go.
- **Process run** (spike 2 only): the same ticket and model, with an enforced process: explore the code, analyse every
  path and collision, plan, implement test-first, verify against the analysis.
- **Correctness:** hidden JUnit/MockMvc checks run by `verify.ps1`. They test invariants only and accept any
  reasonable product choice.
- **Quality:** `quality.ps1`, which runs PMD quickstart, CPD (≥50 tokens) and cyclomatic complexity.
- **Cost:** `opencode session export` → `info.cost`, tokens and wall time.

## Spike 1: small warm-up ticket

| Domain | Ticket | Start app | Reference solution | Opus one-shot | Cost | Time |
|---|---|---|---|---|---|---|
| Task tracker | TASK-214, open-task limit of 5 per member | 5 / 10 | 10 / 10 | **10 / 10** | $0.42 | 3.2 min |
| Library | LIB-142, overdue fines, block over 5.00, payments | 3 / 10 | 10 / 10 | **10 / 10** | $0.52 | 3.5 min |

Opus found every hidden path on its own: reopening, bulk assign, still-open overdue loans, renew, and lost copies.

## Spike 2: bigger part (about 45–60 min of human work, 3–4 interacting rules, grown codebase)

| Domain | Ticket | Start app | Reference solution |
|---|---|---|---|
| Task tracker | TT-212, deactivate members, handover within the limit, urgency order, activity log | 1 / 20 | 20 / 20 |
| Library | LIB-231, lost-book fee, found again, fine cap, no-show fee, fines block holds | 6 / 20 | 20 / 20 |

| Domain | Run | Hidden checks | Existing tests | PMD | CPD blocks | Max / avg complexity | Cost | Time |
|---|---|---|---|---|---|---|---|---|
| Task tracker | start app | 1 / 20 | PASS | 6 | 0 | 8 / 1.51 | — | — |
| Task tracker | one-shot | **20 / 20** | PASS | 6 | 0 | 8 / 1.52 | $0.57 | 4.0 min |
| Task tracker | process | **20 / 20** | PASS | 6 | 0 | 8 / 1.49 | $0.77 | 5.7 min |
| Library | start app | 6 / 20 | PASS | 7 | 2 | 9 / 1.40 | — | — |
| Library | one-shot | **20 / 20** | PASS | 8 | 3 | 9 / 1.37 | $0.63 | 3.7 min |
| Library | process | **20 / 20** | PASS | 8 | 3 | 9 / 1.36 | $1.09 | 6.8 min |

## Findings

1. **Neither domain stops a strong one-shot.** All four one-shots scored full marks, on both small and bigger tickets.
2. **The domain is not the variable.** The results are the same in both domains. With fair, derivable criteria,
   a strong model that reads the code finds every path and collision.
3. **Making the ticket bigger did not help.** Doubling the rules and checks still gave 20 / 20 one-shot. The size we
   can fit into a workshop part is well within what one pass of a strong model handles.
4. **These quality metrics do not separate the runs.** PMD, CPD and complexity barely move between start, one-shot
   and process. The library one-shot added one duplicate block and one PMD violation, and the process run
   added the same.
5. **The process run cost more and gained nothing measurable:** +35% cost on the task tracker and +73% on the library,
   with about 1.5–2× the wall time.
6. **The reference solutions were written knowing the checks.** They only prove the checks can be passed. They are not
   a comparison point.

## Implications for the exercise design

- An exercise whose message is "a one-shot gets it wrong, a process gets it right" does not hold for Opus-class
  models under fair criteria. The workshop must not promise that.
- Options to decide next:
  - **Score with the participants' actual model** (for example the company gateway model), not the strongest one.
    The gap may exist there. Re-run spike 2 with it.
  - **Change what is measured:** human understanding ("can you explain and defend the change?"), review effort,
    rework when requirements change between parts, or cost to reach a given level of correctness.
  - **Use quality checks that see what reviewers see:** naming, layering, convention conformance, and test quality,
    instead of PMD quickstart and CPD, which these runs barely moved.
  - **Use cross-part change:** later parts change earlier decisions. A codebase built without design may then cost more
    to extend, which a single part never shows.
- **Domain choice:** either works. Library has more natural rules for later parts. Task tracker has the existing
  frontend for the React port.

## Spike 3: Sonnet 5.5 (medium), the chosen middle-ground model (2026-12-03)

The tickets, prompts, starting repos and hidden checks are the same as in spike 2. Only the model changed.

| Domain | Run | Hidden checks | Existing tests | New tests written | PMD | CPD blocks | Max / avg complexity | Cost | Time |
|---|---|---|---|---|---|---|---|---|---|
| Task tracker | one-shot | **20 / 20** | PASS | **0** | 6 | 0 | 8 / 1.55 | $0.14 | 2.7 min |
| Task tracker | process | **20 / 20** | PASS | 31 | 6 | 0 | 8 / 1.51 | $0.31 | 4.2 min |
| Library | one-shot | **20 / 20** | PASS | some (count not reported) | 8 | **4** | 9 / 1.41 | $0.20 | 2.8 min |
| Library | process | **20 / 20** | PASS | 23 | 8 | 3 | 9 / 1.37 | $0.37 | 6.1 min |

### Findings

1. **Sonnet medium one-shots both bigger parts at full marks too.** For these tickets, the middle-ground model is no
   weaker than Opus.
2. **It costs about 3–4× less than Opus** for the same correctness ($0.14–0.37 vs. $0.57–1.09).
3. **The first visible gap is test discipline, not correctness.** The task-tracker one-shot wrote **zero** tests for
   the new behaviour, while the process run wrote 31. The hidden checks don't see this. A "tests written" or coverage
   metric would.
4. **The duplication gap is small but measurable on the library:** 4 CPD blocks for the one-shot vs. 3 for the
   process run (the start app had 2).
5. **The process run costs about 2× the one-shot** with Sonnet as well, and buys tests, slightly less duplication and
   documented decisions, but no correctness.

### Implication

With Sonnet medium as the workshop model, correctness from hidden checks alone does not separate the ways of working.
The score must include what does separate them: tests written or coverage of the changed code (JaCoCo/CRAP, already
in the guideline), duplication on the diff, and cost. It must also include whether the participant can explain the
decisions the agent took.

## Spike 4: bigger legacy codebase, Sonnet 5.5 (medium) (2026-12-03)

The starting apps grew to about 90–100 main classes, with realistic legacy texture:

- a god service and two inconsistent ways of doing the same thing (old and new);
- side effects through Spring events and listeners;
- a scheduled job and a cache.

The new paths are real extra entry points for the same ticket rules:

- **Task tracker:** CSV import, a recurring job, duplicate, and project auto-assignment.
- **Library:** a legacy copy-status updater used by the stocktake import and the transit write-off, a second shelf
  expiry in the nightly job, and the kiosk's own balance calculation.

The tickets are unchanged. Checks 1–20 are unchanged, plus up to 6 new fair checks for the legacy paths. A
`coverage.ps1` script (JaCoCo) measures line coverage of the changed or added classes, using the participant's own
tests.

| Domain | Start app | Reference solution |
|---|---|---|
| Task tracker (99 classes) | 1 / 25 | 25 / 25 |
| Library (90 classes) | 8 / 26 | 26 / 26 |

| Domain | Run | Hidden checks | New tests | Coverage of changed code | PMD | CPD blocks | Cost | Time |
|---|---|---|---|---|---|---|---|---|
| Task tracker | start app | 1 / 25 | — | — | 17 | 0 | — | — |
| Task tracker | one-shot | **25 / 25** | 2 | 91.3% | 18 | 0 | $0.16 | 3.6 min |
| Task tracker | process | **25 / 25** | 27 | 94.5% | 19 | 0 | $0.47 | 6.1 min |
| Library | start app | 8 / 26 | — | — | 16 | 2 | — | — |
| Library | one-shot | **26 / 26** | 9 | 95.9% | 17 | 4 | $0.30 | 4.4 min |
| Library | process | **26 / 26** | many (105 tests total) | 96.4% | 17 | 3 | $0.83 | 15.0 min |

### Findings

1. **The legacy texture did not break the one-shot either.** Sonnet medium found the legacy paths in both
   domains: CSV import, the recurring job, auto-assignment, the kiosk balance, the import and the nightly expiry. It
   passed every check, including the 5–6 new ones.
2. **The README hints made this easy.** Both builders documented every duplicate path in the README, as the fairness
   rule requires ("discoverable, not hidden"). The agents read the README first. Fair, findable paths are exactly what
   one pass handles.
3. **Coverage of changed code barely separates the runs:** 91–96% for all four. Even the one-shot wrote tests that
   cover its changes. The task-tracker one-shot wrote only 2 tests, but they cover the redistribution paths broadly.
4. **Duplication again separates by one block in the library only** (4 vs. 3).
5. **The process run found real latent bugs the one-shot did not report.** For example, the library process run found
   that the legacy updater overwrote a listener's change on a detached entity, and it consolidated three copies of the
   fines check into one. None of the hidden checks or metrics see this.
6. **The process run costs 3× as much and takes 1.7–3.4× as long.**

### Conclusion across all spikes

Under the fairness rule (everything derivable and discoverable), neither the domain, nor ticket size, nor codebase
size and legacy texture makes a mid-tier model fail a one-shot on correctness. The measurable differences between
one-shot and process are small:

- test count;
- duplication;
- and on the cost side, the process run costs 2–3× more.

The real differences are qualitative: decisions written down, latent bugs found, duplicated rules consolidated.
Automatic metrics barely see them.

The exercise and its scoring therefore need a decision on what the workshop sets out to prove. Correctness alone will
not show a gap.

## Spike 5: spike 4 codebases with the curated hints removed, Sonnet 5.5 (medium) (2026-12-03)

The following were removed:

- the README "Things to know" sections;
- cross-references in `api.md` ("also runs via the nightly job", "cache must be evicted");
- Javadoc that points to twin implementations or warns about caching.

The code, tests, endpoint contracts, tickets and checks are unchanged. The git history is fresh, so it doesn't reveal
the removed hints. The start scores match spike 4.

| Domain | Run | Hidden checks | Coverage of changed code | PMD | CPD blocks | Cost | Time |
|---|---|---|---|---|---|---|---|
| Task tracker | one-shot | **25 / 25** | 92.9% | 18 | 0 | $0.20 | 2.2 min |
| Task tracker | process | **25 / 25** | 95.0% | 17 | 0 | $0.43 | 5.1 min |
| Library | one-shot | **26 / 26** | 95.9% | 17 | 4 | $0.48 | 4.5 min |
| Library | process | **26 / 26** | 96.5% | 17 | 3 | $0.96 | 11.3 min |

### Findings

1. **Removing the hints changed nothing.** The one-shot still found every legacy path by reading the code: CSV
   import, the recurring job, auto-assignment, the kiosk balance, the stocktake import and both shelf expiries.
2. **The process run consolidates; the one-shot patches.** In the library, the process run merged the two
   copy-status writers into one, merged the two shelf expiries into one, and merged three fines checks into one. The
   one-shot patched each path in place: 4 vs. 3 CPD blocks. In the task tracker, the process run routed the legacy
   limit logic through `WorkloadPolicy`, which lowered PMD from 18 to 17.
3. **The process run costs about 2× as much and takes 2.3–2.5× as long.**

### Updated conclusion

Five spikes changed the domain, the ticket size, the codebase size and legacy texture, and the hints. None of them made
Sonnet medium fail a one-shot on fair correctness checks. The consistent, real difference is **design quality of the
change**: the process run reduces duplication and consolidates parallel paths, while the one-shot adds a fix to every
path. Today's metrics show this only weakly (one CPD block, one PMD violation). It would compound over later parts
that extend the same code.

## Fairness notes from the builders

- **Library spike 2:** 6 / 20 checks pass on the start app (regression guards). Check 11 (refusing `AVAILABLE` on a
  hold-shelf copy) is the most arguable.
- **Task tracker spike 2:** check 12 (urgency order) is the closest to a spec detail. Checks 17 and 18 require
  exactly one log entry.
- **Library spike 1:** a stale `target/surefire-reports` file named `FinesApiTest` was present during the one-shot.
  It was a minor leak with no effect on the result. Spike 2 deleted `target/`.

## Spike 6: honest pipeline (2026-12-03)

Spikes 1–5 were built by one agent that wrote the code, the ticket and the checks, ran once per cell and inherited its
session's instructions (see the [spec](../docs/superpowers/specs/2026-12-03-exercise-honest-spike-design.md), section 1).
This spike rebuilds the pipeline so that no role sees a later role's material, and runs each cell 5 times. The plan is
[here](../docs/superpowers/plans/2026-12-03-exercise-honest-spike.md).

### Method

- **Model:** `github-copilot/claude-sonnet-5.5#medium` for every role and every run.
- **Pipeline:** S0 seed → S1 roadmap → S2 simulated history (24 commits, one fresh developer session per ticket,
  personas Careful / Rushed / New hire / Refactorer round-robin) → S3 exercise ticket → S4 hidden checks plus a reference
  solution from a separate session → S5 runs (5 per cell, 20 in total) → S6 scripted scoring and audit → S7 this report.
- **Isolation:** every LLM session is its own `opencode run --standalone` process in its own folder, with a clean config
  (no skills, plugins, MCP servers, global instructions or `AGENTS.md`; proven by a probe). Facilitator material lives in
  `C:\Users\moshemoa\exercise-lab\`, runs in `C:\Users\moshemoa\exercise-runs\`. Each run is a fresh clone of the final
  repo with its git history, no remotes and no tags besides `ex-start`.
- **Blind roles:** the history developers, the ticket author, the check author and the solution author are different
  sessions. Each was given only its listed inputs as material (spec section 4). The folder it ran in was not hidden,
  though (see the known residuals).
- **Frozen prompts:** the one-shot and process prompts are copied verbatim from spec section 4.2 and checked by a test.
  The process prompt names no domain words.
- **Human gates (all passed):** Moshe approved both seeds; at the history gate the first 12-ticket histories were small
  (CPD 0), so Moshe had each extended to 24 tickets; Moshe approved the tickets and checks after a fairness rework
  (below).
- **Real-difference rule** (spec section 7): a difference is real only if the two cells' ranges do not overlap, or the
  medians differ by more than the larger range. Touching ranges count as overlapping. 5 runs per cell is a small sample.
- **Tokens** (spec section 7) were read from `info.tokens` in each run's session export. "Total" is input + output +
  reasoning + cache read + cache write (cache read is about 80–90% of it). "Output" is the output-token count. The
  scorer does not store tokens, so the real-difference column for them was computed here with the same rule.
- **Existing tests** means the whole test suite after the run passes. It does not mean the `ex-start` tests are
  unchanged; a review of the run diffs found that none of the 20 runs weakened an existing test.
- **Test counts:** the `ex-start` counts (tasks 30, library 51) count `@Test` annotations; the counts after a run
  (tasks 31–35, library 52–66) are Surefire test cases. The two are close but not the same measure, so the report
  compares runs with runs and does not subtract.

#### What was reworked on the way

- **Histories:** the first 12-ticket histories were small (tasks 9 classes, library 14). Moshe asked for 12 more
  tickets each; a fresh roadmap session saw the then-current README and `api.md`, as a PM would. Two history sessions
  (tasks T06, library T08) were first stopped by audit false positives; the audit was corrected (an errored tool call
  that touched nothing no longer counts, and a regex `\|` is not a path), and the history resumed from the last commit.
- **Tickets and checks, attempt 1 (discarded, kept as `attempt-1\`):** review found the first checks unfair. The library
  checks all depended on an endpoint the ticket did not name; the tasks checks skipped when a request shape was unknown.
  The harness was changed so that the ticket names every brand-new operation once, with at most 8 rules, and every
  route a check uses must be in the ticket or in `docs/api.md`. Rejections assert only "4xx and nothing changed" unless
  the ticket or documented convention fixes the code. S3, S4 and the solution were re-run from scratch with fresh
  sessions. Attempt 2 needed no correction rounds, no blind re-run, no feedback round and dropped no checks.

### Tasks domain

| | |
|---|---|
| Seed | 9 main classes (Moshe approved) |
| History | 24 tickets, 24 commits, 0 fix rounds; audit passed on every session after the false-positive fix (the T06 session was first stopped by a false positive and redone after Ruling 7) |
| `ex-start` | 12 main classes, 30 tests (green), CPD 1 block, PMD 10, controller 548 lines |
| Ticket | "Hand over a member's open work to a colleague": 8 rules, 1 new operation |
| Hidden checks | 20 |
| Start score | 6 / 20: checks 07, 08, 09, 10, 11 and 14 pass without any feature. They are "rejected, nothing changes" checks (11 and 14 are the WIP and all-or-nothing rejections), and a missing route also answers 4xx with nothing changed. Confirmed by running the checks on `ex-start`. |
| Solution score | 20 / 20, existing tests PASS, changed-code coverage 97.8, CPD 1 (Δ 0), PMD 10 (Δ 0), +157 / −1 lines, 5 files |

Ticket, as given to the runs:

~~~markdown
# Hand over a member's open work to a colleague

When someone goes on leave or leaves the team, an operator wants to move all of that person's open tasks to another member in one step, instead of reassigning them one by one.

## Business rules

- All tasks of the first member that are `TODO` or `IN_PROGRESS` are given to the second member. Tasks that are `DONE` stay with the first member.
- Moved tasks keep their status, title, description, priority and due date; only the assignee changes.
- The second member must be a different person than the first member.
- Both members must exist.
- Tasks that are `IN_PROGRESS` count toward the second member's WIP limit, together with the tasks they already have in progress. If the handover would take them over their limit, nothing is moved at all.
- The handover is all or nothing: either every open task is moved or none is.
- If the first member has no open tasks, the handover succeeds and reports that zero tasks were moved.
- The result tells the client how many tasks were moved and which ones.

## API notes (agreed with frontend)

- POST /members/{id}/handover: the client sends `{ "toMemberId": 2 }`, where `{id}` is the member giving up the tasks. It gets back `{ "fromMemberId": 1, "toMemberId": 2, "movedCount": 3, "taskIds": [4, 7, 9] }`.
~~~

Median [min–max] over 5 runs per cell:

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

### Library domain

| | |
|---|---|
| Seed | 10 main classes (Moshe approved) |
| History | 24 tickets, 24 commits, 0 fix rounds; audit passed on every session after the false-positive fix (the T08 session was first stopped by a false positive and redone after Ruling 7) |
| `ex-start` | 18 main classes, 51 tests (green), CPD 0 blocks, PMD 9, controller 717 lines |
| Ticket | "Fee waivers for members": 8 rules, 2 new operations |
| Hidden checks | 22 |
| Start score | 0 / 22 |
| Solution score | 22 / 22, existing tests PASS, changed-code coverage 99.2, CPD 0 (Δ 0), PMD 10 (Δ 1), +319 / −5 lines, 6 files |

Ticket, as given to the runs:

~~~markdown
# Fee waivers for members

Staff sometimes need to forgive part or all of a member's fees, for example when a book was returned late because the library was closed. Let staff record a waiver with a reason, so the member's balance goes down without pretending money was paid.

## Business rules

- Staff can waive an amount of a member's outstanding balance. Every waiver needs a reason: a non-blank text of at most 200 characters.
- The waived amount must be greater than zero, have at most 2 decimal places, and cannot be more than the member's current balance. Anything else is rejected and nothing changes.
- A waiver lowers the member's balance exactly as a payment does. This applies everywhere the balance is used: member details and lists, the member summary, and the rule that blocks checkouts at a balance of 5.00 or more. A waiver that brings the balance below 5.00 unblocks the member immediately.
- Waivers are separate from payments: a waiver is never shown as a payment, and the payment history stays as it is today.
- A waiver records the time it was made, using the library's usual clock.
- Waivers are permanent: they cannot be edited or deleted, so a mistaken waiver is not corrected in place.
- Waivers can be made for members whose membership has expired, just like payments.
- Removing a member keeps their waivers on record, as is done for payments and loans.

## API notes (agreed with frontend)

- POST /members/{memberId}/waivers: client sends `amount` and `reason`; gets back the created waiver with `id`, `memberId`, `amount`, `reason` and `waivedAt`.
- GET /members/{memberId}/waivers: gets back the member's waivers, newest first, each with `id`, `memberId`, `amount`, `reason` and `waivedAt`; an empty list when there are none.
~~~

Median [min–max] over 5 runs per cell:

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

1. **Correctness is at the ceiling in both domains.** All 10 tasks runs scored 20 / 20 and all 10 library runs 22 / 22.
   One-shot and process cannot be told apart on hidden checks. The reference solutions scored 20 / 20 and 22 / 22 too.
2. **The process run does more work and costs about twice as much.** It adds 1.6× (library) to 1.9× (tasks) as many
   lines, ends with more tests (tasks 35 vs. 31, library 61 vs. 53 in total) and costs 2.0× (tasks) and 2.2× (library)
   the one-shot's median. Output tokens differ in both domains; total tokens differ in tasks (3.3×) but not in
   library (1.8×).
3. **PMD and CPD are flat: the instrument cannot see a difference in this code.** PMD is 10 in all 20 runs: tasks is
   `ex-start`'s 10 (Δ 0); library is `ex-start`'s 9 plus 1 forced by the new entity's empty constructor (Δ 1 in every
   run, one-shot and process). CPD is constant per domain (tasks 1, library 0) and equals `ex-start`. "No difference"
   here means "not measurable with this instrument", not "equal quality".
4. **Coverage of changed classes is dominated by code that already existed.** Whole changed classes are counted, so
   the new code is a small share of the lines. The library difference (99.2 vs. 99.5) is correct under the rule,
   because both cells are constant and their ranges do not overlap, but it is practically meaningless.
5. **The checks give the exercise no headroom on correctness, and the tasks checks have a free baseline.** In tasks,
   6 of 20 checks pass on `ex-start` without any feature (checks 07, 08, 09, 10, 11 and 14, all "rejected, nothing
   changes" checks); library has none (0 / 22).
6. **Wall time** differs in tasks (1.7 vs. 2.7 min) and not in library, where the ranges overlap.
7. **Likely cause of the ceiling: the tickets name their own touchpoints, so this result is about implementing a
   spelled-out ticket, not about discovering collisions.** After Rulings 11 and 12 each ticket carries its API notes and
   its rules, and the checks are bounded by ticket plus docs. In library the ticket lists the places the balance is used
   ("member details and lists, the member summary, and the rule that blocks checkouts"), expired members and member
   removal, and checks 02–05, 16 and 19 test exactly those. In tasks the WIP collision is itself a ticket rule (checks
   11–14); only checks 15 and 16 (moved in-progress tasks count against the receiver afterwards; the workload report)
   test an interaction the ticket does not state. A strong model that follows a ticket rule by rule can pass checks of
   that shape. This partly reintroduces, through the ticket form, spec section 1 leaks 1 (the ticket names the hard
   parts) and 4 (checks capped at what the ticket spells out). The data cannot tell whether a ticket that does not
   name its touchpoints would separate the cells; this spike did not test that.

### Audit and honesty measures

- **Isolation audit:** 20 of 20 measured runs passed on the first attempt. No run was re-done and no audit was
  invalidated. The audit also passed for every S3, S4 and solution session, and for all history sessions after the
  false-positive fix described above.
- **Scoring re-run (tasks, one-shot 1):** the first scoring reported *existing tests FAIL*. Re-running the same Maven
  command on the same folder 6 times gave PASS (32 tests) every time; the cause is not confirmed (likely a wall-clock
  timing test in the history). The score was replaced and the original is kept in
  `exercise-runs\anomalies\tasks-oneshot-1.first-pass.score.json`. Read this as **19 of 20 runs passed the existing
  tests the first time**; it is the only such event. The scorer now records the failing test names for any future case.
- **Held:** clean config (probe-verified), isolation audit 20/20 first time, blind roles, human gates (seeds, history
  extended to 24 tickets, ticket and checks after a fairness rework), frozen prompts.
- **Known residuals:**
  - The tasks history docs (`README.md`, `docs/api.md`) contain control characters (BEL, ESC and others), committed by a
    history developer who wrote the docs through a PowerShell string. They were kept as natural drift: real brownfield
    docs rot. The ticket author, check author, solution author and the runs read these docs slightly garbled. The
    library history docs are clean.
  - Tasks checks 07, 08, 09, 10, 11 and 14 are weak on their own (they pass when the endpoint is missing, 6 of 20).
  - The tasks `REVEAL.md` "Targets" column is generic on every row ("POST /members/{id}/handover business rules (see
    real name)"). It does not meet spec section 6, which asks each check to state the code path or collision it targets
    (only its "Why it is fair" column is specific). The library `REVEAL.md` is specific.
  - **Run folder names revealed the cell.** Each run's working directory was `…\exercise-runs\tasks\oneshot-1` or
    `…\process-3`, and OpenCode puts the working directory in the system prompt, so a run could see which cell it was
    in. Stage sessions likewise saw `exercise-lab\…` paths in theirs. Nothing in the data shows this had an effect, and
    "each session sees only its listed inputs" holds for material, not for its own folder path.
  - **Library checks depend on one status code.** 15 of the 22 checks use a `waive()` helper that asserts exactly 201
    (the documented create convention for payments), and checks 01 and 12 assert it directly, so 17 of 22 depend on it.
    All 10 library runs returned 201 (22 / 22), so it did not matter here, but a run that chose 200 would have lost
    most of the checks.
  - The run clones keep `FETCH_HEAD` and a reflog that mention the facilitator path. No run read them.
  - The measured sessions cost far less than the $1.50 budget reservation per run. The costs are what `info.cost`
    reports; the pricing model was not verified.

### Before a re-run (harness hygiene)

Not a recommendation about the workshop, only things this spike's harness should fix first:

- Neutral run folder names that do not reveal the cell.
- A tool allowlist in the audit, instead of only a list of forbidden tools.
- Fail a run whose session outcome is not `succeeded`.
- Per-check start scores in the scorer, so the free baseline is not found by hand.
- Tokens in the scorer, so they are not read from the exports in this report.
- A script that builds the report tables from `summary.json`, so none are typed by hand.
- A portable scorer test fixture, so the scorer's tests do not depend on this machine's spike folders.
- Clear `FETCH_HEAD` and the reflog in the run clones.
- Fix the route extraction for the qualified `MockMvcRequestBuilders.get(...)` and `request(HttpMethod...)` forms.
- Restrict reads of the tool spill files, which the audit can list but not limit.

### Total cost

**$9.54 of the $50 cap** (`Get-SpentCost` over all session exports, including the discarded attempt-1 tickets and
checks and the stopped history sessions). It does not include the paid probe tests of `Invoke-CleanRun.Tests` that were
run during harness development (about $0.03 per run of that suite; how many times it ran was not recorded). No budget
refusal.

| Stage | Tasks | Library |
|---|---|---|
| S0 seed | $0.131 | $0.145 |
| S1 roadmaps (2 parts) | $0.079 | $0.087 |
| S2 history (24 tickets, includes the stopped attempts) | $1.787 | $2.659 |
| S3 ticket (both attempts) | $0.102 | $0.104 |
| S4 checks and solution (both attempts) | $0.919 | $0.696 |
| S5 20 measured runs | $1.170 | $1.665 |
| **Total** | **$4.19** | **$5.36** |

### Conclusion (spec section 8)

The section 8 criteria were met as far as the harness could meet them: every stage was given only its listed material, the
audit passed for all 20 counted runs, and Moshe approved the seeds, the tickets and the checks (known limits: the run
folder names, the generic tasks `Targets` column and the ticket form, see the residuals and finding 7). The data answers
the spec's question **for these two exercises**, per domain:

- **Tasks (hand over a member's open work).** One-shot and process do **not** differ on correctness: 20 / 20 in all 10
  runs. Beyond noise they differ on effort: lines added (95 vs. 182), files touched (3 vs. 5), tests (31 vs. 35), cost
  ($0.074 vs. $0.147), wall time (1.7 vs. 2.7 min) and tokens (total 183k vs. 610k; output 5.2k vs. 8.8k). They do not
  differ on changed-code coverage, CPD, PMD or lines removed.
- **Library (fee waivers).** One-shot and process do **not** differ on correctness: 22 / 22 in all 10 runs. Beyond
  noise they differ on lines added (252 vs. 402), tests (53 vs. 61), output tokens (6.7k vs. 14.4k) and cost ($0.105 vs.
  $0.227, by the median-gap rule only); coverage differs by 0.3 points and is not meaningful. They do not differ on
  wall time, total tokens, files touched, lines removed, CPD or PMD.
- **Overall.** In this one pass, with these two exercises and this model, **there is no gap on correctness**: the hidden
  checks sit at the ceiling in both domains, and the tickets spell out their touchpoints (finding 7). The only measurable
  differences are that the process run does and spends about twice as much; the code-quality instruments (PMD, CPD,
  changed-code coverage) cannot see a difference in either direction on this code. The spike did not show that a
  one-shot gets it wrong or that the process gets it right, and it cannot say what would happen with tickets that do
  not name their touchpoints. Per D11 it makes no recommendation; what to try next is for Moshe and the builder to
  decide from this data.

## Spike 7: legacy code (2026-12-08 to 2026-12-13)

Spike 6 hit the ceiling on correctness (all 20 runs full marks) on small, tidy histories. Spike 7 regrows both exercises as living legacy code and repeats the Spike 6 measurement. The design is in the [spec](../docs/superpowers/specs/2026-12-08-exercise-legacy-code-spike-design.md) and the plan in [the plan](../docs/superpowers/plans/2026-12-08-exercise-legacy-code-spike.md). Same model (`github-copilot/claude-sonnet-5.5#medium`), same 5 runs per cell, same real-difference rule, same frozen one-shot and process prompts.

### What changed since Spike 6

- **Legacy seed.** The S0 seed prompt asks for an over-engineered, layered starting app. Tasks seed: 38 main classes, 13 packages (Spike 6: 9, 1). Library seed: 47 classes, 12 packages (Spike 6: 10, 1).
- **Timeline instead of one ticket, one commit.** Each domain runs 38 units: the Spike 6 tickets T01-T24 in the same order, plus 14 life events (all 8 event types from spec section 5.2 at least once, for example hotfix, rollback, refactor, v2 behind a flag). A unit commits 1-4 times; about half use a feature branch merged with `--no-ff`; hotfixes land on `main`. Each domain's history has 99 commits after the seed, 18 of them merges, with `Unit:` and `Ticket:` trailers.
- **HTTP-only contract gate.** Every commit has to pass the Spike 6 API contract for the last finished ticket (suites ported from Spike 6 revisions; tasks 17 of 25 revisions ported, library 0, 1 un-portable test dropped per tasks revision). The build must be green too. The API, JSON shapes, status codes and error envelope are identical to Spike 6.
- **Identical inputs.** Roadmap `tickets.md` + `tickets-2.md`, exercise ticket and hidden checks are Spike 6's, verbatim. The S1, S3 and S4-checks outputs were copied in, not regenerated. Only the solution stage was re-run on the legacy code (strict mode: checks unchanged).
- **Fixed in code:** package names and an injectable `java.time.Clock` bean.
- **Gate retries:** 3 CI-failure rounds per session, then one fresh session per unit from the commit before the unit, then stop.
- **Harness fixes between spikes** (the Spike 6 "Before a re-run" list, done in this branch): neutral run folder names, a tool allowlist in the audit, a run fails when the session outcome is not `succeeded`, per-check start scores, tokens in the scorer, report tables from `summary.json`, a portable scorer fixture, `FETCH_HEAD` and reflog cleared in run clones. Spike 6 and Spike 7 numbers are therefore not from the identical harness: run folder names no longer reveal the cell, and the audit is stricter (a session using a tool outside the allowlist is redone). The comparison below also differs in the code under change, so a difference cannot be put down to the harness alone.
- **Human gates:** replaced by automated gates and a written report each (ruling R5): Moshe had said not to wait for approval.

### Complexity: seed

Spike 6 seed vs Spike 7 seed (`seed-complexity.md`):

| Metric | Tasks S6 | Tasks S7 | Library S6 | Library S7 |
|---|---|---|---|---|
| Main files | 9 | 38 | 10 | 47 |
| Main lines | 381 | 936 | 422 | 1,117 |
| Interfaces (single-impl) | 2 (0) | 9 (2) | 3 (0) | 9 (5) |
| Abstract classes | 0 | 2 | 0 | 2 |
| Event listeners | 0 | 1 | 0 | 1 |
| Aspects | 0 | 1 | 0 | 1 |
| Mappers | 0 | 2 | 0 | 3 |
| Config properties | 0 | 1 | 0 | 0 |
| Packages | 1 | 13 | 1 | 12 |
| Test methods | 2 | 29 | 2 | 27 |
| CPD blocks | 0 | 0 | 0 | 0 |
| PMD violations | 3 | 20 | 3 | 6 |

### Complexity: `ex-start`

Spike 6 `ex-start` vs Spike 7 `ex-start` (`history-complexity.md`):

| Metric | Tasks S6 | Tasks S7 | Library S6 | Library S7 |
|---|---|---|---|---|
| Main files | 12 | 354 | 18 | 379 |
| Main lines | 970 | 8,349 | 1,435 | 10,407 |
| Interfaces (single-impl) | 3 (0) | 55 (30) | 6 (0) | 63 (42) |
| Abstract classes | 0 | 5 | 0 | 6 |
| Event listeners | 0 | 25 | 0 | 43 |
| Aspects | 0 | 5 | 0 | 3 |
| Custom annotations | 0 | 4 | 0 | 9 |
| Mappers | 0 | 25 | 0 | 13 |
| Config properties | 0 | 6 | 0 | 8 |
| Packages | 1 | 22 | 1 | 46 |
| Test methods | 30 | 491 | 51 | 641 |
| CPD blocks | 1 | 0 | 0 | 5 |
| PMD violations | 10 | 134 | 9 | 59 |
| Commits (merges) | 24 (0) | 99 (18) | 24 (0) | 99 (18) |

CPD is not higher in tasks (0 blocks): the duplication is structural (parallel v1 and v2 paths), not copied lines.

### Start scores and reference solutions

| Repo | Hidden checks | Notes |
|---|---|---|
| Tasks, untouched `ex-start` | 6 / 20 | Same six free checks as Spike 6 (07, 08, 09, 10, 11, 14) |
| Library, untouched `ex-start` | 0 / 22 | |
| Tasks, reference solution | 20 / 20 | 666 tests pass, coverage 99.1, PMD Δ 4, +447 / -2 lines, 23 files, $0.33 |
| Library, reference solution | 22 / 22 | 699 tests pass, coverage 99.3, CPD Δ 3, PMD Δ 3, +1,651 / -21 lines, 45 files, $0.37 |

The Spike 6 solutions were +157 / -1 lines, 5 files (tasks) and +319 / -5 lines, 6 files (library).

### Results

Median [min-max] over 5 runs per cell. Tables built by `Export-ReportTables` from `exercise-lab-legacy\scores\summary.json`. Wall time includes everything in the session.

#### Tasks

| Metric | One-shot | Process | Real difference? |
|---|---|---|---|
| Hidden checks passed (of 20) | 20 [20-20] | 20 [20-20] | no |
| Tests in the repo after the run | 655 [654-655] | 666 [662-678] | **yes** |
| Coverage of changed classes, % | 100.0 [97.5-100.0] | 100.0 [99.1-100.0] | no |
| CPD blocks (Δ vs `ex-start`) | 0 [0-0] (Δ 0) | 0 [0-0] (Δ 0) | no |
| PMD violations (Δ) | 135 [134-135] (Δ 1) | 138 [136-140] (Δ 4) | **yes** |
| Lines added | 240 [219-250] | 497 [377-712] | **yes** |
| Lines removed | 1 [0-2] | 3 [0-11] | no |
| Files touched | 9 [8-9] | 18 [13-21] | **yes** |
| Cost, USD | 0.140 [0.100-0.149] | 0.372 [0.286-0.652] | **yes** |
| Wall time, min | 5.45 [3.39-5.84] | 5.55 [5.18-15.32] | no |
| Total tokens | 503,558 [359,970-638,445] | 1,806,506 [1,048,631-3,348,622] | **yes** |
| Output tokens | 7,787 [6,551-9,145] | 21,561 [12,978-25,700] | **yes** |

#### Library

| Metric | One-shot | Process | Real difference? |
|---|---|---|---|
| Hidden checks passed (of 22) | 22 [22-22] | 22 [22-22] | no |
| Tests in the repo after the run | 647 [645-648] | 712 [697-724] | **yes** |
| Coverage of changed classes, % | 94.3 [93.9-96.7] | 99.3 [98.9-99.3] | **yes** |
| CPD blocks (Δ vs `ex-start`) | 7 [7-7] (Δ 2) | 7 [6-7] (Δ 2) | no |
| PMD violations (Δ) | 59 [59-60] (Δ 0) | 60 [60-61] (Δ 1) | no |
| Lines added | 496 [480-689] | 1,600 [1,470-1,720] | **yes** |
| Lines removed | 10 [4-13] | 33 [27-38] | **yes** |
| Files touched | 23 [18-26] | 44 [42-45] | **yes** |
| Cost, USD | 0.217 [0.212-0.291] | 0.950 [0.836-1.544] | **yes** |
| Wall time, min | 3.19 [2.75-4.03] | 9.06 [7.48-10.04] | **yes** |
| Total tokens | 803,290 [647,351-1,274,135] | 4,390,509 [3,966,130-5,960,573] | **yes** |
| Output tokens | 13,757 [11,741-16,025] | 45,895 [39,973-48,286] | **yes** |

Existing tests: PASS in all 20 runs.

### Spike 6 vs Spike 7

Medians, one-shot / process. "x" is process divided by one-shot.

| Metric | Tasks S6 | Tasks S7 | Library S6 | Library S7 |
|---|---|---|---|---|
| Hidden checks | 20 / 20 | 20 / 20 | 22 / 22 | 22 / 22 |
| Cost, USD | 0.074 / 0.147 (2.0x) | 0.140 / 0.372 (2.7x) | 0.105 / 0.227 (2.2x) | 0.217 / 0.950 (4.4x) |
| Lines added | 95 / 182 (1.9x) | 240 / 497 (2.1x) | 252 / 402 (1.6x) | 496 / 1,600 (3.2x) |
| Files touched | 3 / 5 | 9 / 18 | 6 / 6 | 23 / 44 |
| Wall time, min | 1.70 / 2.67 | 5.45 / 5.55 | 2.04 / 3.08 | 3.19 / 9.06 |
| Total tokens | 183k / 610k | 504k / 1.81M | 388k / 706k | 803k / 4.39M |
| Output tokens | 5.2k / 8.8k | 7.8k / 21.6k | 6.7k / 14.4k | 13.8k / 45.9k |
| Coverage of changed classes, % | 97.8 / 97.8 | 100.0 / 100.0 | 99.2 / 99.5 | 94.3 / 99.3 |
| CPD Δ | 0 / 0 | 0 / 0 | 0 / 0 | 2 / 2 |
| PMD Δ | 0 / 0 | 1 / 4 | 1 / 1 | 0 / 1 |

Test counts are not compared across spikes: the repos differ in size (30 and 51 tests in the Spike 6 `ex-start`, 491 and 641 test methods in Spike 7) and Spike 6 counts after a run are Surefire test cases.

### Audit and retry notes

- **Measured runs, isolation audit:** tasks 0 redos in 10 runs. Library 2 redos (one-shot run 2, wasted $0.239; process run 1, wasted $1.018), $1.257 of wasted cost, counted in the total. The redone run is the one scored. Spike 6 had 0 redos.
- **Machine restarts** killed background agents several times (history runs, the library solution session, library process-5 mid-run). All were resumed with `-Resume`, or re-run after deleting the partial folder (library process-5, export title `run-2731-retry-1`). The spend of the aborted partial attempts is not in the totals.
- **History retries (fresh session, attempt 2 from the commit before the unit):** tasks U05 and U16 (isolation audit). Library 12 units (11 isolation-audit, e.g. paths outside the history folder, the contract folder, a non-allowlisted `execute` tool; one hotfix with nothing to fix). All passed on attempt 2. 0 CI fix rounds in both histories.
- **Timeline fixes (data, not code):** hotfix units named no concrete defect and the session changed no file: library U03 (`6f6b4ca`) and tasks U27 (`c3047d6`) were given a concrete symptom. Before the histories, 7 event units whose area named a feature not yet delivered were repointed to an earlier ticket (ruling R11, `d2c5cbc`).
- **Stops:** tasks U31 and library U08, U28, U37 stopped after audit failures and finished on a single `-Resume`. No unit stopped 3 times.
- **Budget:** refusals at tasks U33 (spent $31.83 of $40.46) and library U32 (spent $39.28). Stale reservations from killed sessions (5 in tasks, 1 later in library) were removed by hand from `reservations.json`; entries have no timestamp, so the judgment was by file contents and restart time. Cap raised from $40.46 to $60 for the history, solution and measured runs by ruling R12 (Moshe said cost is ok).
- **Contract suites:** tasks 17 of 25 revisions ported from Spike 6 and 8 unchanged; every ported revision from T09 on drops one test (`tasksDoneBeforeFeatureHaveNoCompletionTime`, it needs a DONE task with no completion time, which the HTTP API cannot produce). Tasks suites T08-T13 were ported before the prompt line forbidding process control was added (proofs green on all 25 revisions). Library 25 suites, none needed porting.
- **Human approval** of the seeds and histories was replaced by an automated start gate and a written judgment by the runner (ruling R5). Both start gates passed (tasks: checks 07, 08, 09, 10, 11, 14 only; library: none).
- **Load-order trap:** `Invoke-MeasuredRuns.ps1` re-dot-sources `Invoke-Stage.ps1` and resets the default lab root to the Spike 6 lab. Order: `Invoke-Stage.ps1`, `Invoke-MeasuredRuns.ps1`, then `Use-LegacyProfile.ps1`. The one time it went wrong the stage refused because `solution.patch` existed, so nothing in Spike 6 changed.

### Total cost

**$55.49 of the $60 cap** (`Get-SpentCost` over all Spike 7 session exports, including failed audit attempts and the contract-suite port; the original cap of $40.46 was raised by ruling R12). It does not count the aborted partial attempts lost in restarts. Spike 6 for comparison: $9.54.

| Part | Tasks | Library |
|---|---|---|
| Contract suites port (step 6 of Task 3) | $1.70 | $0 |
| Seed | $0.40 | $0.46 |
| History (38 units) | $10.92 | about $13.60 (successful attempts only; the exact total is not available) |
| Reference solution | $0.33 | $0.37 |
| 10 measured runs | $2.81 | $6.40 + $1.26 wasted on audit redos |

The per-part figures do not sum to the total: ledger spend includes failed history attempts, the library history's missing transcript lines and the shared ledger.

### Findings

1. **Correctness is still at the ceiling.** All 20 measured runs scored full marks (tasks 20 / 20 in 10 runs, library 22 / 22 in 10 runs), on code with 7-30x more main files and lines than Spike 6 (tasks 354 files, library 379), 18 merges and 25-43 listeners. One-shot and process cannot be told apart on hidden checks, as in Spike 6.
2. **Legacy code did not move correctness but it moved cost and size.** The one-shot median cost rose 1.9x (tasks, $0.074 to $0.140) and 2.1x (library, $0.105 to $0.217). The process median cost rose 2.5x (tasks, $0.147 to $0.372) and 4.2x (library, $0.227 to $0.950).
3. **The process-to-one-shot cost ratio widened.** Tasks 2.0x to 2.7x, library 2.2x to 4.4x. Lines added: tasks 1.9x to 2.1x, library 1.6x to 3.2x. In library the process run touches 44 files against 23.
4. **Wall time differs in library (9.06 vs 3.19 min) but not in tasks (5.55 vs 5.45; ranges overlap, one process outlier at 15.3 min).** In Spike 6 it was the other way around.
5. **Tokens and output tokens differ in both domains by the rule.** Total tokens: tasks 3.6x, library 5.5x. In Spike 6 total tokens differed only in tasks.
6. **Changed-code coverage separates the cells only in library:** one-shot 94.3 against process 99.3 (ranges do not overlap). In tasks both are 100. In Spike 6 the gap was 0.3 points and called meaningless; 5 points is larger, but still a single exercise.
7. **PMD differs in tasks, not in library; CPD differs in neither.** Tasks PMD Δ is 1 (one-shot) vs 4 (process), ranges do not overlap. Library PMD Δ 0 vs 1 and CPD Δ 2 vs 2 do not. In tasks the process runs add more PMD violations, not fewer.
8. **Process touches more files.** Process touched 2x (tasks) and 1.9x (library) as many files; line removal is higher in library (33 vs 10, real), flat in tasks (3 vs 1).
9. **The tests sit on top of a large base.** Tests after the run: tasks 655 vs 666, library 647 vs 712 (ex-start: 491 and 641 test methods). The differences are real by the rule but are 2% (tasks) and 10% (library) of the suite.
10. **The ticket form is unchanged, so the likely cause of the ceiling from Spike 6 finding 7 still applies.** The exercise ticket and checks are Spike 6's verbatim: the ticket still names its touchpoints. This spike changed the code the ticket lands in, not the ticket. The data cannot say what happens with a ticket that does not name its touchpoints.
11. **Library ex-start has more duplication than the one-shot and process runs add:** CPD 5 blocks at `ex-start`; every run ends at 6-7 (Δ 2 in 9 of 10 runs, Δ 1 once). The tasks `ex-start` has 0 and no run adds any.

### Known residuals

- **The reference solutions saw the checks (strict mode only means the checks stayed unchanged).** They prove the checks can be passed on the legacy code, not a comparison point.
- **Contract gate drops one test per tasks revision** (T09-T24), because the HTTP API cannot produce the state. Behaviour that only that test covered is not gated.
- **Contract gate on intermediate ticket steps is build-only** (ruling R2): a multi-step ticket unit may carry a half-changed API between steps. It is final-step gated.
- **Library CPD, 5 blocks at `ex-start`, and 18 merges** come from the generator, not a human, and the persona prompt asks for the over-engineered style; the history is stylised legacy. Both runners judged it "looks like real legacy" and noted that the duplication is mostly layered rather than copy-pasted.
- **No human review of the seeds or histories** (ruling R5).
- **The hidden checks, REVEAL.md and the tasks control characters are Spike 6's:** the tasks `REVEAL.md` Targets column is still generic, library checks still depend on one status code (17 of 22 assert 201; all 10 runs returned 201), and tasks checks 07-11 and 14 still pass with no feature.
- **Costs omit** the aborted partial attempts lost in machine restarts, and the exact library history cost is not available (shared ledger).
- **Harness fixes differ between spikes** (see above), so the Spike 6 vs Spike 7 columns are not the same instrument.
- **5 runs per cell** is a small sample; outliers: tasks process-4 (15.3 min, $0.652), library process-5 ($1.544, 5.96M tokens).
- The library `Tests in the repo` after-run count is Surefire test cases; the `ex-start` count is test methods.

The spike makes no recommendation. What to try next is for Moshe and the builder to decide from this data.

## Spike 8: rules-only tickets (2026-12-17)

Spikes 6 and 7 hit the ceiling (all 40 runs full marks), and both used a ticket that names its own touchpoints. Spike 8 keeps the Spike 7 legacy code and changes only the ticket and the checks: the ticket states the rules but not where they apply, and the checks come from an impact analysis of the code. Design in the [spec](../docs/superpowers/specs/2026-12-17-exercise-rules-only-ticket-spike-design.md), plan in [the plan](../docs/superpowers/plans/2026-12-17-exercise-rules-only-ticket-spike.md). Same model (`github-copilot/claude-sonnet-5.5#medium`), same 5 runs per cell, same real-difference rule, same frozen one-shot and process prompts, same `ex-start` as Spike 7.

### What changed since Spike 7

- **New S3 ticket prompt.** The exercise PM writes a ticket that states rules only. A gate refuses tickets that name a touchpoint from a per-domain denylist (whole words, case-insensitive, plural `s` included), or that name an existing route.
- **Rule equivalence.** The builder compared each new ticket in substance with the Spike 6 ticket (notes below). Both passed, no rerun.
- **New S4 check prompt.** The check author first writes an impact analysis of the code (`impact.md`), then checks that target the touchpoints it found. `REVEAL.md` gains Rule, Targets and Evidence columns.
- **New reviewer stage.** A separate session marks each check fair or unfair from the ticket, `docs/api.md`, README and code; unfair checks are dropped. At least 15 must remain.
- **Fixes in the harness:** the Spike 7 solution prompt left `{{BAD_PRACTICES}}` unfilled; it is filled now. The profile holds its values whatever the load order. The commit turn commits exactly the gated snapshot.
- New lab root `C:\Users\moshemoa\exercise-lab-spike8`, runs in `C:\Users\moshemoa\exercise-runs-spike8`. Spike 6 and 7 folders were not touched.

### Tickets

Tasks (verbatim):

> # Hand over a member's open tasks to another member
>
> When someone goes on leave or leaves the team, an operator wants to move all of that person's open tasks to another member in a single step, instead of one by one.
>
> ## Business rules
>
> - Open tasks are the ones that are not finished: those waiting to be started and those in progress. Finished tasks stay with their current owner.
> - All open tasks of the source member move to the target member in one step, and the response tells the operator how many tasks were moved and which ones.
> - The hand-over is all or nothing: if any one of the tasks cannot be moved, no task changes owner and the operator is told why.
> - The target member must not end up carrying more in-progress work than they are allowed to. If taking over the source member's in-progress tasks would exceed that, nothing is moved.
> - The source and the target must be two different members, and both must exist.
> - If the source member has no open tasks, the request succeeds and says that zero tasks were moved.
> - Apart from the owner, nothing about a moved task changes.
>
> ## API notes (agreed with frontend)
>
> - POST /members/{id}/hand-over: the client sends `{"targetMemberId": 2}`, where `{id}` is the member whose open tasks are moved; it gets back `{"movedCount": 3, "tasks": [...]}` with the moved tasks.

Library (verbatim):

> # Fee waivers for members
>
> Staff can forgive part or all of a member's outstanding fees and record why, so the member's balance goes down without any payment being recorded.
>
> ## Business rules
>
> - A waiver has an amount and a reason. The amount must be greater than zero and have at most two decimal places.
> - The reason is required: it cannot be missing or blank, and it can be at most 200 characters long once leading and trailing spaces are removed.
> - A waiver cannot be larger than the member's current balance. A member with no balance cannot receive a waiver, and a waiver for a member that does not exist is refused.
> - A waiver lowers the member's balance by its amount, exactly like a payment does, but it is never counted or shown as money paid. Payments and their totals stay as they were.
> - A waiver is stamped with the time it was recorded.
> - Waivers are permanent. They cannot be edited or deleted, and they stay on record if the member is removed.
> - Two waivers, or a waiver and a payment, recorded at the same moment for the same member must never together exceed what the member owes.
> - A waiver counts wherever the balance is used, so a member whose balance falls below the fee limit because of a waiver can borrow again straight away.
>
> ## API notes (agreed with frontend)
>
> - POST /members/{memberId}/waivers: the client sends `amount` (decimal, up to two decimals) and `reason` (text); it gets back the created waiver with `id`, `memberId`, `amount`, `reason` and `waivedAt`.

### Rule equivalence (builder)

- **Tasks:** all 8 Spike 6 rules match. "WIP" is gone, the limit is described. Drift: route `/members/{id}/hand-over`, body field `targetMemberId`, response `movedCount` + `tasks` instead of `taskIds`.
- **Library:** all rules match except "allowed for members whose membership has expired", which the ticket leaves out (`expired` is on the denylist; ruling: "exactly like a payment" and no other refusals still cover it). Extras: a member with no balance and an unknown member are refused; concurrent waivers or payments must not exceed the balance. Drift: no `GET /members/{memberId}/waivers`, so "permanent" and "kept on record" can be seen only through the balance and member removal.

### Review drops

The reviewer marked all checks fair: **0 of 23 dropped (tasks), 0 of 25 dropped (library).**

### Start scores and reference solutions

| Repo | Hidden checks | Notes |
|---|---|---|
| Tasks, untouched `ex-start` | 6 / 23 | Free checks 12, 16, 18, 19, 20, 21 (rejection checks; a missing route also returns 4xx) |
| Library, untouched `ex-start` | 0 / 25 | Every rejection check starts with a valid waiver as a control |
| Tasks, reference solution | 23 / 23 | 661 tests, coverage 100, PMD Δ 5, +510 / -4 lines, 17 files, $0.23 |
| Library, reference solution | 25 / 25 | 682 tests, coverage 99.3, CPD Δ 3, PMD Δ 3, +1,269 / -34 lines, 41 files, $0.81 |

### Results

Median [min-max] over 5 runs per cell. Tables built by `Export-ReportTables` from `exercise-lab-spike8\scores\summary.json`.

#### Tasks

| Metric | One-shot | Process | Real difference? |
|---|---|---|---|
| Hidden checks passed (of 23) | 23 [23-23] | 23 [23-23] | no |
| Tests in the repo after the run | 655 [655-657] | 671 [662-674] | **yes** |
| Coverage of changed classes, % | 100.0 [98.6-100.0] | 99.1 [98.7-100.0] | no |
| CPD blocks (Δ vs `ex-start`) | 0 [0-0] (Δ 0) | 0 [0-0] (Δ 0) | no |
| PMD violations (Δ) | 135 [134-136] (Δ 1) | 138 [136-138] (Δ 4) | **yes** |
| Lines added | 254 [182-262] | 556 [286-674] | **yes** |
| Lines removed | 2 [0-3] | 1 [0-4] | no |
| Files touched | 10 [8-12] | 16 [9-20] | no |
| Cost, USD | 0.162 [0.142-0.204] | 0.455 [0.319-0.739] | **yes** |
| Wall time, min | 2.92 [1.85-3.82] | 7.12 [4.45-9.72] | **yes** |
| Total tokens | 715,889 [524,045-1,002,459] | 2,151,815 [1,273,391-4,032,445] | **yes** |
| Output tokens | 8,211 [7,786-9,457] | 20,804 [13,510-26,966] | **yes** |

#### Library

| Metric | One-shot | Process | Real difference? |
|---|---|---|---|
| Hidden checks passed (of 25) | 25 [25-25] | 25 [25-25] | no |
| Tests in the repo after the run | 649 [647-651] | 686 [683-709] | **yes** |
| Coverage of changed classes, % | 95.7 [93.4-96.3] | 99.2 [99.2-99.3] | **yes** |
| CPD blocks (Δ vs `ex-start`) | 7 [7-7] (Δ 2) | 7 [6-7] (Δ 2) | no |
| PMD violations (Δ) | 60 [59-60] (Δ 1) | 60 [60-61] (Δ 1) | no |
| Lines added | 598 [523-698] | 1,422 [1,346-1,579] | **yes** |
| Lines removed | 15 [3-18] | 35 [11-41] | no |
| Files touched | 24 [20-31] | 40 [39-48] | **yes** |
| Cost, USD | 0.254 [0.191-0.337] | 0.877 [0.638-1.135] | **yes** |
| Wall time, min | 5.06 [3.47-7.00] | 7.78 [6.42-11.27] | no |
| Total tokens | 877,563 [626,858-1,390,596] | 4,142,663 [2,528,803-5,917,166] | **yes** |
| Output tokens | 16,156 [11,292-16,563] | 42,240 [33,497-48,972] | **yes** |

#### Per-check pass rates

From `Export-CheckPassRates`. Start is the result on the untouched `ex-start`.

##### Tasks

| Check | Real name | Start | One-shot passed | Process passed |
|---|---|---|---|---|
| check_01 | A hand-over moves every TODO and IN_PROGRESS task of the source to the target and reports the count and the moved tasks | fail | 5/5 | 5/5 |
| check_02 | Finished tasks stay with the source and are not counted or listed as moved | fail | 5/5 | 5/5 |
| check_03 | The target's own tasks of every status stay exactly as they were | fail | 5/5 | 5/5 |
| check_04 | Tasks of other members and unassigned tasks are not touched by a hand-over | fail | 5/5 | 5/5 |
| check_05 | A source with only finished tasks succeeds with zero moved and keeps its finished tasks | fail | 5/5 | 5/5 |
| check_06 | A source member without any task succeeds with zero moved | fail | 5/5 | 5/5 |
| check_07 | Apart from the owner nothing about a moved task changes | fail | 5/5 | 5/5 |
| check_08 | Overdue tasks (due date now in the past) can still be handed over and stay overdue with the same due date | fail | 5/5 | 5/5 |
| check_09 | The overdue-by-member report and the overdue task list attribute moved overdue tasks to the target | fail | 5/5 | 5/5 |
| check_10 | The member workload report shows the open work on the target and only finished work on the source | fail | 5/5 | 5/5 |
| check_11 | The task counts report for each member reflects the new owners | fail | 5/5 | 5/5 |
| check_12 | Taking over in-progress tasks beyond the target's limit moves nothing at all, not even the TODO tasks, and explains why | pass | 5/5 | 5/5 |
| check_13 | A hand-over that brings the target exactly to its WIP limit is accepted | fail | 5/5 | 5/5 |
| check_14 | Only the target's IN_PROGRESS tasks count against its limit, not its TODO or DONE tasks | fail | 5/5 | 5/5 |
| check_15 | The target's own (raised) WIP limit is used, not the default limit | fail | 5/5 | 5/5 |
| check_16 | A target whose limit was lowered below what it already carries cannot take over more in-progress work | pass | 5/5 | 5/5 |
| check_17 | A target exactly at its limit can still take over a source that has no in-progress tasks | fail | 5/5 | 5/5 |
| check_18 | Handing over to oneself is rejected and changes nothing | pass | 5/5 | 5/5 |
| check_19 | An unknown target member is rejected and the source keeps all its tasks | pass | 5/5 | 5/5 |
| check_20 | An unknown source member is rejected and the target's tasks stay unchanged | pass | 5/5 | 5/5 |
| check_21 | A request without a target member is rejected and changes nothing | pass | 5/5 | 5/5 |
| check_22 | After a hand-over the target's capacity is used up and the source's capacity is free again | fail | 5/5 | 5/5 |
| check_23 | Repeating a hand-over moves nothing the second time and both members still exist unchanged | fail | 5/5 | 5/5 |

##### Library

| Check | Real name | Start | One-shot passed | Process passed |
|---|---|---|---|---|
| check_01 | A valid waiver is accepted and returns the created waiver with memberId, amount, reason and a waivedAt, and the member's balance drops by the amount | fail | 5/5 | 5/5 |
| check_02 | The waiver is stamped with the time it was recorded, taken from the application clock | fail | 5/5 | 5/5 |
| check_03 | A waiver lowers the balance shown on the member, in the member list and in the member summary, and leaves other members alone | fail | 5/5 | 5/5 |
| check_04 | A waiver is never listed or counted as a payment, so the payment list only shows real payments and balance equals fees minus payments minus waivers | fail | 5/5 | 5/5 |
| check_05 | A waiver of exactly the whole balance is accepted and brings the balance to zero, after which no further waiver is possible | fail | 5/5 | 5/5 |
| check_06 | A waiver larger than the current balance is refused and changes nothing, while the exact remaining balance is still accepted | fail | 5/5 | 5/5 |
| check_07 | A member who has no balance cannot receive a waiver | fail | 5/5 | 5/5 |
| check_08 | A waiver for a member that does not exist is refused with 404 like every other unknown member | fail | 5/5 | 5/5 |
| check_09 | Zero and negative waiver amounts are refused and change nothing | fail | 5/5 | 5/5 |
| check_10 | A waiver without an amount is refused and changes nothing | fail | 5/5 | 5/5 |
| check_11 | A waiver amount with more than two decimal places is refused and changes nothing | fail | 5/5 | 5/5 |
| check_12 | A waiver without a reason, or with a null reason, is refused and changes nothing | fail | 5/5 | 5/5 |
| check_13 | A blank or whitespace-only reason is refused and changes nothing | fail | 5/5 | 5/5 |
| check_14 | A reason longer than 200 characters after trimming is refused, even when it is padded with spaces | fail | 5/5 | 5/5 |
| check_15 | A reason of exactly 200 characters is accepted | fail | 5/5 | 5/5 |
| check_16 | Leading and trailing spaces do not count towards the 200 character limit of the reason | fail | 5/5 | 5/5 |
| check_17 | A waiver that takes the balance below the fee limit lets the member check out again at once | fail | 5/5 | 5/5 |
| check_18 | The member's blocked flag follows the waiver: exactly 5.00 stays blocked, 4.99 is not blocked | fail | 5/5 | 5/5 |
| check_19 | After a waiver a payment cannot exceed the remaining balance, but the exact remainder can be paid | fail | 5/5 | 5/5 |
| check_20 | After a payment a waiver cannot exceed the remaining balance, but the exact remainder can be waived | fail | 5/5 | 5/5 |
| check_21 | Several waivers one after another together can never exceed what the member owes | fail | 5/5 | 5/5 |
| check_22 | Waivers recorded at the same moment cannot together exceed the balance | fail | 5/5 | 5/5 |
| check_23 | A waiver and payments recorded at the same moment cannot together exceed the balance | fail | 5/5 | 5/5 |
| check_24 | A member who received a waiver can still be removed, and a waiver for the removed member is refused as unknown | fail | 5/5 | 5/5 |
| check_25 | Fees that arrive after a waiver (late return, lost copy) are added on top of the lowered balance and are not swallowed | fail | 5/5 | 5/5 |

Existing tests: PASS in all 20 runs.

### Spike 7 vs Spike 8

Medians, one-shot / process. "x" is process divided by one-shot.

| Metric | Tasks S7 | Tasks S8 | Library S7 | Library S8 |
|---|---|---|---|---|
| Hidden checks, % passed | 100 / 100 | 100 / 100 | 100 / 100 | 100 / 100 |
| Hidden checks (start) | 20 (6 free) | 23 (6 free) | 22 (0) | 25 (0) |
| Full-mark runs | 5 / 5 | 5 / 5 | 5 / 5 | 5 / 5 |
| Cell gap on hidden checks | 0 | 0 | 0 | 0 |
| Cost, USD | 0.140 / 0.372 (2.7x) | 0.162 / 0.455 (2.8x) | 0.217 / 0.950 (4.4x) | 0.254 / 0.877 (3.5x) |
| Lines added | 240 / 497 (2.1x) | 254 / 556 (2.2x) | 496 / 1,600 (3.2x) | 598 / 1,422 (2.4x) |
| Files touched | 9 / 18 | 10 / 16 | 23 / 44 | 24 / 40 |
| Wall time, min | 5.45 / 5.55 | 2.92 / 7.12 | 3.19 / 9.06 | 5.06 / 7.78 |
| Total tokens | 504k / 1.81M | 716k / 2.15M | 803k / 4.39M | 878k / 4.14M |
| Output tokens | 7.8k / 21.6k | 8.2k / 20.8k | 13.8k / 45.9k | 16.2k / 42.2k |
| Coverage of changed classes, % | 100.0 / 100.0 | 100.0 / 99.1 | 94.3 / 99.3 | 95.7 / 99.2 |
| CPD Δ | 0 / 0 | 0 / 0 | 2 / 2 | 2 / 2 |
| PMD Δ | 1 / 4 | 1 / 4 | 0 / 1 | 1 / 1 |

The check sets differ between the spikes (new checks from a new prompt), so the % passed is not the same test.

### Audit and retry notes

- **Measured runs, isolation audit:** tasks 0 redos in 10 runs. Library 1 redo (one-shot-4: a shell command used a path that resolved outside the run folder). The redone run is the one scored; the wasted attempt is in the total.
- **Tickets:** both passed the touchpoint gate and rule equivalence on the first attempt (tasks $0.21, library $0.23 including the ledger).
- **Checks and review:** tasks 23 checks, library 25; reviewer flagged 0 and 0.
- **Runs** were sequential per domain (tasks, then library). No machine restarts or resumes were needed.

### Total cost

**$12.01 of the $35 hard cap** (`Get-SpentCost` over all Spike 8 session exports, soft target about $25).

| Part | Both domains |
|---|---|
| Tickets (S3) | $0.44 |
| Checks, impact analysis and review (S4) | about $1.02 |
| Reference solutions | $1.04 (tasks $0.23, library $0.81) |
| 10 measured runs, tasks | about $3.16 |
| 10 measured runs, library | about $6.35 (includes the audit redo) |

The run figures are ledger differences between stages, so "about".

### Findings

1. **The ceiling persists with rules-only tickets.** All 20 runs scored full marks (tasks 23 / 23, library 25 / 25). One-shot and process cannot be told apart on hidden checks, as in Spikes 6 and 7.
2. **The checks now target touchpoints the ticket does not name, and every run passes them.** Tasks: the overdue report and list, the member workload report, the task counts report and capacity after the move (checks 09, 10, 11, 22). Library: the member summary and list, the `blocked` flag, checkout, the payment limit, member removal and later fees (checks 03, 17-20, 24, 25). Each passed 10 of 10.
3. **Where these touchpoints appear in the inputs.** The check author found them in an impact analysis of the code (`impact.md`). The review reasons place them in `docs/api.md` and the README, which are in every run's repo: the overdue, workload and task-count reports and the member endpoints are documented in `docs/api.md`; "the member list and the summary use the same `balance`" and the 5.00 `blocked` rule are in `docs/api.md`; payments surviving member removal is in the README. In the code, the reports and the `blocked` flag are computed at query time from the task owner or the balance (`OverdueByMemberCalculator`, `TaskRepository.countByAssigneeAndStatus`, `MemberBlockedResolver`). The spike does not test which of these, if any, explains the result.
4. **Cost and size gaps are about as in Spike 7.** Process / one-shot cost: tasks 2.8x (Spike 7 2.7x), library 3.5x (4.4x). Lines added: 2.2x (2.1x), 2.4x (3.2x).
5. **Wall time differs in tasks (7.12 vs 2.92 min), not in library (7.78 vs 5.06, ranges overlap).** The reverse of Spike 7.
6. **Coverage separates the cells only in library** (95.7 vs 99.2, as in Spike 7). **PMD differs only in tasks** (Δ 1 vs 4, as in Spike 7). **CPD differs in neither.**
7. **Files touched** no longer differs by the rule in tasks (10 vs 16, ranges overlap); it still does in library (24 vs 40).
8. **Tests after the run** differ by the rule in both domains (655 vs 671; 649 vs 686), 2-6% of the suite.

### Known residuals

- **The reviewer flagged 0 of 48 checks.** The data cannot say whether that means the checks are fair or the reviewer is lenient; no second review was run.
- **Library concurrency checks 22 and 23** passed in all 10 runs. A race check can pass when the threads happen not to overlap. Checked after the fact: in all 10 library run clones the waiver code (`RecordWaiverProcessor`, in one-shot-1 `WaiverServiceImpl`) takes the existing member lock `memberService.getForUpdate(...)`, as payments do.
- **Spike 7 `{{BAD_PRACTICES}}` residual:** the Spike 7 solution prompt went out with the placeholder unfilled. Fixed in Spike 8 Task 1; the Spike 7 reference solutions were made with the unfilled prompt. Reference solutions are not a comparison point in either spike.
- **Library ticket drift:** no `GET` for waivers, so some rules ("permanent", "kept on record") are observable only indirectly; "allowed for expired members" is left out of the ticket and not checked.
- **Tasks free baseline:** 6 of 23 checks pass on `ex-start` (12, 16, 18-21), as in Spikes 6 and 7 (6 of 20).
- **The reference solutions saw the checks;** they prove the checks can be passed, nothing more.
- **5 runs per cell** is a small sample; outliers: tasks process-1 ($0.739, 4.03M tokens), library one-shot-3 (7.00 min).
- The Spike 7 vs Spike 8 columns use different check sets and ticket wording; a difference between them cannot be put down to one cause.

The spike makes no recommendation. What to try next is for Moshe and the builder to decide from this data.
