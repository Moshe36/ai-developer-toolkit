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

### 1. The exercise (next step, blocks most other items)

**Goal.** One existing Spring Boot service with one feature delivered in parts. Each part gives participants a place to apply the practice of the chapter just taught, and a score that shows whether the practice helped.

**What the exercise must be**

- **Brownfield.** Existing code with its own rules, tests and history. Strong models one-shot greenfield tasks, which teaches nothing.
- **Not one-shottable, but fair.** A strong model given the task in one prompt should likely miss some hidden criteria. The misses must come from real engineering gaps (unclear requirements, existing conventions, interactions with existing behaviour, edge cases a good brief or plan would surface), never from tricks, puzzles or rules nobody could guess.
- **Hidden criteria tied to the scope.** Every hidden test checks behaviour that belongs to the part's stated goal. A participant who clarifies requirements, reads the code and plans well can reach them.
- **Readable in a workshop.** Small enough that a participant can understand the codebase in minutes and judge the agent's code. Java 21, Spring Boot 3, standard layering (controller, service, repository), no exotic libraries.
- **Room for quality to vary.** The task should allow both clean and messy solutions, so the quality score (complexity, CRAP, duplication, conventions) moves with how the participant worked.
- **Parts build on each other.** Each part starts from the previous part's result. Provide a reset point per part so a participant who failed can continue.

**Each part should exercise its chapter**

| Part | Chapter | What the part needs |
|---|---|---|
| 0 | Warm-up | A small, real change that back-and-forth prompting usually gets partly wrong |
| 1 | Context | A task that continues earlier work, so a heavy session vs. a fresh session with a handoff gives different cost and results |
| 2 | Requirements and design | Ambiguity a good brief and clarifying questions resolve; enough moving parts that a plan pays off |
| 3 | Standards | Conventions in the codebase that an agent breaks unless told, and that an instruction or skill can capture |
| 4 | Evaluations | Edge cases participants can find by writing scenarios, and a place to add a deterministic gate |
| 5 | Put it together | A final part that combines the above, done with a chosen framework |

**Deliverables**

- The domain and the starting codebase. `workshop/task-tracker/` is a candidate base; check what it already contains before reusing it.
- The part briefs (what participants see) and their reset points.
- Hidden acceptance tests in Gherkin and the Cucumber step definitions that run them.
- The scoring script: correctness (hidden tests), quality (PMD, JaCoCo with a CRAP-score script), cost (Activity Tracking Kit).
- The provided "heavy" session for part 1 (a session to load, or a large context file).
- A pilot: run each part with a strong model in one shot and confirm it misses some hidden criteria, then with a good process and confirm it can pass.

### 2. Measurement

- Verify that the Activity Tracking Kit reports tokens and cost in both OpenCode and Copilot.

### 3. Deck

- Fill the placeholders once the exercise exists: exercise steps, scoring command, setup, framework demos.
- Update slides 1–2, which still describe the old "try all four workflows" plan.
- Review the other chapters for redundancy and off-focus slides, as was done for Evals. Context and Standards are the longest.
- Decide on the hidden backup slides at the end of the deck (old Evals versions): keep or delete.
- Speaker notes outside Evals may still refer to the old "trials" plan.
- Small fixes: slide-number position on a few slides; notes on the "Standards made reusable" divider.

### 4. Setup

- Fix `scripts/setup.ps1:32` (`$repo = $PSScriptRoot` points to `scripts/`).
- Adapt the script to enterprise paths and skill sources.
- Check that every framework installs and that switching between them works in both harnesses.

### 5. People and logistics

- Chapter owners (Danny, Tom, Assaf, Dor) and Moshe's review.
- Timing per chapter (kept out of the deck).
- Which theory parts to record.
- A pilot run.

### 6. Later

- Port the exercise to React.
