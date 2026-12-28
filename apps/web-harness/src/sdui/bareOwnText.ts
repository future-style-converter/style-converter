// bareOwnText.ts — wave 57 lane L1: when may a childless component's own text NOT be wrapped?
//
// The capture skin puts the text of a childless component in a `display: block` span
// (PlaceholderContent in ComponentRenderer.tsx). That is harmless while the text is all the
// element holds. It is wrong as soon as something else belongs on the text's line: the block
// starts a new line after it, and the next thing starts another one, so
// `<div id=t1>` with `::before { content: "F" }` and the text "irst-letter" drew two lines
// (WPT css-pseudo/first-letter-with-before-after, css-display/display-contents-before-after-002).
//
// The tag rule (li, form controls, inline tags) stays in the renderer. This is the part that
// depends on the component's own styles and generated text.

/** The two facts the decision needs; a structural type so the tests need no whole component. */
interface OwnTextHost {
  pseudos?: { before?: unknown; after?: unknown } | null;
  text?: string | null;
  meta?: { sourceTag?: string | null } | null;
}

/** Displays whose text shares a line with something outside the text itself: the surrounding line
 *  (`inline`), the parent's (`contents` — css-display-3 §2.5: the element makes no box), or the
 *  item's own marker (`list-item` — css-lists-3 §3.5: an inside marker is the first inline box of
 *  the item, so a block after it leaves the marker alone on a line; the renderer's `li` rule is the
 *  same thing by tag, and any element can be a list item: css-lists/change-list-style-position-002). */
const TEXT_SHARES_A_LINE: ReadonlySet<string> = new Set(['inline', 'contents', 'list-item']);

/**
 * True when the text must stay a bare text node, exactly as the source markup has it.
 *
 * @param component the childless component.
 * @param display   its computed `display` as the web runtime wrote it (undefined = none declared).
 * @param textOverflow its `text-overflow`. The property is about the element's OWN line boxes (css-overflow-3 §5.1) and
 *                  is not inherited, so the text of a block inside it is cut without the ellipsis.
 */
export function ownTextStaysBare(component: OwnTextHost, display: unknown, textOverflow?: unknown): boolean {
  if (typeof textOverflow === 'string' && textOverflow !== 'clip') return true;
  // A cell with a box in it is not empty: `empty-cells: hide` (css-tables-3 §3.6) would draw it.
  if (/^t[dh]$/i.test(component.meta?.sourceTag ?? '') && !component.text) return true;
  // ::before / ::after are inline boxes beside the text unless they say otherwise (css-pseudo-4 §4.1),
  // and when they do say otherwise (block, float, absolute) a bare text node is laid out right too.
  if (component.pseudos?.before || component.pseudos?.after) return true;
  return typeof display === 'string' && TEXT_SHARES_A_LINE.has(display);
}

/**
 * True when a `br` component must be a real `<br>`.
 *
 * As a `<div>` it broke the line only by being a block, which it is while the wire gives it no `display`. A document read
 * from the live browser says `display: inline` (the computed value of a br), and an inline `<div>` breaks nothing: the two
 * lines of css-pseudo/first-line-inherited-no-transition ran together as soon as their text was bare.
 *
 * Wave 60: without a `display` too, as the product's own element table has it. Between `<div>`s every line is a block of
 * its own, and what counts lines (`widows`, a column of a stated height) found none. A break whose line is already
 * over, behind a block or a float, never gets here (LineBreaks.ts in the library).
 *
 * @param tag     the lower-case source tag.
 * @param display the declared `display` keyword of the component, null when the wire has none.
 */
export function isLineBreak(tag: string, display: string | null): boolean {
  return tag === 'br' && (display === null || display === 'inline');
}
