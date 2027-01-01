#!/usr/bin/env node
// Aggregate verify-gate outcomes from .claude-dev/tracking/*/ logs.
// Usage: node hooks/gate-stats.mjs [projectDir]
// Zero model calls; reads only local tracking logs.
import { readdirSync, existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const root = join(process.argv[2] || process.cwd(), '.claude-dev', 'tracking');
if (!existsSync(root)) { console.log('No tracking directory:', root); process.exit(0); }

let sessions = 0, withEdits = 0, blocks = 0, verified = 0, blockedEvidence = 0;
for (const s of readdirSync(root)) {
  const dir = join(root, s);
  sessions++;
  if (existsSync(join(dir, 'edited-files.log'))) withEdits++;
  const b = join(dir, 'verify-gate-blocks.log');
  if (existsSync(b)) blocks += readFileSync(b, 'utf-8').split('\n').filter(Boolean).length;
  const v = join(dir, 'verified.log');
  if (existsSync(v)) {
    verified++;
    if (/^BLOCKED:/m.test(readFileSync(v, 'utf-8'))) blockedEvidence++;
  }
}
console.log(JSON.stringify({
  sessions, sessionsWithEdits: withEdits, gateBlocks: blocks,
  blockRatePerEditedSession: withEdits ? +(blocks / withEdits).toFixed(2) : 0,
  sessionsWithEvidence: verified, blockedEvidence,
}, null, 2));
