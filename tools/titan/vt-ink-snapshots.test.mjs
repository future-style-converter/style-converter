// tools/titan/vt-ink-snapshots.test.mjs — wave 56 L3 U2: snapshots whose ink
// leaves their box are measured in place and shipped as exact flat rectangles.
//
// Pure pins first (they run everywhere), then real drives of the corpus tests
// in the bake's own headless browser; tools/wpt and wpt-buckets.json are
// gitignored, so the drives skip on a checkout without them.

import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { PNG } from 'pngjs';
import puppeteer from 'puppeteer';

import { flatRects, placedOrigin, inkSolve, solveInk, VT_INK_MAX_RECTS } from './vt-ink-snapshots.mjs';
import {
  parseUsedMatrix, snapshotBoxes, isolationCss, viewTransitionBakeFixture,
  closeViewTransitionBakeBrowser, shootViewport, VT_PAINT_EPSILON, VT_COLOR_TOLERANCE,
} from './view-transition-bake.mjs';
import { BROWSER_LAUNCH_ARGS } from './capture-browser-ref.mjs';
import { extractFixture } from './extract-fixture.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));
const WPT = process.env.WPT_DIR ?? join(__dirname, '..', 'wpt');   // the module's own corpus rule
const DIR = 'css/css-view-transitions';
const have = (name) => existsSync(join(__dirname, 'wpt-buckets.json'))
  && existsSync(join(WPT, DIR, `${name}.html`));
const TOL = { paintEpsilon: VT_PAINT_EPSILON, colourTolerance: VT_COLOR_TOLERANCE };
const BLUE = [0, 0, 255, 1], GREEN = [0, 128, 0, 1];

after(async () => { await closeViewTransitionBakeBrowser(); });   // or the process never ends

/** The two composites the browser would give for `paint(x, y)` → [r,g,b,a]|null. */
function shots(w, h, paint) {
  return [0, 255].map((bg) => {
    const png = new PNG({ width: w, height: h });
    for (let i = 0; i < w * h; i++) {
      const [r, g, b, a] = paint(i % w, Math.floor(i / w)) ?? [0, 0, 0, 0];
      [r, g, b].forEach((v, ch) => { png.data[i * 4 + ch] = Math.round(a * v + (1 - a) * bg); });
      png.data[i * 4 + 3] = 255;
    }
    return PNG.sync.write(png);
  });
}
const inside = (x, y, rx, ry, rw, rh) => x >= rx && x < rx + rw && y >= ry && y < ry + rh;

test('flatRects: a bordered box is five rectangles that tile it without overlap', () => {
  const out = flatRects(...shots(40, 40, (x, y) => (
    inside(x, y, 5, 5, 20, 20) ? BLUE : inside(x, y, 0, 0, 30, 30) ? GREEN : null)), TOL);
  assert.equal(out.rects.length, 5);
  assert.equal(out.rects.reduce((n, r) => n + r.rect.w * r.rect.h, 0), 900);   // 30 x 30, once each
  assert.deepEqual(out.rects.find((r) => r.rgba.b === 255).rect, { x: 5, y: 5, w: 20, h: 20 });
  assert.equal(out.coversAll, false);
});

test('flatRects: two separate boxes stay two, and a see-through colour keeps its alpha', () => {
  const out = flatRects(...shots(40, 40, (x, y) => (
    inside(x, y, 0, 0, 10, 10) ? BLUE : inside(x, y, 20, 20, 4, 4) ? [0, 128, 0, 0.5] : null)), TOL);
  assert.deepEqual(out.rects.map((r) => r.rect), [{ x: 0, y: 0, w: 10, h: 10 }, { x: 20, y: 20, w: 4, h: 4 }]);
  assert.equal(out.rects[1].rgba.a, 0.5);
});

test('flatRects: a gradient, a diagonal and one stray pixel too many are refused, never rounded off', () => {
  const grad = shots(40, 40, (x) => [x * 6, 0, 0, 1]);
  const diagonal = shots(40, 40, (x, y) => (x > y ? BLUE : GREEN));
  for (const s of [grad, diagonal]) assert.match(flatRects(...s, TOL).error, /flat rectangles/);
  // Dots: exactly the cap passes, one more is refused — ink is never dropped.
  const dots = (n) => shots(60, 4, (x, y) => (y === 0 && x % 4 === 0 && x / 4 < n ? BLUE : null));
  assert.equal(flatRects(...dots(VT_INK_MAX_RECTS), TOL).rects.length, VT_INK_MAX_RECTS);
  assert.ok(flatRects(...dots(VT_INK_MAX_RECTS + 1), TOL).error);
});

test('placedOrigin: only a pure shift can be undone by subtraction', () => {
  const at = (transform) => placedOrigin({ left: '3px', top: '0px', transform }, parseUsedMatrix);
  assert.deepEqual(at('matrix(1, 0, 0, 1, 8, 108)'), { x: 11, y: 108 });
  assert.deepEqual(at('none'), { x: 3, y: 0 });
  for (const t of ['matrix(2, 0, 0, 3, 0, 0)', 'matrix(0, 1, -1, 0, 0, 0)',
                   'matrix3d(1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1)', 'garbage']) {
    assert.equal(at(t), null, t);
  }
});

test('inkSolve: coordinates become the group\'s own, and snapshotBoxes ships them as measured', () => {
  const measured = flatRects(...shots(40, 40, (x, y) => (inside(x, y, 6, 12, 10, 5) ? GREEN : null)), TOL);
  const s = inkSolve(measured, { x: 10, y: 10 });
  // Ink left of the group's box is a negative left, which a crop would lose.
  assert.deepEqual(snapshotBoxes(s), [{ rect: { x: -4, y: 2, w: 10, h: 5 }, rgba: { r: 0, g: 128, b: 0, a: 1 } }]);
  assert.deepEqual(snapshotBoxes(inkSolve({ rects: [] }, { x: 0, y: 0 })), []);   // nothing painted, no box
});

/** solveInk over one failed 10x10 group at the origin, with chosen pictures. */
function solveOne(paint, over = {}) {
  const group = { name: 'a', documentIndex: 1, left: '0px', top: '0px', transform: 'none', width: '10px', height: '10px', ...over.group };
  return solveInk({
    walk: { groups: [group, ...(over.others ?? [])] },
    wanted: over.wanted ?? [{ name: 'a', which: 'old' }], solved: { 'a|old': { error: 'overflow' } },
    crossFade: over.crossFade ?? [], viewport: { width: 40, height: 40 }, parseUsedMatrix,
    shoot: async () => shots(40, 40, paint), tolerances: TOL,
  });
}

test('solveInk: a fully painted picture is an un-isolated page unless the group covers the viewport', async () => {
  const dirty = await solveOne(() => GREEN);
  assert.match(dirty.bail, /not isolated/);
  assert.equal(dirty.dirty, true);                        // the picture's fault: drive again
  // A bail that is the page's own fault must not cost a second drive.
  assert.equal((await solveOne((x) => [x * 6, 0, 0, 1])).dirty, undefined);
  const big = await solveOne(() => GREEN, { group: { width: '40px', height: '40px' } });
  assert.deepEqual(big.solved['a|old'].flat.map((f) => f.rect), [{ x: 0, y: 0, w: 40, h: 40 }]);
});

test('solveInk: two separate leaves and a group without a position beside others are refused', async () => {
  const small = (x, y) => (x < 4 && y < 4 ? GREEN : null);
  const both = [{ name: 'a', which: 'old' }, { name: 'a', which: 'new' }];
  assert.match((await solveOne(small, { wanted: both })).bail, /paints both leaves/);
  assert.ok((await solveOne(small, { wanted: both, crossFade: ['a'] })).solved['a|new'].flat);
  const beside = { wanted: [both[0], { name: 'b', which: 'old' }], others: [{ name: 'b', documentIndex: -1 }] };
  assert.match((await solveOne(small, beside)).bail, /without a document position/);
});

test('isolationCss: a null offset leaves the group in place; the default still pins it at the origin', () => {
  const group = (css) => css.match(/::view-transition-group\(a\) \{[^}]*\}/)[0];
  assert.doesNotMatch(group(isolationCss('a', 'old', '#000000', null)), /transform|left: 0|top: 0/);
  assert.match(group(isolationCss('a', 'old', '#000000')), /translate\(0px, 0px\) !important;\s+left: 0 !important/);
});

test('wiring: an un-isolated ink picture reaches the re-drive loop, and every picture is the safe one', () => {
  const src = readFileSync(join(__dirname, 'view-transition-bake.mjs'), 'utf8');
  assert.match(src, /dirtyProbe: ink\?\.dirty \? ink\.bail : null,/);
  // One screenshot CALL in the module: the one inside shootViewport.
  assert.equal(src.match(/return page\.screenshot\(|await page\.screenshot\(/g).length, 1);
});

test('shootViewport: photographing never resizes the page, so it never ends a view transition', { skip: !have('class-specificity') }, async () => {
  const browser = await puppeteer.launch({ headless: 'new', args: BROWSER_LAUNCH_ARGS });
  try {
    const page = await browser.newPage();
    await page.setViewport({ width: 358, height: 568, deviceScaleFactor: 1 });
    await page.setContent(`<!DOCTYPE html><style>::view-transition-group(*) { animation-duration: 300s }</style>
      <div style="width:50px;height:50px;background:grey;view-transition-name:box"></div>`);
    await page.evaluate(async () => {
      window.resizes = 0;
      addEventListener('resize', () => { window.resizes++; });
      await document.startViewTransition().ready;
      // setViewport's own resize event may still be on its way: let it pass first.
      await new Promise((r) => setTimeout(r, 200));
      window.resizes = 0;
    });
    for (let i = 0; i < 4; i++) await shootViewport(page);
    // Two frames: resize events are delivered with the next frame.
    const seen = await page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(
      () => r({ resizes: window.resizes, active: document.documentElement.matches(':active-view-transition') })))));
    assert.deepEqual(seen, { resizes: 0, active: true });
  } finally { await browser.close(); }
});

// ── Real drives ─────────────────────────────────────────────────────────────

/** Bake one corpus test and list its visible boxes as "x,y wxh colour", in
 *  viewport coordinates (the group's shift added back). */
async function drive(name) {
  const rel = `${DIR}/${name}.html`;
  const { fixture } = await extractFixture(rel);
  const outcome = await viewTransitionBakeFixture(fixture, rel);
  const root = Object.values(fixture.components).find((c) => String(c.id).endsWith('__vt'));
  const n = (v) => Number.parseFloat(v) || 0;
  const boxes = Object.values(root?.children ?? {}).flatMap((g) => {
    const m = parseUsedMatrix(g.properties.transform);
    return Object.values(g.children ?? {}).map(({ properties: p }) => (
      `${n(g.properties.left) + m.e + n(p.left)},${n(g.properties.top) + m.f + n(p.top)} `
      + `${n(p.width)}x${n(p.height)} ${p['background-color']}`));
  });
  const ground = Object.values(root?.children ?? {}).find((c) => !c.children)?.properties['background-color'];
  return { outcome, boxes, ground, fixture };
}

const B = 'rgb(0, 0, 255)', G = 'rgb(0, 128, 0)', PINK = 'rgb(255, 192, 203)';
// Every box below is readable off the test's own reference page.
const BAKED = {
  // 100x100 blue in a 10px GREEN border: the class-specificity winner itself.
  'class-specificity': [PINK, [`0,0 120x10 ${G}`, `0,10 10x100 ${G}`, `10,10 100x100 ${B}`,
                               `110,10 10x100 ${G}`, `0,110 120x10 ${G}`]],
  // The child sits outside the captured box, at its lower right corner.
  'clip-path-larger-than-border-box-on-child-of-named-element':
    ['rgb(255, 182, 193)', [`0,0 100x100 ${B}`, `100,100 10x10 ${G}`]],
  // A visible 10px child of an invisible one, 100px beyond the captured box.
  'capture-with-visibility-mixed-descendants': [PINK, [`0,0 100x100 ${B}`, `200,200 10x10 ${G}`]],
  // 500px wide: only the 358px the viewport shows are measured and shipped.
  'column-span-during-transition-doesnt-skip': [PINK, [`0,0 358x200 ${G}`]],
};
for (const [name, [ground, boxes]] of Object.entries(BAKED)) {
  test(`ink drive: ${name} bakes its ground and every box of the reference`, { skip: !have(name) }, async () => {
    const got = await drive(name);
    assert.equal(got.outcome.status, 'baked', got.outcome.reason);
    assert.ok(got.outcome.inkLeaves > 0);
    assert.equal(got.ground, ground);
    assert.deepEqual(got.boxes, boxes);
  });
}

// Blur and text stay bails, and the frame-stamped fractional boxes never reach
// the ink pass: their documents must not change.
for (const [name, why] of [['inline-child-with-filter', /ink pass: /], ['animating-new-content', /ink pass: .*flat rectangles/],
                           ['fractional-box-with-shadow-new', /stamped\)$/]]) {
  test(`ink drive: ${name} still bails with its page in place`, { skip: !have(name) }, async () => {
    const { outcome, fixture } = await drive(name);
    assert.equal(outcome.status, 'bailed');
    assert.match(outcome.reason, why);
    assert.equal(fixture._wpt?.viewTransitionBaked, undefined);
  });
}
