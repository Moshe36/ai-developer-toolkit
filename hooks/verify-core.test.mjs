import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { detectFastCheck, detectFullSuite, editedPaths, isCodeFile, runCheck } from './verify-core.mjs';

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
    assert.deepEqual(detectFastCheck(dir, [file]), { command: 'npx', args: ['vitest', 'related', '--run', file], cwd: dir });
});

test('npm with jest finds related tests', () => {
    const dir = project({ 'package.json': '{"dependencies":{"jest":"29"}}' });
    const file = join(dir, 'a.js');
    assert.deepEqual(detectFastCheck(dir, [file]).args, ['jest', '--findRelatedTests', '--passWithNoTests', file]);
});

test('npm without a test runner type-checks only when tsconfig exists', () => {
    assert.equal(detectFastCheck(project({ 'package.json': '{}' }), ['x.ts']), null);
    const dir = project({ 'package.json': '{}', 'tsconfig.json': '{}' });
    assert.deepEqual(detectFastCheck(dir, ['x.ts']).args, ['tsc', '--noEmit', '-p', '.']);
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
