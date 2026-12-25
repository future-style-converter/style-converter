// FieldsetBorderColor.ts — wave-57 L12-U1: the colour of a <fieldset> border
// whose author wrote a border shorthand WITHOUT a colour.
//
// `border: 20px solid` leaves the colour out, and a shorthand resets every
// longhand it leaves out to its initial value (css-cascade-4 §3.1), which for
// border-color is `currentcolor` (css-backgrounds-3 §3.1). The converter only
// writes the longhands the author named, so the wire has the width and the
// style and no colour. On an ordinary element the missing key means
// `currentcolor` anyway. A <fieldset> is the one block element whose UA rule
// carries a border colour of its own (html.css: `border: 2px groove
// ThreeDFace`), so there the missing key let the UA's pale grey through where
// the author's page is black (css-contain/contain-inline-size-fieldset).

/** The four physical sides; the shorthands expand to these only. */
const SIDES = ['Top', 'Right', 'Bottom', 'Left'];

/**
 * The colour keys a fieldset's border shorthand reset, or null when nothing
 * has to be written.
 *
 * A side counts only when the wire declares BOTH its width and a painted
 * style: that pair is what a `border`-family shorthand with its colour left
 * out expands to. A lone `border-style: solid` longhand resets nothing — there
 * the browser really does keep the UA colour — so it is left alone.
 *
 * KNOWN LIMIT: the two longhands `border-width: 2px; border-style: solid`,
 * without a shorthand, reset no colour either, and the browser keeps its grey
 * there. The converter writes the same width and style for them as for
 * `border: 2px solid`, so the wire cannot tell the two apart, and this
 * function paints the text colour for both. The shorthand is the case the
 * corpus has (contain-inline-size-fieldset); no scored test has the pair of
 * longhands. Telling them apart needs the converter to write `currentcolor`
 * for the colour a shorthand leaves out.
 *
 * @param sourceTag the element the component came from (`meta.sourceTag`).
 * @param styles    the style object the engine built from the wire.
 */
export function fieldsetBorderColor(
  sourceTag: string | null | undefined,
  styles: Readonly<Record<string, unknown>>,
): Record<string, string> | null {
  // Every other tag: a missing border colour already computes to currentcolor.
  if (typeof sourceTag !== 'string' || sourceTag.toLowerCase() !== 'fieldset') return null;
  const reset: Record<string, string> = {};
  for (const side of SIDES) {
    const style = styles[`border${side}Style`];
    // `none` / `hidden` paint no edge, so their colour is of no interest.
    if (typeof style !== 'string' || style === 'none' || style === 'hidden') continue;
    // No declared width → not the shorthand pattern (see the doc above).
    if (styles[`border${side}Width`] === undefined) continue;
    // A declared colour is the author's own and always wins.
    if (styles[`border${side}Color`] !== undefined) continue;
    reset[`border${side}Color`] = 'currentcolor';
  }
  // Null keeps every other fieldset's style object byte-identical.
  return Object.keys(reset).length === 0 ? null : reset;
}
