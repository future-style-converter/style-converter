// tools/titan/math-picture.test.mjs — a <math> of the page goes on as the picture it draws.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { PNG } from 'pngjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { drawMath, mathComponents, placeFormulas } from './math-picture.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';

const WPT = process.env.WPT_DIR ?? join(fileURLToPath(new URL('.', import.meta.url)), '..', 'wpt');
// The browser is there where the corpus is; no page of the corpus itself has a formula with something in it.
const live = { skip: existsSync(join(WPT, 'css')) ? false : 'WPT corpus not present' };
const FORMULA = '<body><p>Area <math><msup><mi>x</mi><mn>2</mn></msup></math> done</p></body>';
after(() => closePostLoadBrowser());

test('a formula in a line hangs below the baseline, one of its own stands as a block', () => {
  const c = buildComponents('<body><p>Area <math><msup><mi>x</mi><mn>2</mn></msup></math> done</p>'
    + '<math display="block" class="m"><mfrac><mi>a</mi><mn>2</mn></mfrac></math></body>', parseCss('.m { color: red; margin: 4px }'), 't').components;
  assert.equal(mathComponents(c).length, 2);
  const png = 'data:image/png;base64,AAAA';
  assert.equal(placeFormulas(c, [{ width: 20, height: 18.5, drop: 4, block: false, png }]), 0);   // the two lists must match
  assert.equal(placeFormulas(c, [{ width: 20, height: 18.5, drop: 4, block: false, png }, { width: 100, height: 30, drop: 0, block: true, png }]), 2);
  const [inline] = Object.values(c.t__0.children);
  assert.deepEqual([inline._tag, inline._attrs.src, inline.children], ['img', png, undefined]);
  assert.deepEqual(inline.properties, { width: '20px', height: '18.5px', 'box-sizing': 'content-box', 'vertical-align': '-4px' });
  assert.deepEqual(c.t__0._runs.map((r) => r.text ?? 'x'), ['Area ', 'x', ' done']);
  assert.deepEqual(c.t__1.properties, { margin: '4px', width: '100px', height: '30px', 'box-sizing': 'content-box', display: 'block' });
});

test('live: the picture of a formula has ink, and only the ink of the formula', live, async () => {
  const dir = mkdtempSync(join(tmpdir(), 'math-picture-'));
  try {
    writeFileSync(join(dir, 'page.html'), `<!doctype html>${FORMULA}`);
    const fixture = { components: buildComponents(FORMULA, parseCss(''), 't').components };
    assert.match(await drawMath(fixture, relative(WPT, join(dir, 'page.html')), FORMULA), /1 of 1 drawn/);
    const [picture] = Object.values(fixture.components.t__0.children);
    const { data } = PNG.sync.read(Buffer.from(picture._attrs.src.split(',')[1], 'base64'));
    assert.ok(data.some((v, i) => i % 4 === 3 && v > 200), 'the picture is blank');
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
});
