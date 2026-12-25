// Wave 57 (lane L5, U1) — the `style` attribute of <html> and <body>.
//
// The element walker starts INSIDE <body>, and the synthetic body-root is
// built from stylesheet rules alone, so a declaration written on one of the
// two root tags reached nothing. `<html style="writing-mode: vertical-lr">`
// (css-writing-modes/img-intrinsic-size-contribution-001 and -002, the only
// two corpus documents with such an attribute) was laid out horizontally: the
// blue grid came out 358 px wide where the reference closes it at 204.

/**
 * The root-scope rules, followed by one rule per styled root tag.
 *
 * Appended LAST because the style attribute beats every normal rule of its
 * element (css-cascade-5 §6.1). Which of <html> and <body> wins a property
 * both declare stays the business of propsForBodyRoot's conflict pass.
 *
 * @param rules    the parsed stylesheet, in source order
 * @param tags     `[['html', attrs|null], ['body', attrs|null]]`
 * @param parseCss the extractor's own parser, so a style attribute goes
 *                 through the same declaration grammar as a rule block
 * @returns the input array itself when neither tag has a style, which keeps
 *          every other document byte-identical
 */
export function withRootInlineStyles(rules, tags, parseCss) {
  // One `html { … }` / `body { … }` rule per attribute that is really there.
  const inline = tags.flatMap(([tag, attrs]) =>
    (attrs?.style ? parseCss(`${tag} { ${attrs.style} }`) : []));
  return inline.length > 0 ? [...rules, ...inline] : rules;
}
