#!/usr/bin/env node
// git pre-push hook: run the project's full test suite. Skip with `git push --no-verify` or VERIFY_GATE=off.
import { spawnSync } from 'node:child_process';
import { detectFullSuite } from './verify-core.mjs';

const suite = process.env.VERIFY_GATE === 'off' ? null : detectFullSuite(process.cwd());
if (!suite) process.exit(0);

console.error(`pre-push: ${suite.command} ${suite.args.join(' ')}`);
const { status } = spawnSync(suite.command, suite.args, { cwd: suite.cwd, stdio: 'inherit', shell: true });
process.exit(status ?? 1);
