#!/usr/bin/env node
// tools/titan/meta-quoted-gt.mjs — make a quoted `>` inside a <meta> tag safe
// for the extractor's tag scans.
//
// THE DEFECT. In HTML a `>` between the quotes of an attribute value is plain
// text; only a `>` outside quotes ends the tag (HTML §13.2.5.36/37, the quoted
// attribute-value states). extract-fixture.mjs's scans end a tag at the first
// `>` they meet. A document with no <body> tag has its <head> metadata walked
// as body content, so css-ui/caret-color-block-shape-text-color-001's
//   <meta name="assert" content="... the first <color> value and ...">
// was cut at `<color>` and the rest of the sentence became a text component
// that pushed the tested box one paragraph down.
//
// THE FIX. Rewrite that `>` to `&gt;`. A character reference in an attribute
// value decodes to the same character (§13.2.5.36), so this is the SAME
// document. Only <meta> is touched: it paints nothing and nothing in the
// extractor reads a `>` back out of it, whereas attributes such as `style` or
// `srcdoc` are read raw and would show the reference instead of the character.

// One whole <meta> tag, quotes honoured: quoted runs are consumed as units, so
// the closing `>` of the match is the tag's real end.
const META_TAG_RX = /<meta\b(?:"[^"]*"|'[^']*'|[^'">])*>/gi;
// One quoted attribute value inside such a tag.
const QUOTED_RX = /"[^"]*"|'[^']*'/g;

/** Return `html` with every `>` inside a quoted <meta> attribute value
 *  written as `&gt;`; a document without one comes back unchanged. */
export function escapeQuotedGtInMeta(html) {
  return html.replace(META_TAG_RX, (tag) =>
    // Only the quoted values change; the tag's own closing `>` is kept.
    tag.replace(QUOTED_RX, (value) => value.replace(/>/g, '&gt;')));
}
