// tools/titan/corpus-run.mjs — which gate run the local-only corpus tests read.
//
// WHY THIS EXISTS (wave 56). Eleven tests across the tooling, Compose and
// SwiftUI suites read whole-corpus artifacts out of tools/titan/runs/<id>/,
// which is gitignored. Each one named a run id of its own (wave48-final,
// wave49-final, wave52-ship, wave53-final, wave54-final), and each skipped
// when that run was absent — the right behaviour on CI, where no run exists.
// On 2026-11-17 a disk cleanup pruned the runs to "current + previous gate":
// eight of those tests went quiet and three failed, and nothing said why
// until the next full sweep counted skips (tools/titan/results/wave56-gate/
// _note.md, "the 2026-11-17 run-dir prune").
//
// So the run id is ONE tracked fact — tools/titan/corpus-run-of-record.txt —
// and this module is its only JavaScript reader. corpus-run.test.mjs holds the
// two guards that make the failure loud: no test may name a run id of its own,
// and on a machine that carries gate runs the named run must be among them.

import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

// This file sits in tools/titan/, next to the pointer and to runs/.
const HERE = dirname(fileURLToPath(import.meta.url));

/** The tracked pointer file (absolute path). */
export const CORPUS_RUN_POINTER = join(HERE, 'corpus-run-of-record.txt');

/** A gate run id as gate-driver.sh names them: wave<N>-<suffix>. */
export const RUN_ID_PATTERN = /^wave\d+-[a-z0-9][a-z0-9-]*$/;

/**
 * Parse pointer text: the first line that is neither blank nor a '#' comment.
 * Pure (takes the text), so the test can feed it malformed files.
 * Throws when no such line exists or the line is not a run id — a pointer
 * that names nothing must never read as "no corpus here, skip".
 */
export function parseCorpusRunPointer(text) {
  // Trim every line, drop blanks and comments, keep the rest in file order.
  const lines = String(text).split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('#'));
  if (lines.length === 0) throw new Error('corpus-run-of-record.txt names no run id');
  if (!RUN_ID_PATTERN.test(lines[0])) throw new Error(`corpus-run-of-record.txt: "${lines[0]}" is not a run id (wave<N>-<suffix>)`);
  return lines[0];
}

/** The run id of record, read from the tracked pointer. */
export function corpusRunId() {
  return parseCorpusRunPointer(readFileSync(CORPUS_RUN_POINTER, 'utf8'));
}

/** tools/titan/runs/<id> — the run directory, whether or not it exists here. */
export function corpusRunDir() {
  return join(HERE, 'runs', corpusRunId());
}

/** tools/titan/runs/<id>/sections — where each section's artifacts live. */
export function corpusRunSections() {
  return join(corpusRunDir(), 'sections');
}

/** True when the run of record is on this machine (its sections dir exists). */
export function corpusRunPresent() {
  return existsSync(corpusRunSections());
}

/**
 * The gate runs this machine carries: every directory under tools/titan/runs/
 * that has a sections/ dir. Empty on CI and on a fresh clone. `runsRoot` is a
 * parameter so the test can point it at a synthetic tree.
 */
export function localGateRuns(runsRoot = join(HERE, 'runs')) {
  if (!existsSync(runsRoot)) return [];
  // A run is a directory holding sections/; stray files (.DS_Store) are not.
  return readdirSync(runsRoot)
    .filter((name) => { try { return statSync(join(runsRoot, name, 'sections')).isDirectory(); } catch { return false; } })
    .sort();
}

/**
 * Why a machine's runs do or do not satisfy the pointer.
 *   { state: 'no-runs' }            nothing to read here (CI, fresh clone): tests skip
 *   { state: 'present' }            the named run is here: tests run
 *   { state: 'pruned', have: [...] } runs are here but NOT the named one: a failure
 * Pure over (id, runs) so the test can exercise all three.
 */
export function corpusRunVerdict(id, runs) {
  if (runs.length === 0) return { state: 'no-runs' };
  if (runs.includes(id)) return { state: 'present' };
  return { state: 'pruned', have: runs };
}

/**
 * Code references to a literal gate run under runs/ in one source text.
 * Comment lines and trailing `//` comments are ignored: a comment may cite the
 * run a payload was copied from (that is provenance, not a dependency).
 * Two spellings are code: a path ("…/runs/wave49-final/…") and a path.join
 * argument list ('runs', 'wave49-final'). Returns [{ line, text }].
 *
 * wave90..wave99 are RESERVED for synthetic test data (the target-picker's
 * guard builds records naming wave96/wave97 runs that never existed). Nothing
 * can read a run that does not exist, so those ids are not dependencies. The
 * campaign is in the fifties; revisit this long before a real wave 90.
 */
export function literalRunReferences(source) {
  const hits = [];
  // runs/<id>  or  'runs', '<id>'  (single or double quotes, optional spaces).
  // The lookahead drops the reserved synthetic waves and nothing else.
  const ref = /runs(?:\/|['"]\s*,\s*['"])wave(?!9\d-)\d+-[a-z0-9][a-z0-9-]*/;
  String(source).split('\n').forEach((raw, i) => {
    const t = raw.trim();
    // Whole-line comments: //, /* … */ bodies ("* …"), and shell-style '#'.
    if (t.startsWith('//') || t.startsWith('*') || t.startsWith('/*') || t.startsWith('#')) return;
    // Drop a trailing line comment, but not the "//" of a URL scheme ("://").
    const code = raw.replace(/(^|[^:])\/\/.*$/, '$1');
    if (ref.test(code)) hits.push({ line: i + 1, text: t.slice(0, 160) });
  });
  return hits;
}
