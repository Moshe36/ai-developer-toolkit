#!/usr/bin/env node
// Stop hook: hard verification gate.
// If this session edited code files and no fresh verification evidence exists,
// block stopping and send the agent to verify-app. Evidence = a verified.log
// written after the last edit, containing what ran and its result (or BLOCKED + why).
// Escape hatches: VERIFY_GATE=off, docs-only edits, max 2 blocks per session.
import { readFileSync, writeFileSync, existsSync, statSync } from 'fs';
import { join, extname } from 'path';

const CODE_EXT = new Set(['.ts', '.tsx', '.js', '.jsx', '.mjs', '.java', '.py', '.cs', '.go', '.rs', '.graphql', '.graphqls', '.sql', '.ps1', '.sh']);
const MAX_BLOCKS = 2;

try {
    if (process.env.VERIFY_GATE === 'off') process.exit(0);
    const data = JSON.parse(readFileSync(0, 'utf-8'));
    const { session_id, cwd } = data;
    if (!session_id) process.exit(0);

    const trackingDir = join(cwd || process.cwd(), '.claude-dev', 'tracking', session_id);
    const editedLog = join(trackingDir, 'edited-files.log');
    if (!existsSync(editedLog)) process.exit(0);

    const codeEdits = readFileSync(editedLog, 'utf-8').split('\n')
        .map(l => l.split('\t')[2]).filter(Boolean)
        .filter(p => CODE_EXT.has(extname(p).toLowerCase()));
    if (codeEdits.length === 0) process.exit(0);

    const verifiedLog = join(trackingDir, 'verified.log');
    if (existsSync(verifiedLog) && statSync(verifiedLog).mtimeMs >= statSync(editedLog).mtimeMs) process.exit(0);

    const counterFile = join(trackingDir, 'verify-gate-blocks.log');
    const blocks = existsSync(counterFile) ? readFileSync(counterFile, 'utf-8').split('\n').filter(Boolean).length : 0;
    if (blocks >= MAX_BLOCKS) process.exit(0);
    writeFileSync(counterFile, `${new Date().toISOString()}\n`, { flag: 'a' });

    const unique = [...new Set(codeEdits)];
    const reason = [
        `Verification gate: ${unique.length} code file(s) edited this session with no verification evidence after the last edit:`,
        ...unique.slice(0, 10).map(p => `  - ${p}`),
        '',
        'Before stopping, run the verify-app skill/agent: drive the real surface, then write the evidence package',
        `(commands run + results, states checked/not checked) to ${verifiedLog}.`,
        'If verification is genuinely blocked, write "BLOCKED: <exact blocker>" plus the manual steps to that file instead.',
        'Inspection is not verification. Do not claim done without evidence.',
        'Cost discipline: evidence <= 30 lines, verify only the changed slice, reuse test output already produced this session instead of re-running passing suites.',
    ].join('\n');

    console.log(JSON.stringify({ decision: 'block', reason }));
    process.exit(0);
} catch {
    process.exit(0); // a broken gate must never trap the session
}
