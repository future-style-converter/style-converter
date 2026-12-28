#!/usr/bin/env node
// tools/titan/meta-quoted-gt.mjs — make a quoted `>` inside a tag safe for the
// extractor's tag scans (first <meta> only, since wave 60 every tag).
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
// THE FIX. Rewrite that `>` to `&gt;`, and a `<` to `&lt;`. A character reference in an attribute value decodes to the
// same character (§13.2.5.36), so this is the SAME document. Wave 60: in every tag, not in <meta> alone. The class names
// of a utility sheet hold it (`class="[&>p]:mt-2"`), so does `title="a > b"`, and the element was cut in its own tag.

import { tagsOf } from './unshown-content.mjs';

// One quoted attribute value inside a tag.
const QUOTED_RX = /=\s*(?:"[^"]*"|'[^']*')/g;

/** `html` with every `>` and `<` inside a quoted attribute value written as a reference; without one it comes back
 *  unchanged. The text of a <script> or <style> is no tag and stays. */
export function escapeQuotedAngles(html) {
  if (!/=\s*(?:"[^"<>]*[<>]|'[^'<>]*[<>])|<textarea[^>]*>[^<]*<(?!\/textarea)/i.test(html)) return html;
  let out = '';
  let at = 0;
  let field = null;
  for (const tag of tagsOf(html)) {
    // Wave 60 (round 6): what stands in a <textarea> is text (§13.2.5.2), `<b>` too, but references count in it.
    if (field && tag.end && tag.name === 'textarea') {
      out += html.slice(at, field.after) + html.slice(field.after, tag.at).replace(/</g, '&lt;').replace(/>/g, '&gt;');
      at = tag.at;
    }
    field = tag.name === 'textarea' && !tag.end ? tag : null;
    if (tag.end || !/[<>]/.test(tag.source.slice(1, -1))) continue;
    out += html.slice(at, tag.at) + tag.source.replace(QUOTED_RX, (value) => value.replace(/>/g, '&gt;').replace(/</g, '&lt;'));
    at = tag.after;
  }
  return out + html.slice(at);
}
