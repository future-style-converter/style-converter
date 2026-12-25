// tools/titan/html-latin1-entities.test.mjs — the Latin-1 named character references are decoded in extracted text.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { LATIN1_CHARACTER_REFS } from './html-latin1-entities.mjs';
import { decodeCharacterReferences, extractFixture } from './extract-fixture.mjs';

// Corpus pin: skipped on a checkout without the WPT corpus and its bucket index.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const REL = 'css/css-pseudo/first-letter-005.html';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

test('the list covers U+00A0 to U+00FF without a shift', () => {
  // 96 names: one missing or doubled name would move every later character, so count + spread points prove the order.
  assert.equal(Object.keys(LATIN1_CHARACTER_REFS).length, 96);
  for (const [name, ch] of Object.entries({
    nbsp: '\u00A0', pound: '£', copy: '©', shy: '\u00AD', deg: '°', middot: '·', frac12: '½', iquest: '¿',
    AElig: 'Æ', ETH: 'Ð', times: '×', szlig: 'ß', eacute: 'é', divide: '÷', yuml: 'ÿ',
  })) assert.equal(LATIN1_CHARACTER_REFS[name], ch, name);
});

test('decodeCharacterReferences: Latin-1 names decode, unknown and wrong-case names stay visible', () => {
  assert.equal(decodeCharacterReferences('(&pound;)78.90'), '(£)78.90');
  assert.equal(decodeCharacterReferences('&Eacute;&eacute;'), 'Éé');   // case picks the letter's case
  assert.equal(decodeCharacterReferences('&POUND; &nope;'), '&POUND; &nope;');
  assert.equal(decodeCharacterReferences('&amp;pound;'), '&pound;');   // one pass: never decoded twice
});

test(`corpus: ${REL} carries the pound sign, not its spelling`, { skip: !ready }, async () => {
  const { fixture } = await extractFixture(REL);
  const texts = Object.values(fixture.components).map((c) => c._text).filter(Boolean);
  assert.ok(texts.includes('(£)78.90'), texts.join(' | '));
  assert.ok(texts.includes('Test passes if the "$", "(£)", "₹" and "©" symbols are green.'), texts.join(' | '));
});
