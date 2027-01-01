# Opus prompt - build the PR dashboard MVP

Read docs/pr-dashboard/README.md, skills/pr/SKILL.md, docs/workflow.md,
docs/cost-budget.md first. This toolkit repo only for code; project repos
are accessed read/branch/PR only via Azure DevOps, never copied in.

1. Inventory first, report before building: agent CLIs available headless,
   ADO flavor (cloud/on-prem) and auth that works with the operator's
   Windows identity (az login / credential manager), existing local PR
   tool - what to reuse. No secrets in repo/config/logs, ever.
2. Build the MVP to the acceptance criteria in the spec, smallest thing
   that works: local Node/TS server + static UI, config example with
   placeholders, gitignored real config.
3. Phase 2 of the pr skill must run as a fresh agent session with only
   branch+base+evidence. Prove it in the run history.
4. V1 = open PRs by others: list across repos, fresh-session review,
   update PR description where permitted (original preserved, generated
   section marked), else comment/copy path with clear UI. Approve/Reject
   = ADO reviewer vote as the operator; show identity before acting;
   severe findings block one-click Approve unless override reason typed
   and recorded. Creating new PRs is phase 2 - do not build it yet.
5. Verify on a real open PR by someone else end-to-end (list -> review ->
   update description or comment -> vote),
   with evidence. English .md only. Do not touch instructions/SHARED.md.
6. Report: what works, what is stubbed, cost per prepare run, next slice.
