// tools/titan/readout-paths.mjs — the read-out's write-safety checks (fs reads only, never a write).
//
// What it is for: every read-out (open, final, probe) checks ALL its outputs
// before it runs anything (CONTRACT §2: write only where --out says, never
// into a run, never over an input), so a refusal leaves nothing behind. These
// are those checks, shared by the three kinds. Split out of readout.mjs
// (round 4) so no file passes ~300 lines; the code is unchanged.
import fs from 'node:fs';
import path from 'node:path';
import { REPO_ROOT, UsageError } from './gate-common.mjs';
import { runRefusal, runnerProblem } from './readout-lib.mjs';

// The same directory? Device + inode, so a symlink, a trailing slash or
// another letter case on a case-insensitive volume all count as one.
export function sameDir(a, b) {
  const x = fs.statSync(a), y = fs.statSync(b);
  return x.dev === y.dev && x.ino === y.ino;
}

// Can `p` be written (created or replaced) once the work starts? Checked
// for every output BEFORE anything runs, so a refusal leaves nothing behind.
// kind: 'file' | 'dir' | 'any' (a path a tool creates as it likes).
export function writableProblem(p, kind = 'file') {
  const abs = path.resolve(p);
  if (fs.existsSync(abs)) {
    const st = fs.statSync(abs);
    if (kind === 'dir' && !st.isDirectory()) return `${p} exists and is not a directory`;
    if (kind === 'file' && !st.isFile()) return `${p} exists and is not a regular file`;
    try { fs.accessSync(abs, fs.constants.W_OK); } catch { return `${p} is not writable`; }
    return null;
  }
  const up = existingAncestor(p);
  if (!fs.statSync(up).isDirectory()) return `${p} cannot be created (${up} is not a directory)`;
  try { fs.accessSync(up, fs.constants.W_OK); } catch { return `${p} cannot be created (${up} is not writable)`; }
  return null;
}

// The REAL nearest path at or above `p` that exists (for a path not yet
// created). Real: an out dir that is a symlink into a run must be judged by
// where it points, not by the link's own parents. A dangling symlink on the
// way is refused: a write through it would create its target, wherever that is.
export function existingAncestor(p) {
  let up = path.resolve(p);
  for (;;) {
    let link = false;
    try { link = fs.lstatSync(up).isSymbolicLink(); } catch { /* absent: go up */ }
    if (fs.existsSync(up)) return fs.realpathSync(up);
    if (link) throw new UsageError(`output: ${p} goes through the dangling symlink ${up} (a write would create its target)`);
    up = path.dirname(up);
  }
}

// Is `p` (or the place it will be created) inside the directory `dir`?
// Walks the real ancestors by device + inode, so a symlink or another letter
// case of the run dir counts.
export function insideDir(p, dir) {
  const d = fs.statSync(dir);
  let up = existingAncestor(p);
  for (;;) {
    const st = fs.statSync(up);
    if (st.dev === d.dev && st.ino === d.ino) return true;
    const next = path.dirname(up);
    if (next === up) return false;
    up = next;
  }
}

// Every path a step will write: its stdout record, the value after --json,
// and any other argument under the out dir (a sheets dir) that is not one of
// the read-out's inputs (`given`: a --score or --geo record kept there).
export function stepOutputs(list, out, given) {
  const outs = [];
  for (const s of list) {
    if (!s.cmd) continue;
    if (s.cmd.stdout) outs.push({ p: s.cmd.stdout, kind: 'file' });
    for (const [i, a] of (s.cmd.args || []).entries()) {
      if (s.cmd.args[i - 1] === '--json') outs.push({ p: a, kind: 'file' });
      else if (a.startsWith(`${out}/`) && !given.includes(a)) outs.push({ p: a, kind: 'any' });
    }
  }
  return outs;
}

// Every tool a step will spawn exists in this tree, may be run (not a frozen
// per-wave copy, not the census CLI, under tools/titan/) and is a script its
// runner loads.
export function checkRunnable(list) {
  for (const s of list) {
    if (!s.cmd || s.cmd.lib) continue;
    const refused = runRefusal(s.cmd.tool);
    if (refused) throw new UsageError(`step ${s.id}: ${refused}`);
    if (!fs.existsSync(path.join(REPO_ROOT, s.cmd.tool))) throw new UsageError(`step ${s.id}: no tool ${s.cmd.tool} in ${REPO_ROOT}`);
    const kindProblem = fs.statSync(path.join(REPO_ROOT, s.cmd.tool)).isFile() ? runnerProblem(s.cmd.run, s.cmd.tool) : `${s.cmd.tool} is not a file`;
    if (kindProblem) throw new UsageError(`step ${s.id}: ${kindProblem}`);
  }
}

// Every output can be written, is not one of the inputs (device + inode),
// and is not inside a run dir (judged on the real path); nothing is written.
// `given`: inputs that sit among the outputs' paths (a --score kept under
// --out) and so are not outputs themselves.
export function checkOutputs({ out, list, given, inputs, runDirs }) {
  const outputs = [{ p: out, kind: 'dir' }, ...stepOutputs(list, out, given.filter(Boolean))];
  const ins = inputs.filter(f => f && fs.existsSync(f));
  for (const o of outputs) {
    const p = writableProblem(o.p, o.kind);
    if (p) throw new UsageError(`output: ${p}`);
    if (fs.existsSync(o.p)) for (const f of ins) if (sameDir(o.p, f)) throw new UsageError(`output: ${o.p} is the input ${f} (it would be overwritten while it is read)`);
    for (const d of runDirs.filter(Boolean)) if (insideDir(o.p, d)) throw new UsageError(`output: ${o.p} is inside the run dir ${d} (records never go into a run)`);
  }
}
