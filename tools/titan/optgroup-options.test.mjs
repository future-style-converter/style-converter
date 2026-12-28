// optgroup-options.test.mjs — the options of an <optgroup> are options of the <select> (wave 60).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { liftGroupedOptions } from './optgroup-options.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const build = (body) => buildComponents(`<body>${body}</body>`, parseCss(''), 't').components;

test('grouped options are options of the <select>', () => {
  const c = build('<select><option>one</option><optgroup label="g"><option>three</option><option selected>four</option></optgroup></select>');
  assert.equal(liftGroupedOptions(c), 1);
  assert.deepEqual(Object.values(c.t__0.children).map((k) => [k._tag, k._text]),
    [['option', 'one'], ['option', '\u00a0\u00a0\u00a0\u00a0three'], ['option', 'four']]);
  const loose = build('<select><option>one<option selected>two<optgroup label=g><option>three</select>');
  liftGroupedOptions(loose);
  assert.deepEqual(Object.values(loose.t__0.children).map((k) => k._text), ['one', 'two', '\u00a0\u00a0\u00a0\u00a0three']);
  assert.equal(liftGroupedOptions(build('<select multiple><optgroup label="g"><option>x</option></optgroup></select>')), 0);
});
