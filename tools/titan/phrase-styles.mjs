// tools/titan/phrase-styles.mjs — the bold and the slanted words of a sentence that was folded into one text
// (wave 58, item 58.37).
//
// `<p>there is <strong>no red</strong>.</p>` reaches the wire as ONE text: a <strong> without attributes and without a
// rule of its own is no component (extract-fixture.mjs INLINE_MERGE_TAGS, INLINE_CHAIN_TAGS). Its words were right, but
// drawn upright and regular on every runtime. `_textStyles` (wire: `meta.textStyles`) lists what the browser's own
// style sheet gives them, as ranges of the text: [{ start, end, fontWeight: 'bolder', fontStyle: 'italic' }]. Ranges
// follow each other and never overlap; `bolder` counts from the component's own weight (css-fonts-4 §2.2.1).

import { elementRanges } from './decoration-ranges.mjs';
import { splitPhrases } from './phrase-pieces.mjs';
import { splitStyledRuns } from './phrase-runs.mjs';

// HTML Living Standard §15.3.4: strong, b { font-weight: bolder } — em, i, cite, dfn, var { font-style: italic }.
const BOLDER = new Set(['strong', 'b']);
const ITALIC = new Set(['em', 'i', 'cite', 'dfn', 'var']);

/** Does the browser's own sheet make this element bold or slanted? */
export const isPhrase = (tag) => BOLDER.has(tag) || ITALIC.has(tag);

/** The styled ranges of `text`, which is what `html` folded to; null when there are none, or when the markup does not
 *  fold to `text` (then the words stay plain, as before: a range in the wrong place would be worse). */
export function phraseStyles(source, text, preserveWhitespace, decode) {
  // An unclosed <p> also holds the <style> behind it; that is no part of the sentence.
  // Again until nothing changes: a removal can join two halves into a new element (code scanning, js/incomplete-multi-character-sanitization).
  let html = String(source);
  for (let before = null; before !== html;) {
    before = html;
    html = html.replace(/<(style|script)\b[^>]*>[\s\S]*?<\/\1\s*>/gi, '');
  }
  // A <br> is no part of the text and has no end tag to wait for (wave 59; the caller lets no other element in).
  html = html.replace(/<br\b[^>]*>/gi, '');
  const tags = [...html.matchAll(/<!--[\s\S]*?-->|<([a-zA-Z][\w-]*)[^>]*>/g)]
    .filter((m) => m[1]).map((m) => m[1].toLowerCase());
  if (!tags.some((t) => BOLDER.has(t) || ITALIC.has(t))) return null;
  const ranges = elementRanges(html, text, preserveWhitespace, decode);
  if (!ranges) return null;
  // Cut the text at every edge, so that nested elements (`<b>a <i>b</i></b>`) give ranges side by side.
  const edges = [...new Set(ranges.flatMap((r) => [r.start, r.end]))].sort((a, b) => a - b);
  const out = [];
  for (let i = 0; i + 1 < edges.length; i++) {
    const [start, end] = [edges[i], edges[i + 1]];
    const inside = (set) => ranges.some((r, k) => set.has(tags[k]) && r.start <= start && r.end >= end);
    const style = {
      ...(inside(BOLDER) ? { fontWeight: 'bolder' } : {}),
      ...(inside(ITALIC) ? { fontStyle: 'italic' } : {}),
    };
    if (Object.keys(style).length > 0) out.push({ start, end, ...style });
  }
  return out.length > 0 ? out : null;
}

/** Put the ranges on a component, with the text they were measured on (settleTextStyles reads and removes it). */
export function noteTextStyles(node, cmp) {
  if (node.textStyles && cmp._text) cmp._textStyles = { of: cmp._text, ranges: node.textStyles };
}

/** Last step before a fixture is written. Later passes may have replaced a text (a baked counter, a split line, a
 *  generated prefix); its ranges would then point at other words, so they go. Returns how many were given up. */
export function settleTextStyles(components) {
  let lost = 0;
  for (const [id, cmp] of Object.entries(components ?? {})) {
    const noted = cmp._textStyles;
    if (noted && !Array.isArray(noted)) {
      if (noted.of === cmp._text && !cmp._runs) cmp._textStyles = noted.ranges;
      else if (noted.of === cmp._text && splitStyledRuns(id, cmp, noted.ranges)) delete cmp._textStyles;
      else { delete cmp._textStyles; lost++; }
    }
    splitPhrases(id, cmp);
    lost += settleTextStyles(cmp.children);
  }
  return lost;
}
