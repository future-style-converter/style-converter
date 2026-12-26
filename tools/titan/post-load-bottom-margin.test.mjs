// tools/titan/post-load-bottom-margin.test.mjs — wave 58: a margin that comes out of an `auto` height.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { fixtureStem } from './safe-name.mjs';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture, staticPathsForHtml } from './post-load-extract.mjs';

after(() => closePostLoadBrowser());

const REL = 'css/filter-effects/backdrop-filter-edge-behavior.html';
test('corpus: the margin of a last paragraph stays under its container when the height is written', skipLive(REL), async () => {
  const { all } = await delivered(REL);
  const [, box, text] = all;                                   // body root, <div>, its <p>
  assert.deepEqual([text._tag, text.properties['margin-bottom']], ['p', '16px']);
  assert.deepEqual([box.properties.height, box.properties['margin-bottom']], ['60px', '16px']);
});

const TEXT = 'css/css-text-decor/text-decoration-color-recalc.html';
test('corpus: a paragraph of text keeps its own margin', skipLive(TEXT), async () => {
  const { all } = await delivered(TEXT);
  assert.equal(all.find((c) => c._tag === 'p').properties['margin-bottom'], '16px');
});

// No corpus test has these boxes, so the page is written here: the last child's margin comes out of a plain block only.
test('a box that holds the margin of its last child in gets none under it', skipLive(REL), async () => {
  const dir = mkdtempSync(join(tmpdir(), 'held-margin-'));
  try {
    const box = '<div><p>&nbsp;</p></div>';
    writeFileSync(join(dir, 'page.html'), `<!DOCTYPE html><style>p { height: 20px; margin: 0 0 30px }</style>
<body>${box}<section style="display: flex">${box}</section><section style="display: grid">${box}</section>
<section style="columns: 2">${box}</section></body>`);
    const wpt = process.env.WPT_DIR ?? fileURLToPath(new URL('../wpt', import.meta.url));
    const rel = relative(wpt, join(dir, 'page.html'));
    // The components the static pass would give: an empty one per element.
    const root = {};
    for (const { path } of (await staticPathsForHtml(readFileSync(join(dir, 'page.html'), 'utf8'), join(dir, 'page.html'))).paths) {
      let [map, id] = [root, fixtureStem(rel)];
      for (const i of path) { id += `__${i}`; map = (map[id] ??= { properties: {}, children: {} }).children; }
    }
    const { status, reason, records } = await postLoadAugmentFixture({ _wpt: {}, components: root }, rel);
    assert.equal(status, 'extracted', reason);
    const under = records.filter((r) => r.tag !== 'p').map((r) => `${r.tag} ${r.rect.height} ${r.styles['margin-bottom']}`);
    assert.deepEqual(under, ['div 20 30px', 'section 50 0px', 'div 50 0px', 'section 50 0px', 'div 50 0px', 'section 25 0px', 'div 20 30px']);
  } finally { rmSync(dir, { recursive: true, force: true }); }
});
