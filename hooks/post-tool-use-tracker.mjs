#!/usr/bin/env node
// PostToolUse hook (Claude Code, Codex, VS Code/Copilot): log files the agent edited this session.
import { readFileSync } from 'node:fs';
import { appendEdits, editedPaths, hookInput, trackingDir } from './verify-core.mjs';

try {
    const { sessionId, projectDir, toolName, toolInput } = hookInput(JSON.parse(readFileSync(0, 'utf-8')));
    if (sessionId) appendEdits(trackingDir(projectDir, sessionId), toolName, editedPaths(toolName, toolInput, projectDir));
} catch {
    // tracking is best-effort; never break the session
}
process.exit(0);
