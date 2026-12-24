# Workshop and exercise: handoff (2026-12-24)

For a new session. Task: review the workshop idea, the exercise and the newest suggestions with fresh eyes.
Nothing here is closed to challenge. "Decisions" are Moshe's; "Previous agent's views" are only opinions.

## Read

| File | What | State |
|---|---|---|
| `ai-updates-december-2026.md` (repo root, Hebrew, untracked) | Moshe's suggestions and git repos to review | **Not reviewed by the previous session** |
| `workshop/workshop-guideline.md` | Workshop goal, audience, chapters, frameworks, logistics | Section 9.1 (exercise) is out of date |
| `workshop/agentic-workshop.pptx` | Deck, source of truth with the guideline | Exercise steps are placeholders. See `AGENTS.md` before editing |
| `workshop/exercise/` | The new exercise | See below |
| `workshop/exercise-spike-results.md` | Experiment data, spikes 1-8 | Complete |
| `workshop/exercises/README.md` | How spikes 6-8 were run, old exercises | Research history |

## Goal

Agentic coding is still software engineering. Teach participants to develop correctly with AI, across
frameworks (native harness, Moshe's stack-aware workflow, Superpowers, Agentcraft). Details: guideline sections 1-5.

## Moshe's decisions (2026-12-24)

- One good exercise: the **legacy library** app. "We can always delete from there, but it would be harder to create out of nothing at the smaller application."
- Organised by domain (DDD), then controller/service/repository/dto/model/mapper/config. Messy, over-complex code inside classes is fine.
- Blocking a one-shot is not required: "lets atleast have good excercise to work with".
- Alternative if it isn't good: keep searching the web for a ready-made exercise.
- No spike material in what participants get. Code must be complete.
- Split the exercise into parts. Tickets 2 and 3 approved.
- Delegate to low-cost models, work in parallel where possible.
- Earlier preference: a fair exercise, no hidden tricks or stakeholder-only knowledge.

## The exercise

`workshop/exercise/participant/`: `history.bundle` (start point, tag `ex-start`) and the tickets.
`workshop/exercise/facilitator/`: hidden checks, reference solution patches, notes. Participants get only `participant/`.

| Part | Ticket | Hidden checks | State |
|---|---|---|---|
| 1 | `ticket.md`, fee waivers | 25 (start 0/25) | Solution ported, 25/25, 682 tests pass |
| 2 | `ticket-2.md`, waiver list and account closure | 17 | Solution done, 17/17 |
| 3 | `ticket-3.md`, account statement | 17 | Solution done, 17/17 |

- App: about 530 classes, 643 tests passing at `ex-start`, grouped as `com.example.library.<domain>.<layer>` (catalog, membership, lending, fees, shared). Moves only, no logic changes.
- One large `LibraryController` remains in `shared.controller`; not split.
- Setup: `git clone history.bundle library`, `mvn test`. Java 21. Behind the proxy: `$env:MAVEN_OPTS='-Djavax.net.ssl.trustStoreType=Windows-ROOT'`.
- History commits are authored `exercise-lab`, which looks artificial.
- Solutions: `solution.patch`, `part2.patch`, `part3.patch`, applied in that order (needs `core.autocrlf=true`). Work clone: `%TEMP%\opencode\library-sol`. Results as reported by the agent: part 2 17/17 (713 tests), part 3 17/17 (740 tests).
- Part 2 start score is 4/17 (checks 10-13 pass with no work). Part 3 start score is 0/17.
- Part 1 `check_24` fails after part 2 (24/25): it removes a member who still owes money, which ticket 2 forbids. Expected, not yet handled in scoring.
- The solution agent read the reveal and notes files before implementing, so its passes are weak evidence of fairness.
- The three parts have never been run by a model as a chain, and no person has piloted them.

## Git

Branch `library-exercise-final`. `workshop/exercise/` and this file are **uncommitted**.
`main` equals `origin/main` (includes spike 8). `skills/java-testing/` and `ai-updates-december-2026.md` are untracked on purpose.

## What the experiments showed

- Spikes 1-8: every one-shot and every "process" run passed all hidden checks, including legacy code and rules-only tickets.
- In spikes 6-8 (5 runs per cell) process runs cost about 2-4x as much and added more code and tests. Files touched and wall time did not always differ.
- Quality instruments (PMD, CPD, coverage) mostly could not separate the two; this does not show equal quality.
- Not measured: chained multi-part work, weaker models, participants' understanding.
- The spikes used a single ticket each, on the old package layout.

## Ready-made exercises searched (READMEs only, nothing run, short search)

No drop-in fit was found for Java, brownfield, multi-part, hidden checks and any framework.

| Repo | Notes |
|---|---|
| https://github.com/JoranBergfeld/agentify-pet-clinic | Java PetClinic, six-stage method with peer review; chatbot feature on Azure |
| https://github.com/Zacaria/havesome-sdd | Framework benchmark with hidden tests and simulated product owner; no Java case seen; no license detected |
| https://github.com/gabeorlanski/scb-problems | Multi-checkpoint problems; Python harness, not brownfield |
| https://github.com/jkordick/wad-sdd-build-modernize | Full-day spec-kit lab, TypeScript |
| https://github.com/plannotator/spec-planning-frameworks | Same brief through several frameworks |
| https://github.com/jetbrains-academy/ai-dev-workshop | Python, Superpowers across tools; no license detected |

## Previous agent's views (challenge freely)

- Promise participants tests, written decisions and code they can defend, not "one-shot fails".
- A smaller app would be easier to review in a workshop slot (legacy process runs touched about 44 files). Moshe chose legacy anyway.

## Open

- Review the suggestions file against all of the above.
- Keep this exercise or adopt something found.
- Map parts to chapters; update guideline 9.1 and the deck.
- Measurement (Activity Tracking Kit), scoring script, setup script, pilot: guideline section 9.
