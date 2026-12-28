// tools/titan/ua-abbreviation.mjs — the browser's own dotted line under `<abbr title="…">` (wave 60).
//
// HTML §15.3.4: `abbr[title], acronym[title] { text-decoration: dotted underline }`. The reader has no browser sheet, and
// the wire carries no title, so the word stood without its line on all three runtimes.

/** The declarations to add to the element's own `props`, or null. */
export function uaAbbreviationProps(tag, attrs, props) {
  if ((tag !== 'abbr' && tag !== 'acronym') || attrs?.title === undefined || props?.all !== undefined) return null;
  const out = {};
  if (props?.['text-decoration'] !== undefined) return null;
  if (props?.['text-decoration-line'] === undefined) out['text-decoration-line'] = 'underline';
  if (props?.['text-decoration-style'] === undefined) out['text-decoration-style'] = 'dotted';
  return out;
}
