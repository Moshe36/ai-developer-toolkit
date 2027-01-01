import { test } from 'node:test';
import assert from 'node:assert/strict';
import { resolve } from 'node:path';
import { editedPaths, isCodeFile } from './verify-core.mjs';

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
