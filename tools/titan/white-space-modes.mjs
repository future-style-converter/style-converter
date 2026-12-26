// tools/titan/white-space-modes.mjs — what the static text scanners do with the
// white space of a source text (css-text-3 §4.1.1), wave 58 L17.
//
// THE DEFECT, seen in css-display/display-contents-text-inherit-002: the
// scanners knew two answers, collapse everything or keep everything, so the
// line break that `white-space: pre-line` keeps became a space and "Two" and
// "lines" stood on one line.
//
// A mode is `false` (collapse), `true` (the pre family: keep everything) or
// 'pre-line' (keep segment breaks, collapse spaces and tabs).

const PRESERVING = new Set(['pre', 'pre-wrap', 'break-spaces']);

/** The mode of a resolved `white-space` value. */
export function whiteSpaceMode(value) {
  if (PRESERVING.has(value)) return true;
  return value === 'pre-line' ? 'pre-line' : false;
}

/** Collapse one text. The spaces and tabs around a kept break go with it. */
export function collapseSpaces(text, mode) {
  if (mode === true) return text;
  if (mode === 'pre-line') return text.replace(/\r\n?|\f/g, '\n').replace(/[ \t]*\n[ \t]*/g, '\n').replace(/[ \t]+/g, ' ');
  return text.replace(/[ \t\n\r\f]+/g, ' ');
}

/** Remove the collapsible white space at the start or end of an element's text. */
export const trimStart = (text, mode) => (mode === true ? text : text.replace(mode ? /^[ \t]+/ : /^[ \t\n\r\f]+/, ''));
export const trimEnd = (text, mode) => (mode === true ? text : text.replace(mode ? /[ \t]+$/ : /[ \t\n\r\f]+$/, ''));

const isBlock = (c) => ['block', 'flow-root', 'inline-block', 'list-item'].includes(c.properties?.display)
  || (c.properties?.display === undefined && ['div', 'p', 'li'].includes(c._tag ?? 'div'));

/** The bold words and the lines on them are ranges of the text: they end with it. */
function endRangesAt(c, text) {
  const cut = (list) => list?.map((r) => (r.end > text.length ? { ...r, end: text.length } : r))
    .filter((r) => r.end === undefined || r.end > r.start);
  if (c._decorations) c._decorations = cut(c._decorations);
  // Still with the text it was measured on (phrase-styles.mjs noteTextStyles).
  if (c._textStyles?.ranges) c._textStyles = { of: text, ranges: cut(c._textStyles.ranges) };
}

/**
 * A kept break that ends a block opens no line after it (css-text-3 §4.1.2: the
 * line it would open is empty). Compose measures one all the same and centred
 * the two lines of display-contents-text-inherit-002 as three. Removes that
 * last break of `pre-line` texts, in place; returns how many.
 */
export function dropFinalBreaks(components) {
  let dropped = 0;
  const walk = (c, last) => {
    const kids = Object.values(c.children ?? {}), ends = isBlock(c) || last;
    if (ends && kids.length === 0 && !c._pseudo && !c._runs && c.properties?.['white-space'] === 'pre-line' && /[^\n]\n$/.test(c._text ?? '')) {
      c._text = c._text.slice(0, -1);
      endRangesAt(c, c._text);
      dropped++;
    }
    kids.forEach((k, i) => walk(k, ends && i === kids.length - 1));
  };
  for (const c of Object.values(components ?? {})) walk(c, false);
  return dropped;
}
