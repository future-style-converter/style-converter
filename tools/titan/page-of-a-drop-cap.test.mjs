// tools/titan/page-of-a-drop-cap.test.mjs — what the reader asks Chrome on a page that first-fragment-bake.mjs wrote,
// and on one whose rules stand in a file of their own.
//
// Such a page is read from the rewritten source, but its container units were asked for in the page as it was authored:
// the places did not fit once a <template> stood in only one of the two. And an <svg> or a <math> had lost its name in
// the rewritten page, so an icon on a page with a drop cap was two empty boxes.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const root = mkdtempSync(join(tmpdir(), 'drop-cap-'));
process.env.WPT_DIR = root;                       // read when the modules load, so they are loaded after it
process.env.POST_LOAD_EXTRACT = '1';
const { extractFixture } = await import('./extract-fixture.mjs');
const { firstFragmentFixture } = await import('./first-fragment-bake.mjs');
const { closePostLoadBrowser, getBrowser } = await import('./post-load-extract.mjs');
let chrome = true;
try { await getBrowser(); } catch { chrome = false; }
const ready = chrome && existsSync(new URL('./wpt-buckets.json', import.meta.url));
after(async () => { await closePostLoadBrowser(); rmSync(root, { recursive: true, force: true }); });

test('live: container units, an icon and a formula on a page with a drop cap', { skip: ready ? false : 'no Chromium or no bucket index' }, async () => {
  mkdirSync(join(root, 'css', 'css-pseudo'), { recursive: true });
  const rel = 'css/css-pseudo/first-letter-005.html';          // a name of the corpus, the page is ours
  writeFileSync(join(root, rel), '<!DOCTYPE html><html><head><link rel="match" href="first-letter-005.html"><style>p::first-letter { color: red; font-size: 30px }'
    + ' .w { container-type: inline-size; width: 200px } p::first-line { color: green } .k { width: 50cqw; height: 9px }' // the browser's sizes are taken for a page with ::first-line
    + ' .a { anchor-name: --a; width: 60px } .t { position: absolute; position-anchor: --a; position-area: right; width: 8px }</style></head><body><template><p>off</p></template>'
    + '<div class="w"><div class="k"></div></div><p>Drop cap</p><div class="a">a</div><div class="t">t</div>'
    + '<svg width="9" height="9"><rect width="9" height="9"/></svg><math><mi>a</mi></math></body></html>');
  const { fixture } = await extractFixture(rel);
  const { status } = await firstFragmentFixture(fixture, rel);
  assert.equal(status, 'baked');
  const all = (list) => Object.values(list ?? {}).flatMap((c) => [c, ...all(c.children)]);
  const found = all(fixture.components);
  assert.equal(found.filter((c) => c._tag === 'svg' || c._tag === 'math').length, 2);
  assert.ok(found.some((c) => c.properties?.width === '100px'), 'half of 200px');
  assert.ok(found.some((c) => c.properties?.position === 'absolute' && parseFloat(c.properties.left) >= 60 && parseFloat(c.properties.top) > 9), 'beside its anchor');
});

test('live: container rules, units and anchors in a linked sheet', { skip: ready ? false : 'no Chromium or no bucket index' }, async () => {
  const rel = 'css/css-pseudo/first-letter-005.html';
  mkdirSync(join(root, 'css', 'css-pseudo'), { recursive: true });
  writeFileSync(join(root, 'css', 'css-pseudo', 'a.css'), '.a { anchor-name: --a; width: 60px } .t { position: absolute; position-anchor: --a; left: anchor(right); top: anchor(top) }'
    + ' .w { container-type: inline-size; width: 200px } @container (min-width: 100px) { .k { width: 50cqw } } @container (min-width: 300px) { .k { height: 5px } }');
  writeFileSync(join(root, rel), '<!DOCTYPE html><html><head><link rel="match" href="first-letter-005.html"><link rel="stylesheet" href="a.css"></head>'
    + '<body><div class="a">a</div><div class="t">t</div><div class="w"><div class="k">k</div></div></body></html>');
  const c = Object.values((await extractFixture(rel)).fixture.components);
  assert.deepEqual([c[1].properties.left, c[1].properties.top], ['60px', '0px']);
  assert.deepEqual(Object.values(c[2].children)[0].properties, { width: '100px' });
});
