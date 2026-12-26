// wave-59 L6: `contain: style` scopes counter changes (css-contain-2 §3.3.1).
// The numbers are those the WPT pages name in their own pass condition.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { extractFixture } from './extract-fixture.mjs';

const WPT = process.env.WPT_DIR ?? join(import.meta.dirname, '..', 'wpt');
/** Every generated string of a page in document order. */
async function generated(page) {
  const rel = `css/css-contain/${page}`;
  if (!existsSync(join(WPT, rel))) return null;
  const { fixture } = await extractFixture(rel);
  const out = [];
  const visit = (map) => {
    for (const c of Object.values(map ?? {})) {
      const text = (b) => { if (b?._text != null) out.push(b._text.trim()); };
      text(c._pseudo?.before); visit(c.children); text(c._pseudo?.after);
    }
  };
  visit(fixture.components);
  return out;
}

const PAGES = [
  ['contain-content-011.html', ['17'], 'a contained increment does not reach the outer counter'],
  ['contain-style-counters-001.html', ['5'], 'a change below makes a new counter'],
  ['contain-style-counters-002.html', ['14'], 'display: contents contains nothing'],
  ['contain-style-counters-003.html', ['20'], 'containment on body: siblings share the new counter'],
  ['contain-style-counters-004.html', ['13'], 'the new counter ends with the siblings of its element'],
  ['counter-scoping-001.html', ['1', '1.2'], 'the own increment counts outside, ::after inside'],
  ['counter-scoping-003.html', ['1', '2'], 'two children of a contained box count together'],
];
for (const [page, want, why] of PAGES) {
  test(`${page}: ${why}`, async (t) => {
    const got = await generated(page);
    if (!got) return t.skip('no corpus');
    assert.deepEqual(got, want);
  });
}
