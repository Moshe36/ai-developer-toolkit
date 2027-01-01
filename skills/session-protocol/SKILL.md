---
name: session-protocol
description: Use at the start of any development session and whenever context feels polluted, the task changed mid-session, or the agent is looping - to open clean, work in slices, and close with state on disk. Not for one-question chats.
---

# Session protocol

## Open (2 minutes, agent does it)
1. State the goal in one sentence and the slice you will finish this session.
2. Read state on disk before code: spec/plan, last verified.log, corrections
   log tail. Do not re-derive what is already written.
3. Baseline: run the fast check on the untouched tree. Red baseline = report
   it, fix or quarantine before building on it.

## Work
- One slice at a time. Finish = gate green + evidence, then next slice.
- Fresh context per slice when the harness allows (subagent/worktree);
  the plan file is the memory, not the chat.
- Stop and ask when: requirements conflict, a guardrail blocks twice,
  the fix needs a decision only the human owns, or cost is about to 2x.
  Otherwise decide, note the decision in the plan, keep moving.
- Loop detector: same error 3 times, or re-reading the same files, means
  stop, write what is known to the plan, restart the slice fresh.

## Close (agent does it)
1. pr-prep verdict or explicit NOT READY with what remains.
2. Update plan/state files: done, next slice, open decisions, corrections
   that still need `/correct`.
3. One-line handoff a fresh session can start from without this chat.
