// tools/titan/first-fragment-drop-cap.test.mjs — `initial-letter: 3` goes out as a float three lines high.
// The page goes through the real browser.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { closePostLoadBrowser, getBrowser } from './post-load-extract.mjs';
import { rewrite } from './first-fragment-bake.mjs';

const PAGE = '<!DOCTYPE html><style>body{margin:0} p{width:150px;font:13px/18px Arial,sans-serif;margin:0} '
  + 'p::first-letter{initial-letter:3;margin-right:4px;color:#236}</style><p>Once the garden was quiet and the morning light came slowly over the wall.</p>';

// Like the other live tests: only where the WPT checkout says that this machine captures.
const live = { skip: existsSync(join(fileURLToPath(new URL('.', import.meta.url)), '..', 'wpt', 'css/css-pseudo')) ? false : 'no WPT checkout' };
after(() => closePostLoadBrowser());

test('live: the letter is a float as high as its lines and as wide as its ink', live, async () => {
  const dir = mkdtempSync(join(tmpdir(), 'dropcap-'));
  const page = await (await getBrowser()).newPage();
  try {
    writeFileSync(join(dir, 'p.html'), PAGE);
    const done = await rewrite(page, join(dir, 'p.html'), { realFloat: true, place: 'host' });
    assert.equal(done.reason, undefined);
    const style = await page.evaluate(() => { const s = document.querySelector('p').firstElementChild.style;
      return [s.float, s.height, parseFloat(s.fontSize) > 60, parseFloat(s.width) < 49, s.initialLetter]; });
    assert.deepEqual(style, ['left', '54px', true, true, '']);
  } finally {
    rmSync(dir, { recursive: true });
    await page.close();
  }
});
