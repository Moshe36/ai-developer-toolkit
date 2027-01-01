import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { appendFileSync, existsSync, readFileSync } from 'node:fs';
import { activeQuarantine, detectFastCheck, detectFullSuite, editedPaths, fastChecks, gate, hookInput, isCodeFile, runCheck, trackingDir } from './verify-core.mjs';

function project(files) {
    const dir = mkdtempSync(join(tmpdir(), 'verify-core-'));
    for (const [name, content] of Object.entries(files)) {
        mkdirSync(dirname(join(dir, name)), { recursive: true });
        writeFileSync(join(dir, name), content);
    }
    return dir;
}

const root = 'C:/r';

test('editedPaths reads Claude file_path', () => {
    assert.deepEqual(editedPaths('Edit', { file_path: 'C:/r/src/A.java' }, root), [resolve('C:/r/src/A.java')]);
});

test('editedPaths resolves VS Code relative filePath against project dir', () => {
    assert.deepEqual(editedPaths('replace_string_in_file', { filePath: 'src/A.java' }, root), [resolve(root, 'src/A.java')]);
});

test('editedPaths reads file headers from a Codex apply_patch', () => {
    const patch = '*** Begin Patch\n*** Update File: src/A.java\n@@\n-x\n+y\n*** Add File: src/B.ts\n+z\n*** End Patch';
    assert.deepEqual(editedPaths('apply_patch', { command: patch }, root), [resolve(root, 'src/A.java'), resolve(root, 'src/B.ts')]);
});

test('editedPaths reads file headers from an OpenCode patchText', () => {
    assert.deepEqual(editedPaths('patch', { patchText: '*** Begin Patch\n*** Delete File: old.js\n*** End Patch' }, root), [resolve(root, 'old.js')]);
});

test('editedPaths dedupes MultiEdit files', () => {
    assert.deepEqual(editedPaths('MultiEdit', { files: [{ path: 'a.ts' }, { path: 'a.ts' }] }, root), [resolve(root, 'a.ts')]);
});

test('editedPaths returns nothing for tools without paths', () => {
    assert.deepEqual(editedPaths('Read', {}, root), []);
    assert.deepEqual(editedPaths('Bash', undefined, root), []);
});

test('isCodeFile matches code extensions case-insensitively', () => {
    assert.equal(isCodeFile('x/Foo.JAVA'), true);
    assert.equal(isCodeFile('README.md'), false);
    assert.equal(isCodeFile('run.ps1'), false);
});

test('IDE metadata is not code', () => {
    assert.equal(isCodeFile('C:/r/.idea/misc.xml'), false);
    assert.equal(isCodeFile('C:\\r\\.vscode\\tasks.yml'), false);
});

test('isCodeFile covers Spring config, pom and stylesheets', () => {
    for (const file of ['application.yml', 'application.yaml', 'application.properties', 'pom.xml', 'a.css', 'a.scss']) {
        assert.equal(isCodeFile(file), true, file);
    }
});

test('fastChecks runs each file in the nested project that owns it', () => {
    const dir = project({ 'backend/pom.xml': '<project/>', 'frontend/package.json': '{"devDependencies":{"vitest":"1"}}' });
    const java = join(dir, 'backend/src/main/java/A.java');
    const ts = join(dir, 'frontend/src/a.ts');
    const checks = fastChecks(dir, [java, ts]).checks;
    assert.deepEqual(checks.map(c => c.cwd), [join(dir, 'backend'), join(dir, 'frontend')]);
    assert.ok(checks[0].args.includes('-Dtest=A*Test'));
    assert.deepEqual(checks[1].args, ['--no', '--', 'vitest', 'related', '--run', ts]);
});

test('fastChecks runs Maven from the reactor root, not the module', () => {
    const dir = project({ 'pom.xml': '<project/>', 'svc/pom.xml': '<project/>' });
    const [check] = fastChecks(dir, [join(dir, 'svc/src/main/resources/application.yml')]).checks;
    assert.equal(check.cwd, dir);
    assert.deepEqual(check.args, ['-o', '-q', '-pl', 'svc', 'test-compile']);
});

test('fastChecks sends frontend files under a Maven root to their package.json', () => {
    const dir = project({ 'pom.xml': '<project/>', 'web/package.json': '{"devDependencies":{"vitest":"1"}}' });
    assert.equal(fastChecks(dir, [join(dir, 'web/src/a.tsx')]).checks[0].cwd, join(dir, 'web'));
});

test('fastChecks reports files no project check covers', () => {
    const dir = project({ 'web/package.json': '{"devDependencies":{"vitest":"1"}}', 'lib/package.json': '{}' });
    const files = [join(dir, 'web/a.ts'), join(dir, 'tools/gen.py'), join(dir, 'lib/b.js')];
    const { checks, uncovered } = fastChecks(dir, files);
    assert.equal(checks.length, 1);
    assert.deepEqual(uncovered, [join(dir, 'tools/gen.py'), join(dir, 'lib/b.js')]);
});

test('gate asks the agent to verify only what the passing checks did not cover', async () => {
    const dir = project({ 'web/package.json': '{"devDependencies":{"vitest":"1"}}' });
    const tracking = logEdit(dir, 's', 'web/a.ts', new Date(Date.now() - 60_000));
    logEdit(dir, 's', 'tools/gen.py', new Date(Date.now() - 60_000));
    const r = await gate(dir, 's', stub('pass'));
    assert.equal(r.block, true);
    assert.match(r.reason, /gen\.py/);
    assert.doesNotMatch(r.reason, /a\.ts/);
    writeFileSync(join(tracking, 'verified.log'), 'ran python tools/gen.py: ok');
    const { run, calls } = stub('pass');
    assert.equal((await gate(dir, 's', { run })).block, false);
    assert.equal(calls.length, 0);
});

test('Maven single module runs related tests without -pl', () => {
    const dir = project({ 'pom.xml': '<project/>' });
    const check = detectFastCheck(dir, [join(dir, 'src/main/java/x/Foo.java')]);
    assert.ok(['mvn', 'mvnd'].includes(check.command));
    assert.equal(check.cwd, dir);
    assert.deepEqual(check.args, ['-o', '-q', 'test', '-Dtest=Foo*Test', '-Dsurefire.failIfNoSpecifiedTests=false', '-DfailIfNoTests=false']);
});

test('Maven multi-module limits the run to the changed module', () => {
    const dir = project({ 'pom.xml': '<project/>', 'svc/pom.xml': '<project/>' });
    const check = detectFastCheck(dir, [join(dir, 'svc/src/test/java/BarTest.java')]);
    assert.deepEqual(check.args, ['-o', '-q', '-pl', 'svc', 'test', '-Dtest=BarTest', '-Dsurefire.failIfNoSpecifiedTests=false', '-DfailIfNoTests=false']);
});

test('Maven change with no Java source only compiles tests', () => {
    const dir = project({ 'pom.xml': '<project/>' });
    const check = detectFastCheck(dir, [join(dir, 'src/main/resources/schema.graphqls')]);
    assert.deepEqual(check.args, ['-o', '-q', 'test-compile']);
});

test('npm with vitest runs related tests', () => {
    const dir = project({ 'package.json': '{"devDependencies":{"vitest":"1"}}' });
    const file = join(dir, 'src/a.ts');
    assert.deepEqual(detectFastCheck(dir, [file]), { command: 'npx', args: ['--no', '--', 'vitest', 'related', '--run', file], cwd: dir });
});

test('npm with jest finds related tests', () => {
    const dir = project({ 'package.json': '{"dependencies":{"jest":"29"}}' });
    const file = join(dir, 'a.js');
    assert.deepEqual(detectFastCheck(dir, [file]).args, ['--no', '--', 'jest', '--passWithNoTests', '--findRelatedTests', file]);
});

test('npm without a test runner type-checks only when tsconfig exists', () => {
    assert.equal(detectFastCheck(project({ 'package.json': '{}' }), ['x.ts']), null);
    const dir = project({ 'package.json': '{}', 'tsconfig.json': '{}' });
    assert.deepEqual(detectFastCheck(dir, ['x.ts']).args, ['--no', '--', 'tsc', '--noEmit', '-p', '.']);
});

test('unknown project has no fast check or full suite', () => {
    const dir = project({});
    assert.equal(detectFastCheck(dir, ['x.py']), null);
    assert.equal(detectFullSuite(dir), null);
});

test('full suite runs mvn test or npm test', () => {
    assert.deepEqual(detectFullSuite(project({ 'pom.xml': '' })).args, ['-q', 'test']);
    const dir = project({ 'package.json': '{"scripts":{"test":"vitest"}}' });
    assert.deepEqual(detectFullSuite(dir), { command: 'npm', args: ['test'], cwd: dir });
    assert.equal(detectFullSuite(project({ 'package.json': '{}' })), null);
});

const nodeCheck = code => ({ command: 'node', args: ['-e', code], cwd: tmpdir() });

test('runCheck reports pass and fail by exit code', async () => {
    assert.equal((await runCheck(nodeCheck('process.exit(0)'), 10_000)).status, 'pass');
    const failed = await runCheck(nodeCheck('console.log("boom");process.exit(1)'), 10_000);
    assert.equal(failed.status, 'fail');
    assert.match(failed.tail, /boom/);
});

test('runCheck treats offline dependency errors as inconclusive', async () => {
    const r = await runCheck(nodeCheck('console.error("Could not resolve dependencies");process.exit(1)'), 10_000);
    assert.equal(r.status, 'inconclusive');
});

test('runCheck treats a timeout as inconclusive', async () => {
    assert.equal((await runCheck(nodeCheck('setTimeout(()=>{},5000)'), 300)).status, 'inconclusive');
});

test('runCheck treats a missing tool as inconclusive', async () => {
    assert.equal((await runCheck({ command: 'no-such-tool-xyz', args: [], cwd: tmpdir() }, 10_000)).status, 'inconclusive');
});

test('runCheck keeps only the last 30 lines', async () => {
    const r = await runCheck(nodeCheck('for(let i=1;i<=50;i++)console.log("line"+i);process.exit(1)'), 10_000);
    const lines = r.tail.split('\n');
    assert.equal(lines.length, 30);
    assert.equal(lines.at(-1), 'line50');
});

function logEdit(dir, session, file, at = new Date()) {
    const tracking = trackingDir(dir, session);
    mkdirSync(tracking, { recursive: true });
    appendFileSync(join(tracking, 'edited-files.log'), `${at.toISOString()}\tEdit\t${join(dir, file)}\n`);
    return tracking;
}

const vitestProject = () => project({ 'package.json': '{"devDependencies":{"vitest":"1"}}' });
const stub = status => {
    const calls = [];
    const run = async check => { calls.push(check); return { status, tail: `tail-${status}`, ms: 5 }; };
    return { run, calls };
};

test('gate allows stop when nothing was edited', async () => {
    assert.deepEqual(await gate(vitestProject(), 's'), { block: false });
});

test('gate allows stop after docs-only edits without running anything', async () => {
    const dir = vitestProject();
    logEdit(dir, 's', 'README.md');
    const { run, calls } = stub('fail');
    assert.equal((await gate(dir, 's', { run })).block, false);
    assert.equal(calls.length, 0);
});

test('gate ignores code edited outside the project', async () => {
    const dir = vitestProject();
    const tracking = trackingDir(dir, 's');
    mkdirSync(tracking, { recursive: true });
    appendFileSync(join(tracking, 'edited-files.log'), `${new Date().toISOString()}\tEdit\t${join(tmpdir(), 'scratch.mjs')}\n`);
    const { run, calls } = stub('fail');
    assert.equal((await gate(dir, 's', { run })).block, false);
    assert.equal(calls.length, 0);
});

test('gate runs one check per nested project and blocks on any failure', async () => {
    const dir = project({ 'backend/pom.xml': '<project/>', 'frontend/package.json': '{"devDependencies":{"vitest":"1"}}' });
    logEdit(dir, 's', 'backend/src/main/java/A.java');
    logEdit(dir, 's', 'frontend/src/a.ts');
    const calls = [];
    const run = async check => { calls.push(check); return check.command === 'npx' ? { status: 'fail', tail: 'vitest-broke', ms: 1 } : { status: 'pass', tail: '', ms: 1 }; };
    const r = await gate(dir, 's', { run });
    assert.equal(calls.length, 2);
    assert.equal(r.block, true);
    assert.match(r.reason, /vitest-broke/);
});

test('gate blocks with the failure tail and lets go after two blocks', async () => {
    const dir = vitestProject();
    logEdit(dir, 's', 'src/A.ts');
    const { run } = stub('fail');
    const first = await gate(dir, 's', { run });
    assert.equal(first.block, true);
    assert.match(first.reason, /tail-fail/);
    assert.equal((await gate(dir, 's', { run })).block, true);
    assert.equal((await gate(dir, 's', { run })).block, false);
});

test('gate records a pass and resets the block counter', async () => {
    const dir = vitestProject();
    const tracking = logEdit(dir, 's', 'src/A.ts');
    await gate(dir, 's', stub('fail'));
    assert.equal((await gate(dir, 's', stub('pass'))).block, false);
    assert.ok(existsSync(join(tracking, 'verified.log')));
    assert.ok(!existsSync(join(tracking, 'verify-gate-blocks.log')));
    assert.match(readFileSync(join(tracking, 'gate-history.log'), 'utf-8'), /^\S+\tblock\tcheck-failed\n$/);
});

test('gate allows stop when the check is inconclusive', async () => {
    const dir = vitestProject();
    logEdit(dir, 's', 'src/A.ts');
    assert.equal((await gate(dir, 's', stub('inconclusive'))).block, false);
});

test('gate checks every file edited since the last pass, across failures', async () => {
    const dir = vitestProject();
    logEdit(dir, 's', 'src/A.ts');
    await gate(dir, 's', stub('fail'));
    logEdit(dir, 's', 'src/B.ts');
    const { run, calls } = stub('fail');
    await gate(dir, 's', { run });
    assert.ok(calls[0].args.includes(join(dir, 'src/A.ts')));
    assert.ok(calls[0].args.includes(join(dir, 'src/B.ts')));
});

test('gate re-checks only files edited after the last pass', async () => {
    const dir = vitestProject();
    logEdit(dir, 's', 'src/A.ts', new Date(Date.now() - 60_000));
    await gate(dir, 's', stub('pass'));
    logEdit(dir, 's', 'src/B.ts', new Date(Date.now() + 60_000));
    const { run, calls } = stub('pass');
    await gate(dir, 's', { run });
    assert.ok(!calls[0].args.includes(join(dir, 'src/A.ts')));
    assert.ok(calls[0].args.includes(join(dir, 'src/B.ts')));
});

test('gate asks the agent to verify when no check can be detected', async () => {
    const dir = project({});
    logEdit(dir, 's', 'app.py');
    const r = await gate(dir, 's');
    assert.equal(r.block, true);
    assert.match(r.reason, /verified\.log/);
    assert.match(r.reason, /30 lines/);
});

test('gate is off with VERIFY_GATE=off', async () => {
    const dir = project({});
    logEdit(dir, 's', 'app.py');
    process.env.VERIFY_GATE = 'off';
    try {
        assert.equal((await gate(dir, 's')).block, false);
    } finally {
        delete process.env.VERIFY_GATE;
    }
});

test('gate resets the block counter once the agent wrote its own evidence', async () => {
    const dir = project({});
    const tracking = logEdit(dir, 's', 'app.py', new Date(Date.now() - 60_000));
    await gate(dir, 's');
    writeFileSync(join(tracking, 'verified.log'), 'ran python app.py: ok');
    assert.equal((await gate(dir, 's')).block, false);
    assert.ok(!existsSync(join(tracking, 'verify-gate-blocks.log')));
});

test('hookInput reads snake_case payloads from Claude, Codex and VS Code', () => {
    assert.deepEqual(hookInput({ session_id: 's', cwd: 'C:/r', tool_name: 'Edit', tool_input: { file_path: 'a' } }),
        { sessionId: 's', projectDir: 'C:/r', toolName: 'Edit', toolInput: { file_path: 'a' } });
});

test('hookInput reads Copilot CLI camelCase payloads with JSON toolArgs', () => {
    assert.deepEqual(hookInput({ sessionId: 's', cwd: 'C:/r', toolName: 'edit', toolArgs: '{"path":"a"}' }),
        { sessionId: 's', projectDir: 'C:/r', toolName: 'edit', toolInput: { path: 'a' } });
});

test('editedPaths ignores read-only tools even when they carry a path', () => {
    assert.deepEqual(editedPaths('Read', { file_path: 'C:/r/A.java' }, root), []);
    assert.deepEqual(editedPaths('read', { filePath: 'A.java' }, root), []);
    assert.deepEqual(editedPaths('Grep', { path: 'src' }, root), []);
    assert.deepEqual(editedPaths('read_file', { filePath: 'A.java' }, root), []);
    assert.deepEqual(editedPaths('grep_search', { path: 'src' }, root), []);
});

test('Maven module detection does not depend on path spelling', () => {
    const dir = project({ 'pom.xml': '<project/>', 'svc/pom.xml': '<project/>' });
    const forward = dir.split('\\').join('/');
    assert.ok(detectFastCheck(forward, [join(dir, 'svc/src/main/java/A.java')]).args.includes('svc'));
    const lowerDrive = join(dir, 'svc/src/main/java/A.java').replace(/^[A-Z]:/, d => d.toLowerCase());
    assert.ok(detectFastCheck(dir, [lowerDrive]).args.includes('svc'));
});

test('gate re-checks files edited while the previous check was running', async () => {
    const dir = vitestProject();
    logEdit(dir, 's', 'src/A.ts', new Date(Date.now() - 60_000));
    const sleep = ms => new Promise(r => setTimeout(r, ms));
    await gate(dir, 's', { run: async () => { await sleep(30); logEdit(dir, 's', 'src/B.ts'); await sleep(30); return { status: 'pass', tail: '', ms: 60 }; } });
    const { run, calls } = stub('pass');
    await gate(dir, 's', { run });
    assert.ok(calls[0]?.args.includes(join(dir, 'src/B.ts')));
});

test('npm checks never install missing packages', () => {
    const dir = project({ 'package.json': '{"devDependencies":{"vitest":"1"}}' });
    assert.equal(detectFastCheck(dir, ['a.ts']).args[0], '--no');
});

test('runCheck treats an npx refusal to install as inconclusive', async () => {
    const r = await runCheck(nodeCheck('console.error("npm error npx canceled due to missing packages");process.exit(1)'), 10_000);
    assert.equal(r.status, 'inconclusive');
});

test('quarantine keeps only well-formed entries that have not expired', () => {
    const dir = project({ '.verify-quarantine': '# flaky\nFooTest alice 2027-01-31\nOldTest bob 2026-12-31\nNoOwnerTest\nBadDateTest carol soon\n' });
    assert.deepEqual(activeQuarantine(dir, '2027-01-01'), ['FooTest']);
    assert.deepEqual(activeQuarantine(project({}), '2027-01-01'), []);
});

test('Maven excludes quarantined tests from the related run', () => {
    const dir = project({ 'pom.xml': '<project/>', '.verify-quarantine': 'FooTest alice 2999-01-01\n' });
    const check = detectFastCheck(dir, [join(dir, 'src/main/java/x/Foo.java')]);
    assert.equal(check.args[3], '-Dtest=Foo*Test,!FooTest');
    assert.deepEqual(check.quarantined, ['FooTest']);
    assert.equal(detectFastCheck(dir, [join(dir, 'pom.xml')]).quarantined, undefined);
});

test('vitest and jest exclude quarantined test files', () => {
    const q = { '.verify-quarantine': 'a.test alice 2999-01-01\n' };
    assert.ok(detectFastCheck(project({ ...q, 'package.json': '{"devDependencies":{"vitest":"1"}}' }), ['a.ts']).args.includes('--exclude=**/a.test.*'));
    assert.ok(detectFastCheck(project({ ...q, 'package.json': '{"dependencies":{"jest":"29"}}' }), ['a.js']).args.includes('--testPathIgnorePatterns=a.test\\.'));
});

test('gate reports a pass with quarantined tests as inconclusive, never as pass', async () => {
    const dir = project({ 'package.json': '{"devDependencies":{"vitest":"1"}}', '.verify-quarantine': 'ATest alice 2999-01-01\n' });
    const tracking = logEdit(dir, 's', 'src/A.ts');
    assert.equal((await gate(dir, 's', stub('pass'))).block, false);
    const evidence = readFileSync(join(tracking, 'verified.log'), 'utf-8');
    assert.match(evidence, /\tinconclusive\t/);
    assert.match(evidence, /quarantined, not run: ATest/);
});

test('gate still blocks on a real failure while tests are quarantined', async () => {
    const dir = project({ 'package.json': '{"devDependencies":{"vitest":"1"}}', '.verify-quarantine': 'ATest alice 2999-01-01\n' });
    logEdit(dir, 's', 'src/A.ts');
    assert.equal((await gate(dir, 's', stub('fail'))).block, true);
});