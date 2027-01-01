#!/usr/bin/env node
// PostToolUse hook (Claude Code, Codex, VS Code): log files the agent edited this session.
import { readFileSync } from 'node:fs';
import { appendEdits, editedPaths, trackingDir } from './verify-core.mjs';

try {
    const { session_id, tool_name, tool_input, cwd } = JSON.parse(readFileSync(0, 'utf-8'));
    if (!session_id) process.exit(0);
    const projectDir = cwd || process.cwd();
    appendEdits(trackingDir(projectDir, session_id), tool_name, editedPaths(tool_name, tool_input, projectDir));
} catch {
    // tracking is best-effort; never break the session
}
process.exit(0);
