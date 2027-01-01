import { appendFileSync, mkdirSync } from 'node:fs';
import { extname, join, resolve } from 'node:path';

const CODE_EXT = new Set(['.ts', '.tsx', '.js', '.jsx', '.mjs', '.cjs', '.java', '.kt', '.py', '.cs', '.go', '.rs', '.graphql', '.graphqls', '.sql']);
const PATCH_FILE_HEADER = /^\*\*\* (?:Add|Update|Delete) File: (.+)$/gm;

export function isCodeFile(path) {
    return CODE_EXT.has(extname(path).toLowerCase());
}

// Each harness names its edit-tool fields differently; a path field means it edited a file.
export function editedPaths(toolName, toolInput, projectDir) {
    const input = toolInput ?? {};
    const raw = [input.file_path, input.filePath, input.path, ...(input.files ?? []).map(f => f?.path)];
    for (const text of [input.command, input.patch, input.input]) {
        if (typeof text === 'string') raw.push(...[...text.matchAll(PATCH_FILE_HEADER)].map(m => m[1].trim()));
    }
    const paths = raw.filter(p => typeof p === 'string' && p).map(p => resolve(projectDir, p));
    return [...new Set(paths)];
}

export function trackingDir(projectDir, sessionId) {
    return join(projectDir, '.claude-dev', 'tracking', sessionId);
}

export function appendEdits(dir, toolName, paths) {
    if (paths.length === 0) return;
    mkdirSync(dir, { recursive: true });
    const timestamp = new Date().toISOString();
    appendFileSync(join(dir, 'edited-files.log'), paths.map(p => `${timestamp}\t${toolName}\t${p}\n`).join(''));
}
