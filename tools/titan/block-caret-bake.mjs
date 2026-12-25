#!/usr/bin/env node
// tools/titan/block-caret-bake.mjs — draw a STEADY block caret as the inline
// box it looks like.
//
// WHY. css-ui-4 §5.2.3 `caret-shape: block` paints the caret as a filled box
// behind the character that follows the insertion point, and §5.2.1 lets the
// second `caret-color` value recolour that character. No runtime owns a text
// insertion point (the fixtures are static documents), so nothing painted it:
// every capture of the block-caret tests lacked the 45x97 block of the ref.
// The WPT refs themselves state the equivalence this module uses —
//   <div><span style="background-color: black; color: white">a</span>bc</div>
//
// WHEN. Only for a caret that is part of the still picture:
//   - the focused element is editable and holds exactly one text node;
//   - its selection is collapsed (a caret, not a range) in that text node,
//     with a visible character after it;
//   - computed `caret-shape` is `block` and `caret-animation` is `manual` (an
//     `auto` caret blinks, so no single frame is "the" picture);
//   - the author named a caret colour. With `caret-color: auto` alone the UA
//     picks a translucent colour (the .tentative tests) — not modelled here.
// Bar and underscore carets stay unpainted: they are lines, not boxes behind
// a glyph.

/** Runs in the page. Describes the block caret, or says why there is none:
 *  `absent` = there is no steady block caret, `skipped` = there is one, in a
 *  shape this module does not model. */
export function inPageBlockCaret() {
  const el = document.activeElement;                 // the focused element
  if (!el || el === document.body || !el.isContentEditable) return { absent: 'no focused editable' };
  const cs = getComputedStyle(el);                   // live, post-script values
  if (cs.caretShape !== 'block') return { absent: `caret-shape ${cs.caretShape}` };
  if (cs.caretAnimation !== 'manual') return { absent: `caret-animation ${cs.caretAnimation}` };
  const node = el.firstChild;                        // the only supported content
  if (el.childNodes.length !== 1 || node.nodeType !== Node.TEXT_NODE) return { skipped: 'content is not one text node' };
  const sel = getSelection();                        // where the caret stands
  if (!sel.isCollapsed) return { skipped: 'selection is a range' };
  // Chromium reports a caret at the very start either in the text node or in
  // the element (offset 0) — the same insertion point.
  const offset = sel.anchorNode === node ? sel.anchorOffset
    : sel.anchorNode === el && sel.anchorOffset === 0 ? 0 : null;
  if (offset === null) return { skipped: 'caret is outside the text node' };
  // `ink` resolves the `currentcolor` a first caret colour of `auto` means.
  return { text: node.data, offset, ink: cs.color };
}

/** Split a `caret-color` value into its colours at top-level white space. */
export function caretColors(value) {
  // A function's own spaces ("rgb(0 0 0)") sit inside its parentheses.
  return value.trim().match(/(?:[^\s(]|\((?:[^()]|\([^()]*\))*\))+/g) ?? [];
}

/** The first user-perceived character of `text` (a base letter keeps its
 *  combining marks — a block caret covers the whole cluster). */
function firstCluster(text) {
  const [first] = new Intl.Segmenter('en', { granularity: 'grapheme' }).segment(text);
  return first?.segment ?? '';
}

/** Every component of the fixture, nested ones included, as [id, component]. */
function* allComponents(map) {
  for (const [id, c] of Object.entries(map ?? {})) {
    yield [id, c];                                   // this component
    yield* allComponents(c.children);                // then its descendants
  }
}

/**
 * Bake the caret `probe` describes into `fixture`, in place.
 * Returns `{ baked: id, note }`, `{ skipped: reason, note }` for a block caret
 * left unpainted, or `{ absent: reason }`; `note` is for the extraction log.
 */
export function bakeBlockCaret(fixture, probe) {
  if (probe.absent) return probe;                    // nothing to paint
  // A caret that IS there but is not baked always leaves its reason behind.
  const skip = (reason) => ({ skipped: reason, note: `block caret NOT baked: ${reason}` });
  if (probe.skipped) return skip(probe.skipped);     // the page's own refusal
  // The author's colours come from the fixture, not from the page: Chromium
  // 155 drops the two-value form, so its computed value is not the authored
  // one. The same declaration also identifies the component.
  const hosts = [...allComponents(fixture.components)].filter(([, c]) =>
    c.properties?.['caret-color'] && c._text === probe.text && !c._runs && !c.children);
  if (hosts.length !== 1) return skip(`${hosts.length} components match the focused element`);
  const [[hostId, host]] = hosts;
  const [first, second] = caretColors(host.properties['caret-color']);
  // A lone `auto` is the UA's own (translucent) choice; var() needs a cascade.
  if ((first === 'auto' && !second) || /var\(/i.test(host.properties['caret-color'])) {
    return skip(`caret-color ${host.properties['caret-color']}`);
  }
  const glyph = firstCluster(probe.text.slice(probe.offset));
  if (!glyph.trim()) return skip('no visible character after the caret');
  // `auto` and `currentcolor` both mean the element's own text colour here.
  const used = (c) => (/^(auto|currentcolor)$/i.test(c) ? probe.ink : c);
  const span = { properties: { 'background-color': used(first) }, _text: glyph, _tag: 'span' };
  // Second value `auto` (or none): the glyph keeps the inherited colour.
  if (second && second !== 'auto') span.properties.color = used(second);
  const id = `${hostId}__caret`;                     // cannot collide: walk ids end in digits
  const before = probe.text.slice(0, probe.offset);
  const after = probe.text.slice(probe.offset + glyph.length);
  // Same shape buildComponents gives `<div>x<span>a</span>bc</div>`: the runs
  // carry the order, `_text` the host's own characters.
  host._text = before + after;
  host._runs = [
    ...(before ? [{ text: before }] : []),           // text before the caret
    { child: id },                                   // the covered character
    ...(after ? [{ text: after }] : []),             // text after it
  ];
  host.children = { [id]: { id, ...span } };
  return { baked: id, note: 'block caret baked' };
}
