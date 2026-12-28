// tools/titan/first-fragment-checks.test.mjs — the checks of first-fragment-bake.mjs that decide whether a rewritten page
// may replace the old extraction. Each test is a page that one check alone has to stop. Live only, like the live half of
// first-fragment-letter.test.mjs: they need the WPT checkout and the bucket index.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { firstFragmentFixture, rewrite, WAYS } from './first-fragment-bake.mjs';
import { closePostLoadBrowser, getBrowser } from './post-load-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const live = { skip: existsSync(join(WPT, 'css/css-pseudo')) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present' };
const TMP = mkdtempSync(join(tmpdir(), 'first-fragment-'));
after(async () => { await closePostLoadBrowser(); rmSync(TMP, { recursive: true, force: true }); });

/** A corpus page with `extra` at its end, rewritten the first way. `read` runs in the page that is left open.
 *  Returns `{ reason }` or `{ note, value }`. */
async function rewritten(name, extra = '', read = null) {
  const file = join(TMP, `${name}.html`);
  writeFileSync(file, readFileSync(join(WPT, 'css/css-pseudo', `${name}.html`), 'utf8') + extra);
  const page = await (await getBrowser()).newPage();
  try {
    const { reason, note } = await rewrite(page, file, WAYS[0]);
    return reason ? { reason } : { note, value: read && await page.evaluate(read) };
  } finally {
    await page.close();
  }
}

test('live: a page whose rewrite is another picture keeps its old fixture (first-line-with-inline-block)', live, async () => {
  const rel = 'css/css-pseudo/first-line-with-inline-block.html';
  const { fixture } = await extractFixture(rel);
  const before = JSON.stringify(fixture);
  const outcome = await firstFragmentFixture(fixture, rel);
  // The lime line of the inline-block is lost: a few hundred pixels, where the check allows 6.
  assert.equal(outcome.status, 'bailed');
  assert.match(outcome.reason, /^picture-differs \(\d+ px\)/);
  assert.equal(JSON.stringify(fixture), before);
});

test('live: a list marker that would change its colour is refused', live, async () => {
  // The marker is written in the ink of its item, so a ::marker colour of its own cannot be said.
  const plain = await rewritten('first-letter-exclude-inline-marker');
  assert.match(plain.note, /8 list items/, 'without the colour the page is written');
  const { reason } = await rewritten('first-letter-exclude-inline-marker', '<style>li > ::marker { color: red }</style>');
  assert.match(reason, /^items-differ \(\d+ px\)$/);
});

test('live: a page that still moves is refused before anything is written', live, async () => {
  const moving = '<style>@keyframes m { to { margin-left: 300px } }</style><p style="animation: m 1s linear infinite alternate">moves</p>';
  assert.equal((await rewritten('first-letter-005', moving)).reason, 'not-time-stable');
  // The same paragraph at rest is no obstacle.
  assert.equal((await rewritten('first-letter-005', moving.replace('infinite', '0'))).reason, undefined);
});

test('live: a scrolled page is refused, the fixture has no scroll position', live, async () => {
  const box = (then) => `<div id="s" style="height: 20px; overflow: hidden">a<br>b<br>c</div><script>${then}</script>`;
  assert.equal((await rewritten('first-letter-005', box('s.scrollTop = 10'))).reason, 'scrolled');
  assert.equal((await rewritten('first-letter-005', box(''))).reason, undefined);
});

test('live: a soft line end eats its space (first-line-line-height-001)', live, async () => {
  const { value } = await rewritten('first-line-line-height-001', '', () => {
    const br = document.querySelector('div > br');
    return [br.previousSibling.textContent.trim(), br.nextSibling.data.slice(0, 8)];
  });
  // Read in the page itself: the extraction trims the text and would hide a space left in front of line two.
  assert.deepEqual(value, ['Lorem ipsum dolor', 'sit amet']);
});

test('live: an Arabic word elsewhere on the page is no obstacle, a page turned round is, and of one paragraph only that one is left out (wave 60)', live, async () => {
  const word = '<p><a href="#">\u0627\u0644\u0639\u0631\u0628\u064A\u0629</a></p>';
  const { reason, note } = await rewritten('first-letter-005', word);
  assert.equal(reason, undefined);
  assert.match(note, /letters/);
  assert.equal((await rewritten('first-letter-005', '<style>body { direction: rtl }</style>')).reason, 'bidi');
  // Before, one such paragraph cost the whole page its letters.
  const one = await rewritten('first-letter-005', word + '<style>p::first-line { color: blue }</style>');
  assert.match(one.note, /letters.*left out \(bidi\)/);
});

test('live: ::first-letter and ::first-line of a linked sheet are found (wave 60)', live, async () => {
  writeFileSync(join(TMP, 'linked.css'), 'section::first-letter { font-size: 40px; color: red } section::first-line { color: green }');
  const { note, value } = await rewritten('first-letter-005', '<link rel="stylesheet" href="linked.css"><section>Once upon a time</section>', () => {
    const s = document.querySelector('section');
    return [...s.querySelectorAll('*')].map((e) => [e.textContent, getComputedStyle(e).fontSize]).find(([t]) => t === 'O');
  });
  assert.match(note, /letters/);
  assert.deepEqual(value, ['O', '40px']);
});
