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
