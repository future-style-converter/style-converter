// Wave 57 (lane L3, U3) — what ONE decorating box draws, for the
// `_decorations` list: over which part of the run, with which inset, offset,
// thickness and style.
//
// extract-fixture.mjs flattens `the quick <u>brown</u> fox` to one run and
// lists the lines that paint over it. The list said only line and colour, so
// every runtime underlined the whole sentence (css-text-decor/text-
// decoration-inset-001 and fourteen siblings), drew the dashed and wavy lines
// of text-decoration-style-multiple solid, and could not tell which of two
// underlines `text-underline-offset` belongs to (inset-009).
//
// Added keys on an entry, all optional and all omitted when they say nothing
// new (schema/spec/04-metadata-fields.md):
//   start, end  UTF-16 offsets into the run's text; absent = the whole run
//   inset       `text-decoration-inset` as written ("10px -10px")
//   offset      `text-underline-offset`, for underlines only
//   thickness   `text-decoration-thickness`
//   style       `text-decoration-style`
// The last three are written when the boxes of one run disagree with the
// component's flat properties, which hold a single merged value.

// css-text-decor-4 §2.2 style keywords, to pick them out of the shorthand.
const STYLES = new Set(['solid', 'double', 'dotted', 'dashed', 'wavy']);

// Split on white space outside parentheses (`calc(1px + 2px)` is one token).
const tokens = (value) => String(value).match(/(?:[^\s(]+(?:\([^)]*\))?|\([^)]*\))+/g) ?? [];

// `auto`, `solid`, `0px` and "nothing" all mean: the initial value.
const isInitial = (key, value) => value == null
  || value === (key === 'style' ? 'solid' : 'auto');

/**
 * The modifiers one element declares, in lower case; null = not declared.
 * A `text-decoration` shorthand resets style and thickness (css-text-decor-4
 * §2.5), so their initial value counts as declared there.
 */
export function decorationModifiers(props) {
  const shorthand = props['text-decoration'] ?? props['-webkit-text-decoration'];
  const parts = shorthand ? tokens(shorthand).map((t) => t.toLowerCase()) : [];
  const low = (v) => (v == null ? null : String(v).trim().toLowerCase());
  return {
    style: low(props['text-decoration-style'])
      ?? (shorthand ? parts.find((t) => STYLES.has(t)) ?? 'solid' : null),
    // A length or `from-font` in the shorthand is its thickness.
    thickness: low(props['text-decoration-thickness'])
      ?? (shorthand ? parts.find((t) => /^[\d.]/.test(t) || t === 'from-font') ?? 'auto' : null),
    // Not part of the shorthand, and INHERITED (css-text-decor-4 §2.8).
    offset: low(props['text-underline-offset']),
    // Not inherited; `0` in any unit trims nothing, so it is left out.
    inset: insetOf(props['text-decoration-inset']),
  };
}

/** `text-decoration-inset` as written, or null when it changes nothing. */
export function insetOf(value) {
  if (value == null) return null;
  const t = tokens(value);
  // One or two components (css-text-decor-4 §2.6); anything else is invalid.
  if (t.length < 1 || t.length > 2) return null;
  return t.every((x) => /^[-+]?(?:0+\.?0*|\.0+)[a-z%]*$/i.test(x)) ? null : t.join(' ').toLowerCase();
}

/**
 * Where each element of a flattened run starts and ends in the run's text,
 * in document order of the open tags. Returns null when the markup does not
 * nest cleanly or does not flatten to `text` — the caller then keeps the
 * old whole-run answer.
 */
export function elementRanges(html, text, preserveWhitespace, decode) {
  let out = '';
  const ranges = [];
  const open = [];
  for (const [token] of String(html).matchAll(/<!--[\s\S]*?-->|<[^>]*>|[^<]+/g)) {
    if (token.startsWith('<!')) continue;                  // comments, doctype
    if (token.startsWith('</')) {                          // end tag
      const r = open.pop();
      if (!r) return null;                                 // nothing to close
      r.end = out.length;
      continue;
    }
    if (token.startsWith('<')) {                           // start tag
      const r = { start: out.length, end: 0 };
      ranges.push(r);
      open.push(r);
      continue;
    }
    // Text: the same decode and css-text-3 §4.1.1 collapse as the run's own
    // flattening, with the white space kept inside the element that wrote it.
    const decoded = decode(token);
    if (preserveWhitespace === 'pre-line') { out = appendPreLine(out, decoded, ranges); continue; }
    for (const ch of decoded) {
      const space = !preserveWhitespace && /[ \t\n\r\f]/.test(ch);
      if (!space) out += ch;
      else if (out !== '' && !out.endsWith(' ')) out += ' ';
    }
  }
  if (open.length) return null;                            // an unclosed tag
  // The run drops its trailing space; ranges end with the run.
  const kept = preserveWhitespace === true ? out : out.replace(/ $/, '');
  if (kept !== text) return null;
  for (const r of ranges) {
    r.start = Math.min(r.start, kept.length);
    r.end = Math.min(r.end, kept.length);
  }
  return ranges;
}

/**
 * `out` with one more text of a `white-space: pre-line` run (css-text-3 §4.1.1):
 * a line break stays, the spaces around it go, also when another element wrote
 * them (`<b>b </b>\n`): its range then ends before the space.
 */
function appendPreLine(out, text, ranges) {
  for (const ch of text.replace(/\r\n?|\f/g, '\n')) {
    if (ch === '\n') {
      if (out.endsWith(' ')) {
        out = out.slice(0, -1);
        for (const r of ranges) {
          r.start = Math.min(r.start, out.length);
          r.end = Math.min(r.end, out.length);
        }
      }
      out += '\n';
    } else if (ch !== ' ' && ch !== '\t') out += ch;
    else if (out !== '' && !/[ \n]$/.test(out)) out += ' ';
  }
  return out;
}

/** How many elements a fragment holds (its open tags). */
export const countElements = (html) =>
  [...String(html).matchAll(/<!--[\s\S]*?-->|<[^>]*>/g)]
    .filter(([t]) => !t.startsWith('</') && !t.startsWith('<!')).length;

/** Does this range hold no text of the run? `<u></u>` in front of a word is
 *  such a box: the browser draws no line for it (css-text-decor-4 §2.1 draws
 *  over text), and the schema has no empty range (`end` is at least 1). */
export const isEmptyRange = (r) => !!r && r.end <= r.start;

/**
 * The entries a runtime needs, from the complete per-box list.
 * `flat` holds the component's own merged modifiers: a value that equals
 * them on every line is left out, because the runtimes read it there.
 * A box without text is left out too, before its modifiers can count.
 */
export function wireEntries(allBoxes, textLength, flat) {
  const boxes = allBoxes.filter((b) => !isEmptyRange(b));
  // Written for all lines or for none, so "absent" keeps one meaning.
  const needed = (key, list) => list.some((b) =>
    (isInitial(key, b[key]) ? null : b[key]) !== (isInitial(key, flat[key]) ? null : flat[key]));
  const underlines = boxes.filter((b) => b.line === 'underline');
  const style = needed('style', boxes);
  const thickness = needed('thickness', boxes);
  // Two underlines share one flat offset only if each is told so.
  const offset = needed('offset', underlines)
    || (underlines.length > 1 && !isInitial('offset', flat.offset));
  return boxes.map((b) => ({
    line: b.line,
    ...(b.color != null ? { color: b.color } : {}),
    // A box around the whole run needs no range.
    ...(b.start > 0 || b.end < textLength ? { start: b.start, end: b.end } : {}),
    ...(b.inset ? { inset: b.inset } : {}),
    ...(offset && b.line === 'underline' ? { offset: b.offset ?? 'auto' } : {}),
    ...(thickness ? { thickness: b.thickness ?? 'auto' } : {}),
    ...(style ? { style: b.style ?? 'solid' } : {}),
  }));
}

/**
 * The list for an element that keeps its own box and declares an inset
 * (`<u>ultra-<sup>quick</sup></u>`, inset-005/006/011/014): the property has
 * no other channel to the runtimes. Null for every element without one.
 * `lines` and `color` are the element's own contribution.
 */
export function ownInsetEntries(props, { lines, color }) {
  const inset = insetOf(props['text-decoration-inset']);
  if (!inset || lines.length === 0) return null;
  const c = color ?? props.color ?? null;
  const hasColor = c != null && String(c).trim().toLowerCase() !== 'currentcolor';
  return lines.map((line) => ({ line, ...(hasColor ? { color: c } : {}), inset }));
}
