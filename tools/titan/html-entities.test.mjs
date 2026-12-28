// tools/titan/html-entities.test.mjs — the named character references are decoded in extracted text.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { CHARACTER_REFS, LEGACY_CHARACTER_REFS } from './html-entities.mjs';
import { decodeReferences } from './decode-references.mjs';
import { decodeCharacterReferences, extractFixture } from './extract-fixture.mjs';

// Corpus pin: skipped on a checkout without the WPT corpus and its bucket index.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const REL = 'css/css-pseudo/first-letter-005.html';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

test('the table is whole: 2125 names, 106 of them also without a semicolon', () => {
  assert.equal(CHARACTER_REFS.size, 2125);
  assert.equal(LEGACY_CHARACTER_REFS.length, 106);
  for (const [name, ch] of Object.entries({
    nbsp: '\u00A0', ldquo: '“', rsquo: '’', euro: '€', trade: '™', NewLine: '\n', Tab: '\t', zwnj: '\u200C',
    AElig: 'Æ', hellip: '…', zopf: '\u{1D56B}', NotEqualTilde: '\u2242\u0338',
  })) assert.equal(CHARACTER_REFS.get(name), ch, name);
});

test('without a semicolon: the longest old name in text, nothing in front of a letter or = in an attribute', () => {
  assert.equal(decodeReferences('&copy 2024 &notit; &ldquo x &#65 &#x42'), '© 2024 ¬it; &ldquo x A B');
  assert.equal(decodeReferences('&#150;'), '–');
  assert.equal(decodeReferences('?a=1&copy=2&ampx &lt', { attribute: true }), '?a=1&copy=2&ampx <');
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
