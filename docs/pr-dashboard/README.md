# PR Dashboard - product spec

Turn the toolkit's `pr` skill into a product a manager can operate:
one dashboard over a configured list of projects (Azure DevOps repos).
The agent does the PR work; humans approve/reject from the dashboard.
The developer does not open PRs by hand anymore.

## User story
1. Dashboard lists configured projects/repos and their branches ready for PR
   (pushed branch, no open PR, or open PR needing attention).
2. One click "Prepare PR": runs pr skill phase 1 (prove: rules, tests,
   verify-app, evidence verdict) then phase 2 in a FRESH agent session
   (business description, one visual, reviewer guide).
3. Dashboard shows the result: verdict, evidence, visual, PR draft preview.
4. One click "Open PR" creates the Azure DevOps PR (draft first).
5. Reviewer (manager) sees open PRs across all projects in the dashboard
   and can Approve / Reject (vote) / comment from there. ADO remains the
   system of record; the dashboard is a lens + remote control, never a fork.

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
1. Projects: table - repo, branch, ahead/behind, PR status, last verdict,
   actions [Prepare PR] [Open PR] [View].
2. PR detail: business description, visual (Mermaid rendered / table /
   screenshots), evidence package, reviewer guide, diff stat,
   [Approve] [Reject] [Open in ADO].
3. Settings: config path, identity in use, agent CLI detected.

## Acceptance criteria
- [ ] Fresh machine: clone toolkit, copy example config, fill org/repos,
      `npm start`, dashboard lists branches across >=2 repos.
- [ ] Prepare PR on a real branch produces verdict + evidence + visual
      without the operator opening a terminal.
- [ ] Open PR creates a DRAFT ADO PR with the generated body; publish works.
- [ ] Approve/Reject from dashboard lands as the operator's vote in ADO,
      visible in ADO UI; identity shown before acting.
- [ ] No secret in repo, config, logs, or run folders. PAT (if used) only
      in Windows Credential Manager.
- [ ] NOT READY verdict blocks Open PR (override requires typing a reason,
      recorded in run history).
- [ ] Cost: prepare run reuses gate evidence; no full-suite reruns.

## Risks / open questions for Opus on the work machine
- Which agent CLI is actually available headless there, and its flags?
- ADO flavor: cloud dev.azure.com or on-prem Server? API version differences.
- Branch policies: required reviewers/builds - dashboard must surface, not hide.
- Existing local PR tool the operator built earlier: reuse vs replace?
  Inventory it first; closed to changes, open to extensions.
