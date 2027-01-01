# ai-developer-toolkit

Single source of truth for AI developer instructions, skills, agents, commands, and hooks.
All supported tools read directly from this repo via symlinks — no copies, no drift.

## The workflow

Human chooses and merges; the agent does everything in between, and hard
checks run as scripts, not as model goodwill. Full picture with stage-by-stage
"tells" for skipped steps: [docs/workflow.md](docs/workflow.md).

```
Collect -> Human chooses 1-3 -> Session (protocol + Superpowers plan)
-> Build slice (guidelines) -> Verify gate (script) -> pr skill
(phase 1 prove, phase 2 fresh subagent presents) -> Human merges
-> /correct + weekly hygiene -> repeat
```

Framework layers: intent (`instructions/SHARED.md`) · process (Superpowers,
session-protocol) · house rules (guideline skills + `templates/` rules-as-code)
· proof (verify-app, verify gate, pr skill) · correction (`/correct`) ·
measurement (`evals/`, gate-stats). Cost caps per layer:
[docs/cost-budget.md](docs/cost-budget.md). Skills and when they fire:
[docs/skills-map.md](docs/skills-map.md).

## New machine setup

### 1. Prerequisites

**Windows only:** Enable Developer Mode (required for symlinks without admin rights).

```
Settings → System → For developers → Developer Mode → On
```

Or via PowerShell (run as Administrator):

```powershell
reg add "HKLM\SOFTWARE\Microsoft\Windows\CurrentVersion\AppModelUnlock" /t REG_DWORD /f /v AllowDevelopmentWithoutDevLicense /d 1
```

### 2. Clone the repo

```powershell
git clone https://github.com/Moshe36/ai-developer-toolkit.git "$env:USERPROFILE\ai-developer-toolkit"
```

### 3. Run setup

If PowerShell blocks the script, use the batch launcher — no policy change needed:

```
%USERPROFILE%\ai-developer-toolkit\setup.bat
```

Or directly:

```powershell
powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\ai-developer-toolkit\scripts\setup.ps1"
```

The script creates symlinks from each tool's config location into this repo,
wires the verify gate, and installs house-lint deps. Re-run any time to repair.

### 4. Keeping up to date

```powershell
git -C "$env:USERPROFILE\ai-developer-toolkit" pull
```

No re-run needed; tools read through the symlinks, so a pull is instantly live.

## What gets wired up

| Tool | File/folder linked |
|---|---|
| **Claude Code** | `~/.claude/CLAUDE.md`, `skills/`, `agents/`, `commands/`, `hooks/` |
| **OpenCode** | `~/.config/opencode/AGENTS.md` (also reads `~/.claude/` natively) |
| **Codex CLI** | `~/.codex/AGENTS.md`, `~/.agents/skills` → `skills/` |
| **Copilot IntelliJ** | `global-copilot-instructions.md`, `global-agents-instructions.md`, `global-git-commit-instructions.md` |
| **Copilot VS Code** | `settings.json` patched: `codeGeneration.instructions` → `SHARED.md` + `VSCODE.md`; commit instructions → `GIT_COMMIT.md`; skills from `~/.agents/skills` |

## Repo structure

```
instructions/   SHARED.md (canonical rules) + per-tool additions
skills/         One trigger moment each; see docs/skills-map.md
agents/         Subagents (verify-app, reviewers, planners)
commands/       /correct and other slash commands
hooks/          Verify gate (cross-harness), gate-stats, pre-push
templates/      Rules-as-code: ESLint, ArchUnit, Checkstyle, PMD, PR, queue
evals/          Corrections log, scorecard, golden tasks from real failures
docs/           workflow, factory-pilot, correction, measurement,
                cost-budget, skills-map, practice-coverage, playbook
workshop/       Department training material
scripts/        setup.ps1 and installers
```

## Principles

- Hard checks in scripts; skills are guidance, never the only guardrail.
- Every correction becomes a guardrail at the highest enforceable level.
- Overhead budget: under ~10% of development time; 2x is a framework bug.
- Closed to changes, open to extensions.
