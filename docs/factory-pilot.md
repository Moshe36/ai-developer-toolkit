# Factory pilot - one week, one queue, human chooses

Not autonomous. The factory is a loop with the human at exactly two points:
choosing what enters, and merging what proves itself.

## The loop
1. **Collect** - tasks land in `templates/task-queue.md` format (one file per
   project, kept in the project or toolkit): title, why, acceptance checks,
   risk. Anyone/agent can add; adding is not approval.
2. **Choose** - human picks 1-3 tasks for the week. Everything else waits.
   This is the anti-overload gate: capacity is stated before work starts.
3. **Split** - agent writes spec/plan per task (Superpowers), slices small
   enough for one session each.
4. **Build** - one slice per session, session-protocol, verify gate on.
   Parallel only across independent tasks, max 2-3 worktrees, only after
   week 1 data says the gate holds.
5. **Prove** - pr-prep verdict + evidence package on every PR.
6. **Ship / learn** - human merges. Corrections during the week go through
   `/correct`; Friday: gate-stats + scorecard, 5 minutes, tune one thing.

## Week 1 success criteria (measure, do not vibe)
- Every PR has an evidence package; zero "works on my machine" merges.
- Gate block rate and pr-prep NOT READY rate are known numbers.
- At least 3 corrections logged, at least 1 became an automated check.
- Overhead stays under the cost budget; if not, the loop is the bug.

## Explicitly not in the pilot
Autonomous triage bot, unattended Ralph runs, auto-merge, multi-agent
hierarchies. Each needs week-1 numbers first.
