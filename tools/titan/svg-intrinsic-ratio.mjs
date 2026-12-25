//
// tools/titan/svg-intrinsic-ratio.mjs — wave-56 lane L19, unit U1.
//
// Answers ONE question about an SVG file: does it have an intrinsic aspect
// ratio? The pre-raster hop (svg-preraster.mjs) turns every vector into a PNG,
// and a PNG always has two dimensions, hence always a ratio. A vector may not:
// css-ui's w100.svg declares a width and nothing else, so CSS 2.1 §10.4 must
// NOT use its ratio table on it. The hop asks this module and marks the raster
// of a ratio-less vector in its file name, so both natives can tell.
//
// The rule is css-images-3 §4.1 applied to SVG 2 §8.12 "Intrinsic sizing
// properties of SVG content":
//   * width AND height both absolute → the ratio is width ÷ height;
//   * otherwise a usable viewBox     → the ratio is the viewBox's;
//   * otherwise                      → there is no ratio.
// `auto` (the initial value) and percentages are not absolute.
//
// Text-based on purpose: the hop needs the answer on a CACHE HIT too, when no
// browser is running. Chromium's own answer (an `<img>` at two widths, does its
// auto height follow?) was compared once for the seven vectors of the corpus:
// only w100.svg and h100.svg have no ratio, as here.

/** The root element's start tag, or null when the text holds no `<svg>`.
 *  Comments, the XML prolog and a DOCTYPE may all precede it, and a comment
 *  may even contain the characters "<svg", so the scan steps over each comment
 *  whole. Nothing is stripped: the text is only read, never written back. */
function rootStartTag(text) {
  // Left to right, a comment or a start tag, whichever comes first; group 1 is
  // the tag. Quoted values are consumed whole, so a `>` inside one cannot end it.
  for (const m of text.matchAll(/<!--[\s\S]*?-->|(<svg\b(?:[^>"']|"[^"]*"|'[^']*')*>)/gi)) {
    if (m[1]) return m[1];
  }
  return null;
}

/** One attribute's value out of a start tag, or null. The leading whitespace
 *  requirement keeps `stroke-width` from answering for `width`. */
function attr(tag, name) {
  const m = tag.match(new RegExp(`\\s${name}\\s*=\\s*(?:"([^"]*)"|'([^']*)')`, 'i'));
  return m ? (m[1] ?? m[2]).trim() : null;
}

/** Is this `width`/`height` value an ABSOLUTE length greater than zero? A bare
 *  number is px in SVG. A percentage resolves against a viewport the file does
 *  not have, so it is not an intrinsic dimension (SVG 2 §8.12). */
function isAbsoluteLength(v) {
  const m = v === null ? null : v.match(/^\+?(\d*\.?\d+(?:e[+-]?\d+)?)([a-z]*)$/i);
  return m !== null && Number(m[1]) > 0;
}

/** Is this `viewBox` usable — four numbers with a positive size? A zero-sized
 *  one gives no ratio (it disables rendering, SVG 2 §8.6). */
function isUsableViewBox(v) {
  const n = v === null ? [] : v.split(/[\s,]+/).filter(Boolean).map(Number);
  return n.length === 4 && n.every(Number.isFinite) && n[2] > 0 && n[3] > 0;
}

/**
 * Does this SVG have an intrinsic aspect ratio?
 *
 * TRUE when the text cannot be read as SVG at all: "has a ratio" is what every
 * raster claimed before this module existed, so an unreadable file keeps its
 * old behaviour instead of silently taking the new one. A size written in a
 * `style` attribute is treated the same way, because this module reads
 * attributes only and would otherwise report "no width" for a file with one.
 */
export function svgHasIntrinsicRatio(svgText) {
  const tag = rootStartTag(String(svgText));
  if (tag === null) return true;
  // `(?:^|;)` anchors on a declaration start, so `stroke-width:` is not a size.
  if (/(?:^|;)\s*(?:width|height|aspect-ratio)\s*:/i.test(attr(tag, 'style') ?? '')) return true;
  if (isUsableViewBox(attr(tag, 'viewBox'))) return true;
  return isAbsoluteLength(attr(tag, 'width')) && isAbsoluteLength(attr(tag, 'height'));
}
