// tools/titan/ua-header-cell.test.mjs — the browser's own style for `<th>` (wave 58 L17).
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const built = (html) => buildComponents(`<body>${html}</body>`, parseCss(''), 't').components;
const all = (map, tag) => Object.values(map ?? {}).flatMap((c) => [...(c._tag === tag ? [c.properties] : []), ...all(c.children, tag)]);

test('nth-child-of-attr-largedom: a header cell is bold and centred unless the page says otherwise', () => {
  const th = (table) => { const p = all(built(table), 'th')[0]; return [p['font-weight'], p['text-align']]; };
  assert.deepEqual(th('<table><thead><tr><th>#</th></tr></thead></table>'), ['bold', 'center']);
  assert.deepEqual(th('<table style="text-align: right"><tr><th style="font-weight: 400">#</th></tr></table>'), ['400', undefined]);
});
