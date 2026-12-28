// tools/titan/ua-abbreviation.test.mjs — the dotted line of an abbreviation (wave 60).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { uaAbbreviationProps } from './ua-abbreviation.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

test('a title gives the word its line, and the author has the last word', () => {
  const line = { 'text-decoration-line': 'underline', 'text-decoration-style': 'dotted' };
  assert.deepEqual(uaAbbreviationProps('abbr', { title: 'Central European Time' }, {}), line);
  assert.equal(uaAbbreviationProps('abbr', {}, {}), null);
  assert.equal(uaAbbreviationProps('span', { title: 'x' }, {}), null);
  assert.equal(uaAbbreviationProps('abbr', { title: 'x' }, { 'text-decoration': 'none' }), null);
  assert.deepEqual(uaAbbreviationProps('abbr', { title: 'x' }, { 'text-decoration-style': 'solid' }), { 'text-decoration-line': 'underline' });
});

test('it reaches the component', () => {
  const p = buildComponents('<body><p>In <abbr title="x">CET</abbr>.</p></body>', parseCss('abbr { cursor: help }'), 't').components.t__0;
  assert.equal(Object.values(p.children)[0].properties['text-decoration-style'], 'dotted');
});
