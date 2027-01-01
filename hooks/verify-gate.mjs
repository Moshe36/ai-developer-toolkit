#!/usr/bin/env node
// Stop hook (Claude Code, Codex, VS Code/Copilot): block stopping while a fast check of the edited code fails.
// Usage: node verify-gate.mjs --format claude|codex|vscode   (stop-hook JSON on stdin)
import { readFileSync } from 'node:fs';
import { gate, hookInput } from './verify-core.mjs';

// VS Code's Local harness reads hookSpecificOutput; the Copilot runtime reads the top-level fields.
function blockOutput(format, reason) {
    const decision = { decision: 'block', reason };
    return format === 'vscode' ? { ...decision, hookSpecificOutput: { hookEventName: 'Stop', ...decision } } : decision;
}

try {
    const format = process.argv[process.argv.indexOf('--format') + 1] ?? 'claude';
    const { sessionId, projectDir } = hookInput(JSON.parse(readFileSync(0, 'utf-8')));
    if (sessionId) {
        const result = await gate(projectDir, sessionId);
        if (result.block) console.log(JSON.stringify(blockOutput(format, result.reason)));
        else if (format === 'codex') console.log('{}');
    }
} catch {
    // a broken gate must never trap the session
}
process.exit(0);
