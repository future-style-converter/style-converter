// tools/titan/ab-arms.test.mjs — drives ab-arms.selftest.sh, one section per test, plus the CLI and forward-use pins.
//
// Why a driver: ab-arms.sh is bash that switches branches and reverts commits, so its proof is a shell self-test run in
// throwaway `git init` repositories (never this repo; CONTRACT.md §1). The driver gives each section its own scratch dir
// under os.tmpdir(), asserts that dir is outside this repository, holds the transcript, and pins the number of checks each
// section must report "as required" — a section that silently stops checking turns red here, not green.
// The `diff` section is the DIFFERENTIAL proof: the frozen wave55-gate/ab-arms55.sh (copied to a temp dir, never run in
// place) and the shared runner on byte-identical repos must leave byte-identical records.
// Every section runs the shared runner with --wave 97, a wave that does not exist (forward use).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';

const RUNNER = path.join(TITAN_DIR, 'ab-arms.sh');
const SELFTEST = path.join(TITAN_DIR, 'ab-arms.selftest.sh');
const G = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'fixtures', 'ab', 'goldens.json'), 'utf8'));

// Section → the exact number of "as required" checks it reports (a literal list: the test set is static).
const SECTIONS = [
  ['run', 18, 'T1 --run with two arms: records once each, after the last verified restore'],
  ['mL18', 2, 'T2 mutant M-L18 (the wave-54 record order) is RED'],
  ['mperarm', 1, 'T3 mutant M-per-arm (records after each restore) is RED'],
  ['dry', 6, 'T4 the dry run writes nothing; mutant M-dry is RED'],
  ['refuse', 22, 'T5 every refusal exits 2 untouched; a failed git status is exit 2, never clean, in any locale; the cumulative revert check; mutant M-onebyone is RED'],
  ['fail', 11, 'T6 failing driver / never-started driver / failing read-out; mutant M-abdiff is RED; real read-out only off --root; 0 cells is not evidence; a git read failing mid-run is exit 2; no Broken pipe with SIGPIPE ignored'],
  ['revert', 11, 'R1-R6 revert_check on hand-written diffs; mutant M-onebyone is RED'],
  ['against', 14, 'P1-P6, AB2-AB5 the --against corpus-launch check (synthetic blocks); the check is load-bearing; an unreadable tree is exit 2 (proven unreadable first); a long block keeps its MISSING'],
  ['guard', 40, 'G1-G14 no default tree, whole-second waits, a run-id --against, the same-repository guard in every start mode and for a linked worktree (fails closed), explicit pool and pathspec (given to the hasher), readers beside the runner, custom records, interrupt'],
  ['diff', 9, 'DIFFERENTIAL vs the frozen ab-arms55.sh on byte-identical repos: the pathspec fixture, refusals and every record byte-identical'],
];

// A scratch dir under os.tmpdir() — real path, asserted outside this repository before the self-test may use it.
function scratch(tag) {
  const d = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), `ab-arms-${tag}-`)));
  const repo = fs.realpathSync(REPO_ROOT);
  assert.ok(!(d + path.sep).startsWith(repo + path.sep), `scratch ${d} is inside ${repo}`);
  return d;
}

for (const [section, checks, what] of SECTIONS) {
  test(`self-test ${section}: ${what}`, () => {
    const s = scratch(section);
    const env = { ...process.env };
    delete env.AB_ROOT; delete env.TITAN_DEVICE_POOL_DIR;           // the self-test names every root and pool itself
    delete env.TITAN_RUNS_ROOT;                                     // T6d/T6e set their own runs roots
    // The --code-paths file every section passes is the vendored fixture (goldens.json abArms.codePaths): a drift of it
    // turns the diff section red against the frozen runner's embedded list.
    env.AB_CODE_PATHS = path.join(REPO_ROOT, G.abArms.codePaths);
    if (section === 'diff') {
      // The frozen runner is the oracle: a COPY in the scratch dir (it reads nothing beside itself; AB_ROOT is set per run).
      const frozen = path.join(s, 'frozen-ab-arms55.sh');
      fs.copyFileSync(path.join(REPO_ROOT, G.frozen['ab-arms'].path), frozen);
      env.AB_FROZEN = frozen;
      env.AB_DIFF_WAVE = G.abArms.differentialWave;                // the frozen runner's layout (wave<NN>-gate)
    }
    const r = spawnSync('bash', [SELFTEST, path.join(s, 'work'), RUNNER, section], { encoding: 'utf8', env, timeout: 300000 });
    const out = r.stdout + r.stderr;
    assert.equal(r.status, 0, out);
    assert.doesNotMatch(out, /NOT as required/, out);
    assert.match(out, new RegExp(`ab-arms\\.selftest \\[${section}\\]: every check as required`));
    assert.equal(out.split('\n').filter(l => l.startsWith('  as required  ')).length, checks, out);
  });
}

test('CLI through a symlink with no arguments: exit 2 and the usage line', () => {
  const link = path.join(scratch('link'), 'ab-arms-link.sh');
  fs.symlinkSync(RUNNER, link);
  const r = spawnSync('bash', [link], { encoding: 'utf8', env: { ...process.env, AB_ROOT: '' } });
  assert.equal(r.status, 2);
  assert.ok(r.stderr.startsWith('usage: ab-arms.sh <arms-file> --root <dir> --wave <NN>'), r.stderr);
  assert.equal(r.stdout, '');
});

test('forward use: no wave literal in the runner\'s code; the readers it calls are the shared copies beside it', () => {
  const lines = fs.readFileSync(RUNNER, 'utf8').split('\n');
  const code = lines.filter(l => !l.trim().startsWith('#'));
  assert.deepEqual(code.filter(l => /wave[0-9]{2}/.test(l)), [], 'wave literal outside comments');
  // The fixed interfaces with the build-hash and ab lanes (CONTRACT.md §3): the defaults sit beside the runner, the hasher
  // gets --out/--root, the read-out gets --root's runs dir.
  assert.ok(code.some(l => l.includes('HASHER="$HERE/build-hash.sh"') && l.includes('ABDIFF="$HERE/ab-diff.mjs"')));
  // ... and the hasher gets the runner's own --code-paths file (orchestrator decision on m8): one list for both tools.
  assert.ok(code.some(l => l.includes('bash "$HASHER" "${LABEL[i]}" --out "$HASHES" --root "$ROOT" --code-paths "$CODE_PATHS_FILE"')));
  assert.ok(code.some(l => l.includes('node "$ABDIFF" "$run" "$AGAINST" --threshold 0.002 --platforms "${PLATS[i]}" --runs-root "$ROOT/tools/titan/runs"')));
});
