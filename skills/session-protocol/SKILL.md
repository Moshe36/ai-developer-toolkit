---
name: session-protocol
description: Use at the start of every coding session (first message of a new chat on a task), when resuming work from a handoff, when context feels polluted or the agent is looping, and before ending a session - to resume from state on disk and leave a handoff. Not for one-question chats.
---

# Session protocol

Thin wrapper only. Superpowers owns the inner flow: spec/plan (writing-plans),
baseline (using-git-worktrees), per-task gate, stop rules and ledger
(executing-plans), fresh context per task (subagent-driven-development),
3-failed-fixes rule (systematic-debugging). Do not restate them here.

## Open
1. Goal and the slice this session finishes, one sentence each.
2. Resume from disk, not chat: the plan ledger or the last handoff line in
   the task queue. Do not re-derive what is already written.

## Work - only what Superpowers does not cover
- Sessions without a plan (queue size S): the queue line's acceptance checks
  are the spec; the verify gate is the per-slice check.
- Stop and ask when cost is about to 2x the estimate.
- Re-reading the same files with no new edit = looping: write what is known
  to the plan/handoff, restart the slice fresh.

## Close
1. Ready for review: `pr` skill phase 1 verdict. Otherwise NOT READY plus
   what remains.
2. Corrections from this session: `/correct` now, or list them as open.
3. One handoff line in the task queue's In progress entry: done, next
   slice, open decisions. A fresh session starts from it without this chat.
