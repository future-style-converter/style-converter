// tools/titan/shadow-flatten.test.mjs — pins for the wave-56 shadow-tree pass.
//
// The pure half runs everywhere. The live half opens real corpus tests in the
// headless browser the extraction itself uses, so it needs the (gitignored)
// WPT checkout and bucket index and is skipped where they are absent.

import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { shadowFlattenTrigger, anonymousBlocks, flattenLivePage, shadowFlattenFixture } from './shadow-flatten.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { bakeCounterStyles } from './counter-style-bake.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const CS = 'css/css-counter-styles/counter-style-at-rule';
const live = { skip: existsSync(join(WPT, CS)) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present' };
after(() => closePostLoadBrowser());               // one browser for the file

/** One corpus test → the body text of its flat document. */
async function flatBody(rel) {
  const flat = await flattenLivePage(join(WPT, rel));
  assert.equal(flat.reason, undefined, `${rel} must flatten`);
  return flat.html.slice(flat.html.indexOf('<body'));
}
/** One corpus test → the fixture after the pass, plus the pass's outcome. */
async function flatFixture(rel) {
  const { fixture } = await extractFixture(rel);
  const outcome = await shadowFlattenFixture(fixture, rel);
  return { fixture, outcome };
}

test('trigger: only a page that builds a shadow tree; declarative closed roots and view transitions are refused by name', () => {
  assert.equal(shadowFlattenTrigger('<div id=a></div><template><p></template>'), null);
  assert.equal(shadowFlattenTrigger('<!-- host.attachShadow({mode:"open"}) --><div></div>'), null);
  assert.deepEqual(shadowFlattenTrigger('<div><template shadowrootmode=open></template></div>'), { decline: null });
  assert.deepEqual(shadowFlattenTrigger('<script>h.attachShadow({mode: "open"})</script>'), { decline: null });
  assert.deepEqual(shadowFlattenTrigger("<script>h.attachShadow({mode: 'closed'})</script>"), { decline: null }, 'a scripted closed root is remembered and read');
  assert.deepEqual(shadowFlattenTrigger('<div><template shadowrootmode="closed"></template></div>'), { decline: 'closed-shadow-root' });
  assert.equal(shadowFlattenTrigger('<script>h.attachShadow({mode:"open"}); document.startViewTransition()</script>').decline, 'view-transition');
  assert.equal(shadowFlattenTrigger('<script>h.attachShadow({mode:"open"}); d.showModal()</script>').decline, 'top-layer-undeliverable');
});

test('anonymous block: text beside inline elements is boxed only next to a block', () => {
  const el = (display) => ({ tag: 'x', style: { display }, children: [] });
  const [p, span] = [el('block'), el('inline')];
  const boxed = anonymousBlocks([p, '\n', 'two', ' ', span, p]);
  assert.deepEqual(boxed.map((c) => c.tag), ['x', 'div', 'x']);
  assert.deepEqual(boxed[1].children, ['\n', 'two', ' ', span]);
  // No block sibling, no element beside the text, or no real text: untouched.
  for (const same of [['two', span], [p, 'two', p], [p, '\n', span, '\n', p]]) assert.deepEqual(anonymousBlocks(same), same);
});

test('live: a scripted shadow tree reaches the components with its own colours', live, async () => {
  const { fixture, outcome } = await flatFixture('css/selectors/invalidation/nth-child-in-shadow-root.html');
  assert.equal(outcome.status, 'flattened');
  assert.equal(fixture._wpt.structureExtracted, true);
  const kids = Object.values(Object.values(fixture.components)[0].children);
  assert.deepEqual(kids.map((k) => [k._text, k.properties.color]),
    [['Should be green', 'rgb(0, 128, 0)'], ['Should be red', 'rgb(255, 0, 0)']]);
});

test('live: a shadow <style> no longer styles the document (scope-implicit-006)', live, async () => {
  const rel = 'css/css-cascade/scope-implicit-006-print.html';
  const before = JSON.stringify((await extractFixture(rel)).fixture.components);
  assert.match(before, /"background":"red"/, 'the static reading this pass replaces');
  const after6 = JSON.stringify((await flatFixture(rel)).fixture.components);
  assert.match(after6, /"background-color":"rgb\(0, 128, 0\)"/);
  assert.doesNotMatch(after6, /red|255, 0, 0/);
  assert.doesNotMatch(after6, /"100px","height":"100px"\}/, 'the empty host is not a 100x100 stand-in');
});

test('live: @counter-style names are resolved per tree (override, part, fallback)', live, async () => {
  const markers = async (name) => {
    const { fixture, outcome } = await flatFixture(`${CS}/${name}.html`);
    assert.equal(bakeCounterStyles(fixture, outcome.html).status, 'baked');
    return [...JSON.stringify(fixture.components).matchAll(/"_markerText":"([^"]*)"/g)].map((m) => m[1]).join('');
  };
  assert.equal(await markers('access-from-shadow-dom'), 'A.B.C.');
  // The outer ::part() rule names the OUTER `foo`, not the shadow tree's.
  assert.equal(await markers('shadow-dom-part'), 'A.B.C.');
  assert.equal(await markers('override-in-shadow-dom'), 'A.B.C.D.E.F.G.H.I.');
  assert.equal(await markers('fallbacks-in-shadow-dom'), 'A.B.C.X.Y.Z.');
});

test('live: a closed root is drawn like an open one (lang-pseudo-class-across-shadow-boundaries)', live, async () => {
  const body = await flatBody('css/selectors/i18n/lang-pseudo-class-across-shadow-boundaries.html');
  // Four hosts, four green strips. The second is painted by the shadow sheet:
  // reading only light children left its transparent `<div>` in that place.
  assert.equal(body.match(/background-color: rgb\(0, 128, 0\)/g)?.length, 4);
  assert.match(body, /<div id="host2"[^>]*><div style="[^"]*background-color: rgb\(0, 128, 0\)/);
  assert.doesNotMatch(body, /255, 0, 0/);
});

test('live: slots are replaced by their nodes, in slot order, with generated content', live, async () => {
  const { fixture } = await flatFixture('css/css-lists/counter-list-item-slot-order.html');
  const s = JSON.stringify(fixture.components);
  assert.deepEqual([...s.matchAll(/"_text":"([^"]*)"/g)].map((m) => m[1]), ['1 ', 'One', '2 ', 'Two', '2.1 ', 'Two Point One']);
  assert.doesNotMatch(s, /slot"/);
});

test('live: a display:contents host gives its text to the line it sits on', live, async () => {
  const body = await flatBody('css/css-display/display-contents-shadow-host-whitespace.html');
  assert.match(body, /<div>\s*two <span>words<\/span>\s*<\/div>/);
});

test('live: visited links carry the colours the page paints, underline included', live, async () => {
  const body = await flatBody('css/css-cascade/scope-visited.html');
  assert.match(body, /<a id="visited" href="" style="background-color: rgb\(255, 127, 80\); color: rgb\(85, 26, 139\);">/);
  assert.match(body, /<a id="unvisited" href="x" style="background-color: rgb\(135, 206, 235\);">/);
});

test('live: a value that cannot be pinned refuses the page and leaves the fixture alone', live, async () => {
  const rel = 'css/css-anchor-position/pseudo-element-with-slotted-anchor.html';
  const plain = JSON.stringify((await extractFixture(rel)).fixture);
  const { fixture, outcome } = await flatFixture(rel);
  assert.equal(outcome.status, 'bailed');
  assert.match(outcome.reason, /^unpinned/);
  assert.equal(JSON.stringify(fixture), plain);
});

test('live: the decoration line of a shadow tree is pinned as its longhands (propagation-shadow)', live, async () => {
  const body = await flatBody('css/css-text-decor/text-decoration-propagation-shadow.html');
  assert.match(body, /text-decoration-line: underline;/);
  assert.doesNotMatch(body, /text-decoration: /, 'the shorthand would overwrite them');
});

test('CLI: the counter bake reads the flat source', () => {
  // The other two CLI gates are driven for real in shadow-flatten-synthetic.
  const src = readFileSync(join(HERE, 'extract-fixture.mjs'), 'utf8');
  assert.match(src, /flattened \? flat\.html : await readTestSource\(rel\)/);
});
