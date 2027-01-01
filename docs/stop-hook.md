# Verify gate

An agent that edited code cannot finish its turn until a fast check of that code passes.
The check is run by a script, not by the model: a passing check costs 0 model calls.
The full test suite runs only on `git push`.

Works in Claude Code, Codex, VS Code / Copilot and OpenCode. All of them share
`hooks/verify-core.mjs`.

## How it decides

1. After each tool call, the tracker logs edited files to
   `.claude-dev/tracking/<session>/edited-files.log`.
2. When the agent tries to stop, the gate takes the code files inside the project edited since the last
   pass. Code means source, Spring config (`.yml`, `.yaml`, `.properties`), `.xml` (pom) and
   stylesheets (`.css`, `.scss`). Files outside the project dir (temp scripts) and IDE metadata
   (`.idea/`, `.vscode/`) are ignored.
   None (docs only, nothing edited) → stop allowed, nothing runs.
3. Each file is checked in the project that owns it: the outermost `pom.xml` (the Maven reactor) for
   Java, Kotlin, SQL, GraphQL schema and config files, otherwise the nearest `package.json`. So a repo with
   `backend/` and `frontend/` folders runs one check in each. The fast checks share a 90 s budget:

   | Project | Fast check |
   |---|---|
   | Maven (`pom.xml`) | `mvn -o -q [-pl <changed modules>] test -Dtest=<Foo*Test per changed Foo.java>`; `test-compile` if no Java changed; `mvnd` if installed |
   | npm + vitest | `npx vitest related --run <files>` |
   | npm + jest | `npx jest --findRelatedTests --passWithNoTests <files>` |
   | npm + tsconfig | `npx tsc --noEmit -p .` |
   | anything else | no script check: the agent is asked to verify and write `verified.log` |

4. Result:
   - **pass** → the script writes `verified.log`, stop allowed.
   - **fail** → stop blocked; the agent gets only the last 30 lines of output. The check re-runs on the next stop.
   - **inconclusive** (timeout, tool missing, offline Maven dependency) → stop allowed, recorded in `verified.log`.
   - **no auto check** (for some or all files) → after any automatic checks pass, stop is blocked until
     the agent writes its evidence for the uncovered files to `verified.log`. If
     verification is genuinely impossible, the agent writes `BLOCKED: <exact blocker>` plus the manual
     steps instead. BLOCKED counts as evidence only here: it cannot override a failing automatic check.
5. Max 2 blocks in a row, then the gate lets go. The counter resets on every pass.

Escape hatch: `VERIFY_GATE=off` (also skips pre-push).

## Full suite on push

`scripts\install-pre-push.ps1 [-Repo <path>]` installs `.git/hooks/pre-push` in one repo. It runs
`mvn -q test` or `npm test`. It refuses to overwrite a foreign pre-push hook or a
`core.hooksPath` (husky) setup and prints the line to add instead. Skip once with `git push --no-verify`.

## Wiring

`setup.bat` does all of it:

- Claude Code: `~/.claude/settings.json` → `PostToolUse` tracker + `Stop` gate `--format claude`
- Codex: `~/.codex/hooks.json` → same, `--format codex`. Codex skips new or changed hooks until you
  trust them: run `/hooks` once in Codex and trust both entries (again after any change to them).
- VS Code / Copilot: `~/.copilot/hooks/verify-gate.json` → same, `--format vscode`
- OpenCode: `~/.config/opencode/plugins/verify-gate` → `opencode/verify-gate` (uses the
  experimental `experimental.idle` session hook)
- `.claude-dev/tracking/` is added to the global git ignore (`~/.config/git/ignore`).

Hooks run as `node "<repo>/hooks/<script>.mjs"`; no PowerShell wrappers (blocked by the default
execution policy).

## Known limits

- Files changed through shell commands (`sed`, scripts) are not tracked.
- The fast check covers build and related tests, not driving the real app. Use the verify-app
  skill for that.
- When the agent verifies by hand (no auto check), the gate checks that `verified.log` is fresh, not
  that it is honest.
- VS Code reads `~/.claude/settings.json` too if `chat.useClaudeHooks` is on; the gate would then
  run twice. It is off by default.

## Cost

- The hooks and plugin are local scripts: zero tokens.
- No edits, docs-only edits, or a passing fast check: zero model calls.
- A failing check: one block carrying only the last 30 lines of output.
- No auto check for the project: the agent verifies, with evidence kept to 30 lines or fewer, only the
  changed slice, and reusing test output it already has.
- Bounded by max 2 blocks in a row and the 90 s check budget. The full suite costs time only on push.

## Tests

`node --test hooks/`
