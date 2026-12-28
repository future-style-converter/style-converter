// Tests for walk-depth.mjs: one depth limit for every body walk, deep enough for the scored corpus, and never silent.
// Run: node --test tools/titan/walk-depth.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { BODY_WALK_MAX_DEPTH, cutElements, cutNote } from './walk-depth.mjs';
import { buildComponents, extractBodyTreeNested, parseCss, stripComments } from './extract-fixture.mjs';

/** The body of css-color/clip-opacity-out-of-flow.html, comments and unclosed yellow <div> included. */
const CLIP_OPACITY = `<!DOCTYPE html>
<div style="overflow: hidden; width: 250px; height: 250px; will-change:transform">
  <div style="overflow: hidden; width: 300px; height: 300px; transform: translateX(0)">
    <div style="overflow: hidden; width: 200px; height: 200px">
      <div style="width: 300px; height: 300px; background: red; opacity: 0.5">
        <div style="width: 400px; height: 400px; background: yellow">
        <!-- These out-of-flow positioned elements are not contained by the inner clip. -->
        <div style="position: absolute; width: 400px; height: 100px; background: blue"></div>
        <div style="position: fixed; width: 100px; height: 400px; background: green"></div>
      </div>
    </div>
  </div>
</div>`;

/** `n` nested <div id="dK">s around one leaf, the outermost being level 1. */
const nested = (n) => {
  let html = '';
  for (let level = 1; level <= n; level++) html += `<div id="d${level}">`;
  return `<body>${html}${'</div>'.repeat(n)}</body>`;
};
/** How many levels a tree has. */
const levels = (nodes) => (nodes.length ? 1 + Math.max(...nodes.map((n) => levels(n.children))) : 0);

test('css-color/clip-opacity-out-of-flow keeps the two out-of-flow boxes on its sixth level', () => {
  const built = buildComponents(stripComments(CLIP_OPACITY), parseCss(''), 'clip');
  const colours = [];
  const visit = (c) => {
    colours.push(c.properties['background'] ?? c.properties['background-color'] ?? '-');
    for (const k of Object.values(c.children ?? {})) visit(k);     // keyed by component id
  };
  for (const c of Object.values(built.components)) visit(c);
  // The first three boxes only clip; red and yellow are levels 4 and 5; blue and green were the lost ones.
  assert.deepEqual(colours, ['-', '-', '-', 'red', 'yellow', 'blue', 'green']);
});

test('a tree as deep as the limit is whole, one level more is cut and says so', () => {
  const whole = extractBodyTreeNested(nested(BODY_WALK_MAX_DEPTH));
  assert.equal(levels(whole), BODY_WALK_MAX_DEPTH);
  assert.deepEqual(cutElements(whole), []);
  assert.equal(cutNote(whole, 'x'), null);

  const cut = extractBodyTreeNested(nested(BODY_WALK_MAX_DEPTH + 1));
  assert.equal(levels(cut), BODY_WALK_MAX_DEPTH);
  assert.deepEqual(cutElements(cut), [Array(BODY_WALK_MAX_DEPTH).fill('div').join('>')]);
  assert.ok(cutNote(cut, 'deep-001').startsWith(`[walk-depth] deep-001: content below level ${BODY_WALK_MAX_DEPTH} is not extracted`));
});

test('text that an element takes over from a plain inline child is no loss at the limit', () => {
  const html = nested(BODY_WALK_MAX_DEPTH).replace('</div>', 'one <b>two</b></div>');
  // With inline merging on, the innermost box carries "one two" itself …
  const merged = extractBodyTreeNested(html, BODY_WALK_MAX_DEPTH, { styledTags: new Set() });
  assert.deepEqual(cutElements(merged), []);
  // … and without it the <b> would have been a component of its own, so it is lost.
  assert.equal(cutElements(extractBodyTreeNested(html)).length, 1);
});

test('buildComponents logs a document that is deeper than the limit', () => {
  const lines = [];
  const warn = console.warn;
  console.warn = (line) => lines.push(line);
  try {
    buildComponents(nested(BODY_WALK_MAX_DEPTH + 3), parseCss(''), 'deep-002');
    buildComponents(nested(BODY_WALK_MAX_DEPTH), parseCss(''), 'fits-001');
  } finally { console.warn = warn; }
  assert.equal(lines.length, 1);
  assert.match(lines[0], /deep-002/);
});

test('every walker takes the limit from this module', () => {
  // The browser walkers cannot be run here, so their source is read: a literal number would let the walks drift apart,
  // and the only symptom would be a page that quietly stays without its browser facts.
  for (const file of ['extract-fixture.mjs', 'post-load-extract.mjs', 'bidi-bake.mjs', 'post-load-own-text.mjs']) {
    const source = readFileSync(new URL(file, import.meta.url), 'utf8');
    assert.match(source, /BODY_WALK_MAX_DEPTH/, file);
    assert.doesNotMatch(source, /maxDepth: *\d|extractBodyTreeNested\([a-zA-Z]+, *\d/, file);
  }
});

test('a page of thirty wrappers keeps its innermost words, and levels do not multiply the work (wave 60)', () => {
  assert.equal(BODY_WALK_MAX_DEPTH, 512);                                    // where Chrome's parser stops nesting too
  // At every level a phrase stands beside the next box: the sentence that once made the walk read each level twice.
  const deep = (n) => `<body>${'<div><p>Say <b>this</b> now</p>'.repeat(n)}<p>Bottom</p>${'</div>'.repeat(n)}</body>`;
  const started = performance.now();
  for (const n of [30, 60]) {
    const text = JSON.stringify(buildComponents(deep(n), parseCss('b { color: red }'), 'deep').components);
    assert.ok(text.includes('"_text":"Bottom"'), `${n} levels`);
  }
  assert.ok(performance.now() - started < 20_000, 'twice the work per level would never end');
});
