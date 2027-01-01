// tools/titan/bidi-sticky-block.test.mjs — a right-to-left block with a sticky box keeps its flow (wave 63).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, mkdtempSync, mkdirSync, writeFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import puppeteer from 'puppeteer';

import { leaveStickyBlocks } from './bidi-sticky-block.mjs';
import { planBidiBake } from './bidi-bake.mjs';

const style = { color: 'rgb(0, 0, 0)', fontFamily: 'Inter', fontSize: '16px', fontStyle: 'normal', fontWeight: '400' };
const word = (text) => [{ style, chars: [...text].map((c, i) => ({ c, rects: [{ x: 90 - i * 8, y: 0, w: 8, h: 20 }] })) }];
const el = (path, more = {}) => ({
  path, tag: 'div', rect: { x: 0, y: 0, width: 100, height: 20 }, rectCount: 1, borderLeft: 0, borderTop: 0,
  display: 'block', position: 'static', decoration: 'none', texts: [], bidiAffected: true, ...more,
});
const sticky = { position: 'sticky', texts: word('שלום') };
const plan = (elements) => planBidiBake({ bodyTextIsBidi: false, elements });

test('no sticky box on the page: the very same list of roots', () => {
  const roots = [el([0]), el([1])];
  const got = leaveStickyBlocks(roots, roots);
  assert.equal(got.roots, roots);
  assert.equal(got.left, 0);
});

test('a sticky box at any depth keeps its block out, a neighbour with a like number does not', () => {
  const roots = [el([1]), el([12])];
  const got = leaveStickyBlocks(roots, [...roots, el([12, 0]), el([12, 0, 3], sticky)]);
  assert.deepEqual(got.roots.map((r) => r.path), [[1]]);
  assert.equal(got.left, 1);
});

test('plan: the only block holds a sticky box: nothing is planned, and it is said', () => {
  const { bail, plan: made } = plan([el([0]), el([0, 0], sticky), el([0, 1], { texts: word('עוד') })]);
  assert.match(bail, /sticky/);
  assert.equal(made, undefined);
});

test('plan: the block beside it is baked as before', () => {
  const beside = el([1], { texts: word('עוד') });
  const got = plan([el([0]), el([0, 0], sticky), beside]);
  assert.equal(got.bail, null);
  assert.deepEqual(got.plan, { ...plan([beside]).plan, left: 1 });
});

test('plan: a sticky box that is itself the root stays baked and stays sticky', () => {
  const { plan: made } = plan([el([0], sticky)]);
  assert.deepEqual(made.roots.map((r) => r.path), [[0]]);
  assert.equal('position' in made.roots[0].props, false);   // the authored `sticky` stands
});

const hasBrowser = async () => { try { return existsSync(await puppeteer.executablePath()); } catch { return false; } };
const live = { skip: await hasBrowser() ? false : 'no headless browser installed' };

test('page: the document still says sticky, and which side its insets mean', live, async () => {
  const dir = mkdtempSync(join(tmpdir(), 'bidi-sticky-'));
  const before = process.env.WPT_DIR;
  process.env.WPT_DIR = dir;
  // A copy of the module of its own: it reads WPT_DIR once, when it loads.
  const { bidiBakeFixture, closeBidiBakeBrowser } = await import('./bidi-bake.mjs?bidi-sticky');
  try {
    mkdirSync(join(dir, 'css', 'made'), { recursive: true });
    writeFileSync(join(dir, 'css', 'made', 'bar.html'), `<!doctype html><style>.w { direction: rtl }
      .b { position: sticky; top: 0; inset-inline-start: 30px; width: 100px }</style>
      <div class="w"><div class="b">שלום</div></div><div class="w">סוף</div>`);
    const block = { id: 'bar__0', properties: { direction: 'rtl' }, children: { bar__0__0: { id: 'bar__0__0', _text: 'שלום',
      properties: { position: 'sticky', top: '0', 'inset-inline-start': '30px', width: '100px' } } } };
    const fixture = { components: { bar__0: structuredClone(block), bar__1: { id: 'bar__1', properties: { direction: 'rtl' }, _text: 'סוף' } } };
    const outcome = await bidiBakeFixture(fixture, 'css/made/bar.html');
    assert.equal(outcome.status, 'baked', outcome.reason);
    assert.equal(outcome.left, 1);
    assert.deepEqual(fixture.components.bar__0, block);
    assert.equal(fixture.components.bar__1.properties.direction, 'ltr');   // the other block is baked
  } finally {
    await closeBidiBakeBrowser();
    if (before === undefined) delete process.env.WPT_DIR; else process.env.WPT_DIR = before;
    rmSync(dir, { recursive: true, force: true });
  }
});
