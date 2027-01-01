# Factory pilot - one week, one queue, human chooses

Not autonomous. The factory is a loop with the human at exactly two points:
choosing what enters, and merging what proves itself.

## The loop
1. **Collect** - tasks land in `templates/task-queue.md` format at
   `docs/task-queue.md` of the repo they change: title, why, acceptance
   checks, size, risk. Anyone/agent can add; adding is not approval.
2. **Choose** - human picks tasks up to the week's capacity in sessions.
   Everything else waits. L tasks are split before they can be chosen.
3. **Split** - M tasks: agent writes spec/plan (Superpowers), slices of one
   session each. S tasks skip spec/plan; the queue line is the spec.
   High-risk tasks: human approves the plan before Build.
4. **Build** - one slice per session, started by naming the
   session-protocol skill in the first message (skills are model-invoked;
   none auto-fires at session start in every harness), verify gate on.
   Parallel only across independent tasks, max 2-3 worktrees, only after
   week 1 data says the gate holds.
5. **Prove** - `pr` skill verdict + evidence package on every PR.
6. **Ship / learn** - human merges. Corrections during the week go through
   `/correct`; Friday: `weekly-hygiene`, one Week log line, tune one thing.

## Week 1 success criteria (measure, do not vibe)
- Every PR has an evidence package; zero "works on my machine" merges.
- Gate block rate and pr NOT READY rate are known numbers.
- At least 3 corrections logged, at least 1 became an automated check.
- Overhead stays under the cost budget; if not, the loop is the bug.

## Explicitly not in the pilot
Autonomous triage bot, unattended Ralph runs, auto-merge, multi-agent
hierarchies. Each needs week-1 numbers first.
