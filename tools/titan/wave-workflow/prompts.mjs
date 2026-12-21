// tools/titan/wave-workflow/prompts.mjs — the prompt templates and JSON
// schemas of a wave's BUILD fan-out (builder → skeptic → fix → re-verify per
// lane), rules profile "own-worktree-v1".
//
// Why this file exists: every wave copied the previous wave's
// build-workflow.js by hand and swapped the literals inside its prompt text
// (plan paths, evidence run, lane map, worktree names, dev sha). The copies
// drifted: the wave-54 S1 prompt still said "wave 53" and "the five lanes".
// Here the rule text of the own-worktree lane model lives ONCE, as pure
// functions of a context object X; everything a wave changes comes from its
// lanes.json (see lanes.schema.json) through render.mjs.
//
// Provenance: the text is wave 55's
// tools/titan/results/wave55-plan/build-workflow.js (git blob
// 93dc00e585ed8fcdb733c790e7d8a04510ac0d54) with its per-wave literals lifted
// into X. The differential test in tools/titan/wave-workflow.test.mjs runs
// that frozen script and the rendered one under one stub and requires every
// agent prompt, option, phase, log line and the return value to be equal.
//
// How it is used: render.mjs emits these functions INTO the generated
// Workflow script with Function.prototype.toString, because a Workflow script
// cannot import modules or read files. So every function here must be
// self-contained: it may use only its parameters, the other exported
// functions, and standard globals (JSON, Object). No import, no fs, no
// process — a test pins that.
//
// X (built at runtime by the generated script): the lanes.json config C plus
//   T = args.tree, HEAD = args.head, SPD = args.sp, and L = { id: name }.

// "### L3 · positioned-parent-slot" — the PLAN.md §2 heading of a lane.
export function section(X, id) {
  return `### ${id} · ${X.L[id]}`;
}

// The lane's results dir on the SHARED tree (the only shared-tree path a
// lane writes): <tree>/<laneDirPrefix><lane name>.
export function laneDir(X, id) {
  return `${X.T}/${X.laneDirPrefix}${X.L[id]}`;
}

// The role's own throwaway worktree under the scratchpad dir args.sp.
export function worktree(X, role, id) {
  return `${X.SPD}/${X.worktreePrefix}-${role}-${id}`;
}

// The numbered HARD RULES every role reads. Rule (4)'s geometry self-test
// and the skeptic's step (c) take the command SHAPE of the tool the lanes
// file names: a frozen per-wave copy (under tools/titan/results/) finds its
// plan beside itself and takes no subcommand (the wave-55 text, byte for
// byte); the shared tools/titan/geometry/gate.py needs `--exp <plan>` and the
// shared tools/titan/cells.mjs needs `lookup`. render.mjs derives the flags
// X.geometryPlanFlag / X.cellsVerb from the paths (skeptic round S1); an optional
// paths.residualSpecs adds the shared gate's --residual-specs (verify round N2). Locals keep the names the wave-55
// script used (T, HEAD, PLAN, EXP, MANIFEST, REFS, OUT, WT) so the text below
// stays a near-verbatim copy that a reviewer can diff against the frozen one.
// Known defect kept for byte identity (FOLLOW-UP in the lane note): rule (1)
// says never checkout, rule (5) tells the lane to `git checkout -- .`.
// Rule (4)'s geometry self-test (closing step, cross/forward-use-chain-2.md
// N2): a lane listed in X.noGeometryProbe (render.mjs, from the plan given by
// --exp / --wave) has no probe, and the gate refuses "0 keys in scope" (exit
// 2) for it, so the clause becomes one sentence saying it owes no self-test.
// Every other lane keeps the wave-55 text byte for byte.
export function rules(X, role, id) {
  const T = X.T;
  const HEAD = X.HEAD;
  const PLAN = `${T}/${X.paths.plan}`;
  const EXP = `${T}/${X.paths.expectations}`;
  const MANIFEST = `${T}/${X.paths.manifest}`;
  const REFS = `${T}/${X.paths.refsDir}`;
  const GEO = `${T}/${X.paths.geometryGate}`;
  const RUN = `${T}/tools/titan/runs/${X.evidenceRun}/sections`;
  const OUT = laneDir(X, id);
  const WT = worktree(X, role, id);
  const KEY = `${id}-${X.L[id]}`;
  return `HARD RULES — shared tree ${T}, branch ${X.branch}, HEAD ${HEAD} (= dev ${X.devBase} + the committed wave-${X.wave} plan + the opening-gate records). Read ${PLAN} §0 (the contract — every bullet binds you), §8 step 3 (the lane procedure and the RESUME rule), and your lane's §2 entry.
(0) RESUME FIRST (§8 step 3): if ${OUT}/_note.md exists, read it; re-open the worktree its TREES: line names (or \`git -C ${T} worktree list\` under the name ${WT}); run \`git status\` / \`git diff\` there on your owned paths; restore every \`MUTATING <file> sha256 <pre>\` line that has no \`RESTORED\` pair; DELETE every patch in your lane dir and re-cut all of them; re-run your focused suites and every revert state on the re-cut patches; rewrite the \`patch:\` lines; only then write STATUS:. Continue, do not restart.
(1) YOUR WORKTREE, never the shared tree: \`git -C ${T} worktree add --detach ${WT} ${HEAD}\` (if it exists, re-use it). Provision it BEFORE any build (PLAN §0 "Provisioning"): \`cp ${T}/apps/android-harness/local.properties ${WT}/apps/android-harness/\` and \`cp ${T}/local.properties ${WT}/\`; \`ln -s ${T}/node_modules ${WT}/node_modules\`; write \`TREES: ${WT}\` as the FIRST line of ${OUT}/_note.md (create the dir on the SHARED tree — the lane dir is the only shared-tree path you write). Every Swift build passes \`-derivedDataPath ${WT}/.dd\`. Never commit, checkout, stash or reset anywhere; never remove the worktree (the orchestrator removes it after the landing, §8 step 9½). The WPT sources and refs are gitignored: read them from the SHARED tree (${T}/tools/wpt/…, ${REFS}/<section>/); captures and per-test IR from ${RUN}/<section>/.
(2) OWNERSHIP: edit only your lane's "own:" paths (PLAN §2 "${section(X, id)}") inside your worktree. SEAM FILES are never edited directly (${X.seamFiles.join(', ')}): a lane that needs a hunk edits the seam file in its worktree ONLY to cut \`seam-<n>.patch\` (one seam file + its patch-borne test files per revert unit; the patch header names the base tree ${HEAD}, the seam file's sha256 at base and the content anchor — PLAN §3 / seam-registry.md fix the anchor and the order), then RESTORES the seam file byte-exact before cutting the unit patches. Your owned files must COMPILE without your seam patch (rule 2b): an edit that consumes a symbol only the seam creates rides inside the seam patch.
(3) HOST: NO device, NO Chromium, NO emulator / simulator / adb, no test-all.sh, no section-runner, no gate-driver, no feed-*.mjs, no puppeteer, no full suites, no smoke.sh. FOCUSED suites only, inside your worktree: Compose \`(cd ${WT}/apps/android-harness && ./gradlew :runtime:testDebugUnitTest --tests '<Class>')\` (harness code: \`:app:testDebugUnitTest\`; IC-cache errors → delete runtimes/compose/build/kotlin in YOUR worktree and retry); SwiftUI (worktree root) \`xcodebuild test -scheme StyleConverterRuntime -destination 'platform=macOS,variant=Mac Catalyst,arch=arm64' -derivedDataPath ${WT}/.dd -only-testing:StyleConverterRuntimeTests/<Class>\`; converter \`./gradlew :converter:test --tests '<filter>'\`; web \`npx vitest run <path>\`; tooling \`node --test <file>\`. Other lanes compile the same modules on this host at the same time: expect CPU contention, retry a transient failure, never touch a file you do not own. A device step you need is a WINDOW REQUEST (below), never a command you run.
(4) VERIFICATION OWED (PLAN §0 "Pins and instruments can fail", "Verbatim payloads"; your §2 entry): every pin on the VERBATIM per-test IR of ${RUN}/*/per-test-ir/ (= ${X.openRun}'s); every pin PROVEN able to fail by an EXECUTED mutation of the mechanism, BRACKETED in the note — write \`MUTATING <file> sha256 <pre>\` BEFORE the edit, run the focused test (red), restore byte-exact, write \`RESTORED <file> sha256 <post>\` (post == pre), run again (green); your own blast-radius census (write the script under ${OUT}/ with its output .txt) cross-checked against ${EXP} lanes["${KEY}"] (captureCarriers, wireCarriers, revertUnits) — a census that GROWS is reported in the note as a plan regeneration need, never hidden; ${(X.noGeometryProbe || []).includes(id) ? `this lane declares no geometry probe (${EXP} lanes["${KEY}"].geometryProbes is empty), so it owes no geometry self-test.` : `re-run your lane's geometry probe(s) on ${X.evidenceRun} as a self-test (\`${X.python} -B ${GEO} ${X.evidenceRun}${X.geometryPlanFlag ? ` --exp ${EXP}` : ''}${X.paths.residualSpecs ? ` --residual-specs ${T}/${X.paths.residualSpecs}` : ''} --base ${X.baseRun} --lanes ${id} --self-test\`, exit 0: every GATING key FAILS today, every CONTROL key PASSES).`} LOOK AT THE PNGS (ref under ${REFS}/<section>/, captures under ${RUN}/<section>/{screenshots,ios-screenshots,android-screenshots}/) before and after reasoning about a fix.
(5) REVERT STATES COMPILE (PLAN §0): before delivery, for every chain of your units' revertOrder (${EXP} lanes["${KEY}"].revertUnits[*].revertOrder, and the contingency units once relevant), bring your worktree to that state (apply the patches that state keeps on a clean ${HEAD} checkout of your worktree — use \`git -C ${WT} checkout -- .\` + \`git clean -fd -- <owned paths>\` + \`git apply\` of the kept patches), compile and run the focused tests, and record \`revertStatesCompiled: <state>: <result>\` lines in the note; then restore the full state.
(6) HOUSE RULES: every line commented (the WHY; CSS spec section or parser file for extractors, platform API for appliers); new logic in NEW files ≤ 200 lines (an oversized file gets only a call site, a defaulted parameter or a one-line condition — PLAN §0 lists the files already past 300 lines and what each may receive); no silent fallthroughs (the breadcrumbs PLAN §0 names are part of your unit); "runtime", not "engine"; no scratchpad pointer in any delivered file (a \`TREES:\` line is exempt).
(7) DELIVERY (PLAN §0 "Lanes deliver patches", §4, ${MANIFEST} deliveryContract): in ${OUT}/ on the SHARED tree — \`unit-<U>.patch\` per revert unit (ONLY that unit's owned paths; cut in your worktree with \`git add -N <new files>\` then \`git diff HEAD -- <that unit's paths>\`, so a new file is a creation hunk), \`seam-<n>.patch\` per unit that needs one (cut as in (2)), and \`_note.md\`: TREES: first; what changed and why with file:symbol pointers; one section per REVERT UNIT naming exactly the paths that unit's commit holds; the census with its script + output; every pin with its bracketed mutation lines; \`revertStatesCompiled:\` lines; predictions per target cell with confidence; "## ORCHESTRATOR WINDOW REQUESTS" (the exact command, its expected output, the decision it feeds — this wave's windows: ${X.windows.join(', ')}); then, AFTER the final restore, one \`patch: <name> sha256 <64 hex>\` line per delivered patch (sha256 of the file bytes — \`shasum -a 256\`); and LAST the line \`STATUS: COMPLETE\` or \`STATUS: PARTIAL — <what is left>\`. \`land-units.sh --check\` refuses a note missing TREES:, STATUS: COMPLETE, or any patch's \`patch:\` line / sha256, and any *.patch the ORDER table does not know — read ${MANIFEST} for the exact names it expects for your lane.
(8) Report DATA per the schema; be honest in notVerified.
`;
}

// The builder's prompt: who it is, the rules, and where its contract lives.
export function buildPrompt(X, id) {
  const PLAN = `${X.T}/${X.paths.plan}`;
  const EXP = `${X.T}/${X.paths.expectations}`;
  const MANIFEST = `${X.T}/${X.paths.manifest}`;
  return `You are builder lane ${id} (${X.L[id]}) of wave ${X.wave} of the Style-Converter applier campaign — ${X.laneCountWord} ${X.lanesNoun}, ${X.buildTagline}.
${rules(X, 'build', id)}
YOUR LANE: ${PLAN} "${section(X, id)}" is your contract — targets, mechanism, the change, spec citation, ownership, revert units (with their revertOrder chains), carrier set, pins + mutations, predictions, must-not-move cells, window requests, what you may run. The brief behind it is ${X.T}/${X.paths.briefDir}/${X.L[id]}.md (with its census, replays, looks and probe draft beside it); the generated contract is ${EXP} lanes["${id}-${X.L[id]}"] and ${MANIFEST} (your expected patch names and order). Do the work in your worktree; deliver per rule (7). Return the schema.`;
}

// The adversarial skeptic: executed repros (a)–(h) in its own worktree.
// The wave-55 script appended `.replace('You are builder lane', …)` to the
// rules here and in fix/reverify. The rules' own text never contains that
// phrase, so for every real tree path the call was a no-op and is dropped.
// It DID fire when args.tree / head / sp themselves held the phrase (the
// frozen copy then rewrote the tree path); the render keeps the path as
// given. A deliberate, documented difference (lane note, skeptic round S7).
export function skepticPrompt(X, id) {
  const PLAN = `${X.T}/${X.paths.plan}`;
  const EXP = `${X.T}/${X.paths.expectations}`;
  const MANIFEST = `${X.T}/${X.paths.manifest}`;
  const OUT = laneDir(X, id);
  const KEY = `${id}-${X.L[id]}`;
  return `You are the adversarial SKEPTIC of builder lane ${id} (${X.L[id]}) of wave ${X.wave}. Read ${OUT}/_note.md, the lane's §2 contract in ${PLAN} ("${section(X, id)}"), its brief, ${EXP} lanes["${KEY}"] and ${MANIFEST}.
${rules(X, 'skeptic', id)}
MUST DO, by execution in YOUR OWN worktree ${worktree(X, 'skeptic', id)} (create it per rule (1); apply the lane's delivered patches there with \`git apply\` in landing order — a patch that does not apply on ${X.HEAD} is a must-fix): (a) replay every pin's mutation yourself (apply, run the focused test, confirm red, restore byte-exact, confirm green); (b) re-derive the lane's blast-radius census with YOUR OWN script over the per-test IR / sources (never the lane's script) and compare with ${EXP} lanes["${KEY}"] captureCarriers / wireCarriers and each revertUnits entry — an under-reported radius is the dangerous direction; (c) check every claimed verdict/score with \`node ${X.T}/${X.paths.cellsTool} ${X.cellsVerb}'<terms>' ${X.evidenceRun}\`; (d) open the PNGs the lane reasoned from and check the described geometry; (e) look for silent fallthroughs, untested branches, files over 200 lines of new logic, uncommented lines, scratchpad pointers (TREES: exempt), probe leftovers, edits outside ownership (the patches' paths vs the own: list), a seam patch whose header does not name ${X.HEAD} and the seam file's sha256 at base, an owned file that does not compile without the seam patch (rule 2b); (f) re-run every revert state the note claims compiled (\`revertStatesCompiled:\`) on your worktree; (g) check each unit patch's path list equals the note's unit section and the manifest's expectation, and that every \`patch:\` sha256 line matches the file bytes; (h) honesty: are predicted flips labelled DEGENERATE where the picture would still be wrong? Write ${OUT}/skeptic.md (verdict, repros with outputs, defects ranked, what you could not check) and return the schema. Never edit the lane's patches or note.`;
}

// The fix lane: STATUS: PARTIAL first, COMPLETE last, so a kill mid-fix
// leaves a note that land-units.sh --check refuses.
export function fixPrompt(X, id, defects) {
  const OUT = laneDir(X, id);
  return `You are the FIX lane for builder lane ${id} (${X.L[id]}) of wave ${X.wave}. The skeptic found these defects with executed evidence (${OUT}/skeptic.md has the full text):
${JSON.stringify(defects, null, 1)}
${rules(X, 'fix', id)}
FIRST write \`STATUS: PARTIAL — fix-r1 in progress\` as a new last line of ${OUT}/_note.md (PLAN §8 step 3 "Fix lanes"), then work in your worktree ${worktree(X, 'fix', id)} (apply the builder's patches there first). Re-run each skeptic check first; fix every must-fix (and should-fix when safe) inside the lane's ownership; re-run the touched focused suites; re-execute the affected mutations (bracketed); re-cut EVERY patch of the lane (delete the old ones), re-run the revert states, rewrite the \`patch:\` lines; append "## Fix pass" to the note (defect → action, outputs); and LAST write \`STATUS: COMPLETE\` (or PARTIAL — why). Return the schema.`;
}

// The re-verifier: re-runs each must-fix check against the current patches.
export function reverifyPrompt(X, id) {
  const OUT = laneDir(X, id);
  return `You are the RE-VERIFIER of builder lane ${id} (${X.L[id]}) of wave ${X.wave}. ${OUT}/skeptic.md lists must-fix defects and ${OUT}/_note.md "## Fix pass" claims each is fixed. For EACH must-fix: re-run the skeptic's check in your own worktree ${worktree(X, 'reverify', id)} with the lane's CURRENT patches applied; confirm the fix or report it unfixed with evidence. Also confirm the note's \`patch:\` sha256 lines match the current patch bytes and the last STATUS line is COMPLETE.
${rules(X, 'reverify', id)}`;
}

// The functions render.mjs emits into the generated script, in order.
export const EMITTED = [section, laneDir, worktree, rules, buildPrompt, skepticPrompt, fixPrompt, reverifyPrompt];

// The builder / fix lane's structured result (wave 55's LANE, verbatim).
export const LANE = {
  type: 'object',
  properties: {
    lane: { type: 'string' }, status: { type: 'string', enum: ['COMPLETE', 'PARTIAL'] }, summary: { type: 'string' },
    worktree: { type: 'string' },
    patches: { type: 'array', items: { type: 'object', properties: { name: { type: 'string' }, unit: { type: 'string' }, sha256: { type: 'string' }, paths: { type: 'array', items: { type: 'string' } } }, required: ['name', 'unit', 'sha256', 'paths'] } },
    revertStatesCompiled: { type: 'array', items: { type: 'string' } },
    windowRequests: { type: 'array', items: { type: 'string' }, description: 'commands the orchestrator must run in a device-idle window, verbatim, each with its expected output and the decision it feeds' },
    pins: { type: 'array', items: { type: 'object', properties: { test: { type: 'string' }, mutation: { type: 'string' }, result: { type: 'string' } }, required: ['test', 'mutation', 'result'] } },
    censusDelta: { type: 'string', description: 'how your own census compares with expectations.json (identical / grew by … / shrank by …)' },
    predictedFlips: { type: 'array', items: { type: 'string' } },
    notVerified: { type: 'array', items: { type: 'string' } },
    remaining: { type: 'array', items: { type: 'string' } },
  },
  required: ['lane', 'status', 'summary', 'worktree', 'patches', 'revertStatesCompiled', 'windowRequests', 'pins', 'censusDelta', 'predictedFlips', 'notVerified'],
};

// The skeptic / re-verifier's structured result (stable since wave 53).
export const SKEPTIC = {
  type: 'object',
  properties: {
    skeptic: { type: 'string' }, verdict: { type: 'string', enum: ['CLAIM-HOLDS', 'MIXED', 'DEFECT-CONFIRMED'] },
    executedRepros: { type: 'array', items: { type: 'string' } },
    defects: { type: 'array', items: { type: 'object', properties: { severity: { type: 'string', enum: ['must-fix', 'should-fix', 'nit'] }, file: { type: 'string' }, what: { type: 'string' }, evidence: { type: 'string' }, fix: { type: 'string' } }, required: ['severity', 'file', 'what', 'evidence', 'fix'] } },
    mustFixBeforeGate: { type: 'boolean' },
  },
  required: ['skeptic', 'verdict', 'executedRepros', 'defects', 'mustFixBeforeGate'],
};

// "seven" for 7: the prompts say "seven lanes". Past twelve, digits.
const WORDS = ['zero', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten', 'eleven', 'twelve'];
export function countWord(n) {
  return n >= 0 && n < WORDS.length ? WORDS[n] : String(n);
}

// The Workflow meta literal. It must be a pure literal in the emitted file,
// so render.mjs computes it here and writes it as JSON.
export function metaFor(C) {
  const lanes = C.lanes;
  return {
    name: `wave${C.wave}-build`,
    description: `Wave ${C.wave} builders (${countWord(lanes.length)} ${lanes.length === 1 ? 'lane' : 'lanes'}, each in its own throwaway worktree, delivering unit + seam patches per PLAN §0 ${C.deliveryDecision}), one executed-repro skeptic per lane, fix lanes, re-verification; file-driven and resumable`,
    phases: [
      { title: 'Build', detail: lanes.map((l) => `${l.id} ${l.name}`).join(' · '), model: 'opus' },
      { title: 'Skeptics', detail: 'one per lane: own census, patches applied to a throwaway worktree, mutation replay, revert states', model: 'opus' },
      { title: 'Fix', detail: 'must-fix defects (STATUS: PARTIAL first, COMPLETE last), then re-verification', model: 'opus' },
    ],
  };
}
