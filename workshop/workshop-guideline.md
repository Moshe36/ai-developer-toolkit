# Agentic Development Workshop: Guideline

This is the source of truth for the workshop design. Other files (`workshop-plan.md`, the deck) are older and are aligned to this one, not the other way round.

## 1. Goal

**Main idea:** agentic coding is still software engineering. The workshop takes the practices we already know (requirements, design before code, standards, onboarding, testing, code review, definition of done) and shows how they apply when working with agents.

Participants leave with:

- **Understanding.** The old practices still hold, and they know how each one looks in an agentic workflow.
- **Knowledge of the frameworks.** They know several frameworks that package these practices (Superpowers, Agentcraft, Moshe's stack-aware workflow, the harness's built-in tools) and have tried at least one. Nobody knows yet which framework is right, so we present the options and let people choose. The end goal is that the frameworks are installed on every participant's machine.
- **Confidence.** They know *what* they are doing and *why* it works, because they measured it themselves.

## 2. Audience

- Developers who use AI daily and believe they use it well, but in practice go back and forth with the chat.
- They have heard of skills, agents and context, so the basics get only a short refresher.
- Not zero to hero, and not advanced. Aim for about 80% of what we could deliver, so people can absorb it. There will be more workshops.

## 3. Format

### One large exercise, in parts

- One existing Spring Boot codebase. Brownfield, so a strong model can't one-shot it.
- The exercise is split into parts. Each chapter ends with the next part, which builds on the previous one.
- The same exercise all day, so each chapter's result is comparable with the previous one. Participants who learn the exercise's tricks are trusted to keep going without feeding the answer to their agent.
- React is out of scope for now. Once the Spring Boot flow works, it is ported to React.

### Theory and practice in every chapter

- Each chapter: short theory, a hands-on step, a measurement, and a debrief.
- Theory topics get a small exercise too. Example for context: continue a task from a massive pre-loaded session, then do it again in a fresh session after a handoff, and compare.

### Participants score their own work

Participants run a scoring script themselves and get numbers for:

- **Correctness:** hidden acceptance tests written in Gherkin (Tom's idea).
- **Code quality and readability:** static analysis, such as complexity, lint and conventions.
- **Cost:** tokens and money, through the company's **Activity Tracking Kit** (not yet verified in practice).

No anti-leak safeguards. They are not relevant here.

### Participant activation

- Pair reviews of plans.
- "Who managed to break the agent's code?": participants present on stage, speakers rotate, and the room discusses what they did and whether they fully understood the feature.
- Discussion of results in every debrief.

## 4. Chapters

The deck follows these chapters. Every chapter ends with an exercise-step slide (placeholder until the exercise is designed). Slide numbers below are the deck as of the restructure. No times go into the deck.

| # | Chapter | Old-world practice | Deck slides | Exercise step | What participants measure |
|---|---|---|---|---|---|
| 0 | Opening and warm-up | — | 1–11 (incl. the exercise, scoring, step 0) | Run the first part in their usual style. No lecture about it; the score speaks for itself. | Baseline: correctness, quality, cost |
| — | Frameworks: the toolbox for the day | The whole process as a methodology | 12–22 (A–D, practice map, spec-driven development, choosing a model) | Not a separate step: participants may use any framework in any step | — |
| 1 | Context | Knowing what your teammate knows; handoffs | 23–38 | Continue from a massive session, then a fresh session after a handoff | Tokens, cost and correctness, heavy vs. fresh session |
| 2 | Requirements and design before code | Requirements, design review, planning | 39–53 | Brief, agent asks questions, plan, pair review of plans, implement the next part | Correctness and rework vs. the baseline |
| 3 | Standards made reusable | Coding standards, onboarding a new hire | 54–66 | Write instructions or a skill for the codebase's conventions, then implement the next part | Quality with vs. without the skill |
| 4 | Evaluations and deterministic checks | Testing, CI, code review, definition of done | 67–80 (incl. a deterministic check, how the score is computed, break the agent's code) | Write tests or Gherkin scenarios to break the agent's code, then add a hook or gate | "Who broke it?" on stage; scores after the gates are added |
| 5 | Put it together, make it yours | — | 81–87 (make it yours, choose/adapt/apply, step 5, your scores, closing) | The last part with a framework of their choice | Their own scores vs. their warm-up (no class scoreboard) |
| — | Optional, if time allows | — | 88–112: buzzwords, future, toolbox, bonus, advanced evals (setup eval, more checks). 113–119: hidden backup of the old and merged Evals slides | — | — |

Nothing is cut from the deck. Non-core sections sit after "Thank you" as optional material.

## 5. Frameworks

- **A. Native.** The harness as it comes: direct requests and built-in plan mode. A legitimate approach and the baseline.
- **B. Moshe's stack-aware workflow.** `grill-me` for clarification when useful, skills for our actual stack (`frontend-dev-guidelines`, `backend-dev-guidelines`), targeted agents and lean shared instructions. A separate workflow from Tom's.
- **C. Superpowers** (github.com/obra/superpowers). A full process: brainstorming, worktree, plan, subagent-driven or inline execution, test-driven development, code review, finishing the branch. The human approves the design and the plan, and chooses how to finish.
- **D. Tom's Agentcraft** (github.com/tom-dorofeyev/td-agentcraft-kit). Language-agnostic engineering standards enforced through specialist roles. `code-workflow` runs Builder, then scope review, then quality and architecture review, then Refactorer, then verification, **sequentially** in fresh sessions. Findings are tracked, with a five-cycle cap; `planner` and `implementer` handle larger tracked work.

The frameworks overlap: Agentcraft also has a `grill-me` skill, and Superpowers also delegates. Compare how they handle decisions, context, scope and verification, not their names. Make the active framework explicit so a trial doesn't mix the mandatory instructions of two of them.

## 6. Logistics

- Full workday: coffee from 08:30 (possibly 08:00), teaching from 09:00, lunch 12:00–12:40, finish around 16:00.
- 15–20 developers, each working on their own laptop.

## 7. Setup

- The toolkit's setup script (`setup.bat`, which calls `scripts/setup.ps1`) is the common entry point for preparing every harness. It needs adapting to enterprise paths and skill sources.
- Windows is in scope; Linux comes later.
- Known issue, not yet fixed: `scripts/setup.ps1:32` sets `$repo = $PSScriptRoot`, which resolves to `scripts/`, while later paths assume the repository root.
- Before the day, check: installation, authentication, model access, repository build, skill and agent discovery, and one tiny end-to-end task in each harness.

## 8. Building and running the workshop

- **Delegation.** Moshe owns the workshop; each chapter has an owner (for example Danny, Tom, Assaf, Dor) and Moshe reviews what they deliver. If people don't respond or help, escalate to Gal.
- **Presenter rotation.** In later runs, presenters rotate, as in Gal's PR workshop.
- **Recording.** Theory segments are recorded for offline viewing, so later runs can focus on hands-on practice.

## 9. Open items

1. Exercise domain and the split into parts (next step).
2. Chapter owners.
3. Verifying the Activity Tracking Kit for cost measurement.
4. Timing per chapter.
5. Content of new slides, mainly for chapter 4.
