#!/usr/bin/env node
//
// Pins for tools/titan/corpus-run.mjs and the two guards that keep the
// local-only corpus tests from going quiet (wave 56; the 2026-11-17 prune —
// see corpus-run.mjs and tools/titan/results/wave56-gate/_note.md).
//
//   1. the pointer parses, and a malformed one THROWS (never "skip");
//   2. the verdict has three states and only "no-runs" may skip;
//   3. THE SCAN: no test file in any of the four codebases names a gate run
//      under runs/ in code — every corpus read goes through the pointer;
//   4. THE PRESENCE GUARD: on a machine that carries gate runs, the run the
//      pointer names is one of them. This is the test that fails after a
//      prune; on CI and on a fresh clone (no runs at all) it skips, visibly.
//
// Each rule is exercised on synthetic input first, so the guard is proven
// able to fail inside this file — not only by a hand mutation.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, mkdirSync, readdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { dirname, join, relative, resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import {
  CORPUS_RUN_POINTER, RUN_ID_PATTERN, corpusRunId, corpusRunPresent, corpusRunSections,
  corpusRunVerdict, literalRunReferences, localGateRuns, parseCorpusRunPointer,
} from './corpus-run.mjs';

// tools/titan/ → the repo root is two levels up.
const HERE = dirname(fileURLToPath(import.meta.url));
const REPO = resolve(HERE, '..', '..');

// ── 1. the pointer ──────────────────────────────────────────────────────────

test('pointer: the first non-blank, non-comment line is the run id', () => {
  // Comments and blank lines before the id, a trailing comment after it.
  assert.equal(parseCorpusRunPointer('# why\n\n  wave55-final  \n# later\n'), 'wave55-final');
  // Only the FIRST such line counts; a second one is ignored, not concatenated.
  assert.equal(parseCorpusRunPointer('wave57-open\nwave55-final\n'), 'wave57-open');
});

test('pointer: a file that names nothing, or names a non-run, throws', () => {
  // An empty or comment-only pointer must not read as "no corpus, skip".
  assert.throws(() => parseCorpusRunPointer('# only a comment\n\n'), /names no run id/);
  // A path, a typo or a stray word is refused by shape.
  assert.throws(() => parseCorpusRunPointer('tools/titan/runs/wave55-final\n'), /is not a run id/);
  assert.throws(() => parseCorpusRunPointer('wave55\n'), /is not a run id/);
  assert.throws(() => parseCorpusRunPointer('latest\n'), /is not a run id/);
});

test('pointer: the tracked file parses to a run id', () => {
  // The real file, read through the real reader.
  assert.match(corpusRunId(), RUN_ID_PATTERN);
  // And the sections path is built from it, under tools/titan/runs/.
  assert.equal(relative(REPO, corpusRunSections()), join('tools', 'titan', 'runs', corpusRunId(), 'sections'));
});

// ── 2. the verdict ──────────────────────────────────────────────────────────

test('verdict: no runs → skip; the named run among them → present; otherwise → pruned', () => {
  // CI / a fresh clone: nothing under runs/.
  assert.deepEqual(corpusRunVerdict('wave55-final', []), { state: 'no-runs' });
  // A campaign machine that still holds the run.
  assert.deepEqual(corpusRunVerdict('wave55-final', ['wave54-final', 'wave55-final']), { state: 'present' });
  // The 2026-11-17 shape: runs are here, the keyed one is not.
  assert.deepEqual(corpusRunVerdict('wave49-final', ['wave54-final', 'wave55-final']),
    { state: 'pruned', have: ['wave54-final', 'wave55-final'] });
});

test('localGateRuns: a run is a directory holding sections/ — nothing else counts', () => {
  // A synthetic runs/ root: one real run, one empty dir, one stray file.
  const root = mkdtempSync(join(tmpdir(), 'corpus-run-'));
  try {
    mkdirSync(join(root, 'wave90-final', 'sections'), { recursive: true });
    mkdirSync(join(root, 'wave91-open'));              // no sections/: not a run
    writeFileSync(join(root, '.DS_Store'), '');        // a file: not a run
    assert.deepEqual(localGateRuns(root), ['wave90-final']);
    // A root that does not exist is an empty list, not a throw.
    assert.deepEqual(localGateRuns(join(root, 'absent')), []);
  } finally {
    rmSync(root, { recursive: true, force: true });
  }
});

// ── 3. the scan ─────────────────────────────────────────────────────────────

test('scan rule: a literal run under runs/ is flagged in code and ignored in comments', () => {
  // The two code spellings: a path string, and path.join arguments.
  assert.equal(literalRunReferences('const d = "tools/titan/runs/wave49-final/sections";').length, 1);
  assert.equal(literalRunReferences("const d = join(here, 'runs', 'wave49-final');").length, 1);
  assert.equal(literalRunReferences('val rel = "tools/titan/runs/wave52-ship/sections"').length, 1);
  // Provenance in comments is allowed: whole-line, block-body and trailing.
  assert.equal(literalRunReferences('// copied from tools/titan/runs/wave48-final/sections/x.json').length, 0);
  assert.equal(literalRunReferences(' * tools/titan/runs/wave48-final/…').length, 0);
  assert.equal(literalRunReferences('const x = 1; // was runs/wave48-final').length, 0);
  // Not a gate run: a synthetic dir, a vendored fixture dir, a results record.
  assert.equal(literalRunReferences("join(root, 'runs', 'fake')").length, 0);
  assert.equal(literalRunReferences("'../titan/fixtures/per-test-ir/wave49-final/css-multicol'").length, 0);
  assert.equal(literalRunReferences("'./results/wave52-x/digest.wave51-fix.json'").length, 0);
  // wave90..99 are reserved synthetic ids; a real id on the same line still counts.
  assert.equal(literalRunReferences("artifact: 'tools/titan/runs/wave97-ship (gitignored)'").length, 0);
  assert.equal(literalRunReferences('cp("runs/wave97-final", "runs/wave55-final")').length, 1);
  assert.equal(literalRunReferences('const d = "runs/wave9-final";').length, 1);
  assert.equal(literalRunReferences('const d = "runs/wave900-final";').length, 1);
  // The hit carries its 1-based line number.
  assert.deepEqual(literalRunReferences('a\nb "runs/wave53-final"\n').map((h) => h.line), [2]);
});

// Every file under `dir` (recursively) whose name passes `keep`.
function walk(dir, keep, out = []) {
  let names;
  try { names = readdirSync(dir); } catch { return out; }   // a tree absent from a partial checkout
  for (const name of names) {
    // Dependency and build trees hold no test sources of ours.
    if (name === 'node_modules' || name === 'build' || name === '.gradle' || name === 'DerivedData') continue;
    const p = join(dir, name);
    if (statSync(p).isDirectory()) walk(p, keep, out);
    else if (keep(name)) out.push(p);
  }
  return out;
}

test('scan: no test in any codebase names a gate run of its own', () => {
  // The test trees of the four codebases plus the two tooling suites.
  const isTestMjs = (n) => n.endsWith('.test.mjs');
  // The tooling suites are the top-level *.test.mjs of their directory (what `node --test` globs).
  const topLevel = (dir) => walk(dir, isTestMjs).filter((p) => dirname(p) === dir);
  const trees = {
    'tools/titan': topLevel(join(REPO, 'tools', 'titan')),
    'tools/visual': topLevel(join(REPO, 'tools', 'visual')),
    'runtimes/compose': walk(join(REPO, 'runtimes', 'compose', 'src', 'test'), (n) => n.endsWith('.kt')),
    'runtimes/swiftui': walk(join(REPO, 'runtimes', 'swiftui', 'Tests'), (n) => n.endsWith('.swift')),
    'runtimes/web': walk(join(REPO, 'runtimes', 'web', 'tests'), (n) => /\.tsx?$/.test(n)),
    'apps/web-harness': walk(join(REPO, 'apps', 'web-harness'), (n) => /\.test\.tsx?$/.test(n)),
    'apps/android-harness': walk(join(REPO, 'apps', 'android-harness', 'app', 'src', 'test'), (n) => n.endsWith('.kt')),
    'apps/ios-harness': walk(join(REPO, 'apps', 'ios-harness'), (n) => n.endsWith('Tests.swift')),
    'converter': walk(join(REPO, 'converter', 'src', 'test'), (n) => n.endsWith('.kt')),
  };
  // A scan that read nothing would pass vacuously: every tree must yield files.
  for (const [name, list] of Object.entries(trees)) assert.ok(list.length > 0, `the ${name} test tree yielded no files — a path is wrong`);
  const files = Object.values(trees).flat()
    // This file's own rule cases above spell literal runs on purpose.
    .filter((p) => p !== fileURLToPath(import.meta.url));
  const hits = files.flatMap((p) => literalRunReferences(readFileSync(p, 'utf8'))
    .map((h) => `${relative(REPO, p)}:${h.line}: ${h.text}`));
  assert.deepEqual(hits, [],
    'read the corpus through the pointer (corpus-run.mjs / CorpusRun.kt / CorpusRun.swift), never a literal run id');
});

// ── 4. the presence guard ───────────────────────────────────────────────────

test('presence: on a machine that carries gate runs, the run of record is one of them', (t) => {
  const id = corpusRunId();
  const verdict = corpusRunVerdict(id, localGateRuns());
  // CI and a fresh clone carry no runs at all: the corpus tests skip there by design.
  if (verdict.state === 'no-runs') { t.skip('no gate runs on this machine (CI / fresh clone): the local-only corpus tests skip'); return; }
  // Runs are here but not the named one: the corpus tests are silently OFF. Fail.
  assert.equal(verdict.state, 'present',
    `tools/titan/runs/${id} is missing but ${JSON.stringify(verdict.have)} are present — the corpus run of record was pruned. `
    + `Restore it, or re-point ${relative(REPO, CORPUS_RUN_POINTER)} at a run that is here and re-run the corpus tests.`);
  // The two readers agree: present means the sections dir exists.
  assert.equal(corpusRunPresent(), true);
});

// ── 5. Gradle sees the pointer ──────────────────────────────────────────────

test('the Compose build names the pointer file as a test input', () => {
  // Without the declaration Gradle calls the suite up to date after the pointer
  // moves, and the corpus tests report the previous run's result.
  const gradle = readFileSync(join(HERE, '..', '..', 'runtimes', 'compose', 'build.gradle.kts'), 'utf8');
  const code = gradle.split('\n').filter((l) => !l.trim().startsWith('//')).join('\n');
  const declared = /inputs\.file\(projectDir\.resolve\("([^"]+)"\)/.exec(code);
  assert.ok(declared, 'no inputs.file(...) declaration');
  // The declared path, resolved from the module folder, IS the pointer.
  assert.equal(resolve(HERE, '..', '..', 'runtimes', 'compose', declared[1]), CORPUS_RUN_POINTER);
});
