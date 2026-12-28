// tools/titan/first-letter-sizes.test.mjs — a coloured first letter does not cost the page its own sizes (wave 60).
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { firstFragmentFixture } from './first-fragment-bake.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const live = { skip: existsSync(join(WPT, 'css/css-pseudo')) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present' };
after(() => closePostLoadBrowser());

/** Do the components of a test say sizes their page does not? */
async function widths(rel) {
  const { fixture } = await extractFixture(rel);
  assert.equal((await firstFragmentFixture(fixture, rel)).status, 'baked');
  return Object.values(fixture.components).filter((c) => c._role !== 'body-root').map((c) => c.properties.width !== undefined);
}

test('live: paragraphs keep the width of the page; a box that shrinks around its letter takes the measured one', live, async () => {
  assert.deepEqual(new Set(await widths('css/css-pseudo/first-letter-with-quote.html')), new Set([false]));
  assert.ok((await widths('css/css-pseudo/first-letter-001.html')).some(Boolean));
});
