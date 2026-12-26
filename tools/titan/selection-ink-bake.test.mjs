// tools/titan/selection-ink-bake.test.mjs — wave 58: selected text in its ::selection colour.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { everyComponent, skipLive } from './live-corpus.testlib.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { firstFragmentFixture } from './first-fragment-bake.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';

after(() => closePostLoadBrowser());

const REL = 'css/css-text-decor/text-decoration-color-selection-pseudo-01.html';
test('corpus: a page that selects all of its text ships it green and underlined', skipLive(REL), async () => {
  const { fixture } = await extractFixture(REL);
  const outcome = await firstFragmentFixture(fixture, REL);
  assert.equal(outcome.status, 'baked', outcome.reason);
  const text = everyComponent(fixture.components).find((c) => /Underlined/.test(c._text ?? ''));
  assert.equal(text.properties.color, 'rgb(0, 128, 0)');
  assert.equal(text.properties['text-decoration-line'], 'underline');
});
