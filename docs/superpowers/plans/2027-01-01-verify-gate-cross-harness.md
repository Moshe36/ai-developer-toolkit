# Cross-Harness Verify Gate Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When an agent edited code, it cannot stop until a fast, script-run check of the changed code passes, in Claude Code, Codex, VS Code Copilot and OpenCode; the full suite runs only on `git push`.

**Architecture:** One shared Node module (`hooks/verify-core.mjs`) holds all logic: extracting edited paths from any harness's edit tool, auto-detecting a fast check, running it with a time budget, and the gate decision. Thin adapters call it: a stdin hook script for Claude/Codex/VS Code (`--format` picks the output shape), a ~30-line OpenCode V2 plugin, and a git `pre-push` script for the full suite. The script runs checks itself so green output never reaches the model; only a failure tail is sent back.

**Tech Stack:** Node 26 (ESM, `node:test`, `child_process.spawnSync`), OpenCode V2 plugin API (`@opencode/plugin`), PowerShell 5.1 for `setup.ps1`, Git for Windows `sh` for the pre-push shim.

**Spec:** Agreed in conversation on 2027-01-01 (no separate spec file). Summary of decisions:
- Approach A: shared core + thin per-harness adapters.
- Gate runs checks itself (scripts, not model calls). Pass → script writes `verified.log`, stop allowed, 0 model calls. Fail → block with last ~30 lines only.
- Check command is auto-detected. Fast checks only: changed module + related tests. 90 s budget; timeout or inconclusive → allow stop and record it, never block on slowness.
- Full suite only in git `pre-push`.
- Delete `skill-activation-prompt`, `error-handling-reminder`, `skills/skill-rules.json`, and all `.ps1` hook wrappers; hooks are wired as `node <path>.mjs`.

## Global Constraints

- No new npm dependencies. Node built-ins only in `hooks/`.
- Hooks never crash the session: any exception → exit 0, allow stop.
- Fast-check time budget: `90_000` ms. Harness hook timeout: `120` s.
- Max blocks per session without a pass: `2`. Counter resets on every pass.
- Tracking dir: `<projectDir>/.claude-dev/tracking/<sessionId>/` with `edited-files.log` (`<ISO ts>\t<tool>\t<path>` lines), `verified.log`, `verify-gate-blocks.log`.
- Failure tail sent to the model: last `30` lines of combined stdout+stderr.
- Escape hatch: env `VERIFY_GATE=off` disables the gate (not the tracker).
- Code extensions: `.ts .tsx .js .jsx .mjs .cjs .java .kt .py .cs .go .rs .graphql .graphqls .sql`. (`.ps1`/`.sh` removed: no auto-detected check covers them, gating them only costs turns.)
- Commits: `<type>: <subject>`, header ≤ 50 chars.

## Review Focus

1. **Paths differ per harness** (`C:\repo\A.java`, `C:/repo/a.java`, relative `src/A.java`). Expected: resolved against project dir, normalized, deduped. Test in Task 1.
2. **Maven multi-module offline** — sibling module not in local repo → "Could not resolve dependencies". Expected: inconclusive, allow stop, not a block. Test in Task 2.
3. **Build tool missing** (`mvn`/`npx` not on PATH, spawn error). Expected: inconclusive, allow stop. Test in Task 2.
4. **Edits across a failed check** — agent edits `A.java`, check fails, agent edits `B.java`. Expected: next check covers A and B (all edits since last *pass*). Test in Task 3.
5. **OpenCode idle while own subagent/background shell still runs.** Expected: gate skipped until it goes idle again. Manual check in Task 4.

---

### Task 1: Cross-harness edit tracking

**Files:**
- Create: `hooks/verify-core.mjs`
- Create: `hooks/verify-core.test.mjs`
- Modify: `hooks/post-tool-use-tracker.mjs` (use core)
- Delete: `hooks/post-tool-use-tracker.ps1`

**Interfaces:**
- Produces:
  - `editedPaths(toolName: string, toolInput: object, projectDir: string): string[]` — absolute, normalized (`path.resolve`), deduped. Reads `file_path`, `filePath`, `path`, `files[].path`, and for string fields `command`/`patch`/`input` the lines `*** (Add|Update|Delete) File: <p>` (Codex `apply_patch`). Returns `[]` for non-edit tools (no path fields).
  - `isCodeFile(path: string): boolean` — extension in Global Constraints set.
  - `trackingDir(projectDir: string, sessionId: string): string`
  - `appendEdits(dir: string, toolName: string, paths: string[]): void` — creates dir, appends lines.

- [ ] **Step 1: Write failing tests** in `hooks/verify-core.test.mjs` (`node:test` + `node:assert/strict`):
  - `editedPaths('Edit', {file_path:'C:/r/src/A.java'}, 'C:/r')` → `[path.resolve('C:/r/src/A.java')]`
  - `editedPaths('replace_string_in_file', {filePath:'src/A.java'}, 'C:/r')` → `[path.resolve('C:/r/src/A.java')]`
  - `editedPaths('apply_patch', {command:'*** Begin Patch\n*** Update File: src/A.java\n...\n*** Add File: src/B.ts\n*** End Patch'}, 'C:/r')` → resolved A.java and B.ts
  - `editedPaths('MultiEdit', {files:[{path:'a.ts'},{path:'a.ts'}]}, 'C:/r')` → one entry
  - `editedPaths('Read', {}, 'C:/r')` → `[]`
  - `isCodeFile('x/Foo.JAVA')` → true; `isCodeFile('README.md')` → false
- [ ] **Step 2: Run** `node --test hooks/` → FAIL (module not found).
- [ ] **Step 3: Implement** the four functions in `hooks/verify-core.mjs`. Rewrite `post-tool-use-tracker.mjs` to: parse stdin JSON, `projectDir = data.cwd || process.cwd()`, `sessionId = data.session_id`, `paths = editedPaths(data.tool_name, data.tool_input, projectDir)`, append if non-empty; whole body in try/catch → exit 0. Drop the old `TRACKED_TOOLS` allow-list (path presence decides).
- [ ] **Step 4: Run** `node --test hooks/` → PASS. Also pipe `{"session_id":"s1","tool_name":"Edit","tool_input":{"file_path":"A.java"},"cwd":"<tmp>"}` into `node hooks/post-tool-use-tracker.mjs` → `<tmp>/.claude-dev/tracking/s1/edited-files.log` has one line.
- [ ] **Step 5: Commit** `feat: Track edits from any harness edit tool`

### Task 2: Fast check detection and runner

**Files:**
- Modify: `hooks/verify-core.mjs`
- Modify: `hooks/verify-core.test.mjs`

**Interfaces:**
- Consumes: `isCodeFile` (Task 1).
- Produces:
  - `type Check = { command: string, args: string[], cwd: string }`
  - `detectFastCheck(projectDir: string, changedFiles: string[]): Check | null`
  - `detectFullSuite(projectDir: string): Check | null`
  - `runCheck(check: Check, timeoutMs: number): { status: 'pass'|'fail'|'inconclusive', tail: string, ms: number }`

Detection rules (exact):
- **Maven** (`pom.xml` at `projectDir`): tool = `mvnd` if on PATH else `mvn`. Module of a changed file = nearest ancestor dir with `pom.xml`, relative to `projectDir`. Test names: for `Foo.java` under `src/main` → `Foo*Test`; under `src/test` → `Foo`. Args: `-o -q [-pl <mod1,mod2>] test -Dtest=<names joined ','> -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false`. Omit `-pl` when every module is the root.
- **npm** (`package.json` at `projectDir`): `vitest` in deps/devDeps → `npx vitest related --run <files>`; else `jest` → `npx jest --findRelatedTests --passWithNoTests <files>`; else `tsconfig.json` exists → `npx tsc --noEmit -p .`; else `null`.
- Otherwise `null`.
- **Full suite:** Maven → `<tool> -q test`; npm with `scripts.test` → `npm test`; else `null`.
- `runCheck`: `spawnSync(command, args, { cwd, shell: true, timeout, encoding: 'utf8' })` (shell for `mvn.cmd`/`npx.cmd` on Windows). `timeout` hit or spawn error → `inconclusive`. Exit ≠ 0 and output matches `/Could not resolve dependencies|offline mode|is not recognized as an internal|command not found/i` → `inconclusive`. Exit 0 → `pass`. Else `fail`. `tail` = last 30 lines.

- [ ] **Step 1: Write failing tests** (temp dirs via `fs.mkdtempSync`):
  - Maven root-only: `pom.xml` + changed `src/main/java/x/Foo.java` → args include `-Dtest=Foo*Test`, no `-pl`.
  - Maven multi-module: root `pom.xml`, `svc/pom.xml`, changed `svc/src/test/java/BarTest.java` → args include `-pl`, `svc`, `-Dtest=BarTest`.
  - npm vitest: `package.json` `{"devDependencies":{"vitest":"1"}}` → `npx vitest related --run <file>`.
  - npm with nothing → `null` when no tsconfig; `tsc` when tsconfig present.
  - Empty dir → `null`.
  - `runCheck({command:'node',args:['-e','"process.exit(0)"'],cwd})` → `pass`; `exit(1)` → `fail`; `console.error('Could not resolve dependencies');process.exit(1)` → `inconclusive`; `setTimeout(()=>{},5000)` with `timeoutMs:200` → `inconclusive`; `command:'no-such-tool-xyz'` → `inconclusive`.
- [ ] **Step 2: Run** `node --test hooks/` → new tests FAIL.
- [ ] **Step 3: Implement** the three functions per the rules above.
- [ ] **Step 4: Run** `node --test hooks/` → PASS.
- [ ] **Step 5: Commit** `feat: Auto-detect and run fast checks`

### Task 3: Gate decision + Claude/Codex/VS Code stop hook

**Files:**
- Modify: `hooks/verify-core.mjs`, `hooks/verify-core.test.mjs`
- Modify: `hooks/verify-gate.mjs` (becomes thin adapter)
- Delete: `hooks/verify-gate.ps1`

**Interfaces:**
- Consumes: Task 1 + Task 2 functions.
- Produces:
  - `gate(projectDir: string, sessionId: string, opts?: { timeoutMs?: number, run?: typeof runCheck }): { block: false, note?: string } | { block: true, reason: string }`
  - CLI: `node hooks/verify-gate.mjs --format claude|codex|vscode` reading stop-hook JSON on stdin.

Gate algorithm:
1. `VERIFY_GATE=off` → allow.
2. Code edits = log lines with `isCodeFile(path)` and timestamp > `verified.log` mtime (or all, if no `verified.log`). None → allow (0 s cost).
3. Block counter ≥ 2 → allow, note `"gate limit reached"`.
4. `check = detectFastCheck(projectDir, files)`. `null` → block with the agent-verifies reason (current text from `verify-gate.mjs`), increment counter.
5. `runCheck`: `pass` or `inconclusive` → write `verified.log` (`<ISO ts>\t<status>\t<command args>\t<ms>ms` + tail when inconclusive), delete counter, allow. `fail` → increment counter, block with: `Fast check failed: <command args>\n<tail>\nFix it. The check re-runs automatically when you stop.`

Output per format (stdout, exit 0):
- `claude`, `codex`: `{"decision":"block","reason":...}`
- `vscode`: `{"hookSpecificOutput":{"hookEventName":"Stop","decision":"block","reason":...}}`
- allow: print nothing.

- [ ] **Step 1: Write failing tests** for `gate` with injected `run` stub:
  - no log → `{block:false}`
  - only `README.md` edited → `{block:false}`
  - `A.java` edited, stub returns `fail` → `block:true`, reason contains tail; second call same → block; third → `block:false` (limit).
  - stub returns `pass` → `block:false`, `verified.log` exists, counter file gone.
  - Review Focus 4: edit `A.java` → fail; edit `B.java` → stub receives check built from both A and B.
  - Edit after pass → gate runs again (timestamp > verified mtime).
- [ ] **Step 2: Run** `node --test hooks/` → FAIL.
- [ ] **Step 3: Implement** `gate` and rewrite `verify-gate.mjs` as adapter (parse `--format`, stdin `session_id`/`cwd`, call `gate`, print shape; try/catch → exit 0).
- [ ] **Step 4: Run** `node --test hooks/` → PASS. Pipe a stop payload for a temp Maven-less dir with a `.java` edit → prints agent-verifies block in claude shape; with `--format vscode` → nested shape.
- [ ] **Step 5: Commit** `feat: Script-run verify gate for stop hooks`

### Task 4: OpenCode V2 plugin

**Files:**
- Create: `opencode/verify-gate/index.ts`

**Interfaces:**
- Consumes: `editedPaths`, `trackingDir`, `appendEdits`, `gate` from `../../hooks/verify-core.mjs`.

- [ ] **Step 1: Confirm event field names.** Temporary plugin registering `ctx.tool.hook("execute.after", e => console.error(JSON.stringify(e)))` and `ctx.session.hook("experimental.idle", e => console.error(JSON.stringify(e)))`; edit one file in an OpenCode session; read fields from `~/.local/share/opencode/log/opencode.log`. Record: tool name field, input field, session id field. Remove the logging.
- [ ] **Step 2: Implement** `export default Plugin.define({ id: "verify-gate", async setup(ctx) { ... } })` from `@opencode/plugin`:
  - `ctx.tool.hook("execute.after")`: if completed, `appendEdits(trackingDir(ctx.location.directory, sessionId), tool, editedPaths(tool, input, dir))`.
  - `ctx.session.hook("experimental.idle")`: return if `event.background.some(w => w.sessionID === event.sessionID)`; `r = gate(dir, event.sessionID)`; if `r.block` → `await ctx.session.synthetic({ sessionID: event.sessionID, text: r.reason })`.
  - Both callbacks wrapped in try/catch (never break the session).
- [ ] **Step 3: Verify manually** in OpenCode (project with vitest or Maven): edit a file to break a related test → agent gets "Fast check failed" message; fix → stops cleanly, `verified.log` written. Edit only a `.md` → no check runs.
- [ ] **Step 4: Commit** `feat: Verify gate plugin for OpenCode`

### Task 5: Full suite on git pre-push

**Files:**
- Create: `hooks/pre-push.mjs`
- Create: `scripts/install-pre-push.ps1`

**Interfaces:**
- Consumes: `detectFullSuite`.

- [ ] **Step 1: Implement `hooks/pre-push.mjs`:** `check = detectFullSuite(process.cwd())`; `null` → exit 0; else `spawnSync` with `stdio: 'inherit', shell: true`, no timeout; exit with its code. `VERIFY_GATE=off` skips. (Bypass: `git push --no-verify`.)
- [ ] **Step 2: Implement `scripts/install-pre-push.ps1 [-Repo <path>]`** (default: current dir): abort with message if `git config core.hooksPath` is set (husky etc.) or `.git/hooks/pre-push` exists and does not contain `verify-gate`. Otherwise write `.git/hooks/pre-push` (LF endings): `#!/bin/sh` + `exec node "<toolkit>/hooks/pre-push.mjs"`.
- [ ] **Step 3: Verify:** in a temp git repo with `package.json` `{"scripts":{"test":"node -e \"process.exit(1)\""}}` and a bare remote, `git push` → rejected; change to `exit(0)` → push succeeds. Re-run installer → no duplicate/overwrite.
- [ ] **Step 4: Commit** `feat: Run full test suite on git pre-push`

### Task 6: Wiring, cleanup, docs

**Files:**
- Modify: `scripts/setup.ps1`
- Delete: `hooks/skill-activation-prompt.mjs`, `hooks/skill-activation-prompt.ps1`, `hooks/error-handling-reminder.mjs`, `hooks/error-handling-reminder.ps1`, `skills/skill-rules.json`
- Modify: `docs/stop-hook.md`, `README.md:93`, `instructions/CLAUDE.md:14`, `docs/software-factory-playbook.md:11`

- [ ] **Step 1: setup.ps1 — add link** `$userHome\.config\opencode\plugins\verify-gate` → `$repo\opencode\verify-gate` (dir).
- [ ] **Step 2: setup.ps1 — `Update-HookConfig($path, $format)`** following `Update-VSCodeSettings`: merge into the JSON file, replacing only our entries (match on `post-tool-use-tracker`/`verify-gate`/`skill-activation`/`error-handling-reminder` in the command), keep every other hook (ponytail etc.):
  - `PostToolUse`: `node "%USERPROFILE%\.claude\hooks\post-tool-use-tracker.mjs"`
  - `Stop`: `node "%USERPROFILE%\.claude\hooks\verify-gate.mjs" --format <format>`, `timeout: 120`
  - Targets: `~/.claude/settings.json` (`claude`), `~/.codex/hooks.json` (`codex`), VS Code user hooks file (`vscode`; confirm the user-level location in the VS Code hooks docs before writing; if none exists, skip with a log line).
  - Removes the old `UserPromptSubmit` skill-activation and `SessionEnd` error-reminder entries.
- [ ] **Step 3: Delete** the files listed above. Update the doc lines to drop `skill-rules.json`/removed hooks. Rewrite `docs/stop-hook.md` for the new flow (fast check, budget, formats, pre-push, OpenCode plugin, `.claude-dev/` gitignore note). Add `.claude-dev/` to `~/.claude/gitignore-template.txt` guidance in that doc.
- [ ] **Step 4: Verify:** run `scripts/setup.ps1`; `~/.claude/settings.json` has tracker + Stop entries, ponytail hooks untouched, no skill-activation entry. In Claude Code: edit a `.java` file in a Maven repo → stop triggers the fast check. `node --test hooks/` → PASS.
- [ ] **Step 5: Commit** `chore: Wire verify gate, drop obsolete hooks`

**Left out on purpose (flag to user):** `skills/skill-developer/` documents the deleted skill-rules system and is now stale; the workshop deck slide mentions it too. Neither is touched here.
