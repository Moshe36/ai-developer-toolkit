# Design: Honest Exercise Spike (Simulated-History Pipeline)

Status: draft for review. Context: `workshop/workshop-guideline.md` section 9.1, and `workshop/exercise-spike-results.md`
(spikes 1–5).

## 1. Why

Spikes 1–5 found that Sonnet 5.5 (medium) one-shots every exercise we built at full marks. An audit showed those spikes
leaked the design, so their answer to "is the exercise complex enough?" can't be trusted:

1. The same agent wrote the ticket and the hidden checks. The tickets read like specs and named the hard parts
   ("however they try to do it", "just like a returned copy would").
2. The process prompts named the collisions (for example "reopen, bulk", "jobs, listeners, importers").
3. One LLM wrote the codebase to be found: self-describing legacy names, tests for every legacy path, README hints.
4. The checks were capped at what the ticket spelled out.
5. Each cell had a single run.
6. The runs were subagents that inherited this session's instructions and sat next to the checks folder.

This spike rebuilds the pipeline so that each of these leaks is removed. It then measures again whether a one-shot and a
process run differ.

## 2. Goal and non-goals

**Goal:** an honest answer, for both domains, to these questions: does a fair brownfield exercise exist where a
Sonnet-medium one-shot and a Sonnet-medium generic process run differ measurably? On which metrics, and by how much,
taking noise into account?

**Non-goals:**
- building the final workshop exercise;
- writing participant briefs;
- Gherkin or Cucumber (JUnit hidden checks are fine for the spike);
- the React port;
- the Activity Tracking Kit;
- trying the real frameworks (Superpowers, Agentcraft and so on).

**Anti-goals:**
- **Any role seeing material from a later role.** If the developer, ticket author or run agent can see checks,
  solutions, the roadmap or workshop intent, the spike is invalid.
- **Making the exercise hard with tricks.** The fairness rule still holds: every check must be derivable from the
  ticket, the existing code and common sense.

## 3. Decisions (made with Moshe)

| # | Decision |
|---|---|
| D1 | Both domains: task tracker and library lending. |
| D2 | Model for every role and every run: `github-copilot/claude-sonnet-5.5#medium`. |
| D3 | Separate blind roles: the codebase author, the ticket author and the check author are different, isolated agents. |
| D4 | The codebase is grown through a **simulated history** of 12 PM-style tickets, implemented one per fresh session by "developers" with varied instructions. |
| D5 | The history starts from a **tiny seed** of about 8–10 classes per domain, which Moshe reviews before the history runs. |
| D6 | The process side is a **frozen generic prompt**, written before any ticket exists, identical for both domains, with no domain words. |
| D7 | **5 runs per cell.** Cells are domain × {one-shot, process}, so 20 runs in total. Report the median and the min–max range. |
| D8 | **Clean standalone runs.** Each run is a separate `opencode run` process, started in its own repo folder, with a clean config: no skills, plugins, global instructions or `AGENTS.md`. All facilitator material lives outside any folder a run can reach by relative paths. |
| D9 | Score on correctness (hidden checks), coverage of changed code (JaCoCo), duplication (CPD), PMD and cost (session export). |
| D10 | Moshe reviews the exercise ticket and the hidden checks before any measured run. |
| D11 | **One pass per domain.** The spike reports honestly whatever the result. If there's no gap, Moshe and the builder decide the next step from the data. There is no automatic retry loop. |
| D12 | **Green build per history commit.** If a developer session leaves the build red, it is told so (as CI would) and must fix it before committing. Drift stays; broken builds don't. |
| D13 | **Cost cap: $50 in total** for both domains, including re-runs. The orchestrator tracks the total cost from the session exports after every session, and stops and reports if the next stage would exceed the cap. |
| D14 | **Developers keep the docs current.** History developers keep `README.md` and `docs/api.md` up to date as part of done, as any developer would. That's how S1 and S3 see the real system. *(builder's call)* |
| D15 | **History gate.** After S2, a script reports class count, test status and CPD count. Moshe may reject the history before S3. *(builder's call)* |
| D16 | **Rejected or unpassable checks are dropped.** If fewer than 15 remain, a fresh S4 session runs, blind to the earlier `REVEAL.md`. *(builder's call)* |

## 4. Pipeline

Each stage runs in its own isolated session and gets only its listed inputs.

```
 S0 seed ──► S1 roadmap ──► S2 history (12 commits) ──► S3 exercise ticket ──► S4 checks + solution ──► [Moshe review] ──► S5 runs (5×2 per domain) ──► S6 scoring + audit ──► S7 report
```

| Stage | Role | Sees | Never sees | Produces |
|---|---|---|---|---|
| S0 | Seed author | This section only | Everything later | Seed repo of about 8–10 classes: entities, one controller, error envelope, injectable `Clock`, one API test, `pom.xml` (Java 21, Spring Boot 3.5, JPA + H2). Moshe approves it. |
| S1 | Roadmap PM | The seed's README and API doc | Workshop intent, the exercise, checks | 12 short PM-style tickets: goal and business rules in plain language, no class names, no hints about the implementation. Realistic product growth for the domain. |
| S2 | Developers | The current repo and one ticket | Other tickets, the roadmap, workshop intent | One commit per ticket, with a real message. Each session gets one developer persona (see 4.1). |
| S3 | Exercise PM | The final repo's README and API doc, as a PM would see them | The code, checks, the history tickets' intent, workshop intent | **One** exercise ticket for the next feature: about 45–60 minutes of human work, goal and rules in plain language. No endpoints unless a PM would name them, no error codes, and no "make sure every path …" phrasing. |
| S4 | Check author | The final repo and the exercise ticket | The history roadmap, the personas | About 15–25 hidden JUnit/MockMvc checks plus `REVEAL.md`, applying the fairness rule (section 6). Also a reference solution from a **separate** session, used only to prove every check can be passed. |
| S5 | Run agents | Only their own clone of the final repo, and the ticket or frozen process prompt | Everything else | The implementation. |
| S6 | Scorer (scripts, not an LLM) | The run repos, checks, exports | — | Scores and the audit result. |
| S7 | Reporter | Scores and the audit | — | A new section in `workshop/exercise-spike-results.md`. |

### 4.1 Developer personas for S2 (natural drift)

Each of the 12 tickets gets one persona, assigned round-robin in a fixed order. The persona is written in plain words in
the developer's prompt:

- **Careful:** reads the related code, reuses what exists, adds tests.
- **Rushed:** "the demo is in an hour". Gets the feature working with minimal reading and few tests.
- **New hire:** doesn't know the codebase. Reads only the files it needs, and follows its own habits where the
  codebase's conventions aren't obvious.
- **Refactorer:** may clean up what it touches, but only within the ticket's files.

No persona or ticket may mention legacy, duplication, hints, the workshop or future exercises. Drift must come out of
the process, not be designed in.

### 4.2 The frozen process prompt (D6)

This prompt is written and committed into this document **before S1 runs**, and it is never changed afterwards:

> Before writing code: read the codebase (main, tests, docs) and write down its conventions. For each rule in the
> ticket, list every code path in this codebase that can violate or interact with it, and every collision with existing
> behaviour or existing tests. Write down open questions and the decision you take for each. Then write a short plan.
> Implement test-first: for each step write a failing test, then the code, following the existing conventions, with
> small, well-named methods and no duplication. Finally run the full test suite and re-check your diff against your
> list of paths and collisions. Do not ask questions; nobody will answer. Do not commit.

The one-shot prompt is:

> Implement this ticket completely, in one go, without asking questions. Make sure the project builds and the tests
> pass. Do not commit.

Both prompts end with the ticket text, verbatim.

## 5. Isolation (D8)

- **Facilitator root:** `C:\Users\moshemoa\exercise-lab\` (outside `%TEMP%\opencode` and outside the toolkit repo).
  It holds `seed\`, `roadmap\`, `history-tickets\`, `checks\`, `solution\`, `exports\` and `scores\`, one subfolder
  per domain.
- **Run root:** `C:\Users\moshemoa\exercise-runs\<domain>\<cell>-<n>\`. Each run gets its own fresh clone of the final
  repo, with git history (the history is part of the brownfield) but with **no remotes** and no tags besides `ex-start`.
- **How each run starts:** `opencode run --standalone --model github-copilot/claude-sonnet-5.5#medium --auto
  --format json "<prompt>"`, with the working directory set to the run folder. The config is a clean one: an empty
  config dir and no global instructions, skills, plugins or MCP servers. The builder must find out how this OpenCode
  version selects the config dir (for example an environment variable) and prove that it is clean, by asking a test run
  to list the instructions and skills it has.
- **Same isolation for every LLM role (S0–S4):** each one runs as its own standalone process in its own folder, holding
  only its listed inputs.
- **Audit (S6):** export every run session and fail the run if any tool call touches a path outside its run folder, the
  Maven local repo or the JDK. Also check for skill or tool names outside the basic coding tools. A failed audit
  invalidates that run, and it is re-run.

## 6. Fairness rule for checks (unchanged from the guideline)

A check is kept only if a senior reviewer would call its failure a bug **under any reasonable product choice**, and only
if it can be derived from the ticket, the existing code (including its git history) and common sense. Checks test
invariants and consequences, never one particular choice. Open choices are accepted either way. Every check in
`REVEAL.md` states which code path or collision it targets and why it is fair. Moshe reviews them (D10) before S5.

## 7. Measurement (D9)

For each run:

- **Hidden checks passed / N.**
- **Existing tests:** PASS or FAIL.
- **Line coverage of changed or added classes**, using the run's own tests (JaCoCo). The hidden checks are excluded.
- **CPD duplicate blocks** at 50 tokens. Also the CPD **delta** against `ex-start` for the changed files.
- **PMD quickstart violations:** total and delta.
- **Lines added and removed, files touched.**
- **Cost in USD, tokens, wall time:** from `opencode session export`.

For each cell: the median and the min–max range of every metric. **A difference counts as real only if the two cells'
ranges don't overlap**, or the medians differ by more than the larger range. The report says this explicitly.

## 8. Success criteria for this spike

- Every stage ran with its listed inputs only, and the audit passed for all 20 counted runs.
- Moshe approved the seed (D5) and the ticket and checks (D10).
- The report answers, per domain, whether one-shot and process differ on correctness, and which other metrics differ
  beyond noise.

## 9. Left to the builder

- Exact seed contents within the limits in S0.
- Script implementation (verify, quality, coverage, audit, run orchestration).
- Persona wording, within section 4.1.
- Folder layout below the roots in section 5.
- Running runs in parallel or in sequence. Parallel is fine, as long as each run keeps its own folder and process.
