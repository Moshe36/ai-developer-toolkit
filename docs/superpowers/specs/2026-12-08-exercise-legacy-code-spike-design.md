# Design: Legacy-Code Spike (Spike 7)

Status: draft for review. Builds on `docs/superpowers/specs/2026-12-03-exercise-honest-spike-design.md` (Spike 6) and
`workshop/exercises/README.md`.

## 1. Why

In Spike 6, every run of both exercises got full marks, one-shot and process alike. The codebases were small, clean and
conventional, so any agent could read them end to end and change them safely. Real brownfield code isn't like that.

Moshe wants the code itself to be true legacy: over-engineered, layered, indirect, and hard to change correctly in one
pass, while the requirements, the API and the tickets stay exactly as they were. Only the code changes, so any change
in results comes from the code alone.

## 2. Goal, non-goals, anti-goals

**Goal:** regrow both exercises (tasks, library) with the same requirements and the same API, on legacy-style code from
the first commit to the reference solution. Then rerun the Spike 6 measurement and report the result.

**Non-goals:**
- Changing tickets: roadmap tickets, exercise tickets and their wording stay as they are.
- Changing the API: routes, JSON shapes, status codes and the error envelope stay identical.
- Changing hidden checks, scoring, the frozen one-shot and process prompts, the model, or the run count.
- Choosing a domain or making a workshop recommendation.

**Anti-goals (a failure even if it technically works):**
- **Tricks.** No hidden bugs, no traps, no names or comments that lie about behaviour, no knowledge that can't be found in
  the repo. Complexity must be the kind real teams produce, not puzzles.
- **Broken behaviour.** Every commit builds, every test passes, and the documented API holds.
- **Leaking intent to run agents.** S5 run agents still see only their clone and their prompt.
- **Clean code sneaking back in.** A commit written in a tidy, minimal style defeats the purpose.

## 3. Decisions (Moshe)

| # | Decision |
|---|---|
| L1 | Both domains are rebuilt. |
| L2 | Every stage that writes code is legacy-style: S0 seed, S2 history, S4 reference solution. Git history and docs too. |
| L3 | The API stays exactly as in Spike 6: same routes, request and response JSON, status codes and error envelope. |
| L4 | Requirements stay the same: the same Spike 6 roadmap tickets (T1–T24) are replayed in the same order. The exercise ticket is reused verbatim. |
| L5 | Hidden checks are reused unchanged. |
| L6 | Everything else from Spike 6 stays: model (`github-copilot/claude-sonnet-5.5#medium`), isolation, frozen prompts, 5 runs per cell, scoring, the real-difference rule, report data only. |
| L7 | Legacy everywhere: no class, package or structure in the code is fixed except the main package name and the injectable `Clock` bean (both required by the hidden checks). |
| L8 | The history must feel alive, not like 24 scripted one-shot commits: life events between tickets (§5.2), several commits per ticket, branches and merges. Scripts do the plumbing only. Who picks the events was left to the designer (see §12). |

This deliberately reverses one Spike 6 rule, "drift must come out of the process, not be designed in" (Spike 6 §4.1).
Legacy style is now designed in. Honesty is kept by keeping that intent away from S3 and S5 roles.

## 4. What "legacy" means here

The target: code a real enterprise team produces over years, with architects who loved patterns and deadlines that
never allowed cleanup. Every element below must be something a careful reader can follow in the code.

- **Over-engineering:** interfaces with a single implementation, abstract base classes, factories, builders,
  strategy-plus-registry, a generic `Processor<I, O>` or pipeline/handler chain, command objects, wide DTO → command →
  domain → entity mapping layers.
- **Indirection:** Spring application events and listeners, AOP aspects, custom annotations, configuration-driven rules
  (`application.yml` properties, rule tables), lookup by bean name or enum.
- **Scattered rules:** the same business rule enforced in several layers (controller, validator, service, listener,
  entity), sometimes in slightly different forms that agree in behaviour.
- **Half-finished migrations:** an old path and a new path side by side (`LegacyXService` and `XServiceV2`, a feature
  flag, an adapter), both live, with behaviour that matches the documented API.
- **Legacy tests:** tests in mixed styles (MockMvc, Mockito-heavy unit tests, some integration tests), brittle and
  coupled to internals, but all green.
- **Git history:** vague and mixed-quality commit messages ("fix", "WIP", "refactor stuff", "PROJ-12 changes"), some big
  mixed commits, occasional reverts or partial reverts.
- **Docs:** README and `docs/api.md` written in the same style, drifting in wording and structure. `docs/api.md` must
  still describe the API correctly (L3), because the exercise checks depend on it.

There is **no minimum and no ceiling** (Moshe: "go wild, do not stop at the first refactor"). Complexity accumulates
across every stage: every commit adds more patterns on top of the earlier ones and never simplifies them.

### 4.1 Bad-practice catalog

Taken from well-known anti-pattern sources (FizzBuzzEnterpriseEdition, Fowler's code smells and Anemic Domain Model,
Spring Boot anti-pattern write-ups). The seed and personas draw from this list. Each item must still produce correct
behaviour.

| Family | Practices |
|---|---|
| Speculative generality | Interfaces with one implementation, abstract base classes with one subclass, `AbstractBaseEntityServiceImpl<T, ID>`, generic `Processor<I, O>` and handler chains, plugin registries for 1–2 plugins, factories of factories, builders for 2-field objects. |
| Indirection | Spring application events and listeners carrying business rules, AOP aspects that validate or mutate, custom annotations driving behaviour, bean lookup by name or enum, service locator (`ApplicationContext.getBean`), `@Order`-dependent listener chains. |
| Configuration-driven logic | Rules, limits and status transitions read from `application.yml`, rule tables or enum maps; `@ConditionalOnProperty` beans; feature flags with both branches live. |
| Anemic model and scattered rules | Entities with public setters and no behaviour; the same rule checked in the controller, a validator, a service and a listener; status logic in `switch` statements across many classes; magic strings and status codes as constants classes. |
| Mapping layers | DTO → request → command → domain → entity → view, each with its own mapper or converter, some hand-written, some generic via reflection. |
| God and helper classes | A large `*Manager` or `*Facade` coordinating everything; `*Utils`, `*Helper` and `CommonService` with static grab-bags; deep inheritance for "reuse". |
| Half-finished migrations | `XService` and `XServiceV2`, `LegacyXAdapter`, a strangler facade switching on a flag or a field, two DTO generations, both paths live. |
| Copy-paste | Similar flows duplicated and diverging slightly in naming and structure, with the same behaviour. |
| Exception handling | Custom exception hierarchies, exceptions translated across layers, exception-driven control flow, several `@ControllerAdvice` classes with ordering. The documented error envelope must still come out exactly. |
| Primitive obsession and constants | Stringly-typed statuses, `Map<String, Object>` payloads between internal layers, `Constants` interfaces. |
| Transactions and persistence | `@Transactional` on everything, repository calls from listeners and aspects, custom repository fragments, `@Query` strings next to derived queries. |
| Tests | Mockito-heavy unit tests coupled to internals, `@SpyBean`, copy-pasted test setup, base test classes, mixed naming styles. |
| Git history and docs | Vague commit messages, oversized mixed commits, docs that drift in tone and structure (but stay correct about the API). |

Items that would cause incorrect behaviour are banned: swallowing exceptions so the result is wrong, race conditions,
unsafe concurrency, security holes, and data loss.

**Not allowed:** dead code that is actually called by mistake, misleading names, comments that contradict the code,
behaviour that differs from the documented API, deliberate bugs, and code that fails a build or test.

## 5. Pipeline changes per stage

| Stage | Spike 6 | Spike 7 |
|---|---|---|
| S0 seed | 8–10 clean classes | Same features and API as the Spike 6 seed, built legacy-style. Size: roughly 25–40 files under `src/main/java` *(builder's call)*. Moshe approves it. |
| S1 roadmap | Generated | **Not run.** Reuse the Spike 6 roadmap tickets T1–T24 verbatim. |
| S2 history | 24 commits, personas Careful / Rushed / New hire / Refactorer | A timeline of the 24 tickets T1–T24 with life events in between (§5.2), legacy personas (§5.1), several commits per unit of work, branches and merges. The API stays identical to Spike 6 after each ticket (§6). |
| S3 exercise ticket | Generated | **Not run.** Reuse the Spike 6 exercise ticket verbatim. |
| S4 checks | Generated | **Not run.** Reuse the Spike 6 hidden checks unchanged. |
| S4 solution | Senior developer prompt | Rerun on the new code with a legacy-style prompt (follows the codebase's existing patterns). Must score full marks. |
| S5–S7 | — | Unchanged. |

### 5.1 Legacy personas for S2

Round-robin in a fixed order. Each persona's prompt states plainly how they write code. No prompt mentions the
workshop, exercises, checks or agents.

- **Architect:** adds an abstraction layer for every new concept; prefers interfaces, factories and strategies.
- **Framework fan:** reaches for events, aspects, custom annotations and configuration-driven behaviour.
- **Copy-paster under deadline:** copies the nearest similar flow and adapts it; doesn't remove the original.
- **Migrator:** starts moving a concept to a "V2" design, keeps the old path working, leaves both in place.

All personas must keep the build and tests green and follow the API contract (§6). Every commit applies several §4.1
practices, not one. Personas also restructure the code they touch into their own style, layering on top of what earlier
personas built, and never simplify it. Wording is the builder's call within these descriptions.

### 5.2 Life events (L8)

Real legacy comes from time, pressure, partial knowledge, changing minds and team turnover, not from one tidy session
per ticket. The S2 timeline is the 24 tickets in order, with **about 14 life events** placed between them. Each event is
its own isolated developer session with a persona and its own commits. No event changes the API or the documented
behaviour; the gates in §6 still hold after every commit.

Event types (each used at least once per domain):

| Event | What the session is told |
|---|---|
| Hotfix | Production incident in one area, fix it fast; touch only that area; the session gets the area's files listed, not a tour. Lands directly on `main`. |
| Framework adoption | The team adopts a library or Spring feature (e.g. MapStruct, Lombok, Spring events, `@ConfigurationProperties`, Spring AOP) and converts part of the code, not all. |
| Architecture mandate | A new tech lead mandates a style (hexagonal ports and adapters, CQRS, a service layer per aggregate, a generic pipeline) and applies it to one or two areas only. |
| V2 migration start | Start moving a concept to a V2 design behind a config flag, keep both paths live. |
| Migration half-rollback | Part of an earlier migration is rolled back because of an "incident"; the rest stays. |
| Package reorganisation | Move part of the code to a new package scheme (by layer → by feature, or the reverse), leaving the rest. |
| Shared-utilities drive | Pull "common" logic into `*Utils`, `*Helper`, base classes and constants classes. |
| Test rewrite | Rewrite some tests in a new style (e.g. Mockito unit tests, a base test class) and leave the rest. |

**Commits and branches:**
- A ticket or event produces **1–4 commits**. The session works in steps; the script commits after each green step, with
  the persona's commit message.
- **About half** of the units are built on a feature branch and merged with a merge commit; the rest land directly on
  `main`. Hotfixes always land on `main`.
- Commit messages are written by the session in its persona's style (vague, ticket-prefixed, "WIP", "fix review" and so
  on), not cleaned up by the script beyond length.

**Partial knowledge:** hotfix, adoption and mandate sessions are told which area to work in and that they have little
time. They are not given a tour of the codebase.

Total history: roughly 60–90 commits per domain. *(builder's estimate)*

### 5.3 The timeline

The placement and parameters of events are **a fixed timeline written up front** per domain (a JSON file: unit order,
event type, area, persona, branch or `main`, step count). Same structure for both domains; the areas are domain-specific.
The timeline is reviewed by Moshe together with the seed (§8). *(designer's call: reproducible, testable and cheaper
than an LLM team lead.)*

## 6. Keeping the API identical (L3)

The Spike 6 tickets don't fix JSON shapes, so each S2 ticket session gets an extra input: the Spike 6 repo's
`docs/api.md` at the same ticket, labelled as "the agreed API contract for this change". Event sessions get the
`docs/api.md` of the last finished ticket and are told the API must not change. This leaks nothing to run agents;
developers are a build-time role.

**Contract test suites (HTTP-only).** For every Spike 6 ticket revision (seed, T01–T24) a contract suite is prepared
once, before S0:
- **library:** the Spike 6 `src/test` at that revision, unchanged (already HTTP-only, with a test `Clock` bean).
- **tasks:** the Spike 6 `src/test` at that revision, with every use of repositories and entities replaced by HTTP
  calls plus a test `Clock` bean. Tests that can't be expressed through the API (e.g. data that existed before a
  feature) are dropped and listed.
- **Proof:** each suite passes against the Spike 6 code at its own revision.

Gates, enforced by script:

1. **Per commit:** build green and all the repo's own tests pass (as in Spike 6, D12).
2. **Per commit:** the contract suite of the last finished ticket passes against the new code (scratch copy, the
   repo's own tests removed, the suite added).
3. **At `ex-start`:** hidden-check start scores equal Spike 6 exactly (tasks 6 / 20 with the same six checks, library
   0 / 22).
4. **Reference solution:** full marks (20 / 20 and 22 / 22), existing tests pass.

Constraints the hidden checks impose on the code: the main package stays `com.example.tasktracker` /
`com.example.library`; the API is reachable through MockMvc in a `@SpringBootTest`; the `java.time.Clock` bean stays
overridable by a test configuration. Nothing else in the code is fixed.

A failed gate goes back to the same session as a CI failure (Spike 6 Ruling 1: continue by session id).

## 7. Harness fixes first

Apply the "Before a re-run" list in `workshop/exercises/README.md` before any measured run: neutral run folder names, a
tool allowlist, fail sessions that didn't succeed, per-check start scores, tokens in the scorer, report tables built by
script, a portable scorer fixture, clearing `FETCH_HEAD` and reflog, route extraction fixes, and restricting spill-file
reads.

## 8. Complexity gate (Moshe)

After S2, a script reports per domain: files and classes, interfaces with one implementation, abstract classes, event
listeners, aspects, custom annotations, mappers, config-driven beans, commits, merges, CPD, PMD, test count and status.
This is compared with the Spike 6 history. Moshe reviews the code and the report and may reject the history before the
reference solution and runs. (Call depth is not measured; it needs a call-graph tool. Designer's call.)

## 9. Budget

Spike 6 spent $9.54 of $50; $40.46 remains. Estimate for Spike 7: contract suite port about $1, seeds about $1,
histories about $14–20 (about 38 sessions per domain, bigger code, more gate retries), solutions about $1, measured runs
about $8–12 (larger repos raise tokens). Total about $25–35. Stop and report if the next stage would exceed the cap.
*(builder's estimate)*

## 10. Success criteria

- Both histories pass every gate in §6, and Moshe approves them in §8.
- Start scores and reference solution scores match §6.
- All 20 measured runs pass the isolation audit.
- The report gives the same metrics as Spike 6, per domain, plus a comparison against the Spike 6 numbers.

## 11. Outputs

- New facilitator root `C:\Users\moshemoa\exercise-lab-legacy\<domain>\`. Spike 6 outputs are kept untouched.
- New exercise folders `workshop/exercises/tasks-legacy/` and `workshop/exercises/library-legacy/` in the same layout as
  today. *(builder's call on names)*
- A Spike 7 section in `workshop/exercise-spike-results.md`.

## 12. Calls made by the designer (check these)

- **No Spike 6 rerun.** Spike 7 is compared with the published Spike 6 numbers. The report states that the §7 harness
  fixes also changed between the two spikes. A rerun would cost about $8–12 and risk the cap.
- **Commits:** 1–4 per ticket or event, about half via branch and merge (§5.2). Each commit carries a `Unit: Unn`
  trailer and ticket commits also `Ticket: Tnn`, so resume and contract lookup work.
- **Life events chosen by a fixed timeline**, not by an LLM team lead (§5.3).
- **Gate retries:** up to 3 CI-failure rounds in the same session. After that, one fresh session for the same unit,
  starting from the last commit before the unit. If that also fails, stop and report.
- **Rejection loop:** Moshe may reject the seed (with the timeline) or the history up to 2 times per domain, with
  persona, event or seed wording adjusted from his feedback. A third rejection stops that domain and is reported.

## 13. Left to the builder

- Seed size and contents within §4 and §5.
- Persona and event wording within §5.1 and §5.2.
- The exact timelines within §5.2 and §5.3.
- How the tasks contract suites are ported, within §6.
- Complexity metric scripts.
- Folder names.
