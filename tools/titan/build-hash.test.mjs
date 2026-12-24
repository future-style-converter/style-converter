// tools/titan/build-hash.test.mjs — pins for the shared installed-build hasher.
//
// build-hash.sh reads device state, so no committed build-hashes.txt block
// can be reproduced (timestamps, live devices). What CAN be pinned, and is:
//   - the CLI shape: exit 2 + usage through a temp symlink; every refusal;
//   - the block FORMAT on stubbed adb / xcrun / date and synthetic bundles in
//     a throwaway git repo (mktemp; never W, never the campaign tree);
//   - MATCH / MISMATCH / MISSING and the exit code (0 / 1);
//   - stdout always, --out appended only when given, nothing beside itself;
//   - the dirty check reads the --code-paths file (default: the one beside
//     the script), untracked files included, *.md and results/ excluded;
//   - DIFFERENTIAL (CI): the frozen wave-55 copy, run from a scratch mirror
//     with the same stubs, prints the same bytes and appends the same bytes;
//   - forward use: a made-up wave's label and record path, end to end; no
//     wave literal in the script's code.
// CONTRACT §1: every run sets TITAN_DEVICE_POOL_DIR to a mktemp dir and ADB /
// XCRUN to stubs; nothing reads /tmp/titan-device-pool or a real device.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import zlib from 'node:zlib';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';

const SCRIPT = path.join(TITAN_DIR, 'build-hash.sh');
const FROZEN = path.join(TITAN_DIR, 'results', 'wave55-gate', 'installed-build-hash.sh');
const FIX = path.join(TITAN_DIR, 'fixtures', 'build-hash');
const WAVE55_PATHS = path.join(FIX, 'wave55.code-paths.txt');
const USAGE = 'usage: build-hash.sh <label> [--out <file>] [--root <dir>] [--code-paths <file>]   (env TITAN_DEVICE_POOL_DIR, ADB, XCRUN)';
const STAMP = '2099-01-02T03:04:05Z';             // what the date stub prints
const SERIAL = 'emulator-5999', UDID = 'SYNTH-UDID-0001';
const APK_REL = 'apps/android-harness/app/build/outputs/apk/debug/app-debug.apk';
const APP_REL = 'apps/ios-harness/build/Build/Products/Debug-iphonesimulator/StyleConverterTest.app';
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'build-hash-'));
const HAVE_UNZIP = spawnSync('unzip', ['-v'], { encoding: 'utf8' }).status === 0;

const sha1 = buf => crypto.createHash('sha1').update(buf).digest('hex');
function sh(cwd, ...args) {
  // An env object as the last argument isolates the call (see head() below).
  const env = typeof args[args.length - 1] === 'object' ? args.pop() : process.env;
  const r = spawnSync(args[0], args.slice(1), { cwd, encoding: 'utf8', env });
  if (r.status !== 0) throw new Error(`${args.join(' ')}: ${r.stderr}`);
  return r.stdout;
}

// A minimal STORED zip (what unzip -p needs): one local header + data per
// entry, a central directory, the end record. zlib.crc32 is node >= 22.2.
function writeZip(file, entries) {
  const locals = [], centrals = [];
  let off = 0;
  for (const [name, text] of Object.entries(entries)) {
    const data = Buffer.from(text), n = Buffer.from(name), crc = zlib.crc32(data);
    const lh = Buffer.alloc(30); lh.writeUInt32LE(0x04034b50, 0); lh.writeUInt16LE(10, 4);
    lh.writeUInt32LE(crc, 14); lh.writeUInt32LE(data.length, 18); lh.writeUInt32LE(data.length, 22); lh.writeUInt16LE(n.length, 26);
    const ch = Buffer.alloc(46); ch.writeUInt32LE(0x02014b50, 0); ch.writeUInt16LE(20, 4); ch.writeUInt16LE(10, 6);
    ch.writeUInt32LE(crc, 16); ch.writeUInt32LE(data.length, 20); ch.writeUInt32LE(data.length, 24); ch.writeUInt16LE(n.length, 28); ch.writeUInt32LE(off, 42);
    locals.push(lh, n, data); centrals.push(ch, n);
    off += 30 + n.length + data.length;
  }
  const cd = Buffer.concat(centrals), end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(centrals.length / 2, 8); end.writeUInt16LE(centrals.length / 2, 10);
  end.writeUInt32LE(cd.length, 12); end.writeUInt32LE(off, 16);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, Buffer.concat([...locals, cd, end]));
}

// The bundle digest the script computes, in JS: sha1 over the sorted
// "sha1  ./rel" lines (shasum's format). Paths are ASCII, so a byte sort.
function bundleDigest(dir) {
  const files = [];
  (function walk(d, rel) {
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      const r = rel + '/' + e.name;
      if (e.isDirectory()) walk(path.join(d, e.name), r); else files.push(r);
    }
  })(dir, '.');
  files.sort((a, b) => (Buffer.compare(Buffer.from(a + '\0'), Buffer.from(b + '\0'))));
  return sha1(files.map(f => `${sha1(fs.readFileSync(path.join(dir, f)))}  ${f}\n`).join(''));
}

// A throwaway repo with built bundles, an installed copy, a device pool and
// stubs. `opts`: apk (write one), installedApkSha (what adb reports; default
// the built sha), containerDiff (installed .app differs), app (write one).
function scratch(name, { apk = true, app = true, installedApkSha, containerDiff = false } = {}) {
  const base = fs.mkdtempSync(path.join(tmp, `${name}-`));
  const R = path.join(base, 'repo');
  fs.mkdirSync(R);
  sh(R, 'git', 'init', '-q', '-b', 'main');
  for (const [k, v] of [['user.name', 'synthetic'], ['user.email', 'synthetic@example.invalid'], ['commit.gpgsign', 'false']]) sh(R, 'git', 'config', k, v);
  // The real repo ignores build/ at any depth; the built bundles live there.
  fs.writeFileSync(path.join(R, '.gitignore'), 'build/\n');
  for (const f of ['runtimes/a.kt', 'converter/b.kt', 'tools/titan/x.mjs', 'Package.swift', 'docs/n.txt']) {
    fs.mkdirSync(path.dirname(path.join(R, f)), { recursive: true });
    fs.writeFileSync(path.join(R, f), `${f}\n`);
  }
  sh(R, 'git', 'add', '-A'); sh(R, 'git', 'commit', '-q', '-m', 'synthetic base');
  const asset = '{"synthetic":"ir"}\n';
  if (apk) writeZip(path.join(R, APK_REL), { 'AndroidManifest.xml': '<m/>', 'assets/tmpOutput.json': asset });
  if (app) {
    const A = path.join(R, APP_REL);
    fs.mkdirSync(path.join(A, 'Frameworks'), { recursive: true });
    fs.writeFileSync(path.join(A, 'Info.plist'), 'plist\n');
    fs.writeFileSync(path.join(A, 'tmpOutput.json'), asset);
    fs.writeFileSync(path.join(A, 'Frameworks', 'lib.dylib'), 'bin\n');
  }
  // The installed .app container the xcrun stub reports.
  const container = path.join(base, 'container', 'StyleConverterTest.app');
  if (app) {
    fs.cpSync(path.join(R, APP_REL), container, { recursive: true });
    if (containerDiff) fs.writeFileSync(path.join(container, 'Info.plist'), 'other plist\n');
  }
  const builtApk = apk ? sha1(fs.readFileSync(path.join(R, APK_REL))) : '';
  const pool = path.join(base, 'pool');
  fs.mkdirSync(pool);
  fs.writeFileSync(path.join(pool, 'provisioned-android'), `${SERIAL}\nemulator-other\n`);
  fs.writeFileSync(path.join(pool, 'provisioned-ios'), `${UDID}\n`);
  // Stubs: adb prints "<sha>  <path>\r" (a device shell ends lines in CR) and
  // logs its argv; xcrun prints the container; date prints a fixed stamp.
  // ANDROID_HOME/platform-tools/adb is the same stub (the frozen copy's path).
  const stubs = path.join(base, 'stubs');
  fs.mkdirSync(path.join(stubs, 'platform-tools'), { recursive: true });
  const adb = `#!/bin/sh\nprintf '%s\\n' "$*" >> '${base}/adb.argv'\nprintf '%s  /data/app/base.apk\\r\\n' '${installedApkSha ?? builtApk}'\n`;
  fs.writeFileSync(path.join(stubs, 'adb'), adb, { mode: 0o755 });
  fs.writeFileSync(path.join(stubs, 'platform-tools', 'adb'), adb, { mode: 0o755 });
  fs.writeFileSync(path.join(stubs, 'xcrun'), `#!/bin/sh\nprintf '%s\\n' "$*" >> '${base}/xcrun.argv'\n${app ? `printf '%s\\n' '${container}'` : 'exit 1'}\n`, { mode: 0o755 });
  fs.writeFileSync(path.join(stubs, 'date'), `#!/bin/sh\necho ${STAMP}\n`, { mode: 0o755 });
  const env = {
    PATH: `${stubs}:${process.env.PATH}`, HOME: base, TMPDIR: base, LC_ALL: 'C',
    TITAN_DEVICE_POOL_DIR: pool, ADB: path.join(stubs, 'adb'), XCRUN: path.join(stubs, 'xcrun'), ANDROID_HOME: stubs,
  };
  return { base, R, pool, env, builtApk, asset, container };
}

// cwd = the scratch root, so a relative path a mutant might write lands there.
const runScript = (script, args, env) => {
  const r = spawnSync('bash', [script, ...args], { cwd: tmp, encoding: 'utf8', env });
  return { code: r.status, out: r.stdout, err: r.stderr };
};
// The expected short sha, read with the SCRIPT's env (HOME = the scratch dir),
// so a caller's global core.abbrev cannot make the two lengths differ (S5).
const head = s => sh(s.R, 'git', 'rev-parse', '--short', 'HEAD', s.env).trim();

// The expected block for a scenario, spelled out line by line.
function block(s, label, { dirty = [], apkSeen, appBuilt, appSeen, assetIos, assetAnd } = {}) {
  const lines = [`== ${label} — ${STAMP} — HEAD ${head(s)}${dirty.length ? ' + uncommitted code changes (tracked or untracked)' : ''}`];
  for (const d of dirty) lines.push(`   ${d}`);
  const built = s.builtApk || 'MISSING', seen = apkSeen ?? (s.builtApk || 'MISSING');
  lines.push(`android  serial=${SERIAL}  built app-debug.apk sha1=${built}  installed base.apk sha1=${seen}`);
  lines.push(`android  ${s.builtApk && built === seen ? 'MATCH' : 'MISMATCH'}`);
  lines.push(`ios      udid=${UDID}  built .app digest=${appBuilt}  installed .app digest=${appSeen}`);
  lines.push(`ios      ${appBuilt !== 'MISSING' && appBuilt === appSeen ? 'MATCH' : 'MISMATCH'}`);
  lines.push(`asset    sha1 ios=${assetIos} android=${assetAnd}  (the last test-all IR both bundles embed: compare digests only with the same asset line)`);
  return lines.join('\n') + '\n\n';
}

test('CLI with no arguments, launched through a temp symlink: exit 2 and the usage line', () => {
  const link = path.join(tmp, 'link-build-hash.sh');
  fs.symlinkSync(SCRIPT, link);
  const r = runScript(link, [], { PATH: process.env.PATH, TITAN_DEVICE_POOL_DIR: tmp, ADB: '/nonexistent', XCRUN: '/nonexistent' });
  assert.equal(r.code, 2);
  assert.equal(r.out, '');
  assert.equal(r.err, `${USAGE}\n  REFUSED — no label given\n`);
});

test('refusals exit 2 with the exact REFUSED line, nothing on stdout and no device call', () => {
  const s = scratch('refuse');
  fs.mkdirSync(path.join(s.R, 'sub'));
  const real = p => fs.realpathSync(p);
  const empty = path.join(s.base, 'empty-paths.txt');
  fs.writeFileSync(empty, '# only a comment\n\n');
  const typo = path.join(s.base, 'typo-paths.txt');                 // a mistyped magic word: git status dies (S1)
  fs.writeFileSync(typo, 'runtimes\n:(exlude)*.md\n');
  const outDir = path.join(s.base, 'out-is-a-dir');
  fs.mkdirSync(outDir);
  const unborn = path.join(s.base, 'unborn');                     // a repo with no commit: no HEAD to print
  fs.mkdirSync(unborn);
  sh(unborn, 'git', 'init', '-q', '-b', 'main');
  const dangling = path.join(s.base, 'dangling.txt');           // a link into a dir that does not exist
  fs.symlinkSync(path.join(s.base, 'nowhere', 'h.txt'), dangling);
  const P = WAVE55_PATHS;
  // [args, the exact refusal message]. Each case leaves no trailing token a
  // weaker rule could refuse instead (S3): an unknown flag alone, a flag
  // whose value is another flag, an empty value.
  const cases = [
    [['L', '--out'], '--out given without a value'],
    [['L', '--out', '--root', s.R], '--out given without a value'],
    [['L', '--root', s.R, '--code-paths', ''], '--code-paths given without a value'],
    [['L', '--root', ''], '--root given without a value'],
    [['L', '--exp', 'x.json'], '--exp is not accepted: build-hash reads no plan'],
    [['L', '--wave', '55'], '--wave is not accepted: build-hash reads no plan'],
    [['L', '--json', 'x'], 'unknown flag --json'],
    [['L', '--root', s.R, '--code-paths', P, '--bogus'], 'unknown flag --bogus'],
    [['L', 'second'], 'unexpected argument second'],
    [['--root', s.R], 'no label given'],
    [['L', '--root', path.join(s.base, 'pool')], `--root ${real(s.pool)} is not inside a git work tree`],
    [['L', '--root', path.join(s.R, 'sub')], `--root ${real(path.join(s.R, 'sub'))} is not the top of its git work tree (${real(s.R)})`],
    [['L', '--root', s.R, '--code-paths', path.join(s.base, 'absent.txt')], `code-paths file not found: ${path.join(s.base, 'absent.txt')}`],
    [['L', '--root', s.R, '--code-paths', empty], `code-paths file has no pathspec: ${empty}`],
    // A directory is named as one, not "not found" (verify2 M2).
    [['L', '--root', s.R, '--code-paths', s.pool], `code-paths is a directory, not a file: ${s.pool}`],
    // A value flag given twice is refused, not last-wins (verify2 M4).
    [['L', '--root', s.R, '--code-paths', P, '--out', path.join(s.base, 'a.txt'), '--out', path.join(s.base, 'b.txt')], '--out given more than once'],
    [['L', '--root', s.R, '--root', s.R, '--code-paths', P], '--root given more than once'],
    [['L', '--root', s.R, '--code-paths', P, '--code-paths', P], '--code-paths given more than once'],
    // --out is probed by one real open-for-append (S2, N2): a missing dir, a
    // directory, `name/` and a dangling link all fail it before any device call.
    [['L', '--root', s.R, '--code-paths', P, '--out', path.join(s.base, 'no', 'dir', 'h.txt')], `--out cannot be appended to: ${path.join(s.base, 'no', 'dir', 'h.txt')}`],
    [['L', '--root', s.R, '--code-paths', P, '--out', outDir], `--out cannot be appended to: ${outDir}`],
    [['L', '--root', s.R, '--code-paths', P, '--out', path.join(s.base, 'newname') + '/'], `--out cannot be appended to: ${path.join(s.base, 'newname')}/`],
    [['L', '--root', s.R, '--code-paths', P, '--out', dangling], `--out cannot be appended to: ${dangling}`],
    [['L', '--root', s.R, '--code-paths', typo], `git status over the code paths failed (see git's message above): ${typo}`, /pathspec/],
    [['L', '--root', unborn, '--code-paths', P], `--root ${real(unborn)} has no HEAD commit`, /fatal: /],
  ];
  // Permission refusals (S2) are meaningless as root (-w is always true).
  if (process.getuid?.() !== 0) {
    const ro = path.join(s.base, 'ro.txt');
    fs.writeFileSync(ro, 'earlier\n', { mode: 0o444 });
    const roDir = path.join(s.base, 'ro-dir');
    fs.mkdirSync(roDir, { mode: 0o555 });
    cases.push([['L', '--root', s.R, '--code-paths', P, '--out', ro], `--out cannot be appended to: ${ro}`]);
    cases.push([['L', '--root', s.R, '--code-paths', P, '--out', path.join(roDir, 'h.txt')], `--out cannot be appended to: ${path.join(roDir, 'h.txt')}`]);
    // An unreadable code-paths file names its cause in ONE refusal, not
    // bash's own "Permission denied" line plus "has no pathspec" (verify2 M3).
    const noRead = path.join(s.base, 'noread-paths.txt');
    fs.writeFileSync(noRead, 'runtimes\n', { mode: 0o000 });
    cases.push([['L', '--root', s.R, '--code-paths', noRead], `code-paths file cannot be read: ${noRead}`]);
  }
  // gitErr: the case dies in git, whose own message stays on stderr above
  // the refusal (its wording varies by git version, so only a word is pinned).
  for (const [args, msg, gitErr] of cases) {
    const r = runScript(SCRIPT, args, s.env);
    const tag = JSON.stringify(args);
    assert.equal(r.code, 2, `${tag}: ${r.err}`);
    assert.equal(r.out, '', tag);
    const want = `${USAGE}\n  REFUSED — ${msg}\n`;
    if (gitErr) {
      assert.ok(r.err.endsWith(want) && gitErr.test(r.err.slice(0, -want.length)), `${tag}: ${r.err}`);
    } else {
      assert.equal(r.err, want, tag);
    }
  }
  if (process.getuid?.() !== 0) assert.equal(fs.readFileSync(path.join(s.base, 'ro.txt'), 'utf8'), 'earlier\n');
  // No refusal created anything: not the missing dirs, not `newname`.
  for (const p of ['no', 'nowhere', 'newname', 'a.txt', 'b.txt']) assert.equal(fs.existsSync(path.join(s.base, p)), false, `${p} created`);
  assert.equal(fs.existsSync(path.join(s.base, 'adb.argv')), false, 'a refusal reached adb');
  assert.equal(fs.existsSync(path.join(s.base, 'xcrun.argv')), false, 'a refusal reached xcrun');
});

test('clean tree, both sides installed as built: the exact block, exit 0, stdout only (nothing written without --out)', () => {
  const s = scratch('match');
  const r = runScript(SCRIPT, ['wave-x final corpus launch', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(r.code, 0, r.err);
  const d = bundleDigest(path.join(s.R, APP_REL));
  assert.equal(r.out, block(s, 'wave-x final corpus launch', { appBuilt: d, appSeen: d, assetIos: sha1(s.asset), assetAnd: HAVE_UNZIP ? sha1(s.asset) : 'MISSING' }));
  // The pool supplied the serial / UDID; the stubs saw them.
  assert.match(fs.readFileSync(path.join(s.base, 'adb.argv'), 'utf8'), new RegExp(`^-s ${SERIAL} shell sha1sum \\$\\(pm path com\\.styleconverter\\.test`));
  assert.equal(fs.readFileSync(path.join(s.base, 'xcrun.argv'), 'utf8'), `simctl get_app_container ${UDID} com.styleconverter.test app\n`);
  assert.equal(fs.existsSync(path.join(TITAN_DIR, 'build-hashes.txt')), false, 'wrote a record beside the script');
  assert.equal(sh(s.R, 'git', 'status', '--porcelain'), '', 'the run changed the tree it read');
  // The block's temp file (made under $TMPDIR = s.base) is removed on exit.
  assert.deepEqual(fs.readdirSync(s.base).filter(f => f.startsWith('build-hash.')), [], 'temp file left behind');
  // What a step of the block says on stderr still reaches stderr (held while
  // the block is written, replayed once it is whole — verify2 M1), and the
  // block bytes do not change. Here the date stub warns.
  fs.writeFileSync(path.join(s.base, 'stubs', 'date'), `#!/bin/sh\necho 'date-stub: a warning' >&2\necho ${STAMP}\n`, { mode: 0o755 });
  const w = runScript(SCRIPT, ['wave-x final corpus launch', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(w.code, 0, w.err);
  assert.equal(w.out, r.out);
  assert.equal(w.err, 'date-stub: a warning\n');
});

test('--out appends the same bytes stdout carries, after what the file held; a second run appends again', () => {
  const s = scratch('out');
  const out = path.join(s.base, 'build-hashes.txt');
  fs.writeFileSync(out, 'earlier block\n\n');
  const a = runScript(SCRIPT, ['first', '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', out], s.env);
  const b = runScript(SCRIPT, ['second', '--out', out, '--code-paths', WAVE55_PATHS, '--root', s.R], s.env);
  assert.equal(a.code, 0, a.err); assert.equal(b.code, 0, b.err);
  assert.match(a.out, /^== first — /); assert.match(b.out, /^== second — /);
  assert.equal(fs.readFileSync(out, 'utf8'), 'earlier block\n\n' + a.out + b.out);
  // An --out that passes the probe but is replaced underneath during the
  // device calls (here: the adb stub turns it into a directory) is still a
  // refusal, exit 2, with the block on stdout (S2, N2: the post-append check).
  const later = path.join(s.base, 'later.txt');
  const stub = path.join(s.base, 'adb-swap');
  fs.writeFileSync(stub, `#!/bin/sh\nrm -f '${later}'; mkdir '${later}'\nprintf '%s  /x\\n' '${s.builtApk}'\n`, { mode: 0o755 });
  const c = runScript(SCRIPT, ['third', '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', later], { ...s.env, ADB: stub });
  assert.equal(c.code, 2, c.err);
  assert.match(c.out, /^== third — [^\n]*\nandroid {2}serial=[^\n]*\nandroid {2}MATCH\n/);
  assert.ok(c.err.endsWith(`  REFUSED — could not append the block to --out ${later}\n`), c.err);
  assert.deepEqual(fs.readdirSync(later), [], 'something was written into the swapped-in directory');
  // A block that cannot be written whole to its temp file (a full or
  // size-limited $TMPDIR; here `ulimit -f 0`, SIGXFSZ ignored) is exit 2 with
  // ONE line, nothing printed or appended — never a MISMATCH verdict read
  // from a half-written block (verify2 M1). bash 3.2 must not leak the
  // unwritten text into the refusal (the block is written in a subshell).
  // The wrapper script is a literal; every value travels as an argv entry.
  const lim = path.join(s.base, 'limited.txt');
  fs.writeFileSync(lim, 'kept\n');
  const L = spawnSync('bash', ['-c', 'trap "" XFSZ; ulimit -f 0; exec bash "$@"', 'wrap', SCRIPT, 'fourth', '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', lim],
    { cwd: tmp, encoding: 'utf8', env: s.env });
  assert.equal(L.status, 2, L.stderr);
  assert.equal(L.stdout, '');
  assert.match(L.stderr, /^ {2}REFUSED — could not write the block to its temp file [^\n]*build-hash\.[^\n]* \(full or limited \$TMPDIR\?\)\n$/);
  assert.equal(fs.readFileSync(lim, 'utf8'), 'kept\n');
  // The same refusal for a block cut PART-way (verify3 G2): a 1 KiB limit
  // and a 700-character label put the cut inside the block, after the header
  // and the android lines. A check that only asks "not empty" (or "ends in a
  // newline") would print and append the half block and exit 0.
  const longLabel = 'L'.repeat(700);
  const P = spawnSync('bash', ['-c', 'trap "" XFSZ; ulimit -f 1; exec bash "$@"', 'wrap', SCRIPT, longLabel, '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', lim],
    { cwd: tmp, encoding: 'utf8', env: s.env });
  // Unlimited, the same block is longer than the limit, so the cut is real.
  const whole = runScript(SCRIPT, [longLabel, '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(whole.code, 0, whole.err);
  assert.ok(Buffer.byteLength(whole.out) > 1024 && whole.out.indexOf('\nios ') < 1024, `block of ${Buffer.byteLength(whole.out)} bytes must be cut after the android lines`);
  assert.equal(P.status, 2, P.stderr);
  assert.equal(P.stdout, '');
  assert.match(P.stderr, /^ {2}REFUSED — could not write the block to its temp file [^\n]*build-hash\.[^\n]* \(full or limited \$TMPDIR\?\)\n$/);
  assert.equal(fs.readFileSync(lim, 'utf8'), 'kept\n');
  // And a cut that lands exactly on a LINE boundary: the label is sized so
  // the header and the two android lines fill the 1 KiB limit to the byte,
  // the ios line is refused whole, and the half block ends in ONE "\n" — so
  // a check for "ends in a newline" is not enough; it must be the closing
  // "\n\n". (Everything after the label has a fixed length here.)
  const upToIos = whole.out.indexOf('\nios ') + 1;
  const edgeLabel = 'E'.repeat(700 + 1024 - Buffer.byteLength(whole.out.slice(0, upToIos)));
  const edge = runScript(SCRIPT, [edgeLabel, '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(Buffer.byteLength(edge.out.slice(0, edge.out.indexOf('\nios ') + 1)), 1024, 'the android lines must end at byte 1024');
  const E = spawnSync('bash', ['-c', 'trap "" XFSZ; ulimit -f 1; exec bash "$@"', 'wrap', SCRIPT, edgeLabel, '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', lim],
    { cwd: tmp, encoding: 'utf8', env: s.env });
  assert.equal(E.status, 2, E.stderr);
  assert.equal(E.stdout, '');
  assert.match(E.stderr, /^ {2}REFUSED — could not write the block to its temp file [^\n]*build-hash\.[^\n]* \(full or limited \$TMPDIR\?\)\n$/);
  assert.equal(fs.readFileSync(lim, 'utf8'), 'kept\n');
  // The same three cuts WITHOUT --out (verify4 S-B): the temp-file check
  // guards stdout too, not only the record. A check applied only when --out
  // is given would print the half block and exit with a verdict (0 / 1).
  for (const [limit, label] of [['0', 'fourth'], ['1', longLabel], ['1', edgeLabel]]) {
    const N = spawnSync('bash', ['-c', 'trap "" XFSZ; ulimit -f "$1"; shift; exec bash "$@"', 'wrap', limit, SCRIPT, label, '--root', s.R, '--code-paths', WAVE55_PATHS],
      { cwd: tmp, encoding: 'utf8', env: s.env });
    assert.equal(N.status, 2, `limit ${limit}, label of ${label.length}: ${N.stderr}`);
    assert.equal(N.stdout, '', `limit ${limit}, label of ${label.length}: a half block reached stdout`);
    assert.match(N.stderr, /^ {2}REFUSED — could not write the block to its temp file [^\n]*build-hash\.[^\n]* \(full or limited \$TMPDIR\?\)\n$/);
  }
  // A closed stdout: the verdict never reached the caller, so exit 2 with ONE
  // line — after the block was appended to --out, which keeps the record
  // (verify2 M4).
  const shut = path.join(s.base, 'closed-stdout.txt');
  const C = spawnSync('bash', ['-c', 'exec bash "$@" >&-', 'wrap', SCRIPT, 'fifth', '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', shut],
    { cwd: tmp, encoding: 'utf8', env: s.env });
  assert.equal(C.status, 2, C.stderr);
  assert.equal(C.stderr, `  REFUSED — could not write the block to stdout (it was appended to --out ${shut})\n`);
  assert.match(fs.readFileSync(shut, 'utf8'), /^== fifth — [^\n]*\nandroid {2}serial=[^\n]*\nandroid {2}MATCH\n[^]*\nasset {4}[^\n]*\n\n$/);
});

test('MISMATCH and MISSING exit 1: wrong installed apk, a different installed .app, no built apk, no .app at all', () => {
  let s = scratch('mis-apk', { installedApkSha: 'f'.repeat(40) });
  let r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(r.code, 1); assert.match(r.out, /\nandroid {2}MISMATCH\nios {6}udid=.*\nios {6}MATCH\n/);
  assert.match(r.out, new RegExp(`installed base\\.apk sha1=${'f'.repeat(40)}\\n`));

  s = scratch('mis-app', { containerDiff: true });
  r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(r.code, 1); assert.match(r.out, /\nandroid {2}MATCH\n/); assert.match(r.out, /\nios {6}MISMATCH\n/);

  s = scratch('no-apk', { apk: false, installedApkSha: '' });
  r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(r.code, 1);
  assert.match(r.out, /built app-debug\.apk sha1=MISSING {2}installed base\.apk sha1=MISSING\nandroid {2}MISMATCH\n/);
  assert.match(r.out, / android=MISSING {2}\(/);

  s = scratch('no-app', { app: false });
  r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(r.code, 1);
  assert.match(r.out, /built \.app digest=MISSING {2}installed \.app digest=MISSING\nios {6}MISMATCH\n/);
  assert.match(r.out, /asset {4}sha1 ios=MISSING /);
});

test('device inputs: ANDROID_SERIAL beats the pool; line 1 of each pool marker; $ADB / $XCRUN beat PATH and ANDROID_HOME; CR stripped; empty pool', () => {
  let s = scratch('serial');
  let r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], { ...s.env, ANDROID_SERIAL: 'emulator-7777' });
  assert.match(r.out, /\nandroid {2}serial=emulator-7777 /);
  assert.match(fs.readFileSync(path.join(s.base, 'adb.argv'), 'utf8'), /^-s emulator-7777 /);
  // $ADB / $XCRUN are the only binaries reached (S4): the PATH and
  // ANDROID_HOME copies become decoys that would print a wrong answer. The
  // chosen adb prints a bare "<sha>\r" (no path for `cut` to drop the CR
  // with), so only the CR strip makes it MATCH. The iOS marker has two lines.
  s = scratch('override');
  const decoy = `#!/bin/sh\necho "$0 $*" >> '${s.base}/decoy.argv'\nprintf '%s  /x\\n' '${'d'.repeat(40)}'\n`;
  for (const f of ['adb', 'xcrun', path.join('platform-tools', 'adb')]) fs.writeFileSync(path.join(s.base, 'stubs', f), decoy, { mode: 0o755 });
  const chosen = path.join(s.base, 'chosen');
  fs.mkdirSync(chosen);
  fs.writeFileSync(path.join(chosen, 'adb'), `#!/bin/sh\nprintf '%s\\r\\n' '${s.builtApk}'\n`, { mode: 0o755 });
  fs.writeFileSync(path.join(chosen, 'xcrun'), `#!/bin/sh\nprintf '%s\\n' "$*" >> '${s.base}/xcrun.argv'\nprintf '%s\\n' '${s.container}'\n`, { mode: 0o755 });
  fs.writeFileSync(path.join(s.pool, 'provisioned-ios'), `${UDID}\nSYNTH-UDID-OTHER\n`);
  r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], { ...s.env, ADB: path.join(chosen, 'adb'), XCRUN: path.join(chosen, 'xcrun') });
  assert.equal(r.code, 0, r.out + r.err);
  assert.match(r.out, new RegExp(`\\nandroid {2}serial=${SERIAL} {2}built app-debug\\.apk sha1=${s.builtApk} {2}installed base\\.apk sha1=${s.builtApk}\\nandroid {2}MATCH\\nios {6}udid=${UDID} `));
  assert.match(r.out, /\nios {6}MATCH\n/);
  assert.equal(fs.readFileSync(path.join(s.base, 'xcrun.argv'), 'utf8'), `simctl get_app_container ${UDID} com.styleconverter.test app\n`);
  assert.equal(fs.existsSync(path.join(s.base, 'decoy.argv')), false, 'a PATH / ANDROID_HOME binary was reached instead of $ADB / $XCRUN');
  s = scratch('nopool');
  fs.rmSync(path.join(s.pool, 'provisioned-android')); fs.rmSync(path.join(s.pool, 'provisioned-ios'));
  r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.match(r.out, /\nandroid {2}serial=none /); assert.match(r.out, /\nios {6}udid=none /);
});

test('dirty check: tracked and untracked code files are listed; *.md and tools/titan/results are not; the list comes from --code-paths', () => {
  const s = scratch('dirty');
  fs.writeFileSync(path.join(s.R, 'runtimes', 'a.kt'), 'edited\n');                 // tracked, modified
  fs.writeFileSync(path.join(s.R, 'runtimes', 'new.kt'), 'new\n');                  // untracked source
  fs.writeFileSync(path.join(s.R, 'runtimes', 'notes.md'), 'doc\n');                // *.md: excluded
  fs.mkdirSync(path.join(s.R, 'tools', 'titan', 'results'), { recursive: true });
  fs.writeFileSync(path.join(s.R, 'tools', 'titan', 'results', 'r.txt'), 'rec\n');  // results/: excluded
  fs.writeFileSync(path.join(s.R, 'docs', 'n.txt'), 'not code\n');                 // outside the code paths
  const r = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  const lines = r.out.split('\n');
  assert.equal(lines[0], `== L — ${STAMP} — HEAD ${head(s)} + uncommitted code changes (tracked or untracked)`);
  assert.deepEqual(lines.slice(1, 3), ['    M runtimes/a.kt', '   ?? runtimes/new.kt']);
  assert.match(lines[3], /^android {2}serial=/);
  // A code-paths file that names only converter/ sees a clean tree.
  const narrow = path.join(s.base, 'narrow.txt');
  fs.writeFileSync(narrow, '# only the converter\nconverter\n');
  const n = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', narrow], s.env);
  assert.equal(n.out.split('\n')[0], `== L — ${STAMP} — HEAD ${head(s)}`);
  // The same list spelled with CRLF ends, padding, or no final newline reads
  // the same as readCodePaths() reads it (N3): a dropped last line or a
  // pathspec carrying '\r' would match nothing and print a clean header.
  const spell = (name, text) => { const f = path.join(s.base, name); fs.writeFileSync(f, text); return runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', f], s.env); };
  const ref = spell('ref.txt', 'converter\nruntimes\n');
  assert.match(ref.out, /^== L — [^\n]* \+ uncommitted code changes \(tracked or untracked\)\n {4}M runtimes\/a\.kt\n/);
  for (const [name, text] of [['crlf.txt', 'converter\r\nruntimes\r\n'], ['pad.txt', '  converter\t\n\truntimes  \n'], ['nonl.txt', 'converter\nruntimes']]) {
    assert.equal(spell(name, text).out, ref.out, name);
  }
  // The same list through a process substitution (a pipe, /dev/fd/<n>) is
  // read like the file (verify2 M2: it was refused as "not found").
  const piped = spawnSync('bash', ['-c', 'exec bash "$0" L --root "$1" --code-paths <(printf "converter\\nruntimes\\n")', SCRIPT, s.R],
    { cwd: tmp, encoding: 'utf8', env: s.env });
  assert.equal(piped.status, ref.code, piped.stderr);
  assert.equal(piped.stdout, ref.out, 'process substitution');
});

test('default --code-paths is the code-paths.txt beside the (symlink-resolved) script, not the wave-55 list', () => {
  const s = scratch('default-paths');
  fs.mkdirSync(path.join(s.R, 'tools', 'titan', 'fixtures'), { recursive: true });
  fs.writeFileSync(path.join(s.R, 'tools', 'titan', 'fixtures', 'f.json'), '{}\n');
  const dflt = runScript(SCRIPT, ['L', '--root', s.R], s.env);
  assert.equal(dflt.out.split('\n')[0], `== L — ${STAMP} — HEAD ${head(s)}`, 'tools/titan/fixtures is excluded by tools/titan/code-paths.txt');
  // Through a symlink in os.tmpdir() the default is still found beside the
  // REAL script (bash 3.2 has no readlink -f; the script resolves the link).
  const link = path.join(s.base, 'linked-build-hash.sh');
  fs.symlinkSync(SCRIPT, link);
  const viaLink = runScript(link, ['L', '--root', s.R], s.env);
  assert.equal(viaLink.code, 0, viaLink.err);
  assert.equal(viaLink.out, dflt.out);
  const w55 = runScript(SCRIPT, ['L', '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.deepEqual(w55.out.split('\n').slice(0, 2), [`== L — ${STAMP} — HEAD ${head(s)} + uncommitted code changes (tracked or untracked)`, '   ?? tools/titan/fixtures/f.json']);
});

// DIFFERENTIAL: the frozen copy is the oracle. It finds its tree four levels
// up and writes build-hashes.txt beside itself, so it is COPIED into the
// scratch repo at its own relative path (under tools/titan/results, which
// the code paths exclude). Its one hard-coded host path, the device pool, is
// rewritten to the scratch pool so nothing reads /tmp/titan-device-pool
// (CONTRACT §1); that is the only edit, and the count is asserted.
function frozenCopy(s) {
  const src = fs.readFileSync(FROZEN, 'utf8');
  const hits = src.split('/tmp/titan-device-pool').length - 1;
  assert.equal(hits, 2, 'the frozen copy names the pool twice (serial, UDID)');
  const dir = path.join(s.R, 'tools', 'titan', 'results', 'wave55-gate');
  fs.mkdirSync(dir, { recursive: true });
  const dst = path.join(dir, 'installed-build-hash.sh');
  fs.writeFileSync(dst, src.split('/tmp/titan-device-pool').join(s.pool));
  return { script: dst, record: path.join(dir, 'build-hashes.txt') };
}

test('DIFFERENTIAL (CI): the frozen wave-55 copy and this script print and append the same bytes (match, dirty + mismatch, missing apk)', () => {
  const scenarios = [
    ['match', {}, () => {}],
    ['dirty-mismatch', { installedApkSha: 'a'.repeat(40), containerDiff: true }, s => {
      fs.writeFileSync(path.join(s.R, 'runtimes', 'a.kt'), 'edited\n');
      fs.writeFileSync(path.join(s.R, 'tools', 'titan', 'new.mjs'), 'x\n');
      fs.writeFileSync(path.join(s.R, 'apps', 'README.md'), 'doc\n');
    }],
    ['missing', { apk: false, installedApkSha: '' }, () => {}],
  ];
  for (const [name, opts, mutate] of scenarios) {
    const s = scratch(`diff-${name}`, opts);
    mutate(s);
    const f = frozenCopy(s);
    const label = `${name} corpus launch (differential)`;
    const frozen = runScript(f.script, [label], s.env);
    const out = path.join(s.base, 'shared-hashes.txt');
    const shared = runScript(SCRIPT, [label, '--root', s.R, '--code-paths', WAVE55_PATHS, '--out', out], s.env);
    assert.ok(frozen.out.startsWith(`== ${label} — ${STAMP} — HEAD `), `${name}: oracle output ${frozen.out}`);
    assert.equal(shared.out, frozen.out, `${name}: stdout differs`);
    assert.equal(fs.readFileSync(out, 'utf8'), fs.readFileSync(f.record, 'utf8'), `${name}: appended record differs`);
    assert.equal(shared.err, frozen.err, `${name}: stderr differs`);
    // The one intended difference: the frozen copy's rc is lost in its
    // `{ …; } | tee` subshell (always 0); this script exits 1 on a mismatch.
    assert.equal(frozen.code, 0, `${name}: the oracle's exit code`);
    assert.equal(shared.code, name === 'match' ? 0 : 1, `${name}: exit code`);
  }
});

test('forward use: a made-up wave\'s label and record path end to end; no wave literal in the script\'s code', () => {
  const s = scratch('forward');
  const gate = path.join(s.base, 'tools', 'titan', 'results', 'wave97-gate');
  fs.mkdirSync(gate, { recursive: true });
  const out = path.join(gate, 'build-hashes.txt');
  const r = runScript(SCRIPT, ['wave97-open corpus launch (attempt 1)', '--out', out, '--root', s.R, '--code-paths', WAVE55_PATHS], s.env);
  assert.equal(r.code, 0, r.err);
  assert.match(r.out, new RegExp(`^== wave97-open corpus launch \\(attempt 1\\) — ${STAMP} — HEAD [0-9a-f]+\\nandroid {2}serial=${SERIAL} `));
  assert.equal(fs.readFileSync(out, 'utf8'), r.out);
  // CONTRACT §0 item 5: a wave literal may appear on comment lines only.
  const code = fs.readFileSync(SCRIPT, 'utf8').split('\n').filter(l => !l.trim().startsWith('#'));
  assert.deepEqual(code.filter(l => /wave[0-9]{2}/.test(l)), []);
  assert.ok(!fs.existsSync(path.join(REPO_ROOT, 'tools', 'titan', 'build-hashes.txt')));
});
