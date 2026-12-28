// tools/titan/container-rules.test.mjs — the rules of an @container block, for the elements Chrome named.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const CARD = '<div class="card"><p class="title">Card title</p></div><div class="card"><p class="title">Other</p></div>';
const CSS = '.card { container-type: inline-size } .title { background: #ddd } '
  + '@container (min-width: 100px) { .title { background: #3b82c4 } .title::before { content: "!" } }';

const read = (containerPlaces) => buildComponents(`<body>${CARD}</body>`, parseCss(CSS), 't', { css: CSS, containerPlaces }).components;
const title = (c, n) => Object.values(c[`t__${n}`].children)[0];

test('a block is on for just the elements Chrome found it on for', () => {
  const c = read([new Set(['0/0', '0/0::before'])]);
  assert.equal(title(c, 0).properties.background, '#3b82c4');
  assert.equal(title(c, 0)._pseudo.before.properties.content, '"!"');
  assert.equal(title(c, 1).properties.background, '#ddd');
});

test('without an answer the block is left out, as before', () => {
  assert.equal(title(read(undefined), 0).properties.background, '#ddd');
});
