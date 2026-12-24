// target-picker-forward.mjs — the forward check of the target picker: is its ORDER any good on waves planned after it?
//
// Why this file exists: the backtest is a fit to waves that were known when the order was chosen. The only real
// evidence comes from new waves. The rule was fixed before any such wave existed (results/target-picker/
// DESIGN-AMENDMENTS.md F9 and I) and stands in target-picker-forward-rule.mjs.
//
//   class    when a wave is planned: is each lane a "picker" lane (aimed at the first 20 groups) or an "other" lane?
//   close    after its closing run: how many of the cells written down by `class` pass now? The closing run is the one the
//            wave's corpus snapshot names (--record): a wave can have several finished runs, and some are thrown away
//   verdict  over two waves (at most three): keep the order, drop it, or not tested
//
// The three steps hand each other files, which stay together in the wave's plan folder, so that what was written at
// planning time is never worked out again later (target-picker-forward-files.mjs reads and checks them).
// Scoring is not done here: `class` reads pass and fail from the ranking, `close` from readRun (score-gate.mjs loadRun).
import fs from 'node:fs';
import path from 'node:path';
import { UsageError, requireRun, takeFlag, hasFlag, runsRootFromArgs, treeRootFromArgs, resolveTreeRoot } from './gate-common.mjs';
import { readRun } from './target-picker-read.mjs';
import { MAX_WAVES, LAST_KNOWN_WAVE, classLanes, closeLanes, judge, sectionOf, waveOf } from './target-picker-forward-rule.mjs';
import { readRanking, readPlan, readClass, readRecord, readWon, couldClose, replaceable, sealed, sha256 } from './target-picker-forward-files.mjs';
import { renderClass, renderClose, renderVerdict, renderReplaced, notTestedLine } from './target-picker-forward-print.mjs';

export const FORWARD_FLAGS = {
  class: ['--json', '--replace'],
  close: ['--record', '--json', '--replace', '--runs-root', '--tree-root'],
  verdict: [],
};

// The next step looks for the file it was made from in the same folder.
function checkFolder(json, input, what) {
  const folder = (file) => fs.realpathSync(path.dirname(path.resolve(file)));
  if (folder(json) !== folder(input)) throw new UsageError(`--json ${json}: is not in the folder of ${what} (${input}); the files of a wave stay together in its plan folder`);
}

// Write a file of ours once. Returns the text to print about it.
function saveOnce(json, value, argv, writeAll) {
  const whole = sealed(value), text = `${JSON.stringify(whole, null, 1)}\n`, saved = `Written: ${json}, sha256 ${sha256(text)}\n`;
  if (fs.existsSync(json)) {
    if (fs.readFileSync(json, 'utf8') === text) return saved.replace('Written', 'Already there, unchanged');
    const old = replaceable(json, whole);
    if (old === null) throw new UsageError(`--json ${json}: exists and is not the same kind of file for wave ${whole.wave}; it is never replaced`);
    if (!hasFlag(argv, '--replace')) throw new UsageError(`--json ${json}: exists with other content. This file is written once per wave; only for a mistake found before it was committed, add --replace`);
    const differs = renderReplaced(old, whole);                 // before the write: an old file it cannot read stays
    writeAll([[json, text]]);
    return saved + differs;
  }
  writeAll([[json, text]]);
  return saved;
}

// The wave's closing run, by its name and its date. An opening run, a probe, an older run or a closing run that was
// thrown away would give wrong counts that look like any other table. Returns the real folder name, not a link's.
function checkClosingName(run, runDir, classed, record) {
  const name = path.basename(fs.realpathSync(runDir)), wave = waveOf(classed.wave);
  if (!couldClose(name, wave)) throw new UsageError(`${run}: the run folder ${name} cannot be the closing run of wave ${wave}: its name must start with wave${wave}- and must not be wave${wave}-open`);
  // The name alone cannot tell: wave 52 shipped from wave52-ship, after wave52-final had stopped the ship.
  if (name !== record.run) throw new UsageError(`${run}: the run folder is ${name}, but ${record.file} says that the wave shipped from ${record.run}: only that run is counted`);
  if (name === path.basename(classed.ranking.run)) throw new UsageError(`${run}: is the run the ranking was made from: nothing was changed between them, so nothing can be won`);
  return name;
}
function checkClosingRun(run, read, classed) {
  const { generatedAt: then } = classed.ranking, now = read.generatedAt;
  if (!(Date.parse(now) > Date.parse(then))) throw new UsageError(`${run}: is not newer than the run of the ranking (its manifest: ${now ?? 'no date'}, the ranking's: ${then}), so it cannot be the closing run`);
  // A probe holds a few sections only and is complete in itself; its missing cells would all count as not won.
  const have = new Set([...read.tests.keys()].map(sectionOf)), gone = [...new Set(classed.failingThen.map(sectionOf))].filter((s) => !have.has(s));
  if (gone.length) throw new UsageError(`${run}: has no scored test in ${gone.length} section${gone.length === 1 ? '' : 's'} where cells failed in the ranking (${gone.join(', ')}): a closing run covers them all`);
}

const COMMANDS = {
  class(pos, argv, { checkOutput, writeAll }) {
    if (pos.length !== 2) throw new UsageError(`forward class takes <rank.json> <expectations.json>, got ${pos.length} names`);
    const json = takeFlag(argv, '--json');
    if (json === undefined) throw new UsageError('forward class needs --json <out.json>: the classes are written down when the wave is planned, and never worked out again');
    checkOutput('--json', json, { runDir: '', treeRoot: resolveTreeRoot(), inputs: pos });
    const ranking = readRanking(pos[0]), result = classLanes(ranking, readPlan(pos[1]));
    checkFolder(json, pos[0], 'the ranking');
    if (result.lanes.every((l) => l.class === 'none')) throw new UsageError(`no lane has a target cell: no cell that fails in the ranking of run ${ranking.run} is predicted to pass by ${pos[1]}. Do the two belong together?`);
    const saved = saveOnce(json, result, argv, writeAll);
    process.stdout.write(`${renderClass(result)}\n${saved}`);
    return 0;
  },
  close(pos, argv, { checkOutput, writeAll }) {
    if (pos.length !== 2) throw new UsageError(`forward close takes <class.json> <closing run>, got ${pos.length} names`);
    const [file, run] = pos, json = takeFlag(argv, '--json'), runsRoot = runsRootFromArgs(argv), snapshot = takeFlag(argv, '--record');
    if (json === undefined && hasFlag(argv, '--replace')) throw new UsageError('--replace is about the --json file, and none is named');
    if (snapshot === undefined) throw new UsageError('forward close needs --record <corpus snapshot json>, the tools/titan/results/corpus-v6-<n>.json of this wave: a wave can have several finished runs, and the tool cannot know which one it shipped from');
    const classed = readClass(file), record = readRecord(snapshot), runDir = requireRun(run, { runsRoot });
    checkOutput('--json', json, { runDir, runsRoot, treeRoot: resolveTreeRoot({ treeRoot: treeRootFromArgs(argv) }), inputs: [file, snapshot, path.join(path.dirname(file), classed.ranking.file)] });
    if (json !== undefined) checkFolder(json, file, 'the class file');
    const name = checkClosingName(run, runDir, classed, record);
    let read;
    // The reader's advice names --partial, which this command does not have: a count over half a run is no count.
    try { read = readRun(runDir, { shownAs: run }); } catch (err) { throw err instanceof UsageError ? new UsageError(`${err.message} (--partial is for "rank" only: "forward close" needs the whole run)`) : err; }
    checkClosingRun(run, read, classed);
    const result = closeLanes(classed, read.tests, { run, name, generatedAt: read.generatedAt, record: { file: snapshot, sha256: record.sha256, artifact: record.artifact } });
    const saved = json === undefined ? 'No file written: --json was not given.\n' : saveOnce(json, result, argv, writeAll);
    process.stdout.write(`${renderClose(result)}\n${saved}`);
    return 0;
  },
  verdict(pos) {
    if (pos.length === 0) throw new UsageError('forward verdict takes one <won.json> per wave, got none');
    if (pos.length > MAX_WAVES) throw new UsageError(`forward verdict takes at most ${MAX_WAVES} waves, got ${pos.length}: after that the verdict is "not tested"`);
    const waves = pos.map(readWon).sort((a, b) => waveOf(a.wave) - waveOf(b.wave)), numbers = waves.map((w) => waveOf(w.wave));
    const repeated = (list) => list.find((n, i) => list.indexOf(n) !== i), twice = repeated(numbers);
    if (twice !== undefined) throw new UsageError(`wave ${twice} is given twice`);
    if (repeated(waves.map((w) => w.closing?.generatedAt)) !== undefined) throw new UsageError('two of these files were counted on the same closing run: one wave cannot stand for two');
    if (numbers[0] <= LAST_KNOWN_WAVE) throw new UsageError(`wave ${numbers[0]} was over when the rule was written, so it cannot test it; the first wave that can is ${LAST_KNOWN_WAVE + 1}`);
    // A third wave is for a shortfall only; added to a finished check it would be a second try at the verdict.
    if (waves.length === MAX_WAVES && judge(waves.slice(0, 2)).verdict !== 'not tested') throw new UsageError(`waves ${numbers[0]} and ${numbers[1]} already have enough lanes for a verdict; a third wave may be added only when they do not`);
    const result = judge(waves);
    process.stdout.write(renderVerdict(result, waves));
    if (result.verdict === 'not tested') console.error(notTestedLine(result));
    return { keep: 0, drop: 1, 'not tested': 2 }[result.verdict];
  },
};

export function forward([step, ...pos], argv, { rejectUnknownFlags, ...output }) {
  if (step === undefined) throw new UsageError('forward needs a step (class | close | verdict)');
  if (!Object.hasOwn(COMMANDS, step)) throw new UsageError(`unknown step "${step}" (class | close | verdict)`);
  rejectUnknownFlags(argv, FORWARD_FLAGS[step]);
  return COMMANDS[step](pos, argv, output);
}
