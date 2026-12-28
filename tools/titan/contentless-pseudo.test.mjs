// tools/titan/contentless-pseudo.test.mjs — which ::before / ::after bags are a box.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const pseudosOf = (css) => buildComponents('<body><p>x</p></body>', parseCss(css), 't').components.t__0._pseudo;

test('no content, none and normal make no box', () => {
  assert.equal(pseudosOf('*::before, *::after { box-sizing: border-box }'), undefined);
  assert.equal(pseudosOf('p::before { content: none; width: 9px } p::after { content: normal; width: 9px }'), undefined);
  // `content` that is lost with its variable is `normal` as well.
  const css = 'p::before { content: var(--none); width: 9px }';
  assert.equal(buildComponents('<body><p>x</p></body>', parseCss(css), 't', { css }).components.t__0._pseudo, undefined);
});

test('an empty string makes a box, and a rule elsewhere in the cascade may hold it', () => {
  const pseudo = pseudosOf('*::before { box-sizing: border-box } p::before { content: "" }');
  assert.deepEqual(pseudo.before.properties, { 'box-sizing': 'border-box', content: '""' });
});
