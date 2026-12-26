// tools/titan/inline-only-runs.test.mjs — inline children without text of the parent between them (wave 58).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { extractFixture } from './extract-fixture.mjs';
import { markInlineOnlyParents } from './inline-only-runs.mjs';

const kid = (over = {}) => ({ properties: {}, _text: 'x', _tag: 'span', ...over });
const spaced = (over = {}) => kid({ _role: 'ws-after', ...over });
/** The `_runs` a parent of `children` gets. */
function runs(children, parent = {}) {
  const cmp = { properties: {}, children, ...parent };
  markInlineOnlyParents({ cmp });
  return cmp._runs;
}

test('two inline boxes share a line, with a space only where the source has one', () => {
  assert.deepEqual(runs({ a: spaced({ _tag: 'sub' }), b: kid({ _tag: 'sup' }) }), [{ child: 'a' }, { text: ' ' }, { child: 'b' }]);
  assert.deepEqual(runs({ a: kid(), b: kid() }), [{ child: 'a' }, { child: 'b' }]);
  assert.deepEqual(runs({ a: kid(), b: spaced() }), [{ child: 'a' }, { child: 'b' }]); // nothing follows b
});

test('a child that is not a text box in the line keeps the old shape', () => {
  for (const other of [{ _tag: 'div' }, { _tag: 'br', _role: 'line-break', _text: undefined }, { _text: '' },
    { properties: { display: 'inline-block' } }, { properties: { float: 'left' } },
    { properties: { position: 'absolute' } }, { children: { c: kid() } }, { _pseudo: { before: {} } }]) {
    assert.equal(runs({ a: spaced(), b: kid(other) }), undefined, JSON.stringify(other));
  }
  assert.equal(runs({ a: kid() }), undefined);
});

test('a parent that lays its children out itself, or keeps white space, is left alone', () => {
  const children = () => ({ a: spaced(), b: kid() });
  assert.equal(runs(children(), { properties: { display: 'flex' } }), undefined);
  assert.equal(runs(children(), { properties: { display: 'inline-grid' } }), undefined);
  assert.equal(runs(children(), { properties: { 'white-space': 'pre-wrap' } }), undefined);
  assert.equal(runs(children(), { _pseudo: { before: { _text: '1' } } }), undefined);
  // Inherited: the parent itself says nothing.
  const pre = { properties: { 'white-space': 'pre' }, children: { cmp: { properties: {}, children: children() } } };
  assert.equal(markInlineOnlyParents({ pre }), 0);
});

// The real page. The pass itself sits in the extractor's command line, which writes files.
const HERE = dirname(fileURLToPath(import.meta.url));
const TEST = 'css/css-text-decor/text-decoration-color.html';
const ready = existsSync(join(process.env.WPT_DIR ?? join(HERE, '../wpt'), TEST));
test('corpus: text-decoration-color keeps its <sub> and <sup> on one line', { skip: !ready }, async () => {
  assert.match(readFileSync(join(HERE, 'extract-fixture.mjs'), 'utf8'), /= markInlineOnlyParents\(result\.fixture\.components\);/);
  const { fixture } = await extractFixture(TEST);
  assert.equal(markInlineOnlyParents(fixture.components), 1);
  const [span] = Object.values(Object.values(fixture.components)[9].children);
  assert.deepEqual(Object.values(span.children).map((c) => c._tag), ['sub', 'sup']);
  const [sub, sup] = Object.keys(span.children);
  assert.deepEqual(span._runs, [{ child: sub }, { text: ' ' }, { child: sup }]);
});
