import { appendFileSync, existsSync, mkdirSync, readFileSync, rmSync, statSync, utimesSync, writeFileSync } from 'node:fs';
import { spawn, spawnSync } from 'node:child_process';
import { basename, dirname, extname, join, relative, resolve, sep } from 'node:path';

const CODE_EXT = new Set(['.ts', '.tsx', '.js', '.jsx', '.mjs', '.cjs', '.java', '.kt', '.py', '.cs', '.go', '.rs', '.graphql', '.graphqls', '.sql']);
const PATCH_FILE_HEADER = /^\*\*\* (?:Add|Update|Delete) File: (.+)$/gm;
// Read/search tools also carry path fields; they must not count as edits.
const READ_ONLY_TOOL = /read|search|grep|glob|list|view|fetch|find/i;

export function isCodeFile(path) {
    return CODE_EXT.has(extname(path).toLowerCase());
}

function pathKey(path) {
    const full = resolve(path);
    return process.platform === 'win32' ? full.toLowerCase() : full;
}

// Each harness names its edit-tool fields differently; a path field means it edited a file.
export function editedPaths(toolName, toolInput, projectDir) {
    if (READ_ONLY_TOOL.test(toolName ?? '')) return [];
    const input = toolInput ?? {};
    const raw = [input.file_path, input.filePath, input.path, ...(input.files ?? []).map(f => f?.path)];
    for (const text of [input.command, input.patch, input.patchText, input.input]) {
        if (typeof text === 'string') raw.push(...[...text.matchAll(PATCH_FILE_HEADER)].map(m => m[1].trim()));
    }
    const byKey = new Map();
    for (const p of raw.filter(p => typeof p === 'string' && p)) {
        const full = resolve(projectDir, p);
        if (!byKey.has(pathKey(full))) byKey.set(pathKey(full), full);
    }
    return [...byKey.values()];
}

export function trackingDir(projectDir, sessionId) {
    return join(projectDir, '.claude-dev', 'tracking', sessionId);
}

// Claude/Codex/VS Code send snake_case; Copilot CLI sends camelCase with toolArgs as a JSON string.
export function hookInput(data) {
    const args = data.tool_input ?? data.toolArgs;
    return {
        sessionId: data.session_id ?? data.sessionId,
        projectDir: data.cwd || process.cwd(),
        toolName: data.tool_name ?? data.toolName,
        toolInput: typeof args === 'string' ? JSON.parse(args) : args,
    };
}

export function appendEdits(dir, toolName, paths) {
    if (paths.length === 0) return;
    mkdirSync(dir, { recursive: true });
    const timestamp = new Date().toISOString();
    appendFileSync(join(dir, 'edited-files.log'), paths.map(p => `${timestamp}\t${toolName}\t${p}\n`).join(''));
}

const TAIL_LINES = 30;
const INCONCLUSIVE_OUTPUT = /Could not resolve dependencies|offline mode|is not recognized as an internal|command not found|npx canceled/i;
const isWindows = process.platform === 'win32';

function isOnPath(tool) {
    return spawnSync(isWindows ? 'where' : 'which', [tool], { stdio: 'ignore' }).status === 0;
}

function readPackageJson(projectDir) {
    const file = join(projectDir, 'package.json');
    return existsSync(file) ? JSON.parse(readFileSync(file, 'utf-8')) : null;
}

function nearestMavenModule(projectDir, file) {
    const root = pathKey(projectDir);
    for (let dir = dirname(resolve(file)); pathKey(dir).startsWith(root) && pathKey(dir) !== root; dir = dirname(dir)) {
        if (existsSync(join(dir, 'pom.xml'))) return relative(resolve(projectDir), dir).split(sep).join('/');
    }
    return '';
}

function relatedTestPattern(file) {
    const name = basename(file, extname(file));
    return file.split(sep).join('/').includes('/src/test/') ? name : `${name}*Test`;
}

function mavenFastCheck(projectDir, changedFiles) {
    const files = changedFiles.map(f => resolve(projectDir, f));
    const modules = [...new Set(files.map(f => nearestMavenModule(projectDir, f)))].filter(Boolean);
    const tests = [...new Set(files.filter(f => /\.(java|kt)$/i.test(f)).map(relatedTestPattern))];
    const moduleArgs = modules.length > 0 ? ['-pl', modules.join(',')] : [];
    const goalArgs = tests.length > 0
        ? ['test', `-Dtest=${tests.join(',')}`, '-Dsurefire.failIfNoSpecifiedTests=false', '-DfailIfNoTests=false']
        : ['test-compile'];
    return { command: mavenTool(), args: ['-o', '-q', ...moduleArgs, ...goalArgs], cwd: projectDir };
}

function mavenTool() {
    return isOnPath('mvnd') ? 'mvnd' : 'mvn';
}

function npmFastCheck(projectDir, pkg, changedFiles) {
    const deps = { ...pkg.dependencies, ...pkg.devDependencies };
    // --no: never let npx download a missing runner during a stop
    if (deps.vitest) return { command: 'npx', args: ['--no', 'vitest', 'related', '--run', ...changedFiles], cwd: projectDir };
    if (deps.jest) return { command: 'npx', args: ['--no', 'jest', '--findRelatedTests', '--passWithNoTests', ...changedFiles], cwd: projectDir };
    if (existsSync(join(projectDir, 'tsconfig.json'))) return { command: 'npx', args: ['--no', 'tsc', '--noEmit', '-p', '.'], cwd: projectDir };
    return null;
}

export function detectFastCheck(projectDir, changedFiles) {
    if (existsSync(join(projectDir, 'pom.xml'))) return mavenFastCheck(projectDir, changedFiles);
    const pkg = readPackageJson(projectDir);
    return pkg ? npmFastCheck(projectDir, pkg, changedFiles) : null;
}

export function detectFullSuite(projectDir) {
    if (existsSync(join(projectDir, 'pom.xml'))) return { command: mavenTool(), args: ['-q', 'test'], cwd: projectDir };
    return readPackageJson(projectDir)?.scripts?.test ? { command: 'npm', args: ['test'], cwd: projectDir } : null;
}

function quoteArg(arg) {
    return /^[\w\-./:\\=@+,*]+$/.test(arg) ? arg : `"${arg.replace(/"/g, '\\"')}"`;
}

function killTree(child) {
    // with shell:true the real tool is a grandchild; kill the whole tree so mvn/node is not orphaned
    if (isWindows) spawnSync('taskkill', ['/pid', String(child.pid), '/T', '/F'], { stdio: 'ignore' });
    else child.kill('SIGKILL');
}

function lastLines(text) {
    return text.trimEnd().split(/\r?\n/).slice(-TAIL_LINES).join('\n');
}

// shell:true is required on Windows to launch mvn.cmd / npx.cmd.
export function runCheck(check, timeoutMs) {
    const started = Date.now();
    return new Promise(done => {
        let output = '';
        let settled = false;
        const finish = status => {
            if (settled) return;
            settled = true;
            clearTimeout(timer);
            done({ status, tail: lastLines(output), ms: Date.now() - started });
        };
        const child = spawn([check.command, ...check.args].map(quoteArg).join(' '), { cwd: check.cwd, shell: true });
        child.stdout.on('data', d => { output += d; });
        child.stderr.on('data', d => { output += d; });
        child.on('error', () => finish('inconclusive'));
        child.on('close', code => finish(code === 0 ? 'pass' : INCONCLUSIVE_OUTPUT.test(output) ? 'inconclusive' : 'fail'));
        const timer = setTimeout(() => { killTree(child); finish('inconclusive'); }, timeoutMs);
    });
}

const FAST_CHECK_TIMEOUT_MS = 90_000;
const MAX_BLOCKS = 2;

function codeFilesEditedSince(editedLog, sinceMs) {
    if (!existsSync(editedLog)) return [];
    const files = readFileSync(editedLog, 'utf-8').split(/\r?\n/)
        .map(line => line.split('\t'))
        .filter(([timestamp, , path]) => path && isCodeFile(path) && Date.parse(timestamp) > sinceMs)
        .map(([, , path]) => path);
    return [...new Set(files)];
}

function lastPassMs(verifiedLog) {
    return existsSync(verifiedLog) ? statSync(verifiedLog).mtimeMs : 0;
}

function countBlocks(counterFile) {
    return existsSync(counterFile) ? readFileSync(counterFile, 'utf-8').split('\n').filter(Boolean).length : 0;
}

function agentMustVerify(files, verifiedLog) {
    return [
        `Verification gate: ${files.length} code file(s) edited with no automatic check for this project:`,
        ...files.slice(0, 10).map(p => `  - ${p}`),
        '',
        `Run the relevant checks, then write what ran and its result to ${verifiedLog}.`,
        'If verification is genuinely blocked, write "BLOCKED: <exact blocker>" plus the manual steps to that file instead.',
        'Cost discipline: evidence <= 30 lines, verify only the changed slice, reuse test output already produced this session instead of re-running passing suites.',
    ].join('\n');
}

function commandLine(check) {
    return [check.command, ...check.args].join(' ');
}

export async function gate(projectDir, sessionId, { timeoutMs = FAST_CHECK_TIMEOUT_MS, run = runCheck } = {}) {
    if (process.env.VERIFY_GATE === 'off') return { block: false };
    const dir = trackingDir(projectDir, sessionId);
    const verifiedLog = join(dir, 'verified.log');
    const counterFile = join(dir, 'verify-gate-blocks.log');

    const files = codeFilesEditedSince(join(dir, 'edited-files.log'), lastPassMs(verifiedLog));
    if (files.length === 0) {
        rmSync(counterFile, { force: true });
        return { block: false };
    }
    if (countBlocks(counterFile) >= MAX_BLOCKS) return { block: false, note: 'gate limit reached' };

    const check = detectFastCheck(projectDir, files);
    if (!check) {
        appendFileSync(counterFile, `${new Date().toISOString()}\n`);
        return { block: true, reason: agentMustVerify(files, verifiedLog) };
    }

    const started = new Date();
    const result = await run(check, timeoutMs);
    if (result.status === 'fail') {
        appendFileSync(counterFile, `${new Date().toISOString()}\n`);
        return { block: true, reason: `Fast check failed: ${commandLine(check)}\n${result.tail}\nFix it. The check re-runs automatically when you stop.` };
    }
    const evidence = `${new Date().toISOString()}\t${result.status}\t${commandLine(check)}\t${result.ms}ms\n`;
    writeFileSync(verifiedLog, result.status === 'pass' ? evidence : `${evidence}${result.tail}\n`);
    // the pass covers only edits made before the check started
    utimesSync(verifiedLog, started, started);
    rmSync(counterFile, { force: true });
    return { block: false, note: `fast check ${result.status}` };
}
