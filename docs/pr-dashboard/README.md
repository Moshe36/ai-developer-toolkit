# PR Dashboard - product spec

Turn the toolkit's `pr` skill into a product a manager can operate:
one dashboard over a configured list of projects (Azure DevOps repos).
The agent does the PR work; humans approve/reject from the dashboard.

V1 SCOPE (operator decision 2027-01-01): existing OPEN PRs opened by
OTHERS. The dashboard reviews their changes and, where permission allows,
updates the open PR (description/visual). Creating new PRs from branches
is phase 2, not v1.

## User story (v1: open PRs by others)
1. Dashboard lists OPEN PRs across configured projects/repos: author, age,
   target branch, policy/build status, reviewer votes, comment threads.
2. One click "Review": fresh agent session reads the PR diff cold (source
   vs target), runs the pr-skill analysis: business description, one
   visual, evidence checks it can run, risks, reviewer guide, and a
   findings list (house-rule violations, missing tests, unclear intent).
3. Dashboard shows the review. If the operator has permission to edit the
   PR, one click "Update PR description" writes the generated
   business/visual section into the ADO PR description (appended under a
   clearly marked generated heading, original text preserved). If no
   permission, the generated text is copyable and/or posted as a PR
   comment thread instead - never fail silently.
4. Reviewer (manager) can Approve / Reject (vote) / comment from the
   dashboard. ADO remains the system of record; the dashboard is a lens
   + remote control, never a fork.
5. Phase 2 (later): Prepare/Open new PRs from branches, per earlier design.

## Non-goals (v1)
Auto-merge, auto-approve, bypassing branch policies, multi-user auth server,
hosting for the whole org. Local-first, single operator, then evaluate.

## Auth - Windows credentials, no secrets in repo
- Runs locally on the operator's Windows machine, under their identity.
- Azure DevOps access via the operator's existing sign-in: prefer
  `az login` / Azure CLI devops extension or Git Credential Manager token
  already on the machine; fallback: PAT stored in Windows Credential
  Manager (never in config files, never in this repo, never logged).
- All ADO calls are made as the operator; votes/approvals are theirs.
  The dashboard must show whose identity will act before approve/reject.

## Architecture (proposed, Opus to validate on the real machine)
- Local web app: small Node/TypeScript server + static UI, `npm start`,
  opens localhost. No build-step-heavy framework for v1 unless justified.
- Config: `pr-dashboard.config.json` (gitignored) - ADO org/project,
  repo list with local clone paths, base branch per repo, reviewers.
  Ship `pr-dashboard.config.example.json` with placeholders only.
- Agent runner: invokes the locally installed agent CLI (Claude Code /
  Copilot / Codex - whichever is present) headless with the pr skill,
  captures verdict + evidence + PR body to a run folder per branch.
  Phase 2 MUST be a fresh session/subagent with only branch+base+evidence.
- ADO client: REST API (pull requests, reviewers/votes, threads) with the
  operator credential above. Draft PR creation, publish, vote approve(10)/
  reject(-10)/wait(-5), list open PRs with policy status.
- State: run history on disk (JSON), so a restart loses nothing.

## Screens (v1, keep it boring and clear)
1. Open PRs: table across projects - repo, PR, author, age, policies,
   votes, last review verdict, actions [Review] [View].
2. PR detail: business description, visual (Mermaid rendered / table /
   screenshots), findings, evidence, reviewer guide, diff stat,
   [Update PR description] [Post as comment] [Approve] [Reject]
   [Open in ADO]. Permission state shown before any write.
3. Settings: config path, identity in use, agent CLI detected.

## Acceptance criteria
- [ ] Fresh machine: clone toolkit, copy example config, fill org/repos,
      `npm start`, dashboard lists open PRs across >=2 repos.
- [ ] Review on a real open PR by someone else produces business
      description + visual + findings without opening a terminal.
- [ ] Update PR description works where permitted (original preserved,
      generated section marked); where not permitted, comment/copy path
      works and the UI says which path was used.
- [ ] Approve/Reject from dashboard lands as the operator's vote in ADO,
      visible in ADO UI; identity shown before acting.
- [ ] No secret in repo, config, logs, or run folders. PAT (if used) only
      in Windows Credential Manager.
- [ ] Findings with severity block a one-click Approve (override requires
      typing a reason, recorded in run history).
- [ ] Cost: prepare run reuses gate evidence; no full-suite reruns.

## Risks / open questions for Opus on the work machine
- Which agent CLI is actually available headless there, and its flags?
- ADO flavor: cloud dev.azure.com or on-prem Server? API version differences.
- Branch policies: required reviewers/builds - dashboard must surface, not hide.
- Existing local PR tool the operator built earlier: reuse vs replace?
  Inventory it first; closed to changes, open to extensions.
