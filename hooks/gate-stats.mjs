#!/usr/bin/env node
// Aggregate verify-gate outcomes from .claude-dev/tracking/*/ logs.
// Usage: node hooks/gate-stats.mjs [projectDir]
// Zero model calls; reads only local tracking logs.
import { readdirSync, existsSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { isCodeFile, isInside } from './verify-core.mjs';

const projectDir = resolve(process.argv[2] || process.cwd());
const root = join(projectDir, '.claude-dev', 'tracking');
if (!existsSync(root)) { console.log('No tracking directory:', root); process.exit(0); }

const lines = file => existsSync(file) ? readFileSync(file, 'utf-8').split(/\r?\n/).filter(Boolean) : [];
const editedCode = line => { const path = line.split('\t')[2]; return path && isCodeFile(path) && isInside(projectDir, path); };

let sessions = 0, withCodeEdits = 0, verified = 0, blockedEvidence = 0;
const blocks = {};
for (const s of readdirSync(root, { withFileTypes: true }).filter(e => e.isDirectory())) {
  const dir = join(root, s.name);
  sessions++;
  if (lines(join(dir, 'edited-files.log')).some(editedCode)) withCodeEdits++;
  // gate-history.log exists only for sessions run after it was added; older blocks were reset away.
  for (const [, outcome, kind] of lines(join(dir, 'gate-history.log')).map(l => l.split('\t'))) {
    if (outcome === 'block') blocks[kind] = (blocks[kind] || 0) + 1;
  }
  const v = join(dir, 'verified.log');
  if (existsSync(v)) {
    verified++;
    if (/^BLOCKED:/m.test(readFileSync(v, 'utf-8'))) blockedEvidence++;
  }
}
const gateBlocks = Object.values(blocks).reduce((a, b) => a + b, 0);
console.log(JSON.stringify({
  sessions, sessionsWithCodeEdits: withCodeEdits, gateBlocks, blocksByKind: blocks,
  blockRatePerCodeSession: withCodeEdits ? +(gateBlocks / withCodeEdits).toFixed(2) : 0,
  sessionsWithEvidence: verified, blockedEvidence,
}, null, 2));
