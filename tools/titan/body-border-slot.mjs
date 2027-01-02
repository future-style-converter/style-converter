// body-border-slot.mjs — wave-56 lane L6 (U3): a root or body element with a
// visible BORDER is a box around the content, so its children nest inside it.
//
// WHY: the extractor folds <html> and <body> into one synthetic `body-root`
// component and emits the body's children as its SIBLINGS. For a borderless,
// unsized body that is invisible. With a border it is not: the empty box
// collapses to a flat line and the content is drawn below it.
// MEASURED on wave56-open: css-values/calc-size-no-body-height-quirk-001 draws
// a 6-px bar where the reference has a frame around the text (web 0.9053), and
// css-writing-modes/inline-box-border-vlr-001 and the four
// css-position/position-{absolute,fixed}-root-element-{flex,grid} show the
// same picture. Those six are ALL the corpus documents with a root-scope
// border, and none of their 18 cells passes.
//
// WHY NOT MORE: wave 30 nested every body that declared an inherited property
// and both natives lost 0.16 on text-decoration-inset-001/002 (the decision
// block above shouldSlotBodyChildren). The trigger here is the border alone.
//
// Pure and dependency-free; the reference numbers are passed in by the caller.

/** css-backgrounds-3 §3.2: the line styles that paint (all but `none` / `hidden`). */
const PAINTING_STYLE = /(^|\s)(dotted|dashed|solid|double|groove|ridge|inset|outset)(\s|$)/i;

/** Every property that can set a border-STYLE: `border`, a side, a logical side, or a `-style` longhand. */
const STYLE_CARRIER =
  /^border(-(top|right|bottom|left|block|inline)(-(start|end))?)?(-style)?$/;

/** The matching properties that can set a border-WIDTH, longhands included. */
const WIDTH_CARRIER =
  /^border(-(top|right|bottom|left|block|inline)(-(start|end))?)?-width$/;

/** A width token that makes a side zero wide (`0`, `0px`, `0em` …). */
const ZERO_WIDTH = /(^|\s)0(\.0+)?([a-z]+)?(\s|$)/i;

/**
 * True when a root-scope property bag declares a border that paints. A border
 * whose own shorthand says `0`, or a bag whose `border-width` is all zero, has
 * nothing to draw and stays on the frozen sibling shape.
 */
export function bodyDeclaresVisibleBorder(props) {
  if (!props) return false;
  const entries = Object.entries(props).filter(([, v]) => typeof v === 'string');
  // An explicit all-zero width longhand silences every style (`border-width: 0`).
  const widths = entries.filter(([k]) => WIDTH_CARRIER.test(k)).map(([, v]) => v);
  if (widths.length > 0 && widths.every((v) => v.trim().split(/\s+/).every((t) => ZERO_WIDTH.test(t)))) {
    return false;
  }
  return entries.some(([k, v]) => STYLE_CARRIER.test(k)
    && PAINTING_STYLE.test(v)
    // Only the shorthands can carry a width beside the style; a colour
    // function's arguments (`rgb(0 0 0)`) are not widths, so they go first.
    && (k.endsWith('-style') || !ZERO_WIDTH.test(v.replace(/\([^)]*\)/g, ''))));
}

/**
 * The bag of the component that now HOLDS the content. A copy: the caller's
 * root bag stays as the cascade built it. The adjustments below exist
 * because one component stands in for two elements and a page:
 *
 *  - `display` declared on <html> only is dropped. There <body> is the one
 *    flex or grid ITEM and its children are ordinary blocks inside it; left
 *    on the box, `display: flex` would lay the paragraphs out as a row. A
 *    display declared on <body> really does apply to its children and stays.
 *  - an in-flow box with no height of its own gets the reference page's body
 *    floor (capture-browser-ref.mjs canvasFrameCss: `:where(body) {
 *    min-height: 100vh; box-sizing: border-box }`), in px because every
 *    runtime resolves it at once. Not when a height is declared
 *    (`calc-size(auto, size)` must hug its text), and not for an
 *    absolutely positioned root, whose insets already decide its height.
 *    At zero specificity in the reference, so any author value wins here too.
 *  - an `em` margin becomes px. The three composed canvases take the body's
 *    margin off this box and inset the page by it, but only when it is a
 *    concrete px value; left in `em`, iOS sizes the frame to the full viewport
 *    and pushes its right edge out of the picture.
 *
 * @param {Record<string,string>} props  the merged html+body bag
 * @param {string|undefined} bodyDisplay the `display` <body> itself declares
 * @param {number} viewportHeightPx      the reference's viewport height
 */
export function borderedBodyBox(props, bodyDisplay, viewportHeightPx) {
  const box = { ...props };
  if (bodyDisplay === undefined) delete box.display;
  if (REFERENCE_BODY && !isOutOfFlow(box) && !isSized(box)) {
    box['min-height'] = `${viewportHeightPx}px`;
    box['box-sizing'] ??= 'border-box';
  }
  emMarginsToPx(box);
  return box;
}

/** The scored pictures of Chrome give every <body> these rules. An ordinary page has none of them. */
export const REFERENCE_BODY = true;
const isOutOfFlow = (box) => /^(absolute|fixed)$/i.test((box.position ?? '').trim());
const isSized = (box) => ['height', 'block-size', 'min-height', 'min-block-size'].some((p) => box[p] !== undefined);

/** `box`, a <body> that is a box of its own (body-layout.mjs), with all the rules the reference gives it, in place. */
export function asInTheReference(box, viewportHeightPx) {
  if (!REFERENCE_BODY) return box;
  box.display ??= 'flow-root';
  box['box-sizing'] ??= 'border-box';
  // A table hands the height on to its rows (CSS 2.1 §17.5.3): a cell of 20px became as high as the screen, and on its own
  // page it is not.
  if (!isOutOfFlow(box) && !isSized(box) && !/^(inline-)?table$/i.test(box.display)) box['min-height'] = `${viewportHeightPx}px`;
  return box;
}

/** One `<number>em` token. */
const EM = /^(-?(?:\d+\.?\d*|\.\d+))em$/i;

/**
 * Rewrites the `em` tokens of every margin declaration, in place, against the
 * box's own font size (css-values-4 §6.1.1). Only when that size is known here:
 * a px `font-size`, or none at all (the reference's 16 px). Anything else — a
 * relative font size, a `font` shorthand, `calc()` — is left as written.
 */
function emMarginsToPx(box) {
  const declared = box['font-size'] ?? (box.font === undefined ? '16px' : '');
  const size = /^(\d+\.?\d*|\.\d+)px$/i.exec(declared.trim());
  if (!size) return;
  for (const [key, value] of Object.entries(box)) {
    if (!/^margin(-|$)/.test(key) || typeof value !== 'string') continue;
    box[key] = value.trim().split(/\s+/).map((token) => {
      const em = EM.exec(token);
      // Trimmed float noise: 1.1em of 20px is 22px, not 22.000000000000004px.
      return em ? `${+(parseFloat(em[1]) * parseFloat(size[1])).toFixed(6)}px` : token;
    }).join(' ');
  }
}
