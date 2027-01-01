# Verify gate — hard stop-hook

`verify-app` as a skill depends on the agent remembering. This hook makes it a gate:
when a session edited code files and no verification evidence exists after the last
edit, stopping is blocked and the agent is sent to verify.

## How it decides

- Reads `.claude-dev/tracking/<session>/edited-files.log` (written by `post-tool-use-tracker`).
- Docs-only edits (`.md` etc.) pass. Code extensions (`.ts/.tsx/.java/.graphql/...`) gate.
- Evidence = `.claude-dev/tracking/<session>/verified.log` newer than the last edit,
  containing what ran and its result — or `BLOCKED: <exact blocker>` + manual steps.
- Max 2 blocks per session, then it lets go. A broken hook never traps the session.
- Escape hatch: `VERIFY_GATE=off`.

## Wiring (Claude Code settings.json)

```json
{
  "hooks": {
    "Stop": [
      { "hooks": [ { "type": "command", "command": "node ~/.claude/hooks/verify-gate.mjs" } ] }
    ]
  }
}
```

Windows: point the command at `verify-gate.ps1` instead.

## Known limits

- The gate checks evidence exists and is fresh, not that it is honest. That is what
  the verify-app agent (independent, evidence-only output) is for.
- Other tools (Copilot/OpenCode/Codex) have no equivalent Stop hook; there the
  SHARED.md rule and PR evidence package carry the same requirement.

## Cost

The hook itself is a local script: zero tokens. It only spends when it blocks,
and then the spend is the verification run itself, not paperwork: one small
evidence file (<= 30 lines), no extra reads beyond the tracker log it already
keeps. If the agent already verified during the task, writing the evidence is
nearly free. The real cost appears only where verification was being skipped -
which is exactly the spend the gate exists to force, and it is bounded by
max 2 blocks, docs-only pass, and changed-slice-only scope.
