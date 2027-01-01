import { appendFileSync, existsSync, mkdirSync, readFileSync } from 'node:fs';
import { spawn, spawnSync } from 'node:child_process';
import { basename, dirname, extname, join, relative, resolve, sep } from 'node:path';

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

const TAIL_LINES = 30;
const INCONCLUSIVE_OUTPUT = /Could not resolve dependencies|offline mode|is not recognized as an internal|command not found/i;
const isWindows = process.platform === 'win32';

function isOnPath(tool) {
    return spawnSync(isWindows ? 'where' : 'which', [tool], { stdio: 'ignore' }).status === 0;
}

function readPackageJson(projectDir) {
    const file = join(projectDir, 'package.json');
    return existsSync(file) ? JSON.parse(readFileSync(file, 'utf-8')) : null;
}

function nearestMavenModule(projectDir, file) {
    for (let dir = dirname(file); dir.startsWith(projectDir) && dir !== projectDir; dir = dirname(dir)) {
        if (existsSync(join(dir, 'pom.xml'))) return relative(projectDir, dir).split(sep).join('/');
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
    if (deps.vitest) return { command: 'npx', args: ['vitest', 'related', '--run', ...changedFiles], cwd: projectDir };
    if (deps.jest) return { command: 'npx', args: ['jest', '--findRelatedTests', '--passWithNoTests', ...changedFiles], cwd: projectDir };
    if (existsSync(join(projectDir, 'tsconfig.json'))) return { command: 'npx', args: ['tsc', '--noEmit', '-p', '.'], cwd: projectDir };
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
