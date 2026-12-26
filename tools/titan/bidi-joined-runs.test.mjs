// wave-59 L6: Arabic words that touch are one run box. The numbers are Chromium's on css-text/boundary-shaping-009.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import puppeteer from 'puppeteer';
import { inlineExtras, joinTextNodes, joinTouchingRuns, lettersJoin, nestSpans } from './bidi-joined-runs.mjs';
import { bidiBakeFixture, closeBidiBakeBrowser } from './bidi-bake.mjs';
import { extractFixture } from './extract-fixture.mjs';

const SALAM = '\u0627\u0644\u0633\u0644\u0627\u0645', ALAIKUM = '\u0639\u0644\u064a\u0643\u0645';
const style = (color) => ({ color, fontFamily: 'sans-serif', fontSize: '36px', fontStyle: 'normal', fontWeight: '400', letterSpacing: 'normal', wordSpacing: '0px', textTransform: 'none' });
const run = (text, x, width) => ({ text, dir: 'rtl', x, y: 200, width, height: 41 });
const elements = [{ path: [0], display: 'block' }, { path: [0, 0], display: 'inline' }];
const key = (text, s) => JSON.stringify([text, s.fontFamily, s.fontSize, s.fontStyle, s.fontWeight, s.letterSpacing, s.wordSpacing, s.textTransform]);

test('letters join by their joining type, vowel signs aside', () => {
  assert.equal(lettersJoin(SALAM, ALAIKUM), true);
  assert.equal(lettersJoin('\u0628\u064e', ALAIKUM), true);      // beh + fatha
  assert.equal(lettersJoin('\u062f\u0627\u0631', ALAIKUM), false); // ends in reh, which joins backwards only
  assert.equal(lettersJoin(SALAM, '\u0621'), false);             // hamza stands alone
  assert.equal(lettersJoin('abc', 'def'), false);
});

test('row 5: a black and a red word that touch become one box with a red span', () => {
  const black = style('rgb(0, 0, 0)'), red = style('rgb(255, 0, 0)');
  const runs = new Map([['0', [{ run: run(SALAM, 176.78, 81.11), style: black }]], ['0.0', [{ run: run(ALAIKUM, 110.11, 66.67), style: red }]]]);
  joinTouchingRuns(runs, elements, { [key(SALAM + ALAIKUM, black)]: 147.35 });
  assert.deepEqual(runs.get('0.0'), []);
  const [word] = runs.get('0');
  assert.deepEqual(word.spans, [{ text: ALAIKUM, color: 'rgb(255, 0, 0)' }]);
  assert.deepEqual([word.run.text, word.run.x, word.run.width], [SALAM, 110.54, 147.35]); // the right edge stays at 257.89
});

test('a span that does more to its letters than colour them keeps them', () => {
  const black = style('rgb(0, 0, 0)'), red = style('rgb(255, 0, 0)');
  const make = () => new Map([['0', [{ run: run(SALAM, 176.78, 81.11), style: black }]], ['0.0', [{ run: run(ALAIKUM, 110.11, 66.67), style: red }]]]);
  const widths = { [key(SALAM + ALAIKUM, black)]: 147.35, [key(SALAM, black)]: 81.1, [key(ALAIKUM, red)]: 66.66 };
  const owners = (inlineExtras) => {
    const runs = make(); joinTouchingRuns(runs, [elements[0], { ...elements[1], inlineExtras }], widths); return [...runs.values()].map((l) => l.length);
  };
  assert.deepEqual(owners([]), [1, 0]);
  assert.deepEqual(owners(['visibility']), [1, 1]);
});

test('row 1: a gap keeps two boxes, each as wide as the string that is sent', () => {
  const s = style('rgb(0, 0, 0)');
  const runs = new Map([['0', [{ run: run(SALAM, 175.42, 82.27), style: s }]], ['0.0', [{ run: run(ALAIKUM, 100.31, 65.11), style: s }]]]);
  joinTouchingRuns(runs, elements, { [key(SALAM, s)]: 81.1, [key(ALAIKUM, s)]: 66.66 });
  assert.deepEqual([runs.get('0')[0].run.x, runs.get('0')[0].run.width], [176.59, 81.1]);
  assert.deepEqual([runs.get('0.0')[0].run.x, runs.get('0.0')[0].run.width], [99.93, 66.66]);
});

test('nothing measured, or nothing to change: the runs stay as painted', () => {
  const s = style('rgb(0, 0, 0)');
  const make = () => new Map([['0', [{ run: run(SALAM, 10, 81.11), style: s }]]]);
  for (const widths of [null, {}, { [key(SALAM, s)]: 81.1 }]) {
    const runs = make(); joinTouchingRuns(runs, elements, widths); assert.deepEqual(runs, make());
  }
});

test('boundary-shaping-010: three text nodes of one word are one string again', () => {
  const s = style('rgb(0, 0, 0)');
  const node = (text, follows) => ({ style: s, chars: [...text].map((c) => ({ c, rects: [] })), ...(follows ? { follows } : {}) });
  const text = (ts) => ts.map((t) => t.chars.map((c) => c.c).join(''));
  assert.deepEqual(text(joinTextNodes([node('\u0627\u0644'), node('\u0633\u0644', true), node('\u0627\u0645', true)])), [SALAM]);
  assert.equal(joinTextNodes([node('\u0627\u0644'), node('\u0633\u0644')]).length, 2);  // something stands between
});

test('spans keep reading order in the shape of `text<span>`', () => {
  const c = { id: 'p__1', _text: SALAM };
  nestSpans(c, [{ text: ALAIKUM, color: 'red' }]);
  assert.deepEqual(c._runs, [{ text: SALAM }, { child: 'p__1__0' }]);
  assert.equal(c.children.p__1__0._text, ALAIKUM);
});

test('what an inline box does beyond colour, font and place, read from Chromium', { skip: process.env.POST_LOAD_E2E !== '1' }, async () => {
  const browser = await puppeteer.launch({ headless: 'new' });
  try {
    const page = await browser.newPage();
    await page.setContent(`<style>span:last-child { opacity: .5 }</style><p>${['color:red;margin-left:4px;font-weight:700;font-size:30px', 'visibility:hidden', 'opacity:.3',
      'border-bottom:3px solid', 'position:relative;top:2px', ''].map((s) => `<span style="${s}">x</span>`).join('')}</p>`);
    const read = await page.evaluate(`(() => { const f = ${inlineExtras}; return [...document.querySelectorAll('span')].map(f); })()`);
    assert.deepEqual(read[0], []);
    assert.deepEqual(read[1], ['visibility']);
    assert.deepEqual(read[2], ['opacity']);
    assert.ok(read[3].includes('border-bottom-style'));
    assert.ok(read[4].includes('position'));
    assert.deepEqual(read[5], ['opacity']);   // the probe behind it does not end its :last-child
    assert.equal(await page.evaluate(() => document.querySelectorAll('span').length), 6);
  } finally { await browser.close(); }
});

// Needs the corpus and Chromium, like the other end-to-end pins.
const DIR = join(process.env.WPT_DIR ?? join(import.meta.dirname, '..', 'wpt'), 'css/css-text/boundary-shaping');
const skip = !existsSync(DIR) || !existsSync(join(import.meta.dirname, 'wpt-buckets.json')) || process.env.POST_LOAD_E2E !== '1';
test('the pages themselves: joined words of 009 and the centred word of 010', { skip }, async () => {
  const texts = (map, out = []) => { for (const c of Object.values(map ?? {})) { if (c._text) out.push([c._text, Object.values(c.children ?? {}).map((k) => k._text)]); else texts(c.children, out); } return out; };
  try {
    const page = async (n) => {
      const rel = `css/css-text/boundary-shaping/boundary-shaping-${n}.html`;
      const { fixture } = await extractFixture(rel);
      assert.equal((await bidiBakeFixture(fixture, rel)).status, 'baked');
      return texts(fixture.components);
    };
    assert.deepEqual((await page('009')).slice(-4), Array(4).fill([SALAM, [ALAIKUM]]));
    assert.deepEqual(await page('010'), [[SALAM, []]]);
  } finally { await closeBidiBakeBrowser(); }
});
