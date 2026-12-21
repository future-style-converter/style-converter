// tools/titan/fixtures/wave-workflow/stub-harness.mjs — evaluate a Workflow
// script (a frozen per-wave build-workflow.js, or one render.mjs generated)
// under ONE stub of the Workflow globals, and return everything it did.
//
// Why: Workflow scripts only build prompt strings and route structured
// results, so with agent / parallel / pipeline / phase / log stubbed they are
// pure functions of their args. Running the frozen wave-55 script and the
// rendered one through this same stub, with the same args and the same agent
// replies, and requiring byte-equal transcripts is the lane's DIFFERENTIAL
// proof (CONTRACT.md §3, wave-workflow). Synthetic harness, written for this
// lane; it is test-only code (no tool imports it).
//
// The script is evaluated as the body of an async function, the way the
// Workflow runner runs it: top-level await and the final `return` work.
// `export const meta =` is the one statement a function body cannot hold, so
// that exact prefix is rewritten to an assignment that captures the meta.

const AsyncFunction = (async () => {}).constructor;
const META_PREFIX = 'export const meta =';

// Deterministic agent replies, keyed by the label's role and lane id.
// policy.died: labels whose agent returns null (a killed agent);
// policy.clean: lane ids whose skeptic finds nothing must-fix.
export function stubReply(label, policy = {}) {
  if ((policy.died || []).includes(label)) return null;
  const [role, rest] = label.split(':');
  const id = rest.split('-')[0];
  if (role === 'build' || role === 'fix') {
    return {
      lane: id, status: role === 'fix' ? 'COMPLETE' : 'PARTIAL',
      summary: `${role} ${id} `.repeat(80),                 // > 500 chars: the return mapping slices it
      worktree: `/SP/${role}-${id}`,
      patches: [{ name: `unit-${id}a.patch`, unit: `${id}a`, sha256: '0'.repeat(64), paths: [`src/${id}.kt`] }],
      revertStatesCompiled: [`${id}a: ok`], windowRequests: [`window ${id}`], pins: [],
      censusDelta: `identical (${role})`, predictedFlips: [], notVerified: [`${role} ${id} nv`],
    };
  }
  const clean = role === 'reverify' || (policy.clean || []).includes(id);
  return {
    skeptic: id, verdict: clean ? 'CLAIM-HOLDS' : 'DEFECT-CONFIRMED', executedRepros: ['r1'],
    defects: clean ? [] : [
      { severity: 'must-fix', file: `src/${id}.kt`, what: 'w1', evidence: 'e1', fix: 'f1' },
      { severity: 'nit', file: 'n', what: 'nit', evidence: 'e', fix: 'f' },
      { severity: 'should-fix', file: 's', what: 'sf', evidence: 'e', fix: 'f' },
    ],
    mustFixBeforeGate: !clean,
  };
}

// Run `source` with `args`; returns { meta, calls, result } where calls is
// the ordered list of every log / phase / agent / pipeline call.
export async function runWorkflow(source, args, policy = {}) {
  if (!source.startsWith(META_PREFIX)) throw new Error('script does not start with `export const meta =`');
  const body = '__meta.value =' + source.slice(META_PREFIX.length);
  const calls = [];
  const box = {};
  const agent = async (prompt, opts) => {
    calls.push({ kind: 'agent', prompt, opts });
    return stubReply(opts.label, policy);
  };
  const parallel = (fns) => Promise.all(fns.map((f) => f()));
  const pipeline = async (...steps) => {                  // not used by wave 55; recorded if a script calls it
    calls.push({ kind: 'pipeline', n: steps.length });
    let v;
    for (const s of steps) v = await s(v);
    return v;
  };
  const phase = (name) => { calls.push({ kind: 'phase', name }); };
  const log = (msg) => { calls.push({ kind: 'log', msg }); };
  const fn = new AsyncFunction('args', 'agent', 'parallel', 'pipeline', 'phase', 'log', '__meta', body);
  const result = await fn(args, agent, parallel, pipeline, phase, log, box);
  return { meta: box.value, calls, result };
}
