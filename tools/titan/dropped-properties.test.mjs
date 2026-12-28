// tools/titan/dropped-properties.test.mjs — the converter-drop report.
//
// fixtures/dropped-properties/excerpt.json holds the real convert-log lines and
// the real converted components of five WPT tests in three sections, cut from a
// gate run. The test lays them out as a run folder (the run's own file names
// are gitignored, so they cannot be committed as they are).
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { parseConvertLog, attributeSection, readRun, compare, formatReport } from './dropped-properties.mjs';
import { corpusRunSections, corpusRunPresent } from './corpus-run.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const TOOL = path.join(HERE, 'dropped-properties.mjs');
const EXCERPT = JSON.parse(fs.readFileSync(path.join(HERE, 'fixtures', 'dropped-properties', 'excerpt.json'), 'utf8'));

// Write the excerpt (optionally edited) as <tmp>/sections/<sec>/{log,out/}.
function makeRun(t, edit = (x) => x) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'dropped-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  for (const [sec, { log, components }] of Object.entries(edit(structuredClone(EXCERPT)))) {
    const s = path.join(dir, 'sections', sec);
    fs.mkdirSync(path.join(s, 'out'), { recursive: true });
    fs.writeFileSync(path.join(s, 'gradle-convert.log'), `${log.join('\n')}\n`);
    fs.writeFileSync(path.join(s, 'out', 'tmpOutput.json'), JSON.stringify({ components }));
  }
  return dir;
}

const row = (report, table, key) => report.rows.find((r) => r.table === table && r.key === key);

test('each table gives its drop to the test that declared it', (t) => {
  const report = compare(readRun(makeRun(t)), null);
  // A: the gap shorthand name the converter does not know.
  assert.deepEqual(row(report, 'A', 'rule-color').tests, ['wpt__css-gaps__flex__flex-gap-decorations-019']);
  assert.deepEqual(row(report, 'A', 'text-decoration-inset').tests, ['wpt__css-text-decor__text-decoration-inset-001']);
  // B: a declaration dropped as invalid, on a child component of its test.
  assert.deepEqual(row(report, 'B', 'align-self: left').tests, ['wpt__css-grid__abspos__grid-abspos-staticpos-align-self-rtl-001']);
  // C: a value the converter kept only as Generic.
  assert.deepEqual(row(report, 'C', 'text-decoration-line: grammar-error').tests, ['wpt__css-text-decor__text-decoration-line-grammar-error-color-001']);
  assert.match(formatReport('r', undefined, report), /css-gaps\/flex__flex-gap-decorations-019/);
});

test('a log that does not line up with the document is refused, not guessed', (t) => {
  const { log, components } = EXCERPT['css-gaps'];
  // One component fewer: every later line would go to the wrong test.
  assert.throws(() => attributeSection('css-gaps', log.join('\n'), { components: components.slice(1) }), /do not line up/);
  // Same number of components, one property count off.
  const bad = structuredClone(components);
  bad[1].properties.pop();
  assert.throws(() => attributeSection('css-gaps', log.join('\n'), { components: bad }), /do not line up \(component /);
  // The CLI says so with exit 2 and prints no table.
  const dir = makeRun(t, (x) => { x['css-gaps'].components.pop(); return x; });
  const r = spawnSync(process.execPath, [TOOL, dir], { encoding: 'utf8' });
  assert.equal(r.status, 2);
  assert.equal(r.stdout, '');
  assert.match(r.stderr, /REFUSED — css-gaps/);
});

test('--since marks new rows, new tests and what stopped being dropped', (t) => {
  // The earlier run never dropped rule-color and did drop an extra property.
  const before = makeRun(t, (x) => {
    x['css-gaps'].log = x['css-gaps'].log.map((l) => l.replace('rule-color, rule-width, rule-style', 'rule-width, rule-style, old-prop'));
    return x;
  });
  const out = path.join(before, 'report.json');
  const r = spawnSync(process.execPath, [TOOL, makeRun(t), '--since', before, '--json', out], { encoding: 'utf8' });
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stdout, /NEW rule-color {2}\[1\] {2}css-gaps\/flex__flex-gap-decorations-019\*/);
  assert.doesNotMatch(r.stdout, /NEW rule-width/);
  assert.match(r.stdout, /no longer dropped since .*: 1 rows\n {2}A old-prop/);
  assert.equal(JSON.parse(fs.readFileSync(out, 'utf8')).rows.find((x) => x.key === 'rule-color').newRow, true);
});

test('shorthand parts and computed-value drops are table B', () => {
  // Line shapes of BorderExpander.kt, TextDecorationExpander.kt and
  // PropertiesParser.kt that the corpus does not reach today.
  const { blocks, trailing } = parseConvertLog([
    "[CSS Parser] border shorthand: unrecognised component 'wat' in '1px wat' — ignored",
    "[CSS Parser] 'color: attr(x)' is invalid at computed-value time — computes to `unset` — why",
    "[CSS Parser] Dropped invalid declaration 'background: attr(*|x)' — bad name (css-syntax-3 §2.2)",
    '[CSS Parser] Parsed 0 properties (0 generic)',
  ].join('\n'));
  assert.equal(trailing.length, 0);
  assert.deepEqual(blocks[0].drops, [['B', 'border: 1px wat (part ignored: wat)'], ['B', 'color: attr(x)'], ['B', 'background: attr(*|x)']]);
});

test('what `all` overrides is no drop, an invalid `all` is one', () => {
  const { blocks } = parseConvertLog([
    "[CSS Parser] 'all: revert' overrides background-color, border-top-color",   // AllShorthandReset.kt (wave 58)
    "[CSS Parser] 'all: attr(x)' is invalid at computed-value time — computes to `unset` — why",
    '[CSS Parser] Parsed 0 properties (0 generic)',
  ].join('\n'));
  assert.deepEqual(blocks, [{ count: 0, generic: 0, drops: [['B', 'all: attr(x)']] }]);
});

test('a shorthand that resets an earlier longhand is no drop', () => {
  const { blocks } = parseConvertLog([
    "[CSS Parser] 'background-position' takes the earlier 'background-position' back to its initial value (css-cascade-5 §2.2)", // ShorthandReset.kt
    '[CSS Parser] Parsed 1 properties (0 generic)',
  ].join('\n'));
  assert.deepEqual(blocks, [{ count: 1, generic: 0, drops: [] }]);
});

test('a value with line breaks is one entry and one row', () => {
  // Shaped like the one value the real log prints over several lines, the
  // background of css-images/cross-fade-target-alpha (read in full there, a drop here).
  const value = 'background: cross-fade(\n          10% linear-gradient(#e66465, #9198e5),\n\t10% red\n        )';
  const key = 'background: cross-fade( 10% linear-gradient(#e66465, #9198e5), 10% red )';
  const { blocks } = parseConvertLog([
    `[CSS Parser] Expanded '${value}' → background-image`,   // no drop
    `[CSS Parser] Dropped invalid declaration '${value}' (css-syntax-3 §2.2)`,
    `[CSS Parser] '${value}' is invalid at computed-value time — computes to \`unset\` — why`,
    `[CSS Parser] Expanded '${value}' → `,
    '[CSS Parser] Parsed 0 properties (0 generic)',
  ].join('\n'));
  assert.deepEqual(blocks, [{ count: 0, generic: 0, drops: [['B', key], ['B', key], ['B', key]] }]);
  // An entry that never ends may hide a drop, so it is refused.
  for (const next of ['[CSS Parser] Parsed 0 properties (0 generic)', '']) {
    assert.throws(() => parseConvertLog(`[CSS Parser] Dropped invalid declaration 'a: b(\n${next}`), /has no end/);
  }
  // Table C reads its value from the document; a line break or tab there must not split the row.
  const generic = { type: 'Generic', data: { propertyName: 'x', rawValue: 'a(\n\tb)' } };
  assert.deepEqual(attributeSection('s', '[CSS Parser] Parsed 1 properties (1 generic)',
    { components: [{ id: 'wpt__s__t__0', name: 'wpt__s__t__0', properties: [generic] }] }).map(([t, k]) => [t, k]), [['C', 'x: a( b)']]);
});

test('a run with no convert log is refused, not reported as clean', (t) => {
  const dir = makeRun(t, () => ({}));
  fs.mkdirSync(path.join(dir, 'sections'), { recursive: true });
  assert.throws(() => readRun(dir), /no section has a convert log/);
});

// Local only: the line-up rule must hold on every section of a real gate run.
test('corpus run of record: every section lines up', { skip: corpusRunPresent() ? false : 'the run of record is not on this machine' }, () => {
  const { sections, rows } = readRun(path.dirname(corpusRunSections()));
  assert.ok(sections >= 30, `${sections} sections`);
  assert.ok(rows.size > 0);
});
