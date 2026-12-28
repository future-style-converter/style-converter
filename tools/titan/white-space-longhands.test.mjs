// tools/titan/white-space-longhands.test.mjs — the two halves of white-space go out as the keyword of the pair.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { joinWhiteSpace } from './white-space-longhands.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

test('white-space-collapse: preserve keeps the spaces of the text', () => {
  const c = buildComponents('<body><p>Keep   these\nlines</p></body>', parseCss('p { white-space-collapse: preserve }'), 't').components;
  assert.equal(c.t__0._text, 'Keep   these\nlines');
  assert.deepEqual(c.t__0.properties, { 'white-space': 'pre-wrap' });
});

test('the pair decides, in the order of the cascade', () => {
  const word = (props) => joinWhiteSpace(props)['white-space'];
  assert.equal(word({ 'white-space': 'nowrap', 'white-space-collapse': 'preserve' }), 'pre');
  assert.equal(word({ 'white-space-collapse': 'preserve', 'white-space': 'nowrap' }), 'nowrap');
  assert.equal(word({ 'white-space-collapse': 'preserve-breaks', 'text-wrap-mode': 'wrap' }), 'pre-line');
  assert.equal(word({ 'white-space': 'preserve nowrap' }), 'pre');
  const kept = { 'white-space-collapse': 'preserve-spaces' };
  assert.equal(joinWhiteSpace(kept), kept);                      // no keyword says this one
});
