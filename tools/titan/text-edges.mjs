// tools/titan/text-edges.mjs — wave 57: the white space a component's text lost
// at its ends when the extractor trimmed it.
//
// Trimming is right for a text that is a whole line: css-text-3 §4.1.2 removes
// white space at both ends of a line. It is wrong as soon as a later step puts
// something else on that line, and by then the text no longer says whether a
// space stood there. So the fact is noted when the text is read.
//
// A side channel, not a wire key: it is needed only until the lines are built.

/** Component (or tree node) → did its source text begin and end with white space? */
const EDGES = new WeakMap();

/** Remember whether the RAW text began and ended with white space. */
export function noteTextEdges(target, raw) {
  EDGES.set(target, { before: /^[ \t\n\r\f]/.test(raw), after: /[ \t\n\r\f]$/.test(raw) });
  return target;
}

/** The same note on the component made from that text. */
export function passTextEdges(from, cmp) {
  if (EDGES.has(from)) EDGES.set(cmp, EDGES.get(from));
  return cmp;
}

/** The note, or undefined when nobody made one (the text is then as it is). */
export const textEdges = (c) => EDGES.get(c);
