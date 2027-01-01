---
name: pr-author
description: Use when a branch is ready and a PR must be created or updated - a fresh, separate session processes what actually changed on the branch and writes the PR for a human reviewer, with a business-level visualization of the change. Humans still review, approve and merge; the agent only prepares. Runs after pr-prep READY, never instead of it.
---

# PR author - fresh eyes, business picture, human decides

## Why a separate session
The session that wrote the code is the worst narrator of it: it remembers
intent, not the diff. A fresh session reads only the branch as the reviewer
will - diff against base, commits, evidence - and describes what is really
there. Intent that is not in the diff does not go in the PR.

## Process (agent, fresh session/subagent)
1. **Read the branch cold.** `git diff <base>...HEAD`, commit list, pr-prep
   evidence. No chat history, no plan promises.
2. **Classify the change in business terms.** What behavior is different for
   a user/operator after this merges? What stays the same? If nothing
   user-visible changed, say so plainly (refactor/infra) and name the risk
   instead of inventing value.
3. **Visualize the substance, pick ONE primary visual:**
   - Flow changed -> Mermaid sequence/flow diagram, before vs after.
   - Data/schema changed -> Mermaid ER or a before/after field table.
   - UI changed -> screenshots of the real surface (from verify-app),
     before/after, states included.
   - Rules/logic changed -> decision table: input -> old result -> new result.
   - Pure refactor -> module map of what moved, explicitly "no behavior change".
   A diagram that restates file names is decoration; delete it.
4. **Write the PR body** (template below), cap ~60 lines plus the visual.
5. **Reviewer guide:** where to start reading, the 1-3 files that carry the
   risk, what to ignore (generated/mechanical), open questions for the human.
6. **Create/update the PR as draft.** Human reviews, requests changes,
   approves, merges. The agent never approves or merges its own PR.

## PR body template
```
## What changes (business)
<2-3 sentences: behavior before -> after, who feels it>
## Visual
<one diagram/table/screenshots>
## Evidence
<pr-prep verdict, counts, surface driven, not-checked list>
## Risk & rollback
<blast radius, feature flag/config, how to revert>
## Reviewer guide
Start: <file>. Risky: <files>. Ignore: <generated/mechanical>.
Open questions: <decisions only a human owns, or "none">
```

## Cost discipline
One fresh session per PR, reads the diff once. Reuse pr-prep evidence and
verify-app screenshots; never re-run checks for the write-up. Update the
same PR on new commits; regenerate only the sections the new diff touches.
