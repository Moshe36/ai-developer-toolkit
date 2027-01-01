#!/usr/bin/env node
// Stop hook (Claude Code, Codex, VS Code): block stopping while a fast check of the edited code fails.
// Usage: node verify-gate.mjs --format claude|codex|vscode   (stop-hook JSON on stdin)
import { readFileSync } from 'node:fs';
import { gate } from './verify-core.mjs';

function blockOutput(format, reason) {
    if (format === 'vscode') return { hookSpecificOutput: { hookEventName: 'Stop', decision: 'block', reason } };
    return { decision: 'block', reason };
}

try {
    const format = process.argv[process.argv.indexOf('--format') + 1] ?? 'claude';
    const { session_id, cwd } = JSON.parse(readFileSync(0, 'utf-8'));
    if (session_id) {
        const result = await gate(cwd || process.cwd(), session_id);
        if (result.block) console.log(JSON.stringify(blockOutput(format, result.reason)));
    }
} catch {
    // a broken gate must never trap the session
}
process.exit(0);
