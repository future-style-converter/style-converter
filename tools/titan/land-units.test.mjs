// tools/titan/land-units.test.mjs — tests of the shared landing engine tools/titan/land-units.sh.
//
// Why: the engine does git work by nature, so every test acts on a throwaway repository under os.tmpdir() (git init, or
// a `git clone --shared --no-checkout` of this repo's object store) — never on this tree. Kinds:
//   unit       the CLI's usage refusal; the ported self-test (land-units.selftest.sh), one test per section, on
//              synthetic repos driven by the tables of a wave that does not exist (wave 97) — the forward-use proof
//   golden     committed record: --emit-manifest regenerates wave55-plan/landing-manifest.json byte for byte, and the
//              wave-55 tables fixture is verbatim from the frozen script (CI)
//   differential  the frozen wave-55 land-units.sh (run from a scratch mirror) and the shared engine on one synthetic
//              repo: --check output and a landing (output + commit ids) byte-equal (CI)
//   local-history the wave-55 --check and landing replayed at b4f64963 (commits only a PR ref reaches; CI skips)
// Mutation runs point the tests at a copy: LAND_UNITS_ENGINE=<engine copy>, LAND_UNITS_TABLES=<tables copy>.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';
import { gitCommitOrSkip } from './gate-testkit.mjs';

const ENGINE = process.env.LAND_UNITS_ENGINE || path.join(TITAN_DIR, 'land-units.sh');
const SELFTEST = path.join(TITAN_DIR, 'land-units.selftest.sh');
const FIX = path.join(TITAN_DIR, 'fixtures', 'land-units');
const TABLES = process.env.LAND_UNITS_TABLES || path.join(FIX, 'wave55.landing.tables');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const W55PLAN = path.join(TITAN_DIR, 'results', 'wave55-plan');
const FROZEN = path.join(REPO_ROOT, GOLDENS.frozenEngine.path);
// core.abbrev: the goldens hold 8-digit commit ids, and git prints 9 once the store is big enough (wave 58).
const GIT_ENV = { ...process.env, GIT_OPTIONAL_LOCKS: '0', LC_ALL: 'C',
  GIT_CONFIG_COUNT: '1', GIT_CONFIG_KEY_0: 'core.abbrev', GIT_CONFIG_VALUE_0: '8' };

// A scratch dir outside this repo (asserted: the git tools must never act inside it). Every one is removed when the file's
// tests end (the two local-history replays alone hold ~300 MB of checkout); LAND_UNITS_KEEP=1 keeps them for debugging.
const SCRATCH = [];
function scratch(tag) {
  const d = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), `lu-${tag}-`)));
  assert.ok(!(d + '/').startsWith(fs.realpathSync(REPO_ROOT) + '/'), `scratch ${d} lies inside ${REPO_ROOT}`);
  SCRATCH.push(d);
  return d;
}
after(() => { if (process.env.LAND_UNITS_KEEP !== '1') for (const d of SCRATCH) fs.rmSync(d, { recursive: true, force: true }); });
const run = (cmd, args, opts = {}) => spawnSync(cmd, args, { encoding: 'utf8', maxBuffer: 1 << 28, env: GIT_ENV, ...opts });
function git(args, opts = {}) {
  const r = run('git', args, opts);
  assert.equal(r.status, 0, `git ${args.join(' ')}: ${r.stderr}`);
  return r.stdout;
}
// git's own blob id of a byte string (pins the frozen oracle without running git on this tree)
const blobSha = buf => crypto.createHash('sha1').update(Buffer.concat([Buffer.from(`blob ${buf.length}\0`), buf])).digest('hex');

// ── unit: the CLI ───────────────────────────────────────────────────────────────────────────────────────────────────
test('cli: run through a symlink in os.tmpdir() with no arguments, it exits 2 with the usage line', () => {
  const d = scratch('cli');
  const link = path.join(d, 'land-units.sh');
  fs.symlinkSync(ENGINE, link);
  const r = run('bash', [link]);
  assert.equal(r.status, 2, r.stdout + r.stderr);
  assert.match(r.stderr, /^usage: land-units\.sh --tables <file>/);
  assert.match(r.stderr, /REFUSED — no arguments: --tables is required/);
});

// ── unit: the ported self-test, one section per test (pinned PASS counts: a section that silently runs fewer checks fails)
function selftestSection(letter, wantPass) {
  const d = scratch(`st-${letter}`);
  const r = run('nice', ['-n', '19', 'bash', SELFTEST, d, ENGINE], { env: { ...GIT_ENV, LU_SELFTEST_ONLY: letter } });
  const out = r.stdout + r.stderr;
  const fails = out.split('\n').filter(l => l.startsWith('FAIL  '));
  assert.deepEqual(fails, [], `self-test ${letter} failed:\n${out}`);
  assert.equal(r.status, 0, out);
  const passes = out.split('\n').filter(l => l.startsWith(`PASS  ${letter}`)).length;
  assert.equal(passes, wantPass, `section ${letter}: ${passes} checks passed, the pin says ${wantPass}\n${out}`);
  assert.ok(out.split('\n').includes(`SUMMARY  ${wantPass} passed / 0 failed`), `no SUMMARY line for ${wantPass} checks`);
}
test('selftest A: the real path on wave 97 (a wave that does not exist, plan by --exp) — check read-only, freshness, landing, contingency', () => selftestSection('A', 27));
test('selftest B: failure paths — fault knob + restore, --from, dirty path, bad seams, drift, order, exit-70 guard, busy tree, plan, selection, delivery rules', () => selftestSection('B', 59));
test('selftest C: a stacked two-lane series and the revert dry-runs, which go red for a hunk inside another unit\'s context', () => selftestSection('C', 19));
test('selftest D: optional units with no patch (tracked / untracked / differing) and the force-added records file', () => selftestSection('D', 15));
test('selftest E: lane-note guards (STATUS, TREES, patch sha256 lines, stale patches, S1 fix patches) and names unlike wave 55\'s', () => selftestSection('E', 24));
test('selftest G: contingency arguments and --print-order', () => selftestSection('G', 10));
test('selftest R: refusals — explicit inputs, no default tree, the holder\'s own git store, the tables header, the exit-code rule, the busy pattern, a report lost after the banner, the cwd source', () => selftestSection('R', 107));

// ── forward use: no wave literal in the engine's code ───────────────────────────────────────────────────────────────
test('forward use: no code line of land-units.sh holds a wave literal (comment lines only)', () => {
  const hits = fs.readFileSync(ENGINE, 'utf8').split('\n')
    .map((l, i) => [i + 1, l]).filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trimStart().startsWith('#'));
  assert.deepEqual(hits, []);
});

// ── committed-record goldens (CI) ───────────────────────────────────────────────────────────────────────────────────
test('golden: --emit-manifest from the wave-55 tables is byte-identical to wave55-plan/landing-manifest.json', () => {
  const d = scratch('man');
  const out = path.join(d, 'landing-manifest.json');
  const r = run('bash', [ENGINE, '--tables', TABLES, '--manifest', out, '--emit-manifest']);
  assert.equal(r.status, 0, r.stdout + r.stderr);
  assert.equal(r.stdout, `land-units.sh — wave 55 (emit-manifest)\nwrote ${out}\n`);
  assert.ok(fs.readFileSync(out).equals(fs.readFileSync(path.join(W55PLAN, 'landing-manifest.json'))), 'manifest bytes differ');
});

test('golden: the wave-55 tables fixture is verbatim from the frozen script (ORDER, OPTIONAL, CONSTRAINTS, FORCE_ADD, constants)', () => {
  const src = fs.readFileSync(FROZEN);
  assert.equal(blobSha(src), GOLDENS.frozenEngine.blob, 'the frozen wave-55 land-units.sh changed');
  const lines = src.toString('utf8').split('\n');
  const block = name => { const t = fs.readFileSync(TABLES, 'utf8').split('\n'); const a = t.indexOf(`[${name}]`); let b = a + 1; while (b < t.length && !t[b].startsWith('[')) b++; return t.slice(a + 1, b).filter(l => l.trim()); };
  assert.deepEqual(block('ORDER'), lines.slice(105, 135));
  assert.deepEqual(block('OPTIONAL'), lines.slice(142, 144));
  assert.deepEqual(block('CONSTRAINTS'), lines.slice(151, 178));
  assert.deepEqual(block('FORCE_ADD'), lines.slice(92, 98).map(l => l.replace(/^FORCE_ADD="/, '').replace(/"$/, '')));
  const header = Object.fromEntries(fs.readFileSync(TABLES, 'utf8').split('\n[')[0].split('\n').filter(l => l && !l.startsWith('#')).map(l => [l.slice(0, l.indexOf(':')), l.slice(l.indexOf(':') + 1).trim()]));
  assert.equal(`CO="${header.commitTrailer}"`, lines[81]);
  assert.equal(`FRESH_SECS=${header.freshSecs}`, lines[82]);
  assert.equal(`RECORDS_SUBJECT="${header.recordsSubject}"`, lines[98]);
  for (const tok of ['kt', 'swift', 'tsx', 'xf']) assert.ok(lines.includes(`SEAM_${tok}=${header[`seam.${tok}`]}`), tok);
  for (const k of ['subjectPrefix', 'laneIds', 'landedBy', 'planRef', 'commitTrailer', 'freshSecs']) assert.ok(header[k], `header key ${k}`);
  // the header values the frozen script spelled inside its code, each against the frozen line that held it
  const c12 = header.c12.split(' ').map(t => (t.includes(':') ? `"$(key_of $i)" == ${t}` : `"\${LANE[i]}" == ${t}`)).join(' || ');
  assert.equal(lines[588], `      c12=""; [[ ${c12} ]] && c12="  (C12)"`, 'c12');
  assert.ok(lines[432].endsWith(`[[ "\${LANE[i]}" == ${header.forceAddLane} ]] && WITH_${header.forceAddLane}=1; done`), 'forceAddLane');
  assert.ok(lines[635].includes(`-m "${header.recordsBody} Lane dirs: \${RECDIRS[*]}$( ((WITH_${header.forceAddLane} && ! CONT)) && echo "${header.forceAddNote}")." -m "$CO"`), 'recordsBody / forceAddNote');
  assert.ok(lines[663].includes(`/_note.md; ${header.planRef}). revertOrder:`), 'planRef');
  assert.ok(lines[664].includes(`-m "Landed by ${header.landedBy} (seq`), 'landedBy');
  assert.equal(lines[195], `  SUBJ[N]="${header.subjectPrefix} \${LANE[N]} \${UNIT[N]}: $(trim "$f11")"; NOTE[N]=$(trim "\${f12:-}")`, 'subjectPrefix');
  // laneIds: the frozen copy accepted exactly the lanes ^L[1-7]$ (its --only check, line 348) — verify N4
  const ids = header.laneIds.split(' ');
  assert.deepEqual(ids, ids.map((_, k) => `L${k + 1}`), 'laneIds is L1..Ln');
  assert.ok(lines[347].includes(`[[ "$l" =~ ^L[1-${ids.length}]$ ]]`), 'laneIds vs the frozen lane regex');
  assert.equal(lines[199], `dir_of() { echo "$R/${header.laneDirPrefix.replace(/^tools\/titan\/results\//, '')}\${SLUG[$1]}"; }`, 'laneDirPrefix');
});

// ── differential (CI): the frozen wave-55 engine, run from a scratch mirror, vs the shared one on one synthetic repo ─
const L6 = 'tools/titan/results/wave55-android-paint-order';
const PATCHES = {
  'unit-U1.patch': 'diff --git a/src/po1.txt b/src/po1.txt\nnew file mode 100644\n--- /dev/null\n+++ b/src/po1.txt\n@@ -0,0 +1 @@\n+paint order one\n',
  'unit-U2.patch': 'diff --git a/src/po1.txt b/src/po1.txt\n--- a/src/po1.txt\n+++ b/src/po1.txt\n@@ -1 +1,2 @@\n paint order one\n+paint order two\n',
  'unit-U3.patch': 'diff --git a/src/po3.txt b/src/po3.txt\nnew file mode 100644\n--- /dev/null\n+++ b/src/po3.txt\n@@ -0,0 +1 @@\n+filter then clip\n',
};
const FIXED = { GIT_AUTHOR_NAME: 'Diff', GIT_AUTHOR_EMAIL: 'diff@example.invalid', GIT_COMMITTER_NAME: 'Diff', GIT_COMMITTER_EMAIL: 'diff@example.invalid', GIT_AUTHOR_DATE: '2026-10-12T10:00:00Z', GIT_COMMITTER_DATE: '2026-10-12T10:00:00Z' };
// The mirror: the frozen script and its beside-itself inputs (the tracked manifest, a synthetic L6-only plan), copied.
function mirror(d) {
  const m = path.join(d, 'mirror', 'tools', 'titan', 'results', 'wave55-plan');
  fs.mkdirSync(m, { recursive: true });
  const src = fs.readFileSync(FROZEN);
  assert.equal(blobSha(src), GOLDENS.frozenEngine.blob);
  fs.writeFileSync(path.join(m, 'land-units.sh'), src);
  fs.copyFileSync(path.join(W55PLAN, 'landing-manifest.json'), path.join(m, 'landing-manifest.json'));
  fs.writeFileSync(path.join(m, 'expectations.json'), JSON.stringify({ lanes: { 'L6-android-paint-order': { dir: L6, revertUnits: { U1: { revertOrder: ['U2', 'U1'] }, U2: { revertOrder: ['U2'] }, U3: { revertOrder: ['U3'] } } } } }, null, 1));
  // shims: no host process is ever "busy"; a fixed export-dir name (so both outputs can be byte-equal); BSD `stat -f %m`
  // answered from node, so the frozen copy reads mtimes the same way on a GNU runner
  const sh = path.join(d, 'shim'); fs.mkdirSync(sh);
  fs.writeFileSync(path.join(sh, 'pgrep'), '#!/bin/sh\nexit 1\n', { mode: 0o755 });
  fs.writeFileSync(path.join(sh, 'mktemp'), '#!/bin/sh\nif [ "$1" = "-d" ]; then case "$2" in */land-units.XXXXXX) t="${2%XXXXXX}FIXED0"; mkdir "$t" && echo "$t" && exit 0;; esac; fi\nexec /usr/bin/mktemp "$@"\n', { mode: 0o755 });
  fs.writeFileSync(path.join(sh, 'stat'), '#!/bin/sh\nif [ "$1" = "-f" ] && [ "$2" = "%m" ]; then exec node -e \'console.log(Math.floor(require("fs").statSync(process.argv[1]).mtimeMs/1000))\' "$3"; fi\nexec /usr/bin/stat "$@"\n', { mode: 0o755 });
  return { m, sh };
}
// A synthetic repo with L6's three deliveries; rebuilt at the same path, it has the same commit ids (fixed dates).
function synthRepo(r) {
  fs.rmSync(r, { recursive: true, force: true });
  git(['init', '-q', '-b', 'main', r]);
  for (const [k, v] of [['user.name', 'Diff'], ['user.email', 'diff@example.invalid'], ['commit.gpgsign', 'false']]) git(['-C', r, 'config', k, v]);
  fs.mkdirSync(path.join(r, 'src')); fs.writeFileSync(path.join(r, 'src', 'base.txt'), 'base\n');
  git(['-C', r, 'add', '-A']); git(['-C', r, 'commit', '-q', '-m', 'synthetic base'], { env: { ...GIT_ENV, ...FIXED } });
  const lane = path.join(r, L6); fs.mkdirSync(lane, { recursive: true });
  let note = `# synthetic\n\nTREES: ${lane}\n\n`;
  for (const [n, body] of Object.entries(PATCHES)) { fs.writeFileSync(path.join(lane, n), body); note += `patch: ${n} sha256 ${crypto.createHash('sha256').update(body).digest('hex')}\n`; }
  fs.writeFileSync(path.join(lane, '_note.md'), note + '\nSTATUS: COMPLETE\n');
  const old = new Date('2026-10-11T00:00:00Z');
  for (const f of fs.readdirSync(lane)) fs.utimesSync(path.join(lane, f), old, old);
}
function bothEngines(mode) {
  const d = scratch(`diff-${mode}`);
  const { m, sh } = mirror(d);
  const tmp = path.join(d, 'tmp'); fs.mkdirSync(tmp);
  const r = path.join(d, 'repo');
  const env = { ...GIT_ENV, ...FIXED, PATH: `${sh}:${process.env.PATH}`, TMPDIR: tmp };
  const flags = [...(mode === 'check' ? ['--check'] : []), '--only', 'L6', '--root', r];
  const res = {};
  for (const [who, cmd] of [['frozen', [path.join(m, 'land-units.sh'), ...flags]],
                            ['shared', [ENGINE, '--tables', TABLES, '--manifest', path.join(m, 'landing-manifest.json'), '--exp', path.join(m, 'expectations.json'), ...flags]]]) {
    synthRepo(r);
    const p = run('bash', cmd, { env });
    res[who] = { status: p.status, stdout: p.stdout, stderr: p.stderr, log: git(['-C', r, 'log', '--format=%H%n%T%n%B']) };
  }
  return res;
}
// A DOCUMENTED difference, pinned so that no differential silently rests on the old exit codes (verify2 X1): with node
// failing, the frozen copy's --emit-manifest leaves with node's own status (127) and node's line; the shared engine gives
// exit 2 and ONE line that carries node's message. The banner on stdout is the same.
// (Called from the --check differential below, so the static test count stays 15.)
function emitDifference() {
  const d = scratch('diff-emit');
  const { m, sh } = mirror(d);
  fs.writeFileSync(path.join(sh, 'node'), '#!/bin/sh\necho "node: command not found" >&2\nexit 127\n', { mode: 0o755 });
  const env = { ...GIT_ENV, PATH: `${sh}:${process.env.PATH}`, TMPDIR: d };
  const frozen = run('bash', [path.join(m, 'land-units.sh'), '--emit-manifest'], { env });
  const out = path.join(d, 'shared-manifest.json');
  const shared = run('bash', [ENGINE, '--tables', TABLES, '--manifest', out, '--emit-manifest'], { env });
  assert.equal(frozen.status, 127, frozen.stdout + frozen.stderr);
  assert.equal(frozen.stderr, 'node: command not found\n');
  assert.equal(shared.status, 2, shared.stdout + shared.stderr);
  assert.equal(shared.stderr, `land-units: --emit-manifest failed: ${out} was not written (node: command not found)\n`);
  assert.equal(shared.stdout, frozen.stdout);
  assert.ok(!fs.existsSync(out) && fs.readdirSync(d).every(f => !f.startsWith('shared-manifest.json')), 'the shared engine left a file');
}
test('differential: the frozen wave-55 engine and the shared one print byte-equal --check output on a synthetic L6 repo (+ the pinned --emit-manifest exit-code difference)', () => {
  const { frozen, shared } = bothEngines('check');
  assert.equal(frozen.status, 0, frozen.stdout + frozen.stderr);
  assert.match(frozen.stdout, /SUMMARY  0 error\(s\), 0 warning\(s\) — landable/);
  assert.equal(shared.stdout, frozen.stdout);
  assert.equal(shared.stderr, frozen.stderr);
  assert.equal(shared.status, frozen.status);
  emitDifference();
});
test('differential: the frozen wave-55 engine and the shared one land the same commits (ids, trees, messages) with byte-equal output', () => {
  const { frozen, shared } = bothEngines('land');
  assert.equal(frozen.status, 0, frozen.stdout + frozen.stderr);
  assert.equal(frozen.log.split('\n').filter(l => /^wave55 /.test(l)).length, 4, frozen.log);   // records + U1 U2 U3
  assert.equal(shared.log, frozen.log);
  assert.equal(shared.stdout, frozen.stdout);
  assert.equal(shared.stderr, frozen.stderr);
  assert.equal(shared.status, frozen.status);
});

// ── local-history goldens: the wave-55 replay in a `git clone --shared --no-checkout` throwaway ─────────────────────
function replayClone(t, tag) {
  for (const sha of GOLDENS.commits) if (!gitCommitOrSkip(t, sha)) return null;
  const rp = GOLDENS.replay, d = scratch(tag), c = path.join(d, 'lu');
  git(['clone', '-q', '--shared', '--no-checkout', REPO_ROOT, c]);
  assert.equal(fs.realpathSync(git(['-C', c, 'rev-parse', '--show-toplevel']).trim()), c);
  for (const [k, v] of [['user.name', 'Replay'], ['user.email', 'replay@example.invalid'], ['commit.gpgsign', 'false']]) git(['-C', c, 'config', k, v]);
  // -B, not -b: cloned from a checkout that is itself on rp.branch (the campaign worktree), the clone already has a
  // branch of that name and -b refuses; -B creates it or moves it to rp.base, the same end state either way
  git(['-C', c, 'checkout', '-q', '-B', rp.branch, rp.base]);
  const tar = run('git', ['-C', REPO_ROOT, 'archive', rp.laneDirsFrom, ...rp.laneDirs, ...rp.forceAddDirs], { encoding: 'buffer' });
  assert.equal(tar.status, 0, String(tar.stderr));
  assert.equal(run('tar', ['-x', '-C', c], { input: tar.stdout }).status, 0);
  const old = new Date(rp.backdate);
  const walk = p => { for (const e of fs.readdirSync(p, { withFileTypes: true })) { const q = path.join(p, e.name); if (e.isDirectory()) walk(q); fs.utimesSync(q, old, old); } };
  for (const dir of rp.laneDirs) walk(path.join(c, dir));
  const tmp = path.join(d, 'tmp'); fs.mkdirSync(tmp);
  // an idle host, as the record's: other sessions' gate / A/B processes on this machine must not print `note` lines or
  // make the landing refuse (the busy guard itself is proven by selftest B)
  const sh = path.join(d, 'shim'); fs.mkdirSync(sh); fs.writeFileSync(path.join(sh, 'pgrep'), '#!/bin/sh\nexit 1\n', { mode: 0o755 });
  const plan = path.join(c, 'tools', 'titan', 'results', 'wave55-plan');
  const args = mode => [ENGINE, ...(mode === 'check' ? ['--check'] : []), '--tables', TABLES, '--manifest', path.join(plan, 'landing-manifest.json'), '--exp', path.join(plan, 'expectations.json'), '--root', c];
  const engine = mode => run('nice', ['-n', '19', 'bash', ...args(mode)], { env: { ...GIT_ENV, TMPDIR: tmp, PATH: `${sh}:${process.env.PATH}` } });
  return { c, engine };
}
// PROJECTION(root-and-export-dir): drop lines 2-3 (the root, and HEAD's line naming the mktemp export dir); for the
// landing also the root on the LANDING line and the 8-hex short ids of the new commits (dates and committer differ).
const dropRootLines = s => s.split('\n').filter((_, i) => i !== 1 && i !== 2).join('\n');
const projectLanding = s => dropRootLines(s).split('\n').map(l => l
  .replace(/^LANDING on .* \(/, 'LANDING on <ROOT> (')
  .replace(/^ok ([0-9]{2})  [0-9a-f]{8}  /, 'ok $1  <sha>  ')
  .replace(/\.\.[0-9a-f]{8}; working tree now:$/, '..<sha>; working tree now:')).join('\n');
test('local-history golden: the wave-55 --check replay equals check-shared.txt and check-throwaway.txt (PROJECTION root-and-export-dir)', t => {
  const rc = replayClone(t, 'h-check'); if (!rc) return;
  const r = rc.engine('check');
  assert.equal(r.status, 0, r.stdout + r.stderr);
  assert.equal(r.stderr, '');
  for (const rec of GOLDENS.replay.records.check) assert.equal(dropRootLines(r.stdout), dropRootLines(fs.readFileSync(path.join(REPO_ROOT, rec), 'utf8')), rec);
});
test('local-history golden: the wave-55 landing replay lands 28 commits whose trees and messages equal b4f64963..5bbc2a41; its output equals land-units.run.txt (PROJECTION)', t => {
  const rc = replayClone(t, 'h-land'); if (!rc) return;
  const r = rc.engine('land');
  assert.equal(r.status, 0, r.stdout + r.stderr);
  const rp = GOLDENS.replay;
  const mine = git(['-C', rc.c, 'log', '--format=%T%n%B', `${rp.base}..HEAD`]);
  const rec = git(['-C', REPO_ROOT, 'log', '--format=%T%n%B', `${rp.base}..${rp.lastLanded}`]);
  assert.equal(git(['-C', rc.c, 'rev-list', '--count', `${rp.base}..HEAD`]).trim(), String(rp.landedCommits));
  assert.equal(mine, rec);
  assert.equal(projectLanding(r.stdout), projectLanding(fs.readFileSync(path.join(REPO_ROOT, rp.records.landing), 'utf8')));
});
