#!/usr/bin/env node
// tools/titan/dropped-properties.mjs — what the converter threw away, per test, for one gate run.
//
// Why this file exists: a declaration the converter cannot read never reaches a
// runtime, and the picture can still score as passing (a missing gap rule or
// error underline is a few pixels). The only trace is the convert log, which
// names the property but not the test. This tool gives each log line back to
// its test and prints three tables, so each opening run shows what is new.
//
//   node tools/titan/dropped-properties.mjs <run> [--since <run>] [--json <out>] [--runs-root <dir>]
//
//   A  properties removed by name (the converter does not know the name)
//   B  declarations dropped, whole or in part (invalid CSS, or a shorthand
//      part the expander did not recognise)
//   C  values not understood (kept on the wire as `Generic`; most readers skip them)
//
// With --since, a test that was not in that row of the earlier run is marked
// with '*', and a row the earlier run did not have at all is marked NEW.
//
// Exit codes: 0 printed; 2 refused (no run, no log, or the log and the
// document do not line up, in which case no line can be given to a test).
import fs from 'node:fs';
import path from 'node:path';
import { UsageError, requireRun, takeFlag, positionals, runsRootFromArgs, runMain, isMain } from './gate-common.mjs';
// The one rule that says which test a flattened component belongs to.
import { testKeyOf } from './split-combined-ir.mjs';

export const USAGE = 'usage: dropped-properties.mjs <run> [--since <run>] [--json <out.json>] [--runs-root <dir>]';

// The three tables, in print order.
export const TABLES = { A: 'removed by name', B: 'dropped declaration', C: 'value not understood (Generic)' };

// The converter's log lines this tool reads. Each one is printed by
// PropertiesParser.kt (the last two by the two shorthand expanders) BEFORE the
// "Parsed N" line that closes the same declaration block.
const PARSED = /^\[CSS Parser\] Parsed (\d+) properties \((\d+) generic\)$/;
const REMOVED = /^\[CSS Parser\] Removed invalid properties: (.+)$/;
// The value is printed as the author wrote it, line breaks included, so these
// four match across lines (the `s` flag) on an entry logEntries put together.
const DROPPED = /^\[CSS Parser\] Dropped invalid declaration '(.*)' (?:\(css-syntax|— )/s;
const COMPUTED = /^\[CSS Parser\] '(.*)' is invalid at computed-value time/s;
const PARTIAL = /^\[CSS Parser\] (\S+) shorthand: unrecognised component '(.*)' in '(.*)' — ignored$/s;
const EMPTIED = /^\[CSS Parser\] Expanded '(.*)' → *$/s;
// Each entry that holds a value: how it starts, and what it holds once whole.
const VALUED = [
  [/^\[CSS Parser\] Dropped invalid declaration '/, DROPPED],
  // `all: revert` beats the declarations before it (css-cascade-4 §3.2): no drop, so no row. `all: attr(x)` can be one.
  [/^\[CSS Parser\] 'all: /, /' (?:overrides |is invalid at computed-value time)/s],
  // A shorthand that resets a longhand written before it (wave 60) drops nothing the page still says.
  [/^\[CSS Parser\] '[\w-]+' takes the earlier '/, / back to its initial value/],
  [/^\[CSS Parser\] '/, COMPUTED],
  [/^\[CSS Parser\] \S+ shorthand: unrecognised component '/, PARTIAL],
  [/^\[CSS Parser\] Expanded '/, /' → /],              // whole with or without longhands behind the arrow
];

/**
 * The log as entries. An entry whose value has line breaks is put back
 * together; one that never becomes whole is refused, because it may be a drop.
 */
function logEntries(text) {
  const entries = [];
  let whole = null;                                    // what the open entry still waits for
  for (const line of String(text).split('\n')) {
    if (whole && !line.startsWith('[CSS Parser]')) entries[entries.length - 1] += `\n${line}`;
    else if (whole) break;                             // the next entry began: refused below
    else { entries.push(line); whole = VALUED.find(([start]) => start.test(line))?.[1] ?? null; }
    if (whole?.test(entries.at(-1))) whole = null;
  }
  if (whole) throw new UsageError(`a convert log entry has no end: ${JSON.stringify(entries.at(-1).slice(0, 120))}`);
  return entries;
}

/** A row key on one line: the rows are printed one per line and split at a tab. */
const oneLine = (key) => key.replace(/\s+/g, ' ').trim();

/**
 * Cut a convert log into one block per "Parsed N" line: the drops seen since
 * the previous one, plus the two counts the converter reported.
 */
export function parseConvertLog(text) {
  const blocks = [];
  let drops = [];                                      // drops of the block being read
  for (const line of logEntries(text)) {
    let m;
    if ((m = PARSED.exec(line))) {                     // closes the block
      blocks.push({ count: Number(m[1]), generic: Number(m[2]), drops });
      drops = [];
    } else if ((m = REMOVED.exec(line))) {             // names only: the values are not logged
      for (const name of m[1].split(', ')) drops.push(['A', name]);
    } else if ((m = DROPPED.exec(line)) || (m = COMPUTED.exec(line))) {
      drops.push(['B', oneLine(m[1])]);
    } else if ((m = PARTIAL.exec(line))) {             // the rest of the shorthand survived
      drops.push(['B', oneLine(`${m[1]}: ${m[3]} (part ignored: ${m[2]})`)]);
    } else if ((m = EMPTIED.exec(line))) {             // a shorthand that produced nothing
      drops.push(['B', oneLine(m[1])]);
    }
  }
  // Drops after the last "Parsed" line belong to no component: never silent.
  return { blocks, trailing: drops };
}

/**
 * Give one section's drops to its tests. The n-th block belongs to the n-th
 * component of the converted document. That only holds while every component
 * printed exactly one block, so both counts are checked for EVERY component
 * and any difference refuses the whole run.
 * Returns [table, key, test] triples.
 */
export function attributeSection(section, logText, doc) {
  const { blocks, trailing } = parseConvertLog(logText);
  const components = doc.components ?? [];
  const refuse = (why) => { throw new UsageError(`${section}: the convert log and the document do not line up (${why}); no drop can be given to a test`); };
  if (blocks.length !== components.length) refuse(`${blocks.length} "Parsed" lines, ${components.length} components`);
  if (trailing.length) refuse(`${trailing.length} drop lines after the last "Parsed" line`);
  const byId = new Map(components.map((c) => [c.id, c]));
  const out = [];
  components.forEach((c, i) => {
    const props = c.properties ?? [];
    const generic = props.filter((p) => p.type === 'Generic');
    const b = blocks[i];
    if (b.count !== props.length || b.generic !== generic.length) {
      refuse(`component ${c.id}: log says ${b.count} properties (${b.generic} generic), document has ${props.length} (${generic.length})`);
    }
    const test = testKeyOf(c, byId);                   // wpt__<section>__<stem>
    for (const [table, key] of b.drops) out.push([table, key, test]);
    // Table C comes from the document itself: it carries the value, the log does not.
    for (const p of generic) out.push(['C', oneLine(`${p.data?.propertyName}: ${p.data?.rawValue}`), test]);
  });
  return out;
}

/** Every drop of a run, as a Map "table\tkey" → sorted test list. */
export function readRun(runDir) {
  const root = path.join(runDir, 'sections');
  const rows = new Map();
  let read = 0;
  for (const section of fs.readdirSync(root).sort()) {
    const log = path.join(root, section, 'gradle-convert.log');
    const json = path.join(root, section, 'out', 'tmpOutput.json');
    const have = [log, json].filter((f) => fs.existsSync(f));
    if (have.length === 0) continue;                   // a folder that never converted
    if (have.length === 1) throw new UsageError(`${section}: has ${path.basename(have[0])} but not its partner`);
    read++;
    const triples = attributeSection(section, fs.readFileSync(log, 'utf8'), JSON.parse(fs.readFileSync(json, 'utf8')));
    for (const [table, key, test] of triples) {
      const id = `${table}\t${key}`;
      if (!rows.has(id)) rows.set(id, new Set());
      rows.get(id).add(test);                          // a test counts once per row
    }
  }
  // An empty table from a run nobody converted would read as "nothing dropped".
  if (read === 0) throw new UsageError(`${root}: no section has a convert log`);
  return { sections: read, rows: new Map([...rows].map(([k, v]) => [k, [...v].sort()])) };
}

/** Join a run with the run before it (null: nothing is marked). */
export function compare(now, before) {
  const rows = [...now.rows].map(([id, tests]) => {
    const [table, key] = id.split('\t');
    const old = before?.rows.get(id);
    return { table, key, tests, newRow: !!before && !old, newTests: before ? tests.filter((t) => !old?.includes(t)) : [] };
  });
  // Tables in order; inside a table the widest reach first, then by name.
  rows.sort((a, b) => a.table.localeCompare(b.table) || b.tests.length - a.tests.length || a.key.localeCompare(b.key));
  // What the earlier run dropped and this one no longer does.
  const gone = [];
  for (const [id, tests] of before?.rows ?? []) {
    const left = tests.filter((t) => !now.rows.get(id)?.includes(t));
    if (left.length) { const [table, key] = id.split('\t'); gone.push({ table, key, tests: left }); }
  }
  return { rows, gone };
}

// "wpt__css-gaps__x" → "css-gaps/x": shorter, and still names the test.
const short = (t) => t.replace(/^wpt__([^_]+)__/, '$1/');

/** The printed report. */
export function formatReport(run, since, { rows, gone }) {
  const out = [`Dropped by the converter: ${run}${since ? ` (marked against ${since})` : ''}`];
  for (const [table, title] of Object.entries(TABLES)) {
    const mine = rows.filter((r) => r.table === table);
    out.push('', `${table}. ${title}: ${mine.length} rows`);
    for (const r of mine) {
      const names = r.tests.map((t) => short(t) + (r.newTests.includes(t) ? '*' : ''));
      out.push(`  ${r.newRow ? 'NEW ' : ''}${r.key}  [${r.tests.length}]  ${names.join(' ')}`);
    }
  }
  if (since) {
    out.push('', `no longer dropped since ${since}: ${gone.length} rows`);
    for (const g of gone) out.push(`  ${g.table} ${g.key}  [${g.tests.length}]  ${g.tests.map(short).join(' ')}`);
  }
  return `${out.join('\n')}\n`;
}

export function main(argv) {
  const known = ['--since', '--json', '--runs-root'];
  const unknown = argv.find((a) => a.startsWith('--') && !known.includes(a));
  if (unknown) throw new UsageError(`unknown flag ${unknown}`);
  const args = positionals(argv, known);
  if (args.length !== 1) throw new UsageError(`give exactly one run, got ${args.length}`);
  const opts = { runsRoot: runsRootFromArgs(argv) };
  const since = takeFlag(argv, '--since');
  const json = takeFlag(argv, '--json');
  const now = readRun(requireRun(args[0], opts));
  const before = since ? readRun(requireRun(since, opts)) : null;
  const report = compare(now, before);
  // The record is written before the print, so a closed pipe cannot lose it.
  if (json) fs.writeFileSync(json, `${JSON.stringify({ run: args[0], since: since ?? null, sections: now.sections, ...report }, null, 1)}\n`);
  process.stdout.write(formatReport(args[0], since, report));
  return 0;
}

// exitCode, not exit(): exit() drops queued stdout and cuts a piped report.
if (isMain(import.meta.url)) process.exitCode = runMain(main, process.argv.slice(2), USAGE);
