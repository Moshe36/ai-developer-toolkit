# ai-developer-toolkit

Single source of truth for AI developer instructions, skills, agents, commands, and hooks.
All supported tools read directly from this repo via symlinks — no copies, no drift.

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

Clone to your home directory (or anywhere — the script uses its own location):

```powershell
git clone https://github.com/Moshe36/ai-developer-toolkit.git "$env:USERPROFILE\ai-developer-toolkit"
```

### 3. Run setup

If PowerShell blocks the script ("running scripts is disabled on this system"), use the batch launcher instead — no policy change needed:

```
%USERPROFILE%\ai-developer-toolkit\setup.bat
```

Or run the PowerShell script directly with an explicit bypass:

```powershell
powershell -ExecutionPolicy Bypass -File "$env:USERPROFILE\ai-developer-toolkit\scripts\setup.ps1"
```

Setup runs the original machine setup and prepares the workshop frameworks. To preview its planned changes without
changing configuration, PATH, or packages, run:

```powershell
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -WhatIf
```

Setup downloads the official Superpowers, Agentcraft and Spec Kit repositories
to `%USERPROFILE%\.ai-developer-toolkit\frameworks`. Existing checkouts are not
updated. Install Copilot CLI first: setup installs its Superpowers plugin, initially
disabled. An existing plugin is left alone. If `uv` is available, setup installs
Specify from the Spec Kit checkout using `uv tool install`; see the
[official uv instructions](https://github.github.io/spec-kit/install/uv.html).
This installs a user-level tool. `-FrameworksOnly` skips the original tool setup
below and only prepares the frameworks.

Select a framework for OpenCode and **Copilot CLI** with one command:

```powershell
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -Framework native
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -Framework moshe
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -Framework superpowers
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -Framework agentcraft
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -Framework speckit
```

`native` removes workshop-managed customizations; `moshe` links this repo's shared
instructions, skills and agents; `superpowers` enables its Copilot plugin and the
OpenCode plugin; `agentcraft` links its workflow instructions, skills and agents
without APM; `speckit` clears other workshop customizations, but requires project
initialization below. OpenCode Superpowers requires V2 2.0.4 or newer. The switch
uses symbolic links and records them and its Copilot plugin ownership in
`%USERPROFILE%\.ai-developer-toolkit\workshop-manifest.json`.

Only links recorded in the manifest and the plugin installed by setup are switched.
Unmanaged conflicting files, links and Copilot Superpowers plugins are left alone;
resolve reported conflicts yourself. Other global, organization, inherited and
project instructions, skills and plugins are **not** disabled, so review them
before assuming the selected framework is the only one active. Spec Kit files
generated in projects are not removed when switching. IDE-specific Copilot settings
are not managed by the switch.

Discovery references: [OpenCode skills](https://opencode.ai/docs/skills/),
[OpenCode agents](https://opencode.ai/docs/agents/), and the
[Copilot CLI configuration directory](https://docs.github.com/en/copilot/reference/copilot-cli-reference/cli-config-dir-reference).

To initialize Spec Kit in a project after reviewing files that `--force` may replace:

```powershell
& "$env:USERPROFILE\ai-developer-toolkit\setup.bat" -FrameworksOnly -SpecProject 'C:\path\to\project' -SpecIntegration copilot -AllowSpecProjectChanges
```

Use `-SpecIntegration opencode` for OpenCode. Windows projects require PowerShell 7+
for the generated Spec Kit scripts. Authentication and model access remain manual.

### 4. Keeping up to date

```powershell
git -C "$env:USERPROFILE\ai-developer-toolkit" pull
```

Linked toolkit content updates with `git pull`; framework checkouts are separate
and are not updated by setup.

---

## What gets wired up

Setup also runs the original machine setup before preparing the frameworks, and
`-FrameworksOnly` skips it. The links below are created by the default setup, not by
`-Framework`.

| Tool | File/folder linked |
|---|---|
| **Claude Code** | `~/.claude/CLAUDE.md`, `skills/`, `agents/`, `commands/`, `hooks/` |
| **OpenCode** | `~/.config/opencode/AGENTS.md` (also reads `~/.claude/` natively as fallback) |
| **Codex CLI** | `~/.codex/AGENTS.md` |
| **Copilot IntelliJ** | `global-copilot-instructions.md`, `global-agents-instructions.md`, `global-git-commit-instructions.md` |
| **Copilot VS Code** | `settings.json` patched with `codeGeneration.instructions` → `SHARED.md` + `VSCODE.md`; `commitMessageGeneration.instructions` → `GIT_COMMIT.md` |

The setup also installs ripgrep and GitHub CLI when missing and adds `bin/` to the user PATH.
These links and VS Code/IntelliJ settings are **not** managed by `-Framework`. The
`~/.config/opencode/AGENTS.md` link in particular makes `-Framework moshe` and
`-Framework agentcraft` refuse to replace it until it is removed.

---

## Repo structure

```
instructions/   Canonical AI behavior rules
  SHARED.md       Single source of truth — all tools derive from this
  CLAUDE.md       Claude Code-specific additions
  COPILOT.md      Copilot IntelliJ-specific additions
  VSCODE.md       Copilot VS Code-specific additions
  GIT_COMMIT.md   Git commit message guidelines

skills/         Reusable skill definitions (loaded on-demand by AI tools)
agents/         Sub-agent role definitions
commands/       Slash commands / custom prompts
hooks/          Automation scripts triggered by tool events
docs/           Specs, ADRs, plans
mcp/            MCP server config references (machine-local, not committed)
```

---

## Adding content

| What | Where | Extra step |
|---|---|---|
| New skill | `skills/<name>/skill.md` | Add trigger rules to `skills/skill-rules.json` |
| New agent | `agents/<name>.md` | None |
| New slash command | `commands/<name>.md` | None |
| New hook | `hooks/<name>.mjs` | Register in Claude Code settings |
| Instruction change | `instructions/SHARED.md` | Propagates to all tools automatically |
