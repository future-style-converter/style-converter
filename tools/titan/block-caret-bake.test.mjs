// tools/titan/block-caret-bake.test.mjs — pins for the caret family (wave 56,
// lane L19): the quoted-`>` escape (meta-quoted-gt.mjs) and the block caret's
// bake (block-caret-bake.mjs). The documents are the corpus's own, verbatim.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { escapeQuotedAngles } from './meta-quoted-gt.mjs';
import { bakeBlockCaret, caretColors, inPageBlockCaret } from './block-caret-bake.mjs';
import { buildComponents, extractInlineStyle, parseCss, stripComments } from './extract-fixture.mjs';

// css-ui/caret-color-block-shape-text-color-001.html, verbatim.
const TEST_001 = `<!DOCTYPE html>
<title>Paint the character overlapping a block caret with the second value of caret-color when it's non-auto</title>
<link rel="help" href="https://drafts.csswg.org/css-ui/#caret-color">
<link rel="match" href="caret-color-block-shape-text-color-001-ref.html">
<meta name="assert" content="When caret-color has a second <color> value and caret-shape is block, the character overlapping the caret is painted with that second color">
<style>
  div {
    font-size: 5em;
  }
  #target {
    caret-color: black white;
    caret-shape: block;
    caret-animation: manual;
  }
  #target:focus {
    outline: none;
  }
</style>
<div id="target" contenteditable spellcheck="false">abc</div>
<script>
  target.focus();
</script>
`;

// ── The quoted `>` ───────────────────────────────────────────────────────────

test('caret-color-block-shape-001: no part of the <meta> sentence becomes page text', () => {
  const cleaned = escapeQuotedAngles(stripComments(TEST_001)); // extractFixture's own pre-pass
  const { components } = buildComponents(cleaned, parseCss(extractInlineStyle(cleaned)), 't');
  // One component, the tested box — not a `t__text` of leaked prose before it.
  assert.deepEqual(Object.entries(components).map(([id, c]) => [id, c._text]), [['t__0', 'abc']]);
});

test('only quoted > inside a tag changes; the tag end and everything else stay', () => {
  assert.equal(escapeQuotedAngles(`<meta content='a > b' name="x>y"><p title="a > b">1 > 0</p>`),
    `<meta content='a &gt; b' name="x&gt;y"><p title="a &gt; b">1 > 0</p>`);
  // A document with nothing to escape comes back as it was.
  const plain = '<meta charset="utf-8"><div>abc</div>';
  assert.equal(escapeQuotedAngles(plain), plain);
  // Wave 60: the class names of a utility sheet hold it, a script may write what looks like a tag.
  assert.equal(escapeQuotedAngles('<div class="[&>p]:mt-2">'), '<div class="[&&gt;p]:mt-2">');
  const script = `<script>x = '<p title="a > b">'</script>`;
  assert.equal(escapeQuotedAngles(script), script);
});

// ── The bake ─────────────────────────────────────────────────────────────────

/** The component extraction yields for `#target`, with the test's own colours. */
const fixtureOf = (caretColor, color) => ({ components: {
  t__0: {
    properties: { 'font-size': '5em', ...(color && { color }), 'caret-color': caretColor,
      'caret-shape': 'block', 'caret-animation': 'manual' },
    _text: 'abc',
  },
} });
const at = (offset, ink = 'rgb(0, 0, 0)') => ({ text: 'abc', offset, ink });
/** The `<span>` the bake added under the host. */
const spanOf = (f) => f.components.t__0.children?.t__0__caret;

test('the four corpus carets bake to the inline box of their own refs', () => {
  for (const [value, ink, expected] of [
    // caret-color-block-shape-text-color-001-ref: black box, white glyph
    ['black white', 'rgb(0, 0, 0)', { 'background-color': 'black', color: 'white' }],
    // -002-ref: black box, the glyph keeps the inherited red
    ['black auto', 'rgb(255, 0, 0)', { 'background-color': 'black' }],
    // -004-ref: `auto` is the element's own blue, the glyph is white
    ['auto white', 'rgb(0, 0, 255)', { 'background-color': 'rgb(0, 0, 255)', color: 'white' }],
    // caret-shape-block-color-001-ref: lime box, black glyph
    ['lime', 'rgb(0, 0, 0)', { 'background-color': 'lime' }],
  ]) {
    const f = fixtureOf(value);
    assert.equal(bakeBlockCaret(f, at(0, ink)).baked, 't__0__caret', value);
    assert.deepEqual(spanOf(f), { id: 't__0__caret', properties: expected, _text: 'a', _tag: 'span' });
    assert.equal(f.components.t__0._text, 'bc');
    assert.deepEqual(f.components.t__0._runs, [{ child: 't__0__caret' }, { text: 'bc' }]);
  }
});

test('a caret in the middle keeps the text on both sides, whole clusters covered', () => {
  // caret-color-block-shape-text-color-003-ref: a<span>b</span>c
  const f = fixtureOf('black white');
  bakeBlockCaret(f, at(1));
  assert.deepEqual(f.components.t__0._runs, [{ text: 'a' }, { child: 't__0__caret' }, { text: 'c' }]);
  // A combining mark belongs to its base letter.
  const g = fixtureOf('lime'); g.components.t__0._text = 'e\u0301x';
  bakeBlockCaret(g, { text: 'e\u0301x', offset: 0, ink: 'black' });
  assert.equal(spanOf(g)._text, 'e\u0301');
});

test('everything else leaves the fixture untouched and says why', () => {
  for (const [value, probe, reason] of [
    ['auto', at(0), /caret-color auto/],              // the UA's translucent choice (.tentative)
    ['var(--c) white', at(0), /var\(--c\)/],          // needs a cascade
    ['black white', at(3), /no visible character/],   // caret after the last letter
    ['black white', { text: 'xyz', offset: 0, ink: 'black' }, /0 components/],
    ['black white', { skipped: 'selection is a range' }, /selection is a range/],
  ]) {
    const f = fixtureOf(value), before = JSON.stringify(f);
    const r = bakeBlockCaret(f, probe);
    assert.match(r.skipped, reason);
    assert.match(r.note, /NOT baked/);                // the log names it
    assert.equal(JSON.stringify(f), before);
  }
  // No block caret at all: nothing to do and nothing to log.
  const f = fixtureOf('transparent lime'), before = JSON.stringify(f);
  assert.deepEqual(bakeBlockCaret(f, { absent: 'caret-shape bar' }), { absent: 'caret-shape bar' });
  assert.equal(JSON.stringify(f), before);
});

test('caretColors splits at top-level white space only', () => {
  assert.deepEqual(caretColors('rgb(0 0 0 / 50%)  white'), ['rgb(0 0 0 / 50%)', 'white']);
  assert.deepEqual(caretColors('color-mix(in srgb, rgb(1 2 3), red) auto'), ['color-mix(in srgb, rgb(1 2 3), red)', 'auto']);
});

// ── The page side, over a minimal DOM stand-in ───────────────────────────────

/** Run the probe against a focused `<div contenteditable>abc</div>`. */
function probeWith({ style = {}, collapsed = true, offset = 0, editable = true, inElement = false } = {}) {
  const node = { nodeType: 3, data: 'abc' };
  const el = { isContentEditable: editable, childNodes: [node], firstChild: node };
  const stubs = {
    document: { activeElement: el, body: {} }, Node: { TEXT_NODE: 3 },
    getComputedStyle: () => ({ caretShape: 'block', caretAnimation: 'manual', color: 'rgb(0, 0, 0)', ...style }),
    getSelection: () => ({ isCollapsed: collapsed, anchorNode: inElement ? el : node, anchorOffset: offset }),
  };
  const saved = Object.keys(stubs).map((k) => [k, Object.getOwnPropertyDescriptor(globalThis, k)]);
  for (const [k, value] of Object.entries(stubs)) Object.defineProperty(globalThis, k, { value, configurable: true });
  try { return inPageBlockCaret(); } finally {
    // Put the real globals back, or remove the ones Node never had.
    for (const [k, d] of saved) d ? Object.defineProperty(globalThis, k, d) : delete globalThis[k];
  }
}

test('the probe reports a steady block caret and nothing else', () => {
  assert.deepEqual(probeWith(), { text: 'abc', offset: 0, ink: 'rgb(0, 0, 0)' });
  assert.equal(probeWith({ inElement: true }).offset, 0);
  // The bar and underscore tests of the corpus pass today and must not move.
  assert.deepEqual(probeWith({ style: { caretShape: 'bar' } }), { absent: 'caret-shape bar' });
  assert.deepEqual(probeWith({ style: { caretShape: 'underscore' } }), { absent: 'caret-shape underscore' });
  // An `auto` caret blinks; a range has no caret; a button is not editable.
  assert.deepEqual(probeWith({ style: { caretAnimation: 'auto' } }), { absent: 'caret-animation auto' });
  assert.deepEqual(probeWith({ editable: false }), { absent: 'no focused editable' });
  assert.deepEqual(probeWith({ collapsed: false }), { skipped: 'selection is a range' });
});
