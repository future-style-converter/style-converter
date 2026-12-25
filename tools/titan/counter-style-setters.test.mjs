// tools/titan/counter-style-setters.test.mjs — wave 56, lane L4 U1 pins.
// The sources below are the corpus's own cssom-*-setter.html scripts; the
// strings asserted are the ones their `-ref.html` files list as plain text.

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { bakeCounterStyles, SCRIPT_MUTATION_REASON, COUNTER_STYLE_LOSSY_REASON } from './counter-style-bake.mjs';
import { extractFixture } from './extract-fixture.mjs';

const CSSOM_DIR = fileURLToPath(new URL('../wpt/css/css-counter-styles/cssom/', import.meta.url));

/** One `<ol>` per type, three empty `<li>` each — the cssom tests' body. */
function listFixture(types, start) {
  const components = {};
  types.forEach((type, i) => {
    components[`l${i}`] = { _tag: 'ol', properties: { 'list-style-type': type },
      ...(start === undefined ? {} : { _attrs: { start: String(start) } }),
      children: { a: { _tag: 'li', properties: {} }, b: { _tag: 'li', properties: {} }, c: { _tag: 'li', properties: {} } } };
  });
  return { _wpt: { lossy: false, lossyReasons: [] }, components };
}
/** Every stamped marker, in document order. */
function markers(fixture) {
  const got = [];
  const walk = (n) => { if (n._markerText) got.push(n._markerText); Object.values(n.children ?? {}).forEach(walk); };
  Object.values(fixture.components).forEach(walk);
  return got;
}
/** The cssom tests' page: one sheet, one rule handle, then `body`. */
const page = (css, body, index = 0) => `<style id="sheet">${css}</style><script>
document.body.offsetWidth;
const sheet = document.getElementById('sheet');
const foo_rule = sheet.sheet.rules[${index}];
${body}
</script>`;

test('a setter that takes effect is applied to the rule before the markers are baked', () => {
  const fx = listFixture(['foo']);
  const out = bakeCounterStyles(fx, page('@counter-style foo { system: extends decimal; }', `foo_rule.pad = '3 "0"';`));
  assert.equal(out.status, 'baked');
  assert.deepEqual(markers(fx), ['001.', '002.', '003.']);
  // Computed, not approximated: the document is no longer marked lossy.
  assert.equal(fx._wpt.lossy, false);
});

test('setters run in order, and an ignored one leaves the earlier value standing', () => {
  const fx = listFixture(['foo']);
  bakeCounterStyles(fx, page('@counter-style foo { system: cyclic; symbols: A B C; }',
    `foo_rule.prefix = '"<"';\nfoo_rule.prefix = '"("';\nfoo_rule.prefix = '1';\nfoo_rule.suffix = '")"';`));
  assert.deepEqual(markers(fx), ['(A)', '(B)', '(C)']);
});

test('`symbols` on an `extends` rule is ignored, not stored (the rule would turn invalid)', () => {
  const fx = listFixture(['foo']);
  bakeCounterStyles(fx, page('@counter-style foo { system: extends lower-roman; }', `foo_rule.symbols = 'A B';`));
  assert.deepEqual(markers(fx), ['i.', 'ii.', 'iii.']);
});

test('a sheet holding other rules keeps the bail: sheet.rules[N] is not our N', () => {
  const fx = listFixture(['foo']);
  const before = JSON.stringify(fx.components);
  const out = bakeCounterStyles(fx, page('p { color: red; } @counter-style foo { system: extends decimal; }', `foo_rule.pad = '3 "0"';`));
  assert.equal(out.status, 'bailed');
  assert.match(out.reason, /^requires-script-mutation/);
  assert.deepEqual(fx._wpt.lossyReasons, [COUNTER_STYLE_LOSSY_REASON, SCRIPT_MUTATION_REASON]);
  assert.equal(JSON.stringify(fx.components), before);
});

test('corpus: every valid cssom setter test bakes the markers its reference lists', async (t) => {
  if (!fs.existsSync(CSSOM_DIR)) { t.skip('corpus not present'); return; }
  for (const stem of ['additive-symbols', 'fallback', 'name', 'negative', 'pad', 'prefix-suffix', 'range']) {
    const rel = `css/css-counter-styles/cssom/cssom-${stem}-setter`;
    const { fixture } = await extractFixture(`${rel}.html`);
    assert.equal(bakeCounterStyles(fixture, fs.readFileSync(`${CSSOM_DIR}cssom-${stem}-setter.html`, 'utf8')).status, 'baked', stem);
    // The reference is a flat list of `<div>001.</div>` lines.
    const ref = fs.readFileSync(`${CSSOM_DIR}cssom-${stem}-setter-ref.html`, 'utf8');
    const want = [...ref.matchAll(/<(div|li)>([^<]+)<\/\1>/g)].map((m) => m[2].trim());
    assert.ok(want.length >= 3, `${stem}: reference shape changed`);
    assert.deepEqual(markers(fixture), want, stem);
  }
});
