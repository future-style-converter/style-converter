// Wave 56 (lane L16, U2) — hand a table row's writing mode to its cells.
//
// `writing-mode`, `text-orientation` and `line-height` do not apply to table
// rows and row groups, but they are inherited (css-writing-modes-4 §3.2,
// §5.1), so a cell under `tr { writing-mode: vertical-rl }` is itself
// vertical. The extracted document lost that on all three runtimes: Chrome
// refuses to compute a vertical mode on the row boxes the web runtime
// rebuilds from separate style rules, and neither native carried
// `text-orientation` down when this was written (they do since later in
// wave 56; the web still needs the value here). The cell of ch-units-vrl-001/002/005/006 was
// therefore laid out horizontally. Writing the inherited declarations on the
// cell itself is what the cascade computes anyway.

// The boxes the three properties do not apply to but pass through.
const ROW_TAGS = new Set(['tr', 'tbody', 'thead', 'tfoot']);

// The cells that inherit from them.
const CELL_TAGS = new Set(['td', 'th']);

// The inherited properties a row can only mean for its cells.
const PASSED_DOWN = ['writing-mode', 'text-orientation', 'line-height'];

// A line-height that resolves against the DECLARING element's font: every
// unit except the bare number (inherited as a factor) and absolute lengths.
const FONT_RELATIVE = /(?:em|ex|ch|ic|cap|lh|%)\b|%/i;

// Keywords that mean "the parent's value" for these three properties. They are
// all inherited, so `unset` is `inherit` (css-cascade-4 §7.3), and with no UA
// rule for them on a cell or a row `revert` ends there too.
const DEFER_TO_PARENT = /^(?:inherit|unset|revert|revert-layer)$/i;

// Does this bag settle `name` itself, rather than hand it to its parent?
const settles = (props, name) => name in props
  // The value may still carry its priority flag.
  && !DEFER_TO_PARENT.test(String(props[name]).replace(/!\s*important\s*$/i, '').trim());

// The lossy mark of a cell whose row line-height could not be written on it.
export const ROW_LINE_HEIGHT_DROPPED_REASON = 'row-line-height-not-baked';

// `font` resets line-height and sets the size, so it counts as both.
const setsFont = (props) => 'font' in props || 'font-size' in props;

/**
 * The declarations a cell must be given because a row above it holds them.
 * `props` is empty for every element that is not a cell under a declaring row.
 * `lineHeightDropped` is true when the cell does inherit a row's line-height
 * but the value cannot be expressed on it; the caller marks the cell lossy.
 *
 * @param tag          the element's tag name
 * @param ownProps     its resolved declarations; only `inherit` and its kin are replaced
 * @param ancestors    document-order ancestor chain, root first
 * @param resolveProps `(tag, attrs, ancestors, pos) → { props }`
 * @returns {{ props: Record<string, string>, lineHeightDropped: boolean }}
 */
export function rowInheritedProps(tag, ownProps, ancestors, resolveProps) {
  const out = {};
  let lineHeightDropped = false;
  // Only cells read the row's values.
  if (!CELL_TAGS.has(tag)) return { props: out, lineHeightDropped };
  // True once an element at or below the row under inspection changed the
  // font: a font-relative line-height would then resolve to another length.
  let fontChanged = setsFont(ownProps);
  // A cell's own `font` shorthand resets line-height: nothing is inherited.
  const cellResetsLineHeight = 'font' in ownProps;
  // …unless `line-height: inherit` stands beside it. The merged bag does not
  // say which of the two came last, so that pair is reported, not guessed.
  const resetIsUnsure = cellResetsLineHeight && 'line-height' in ownProps;
  // Nearest first, and only through the unbroken run of row boxes: from the
  // table outwards the ordinary inheritance channels already work.
  for (let i = (ancestors?.length ?? 0) - 1; i >= 0; i--) {
    const a = ancestors[i];
    if (!ROW_TAGS.has(a.tag)) break;
    const { props } = resolveProps(a.tag, a.attrs, ancestors.slice(0, i), a.pos ?? null);
    for (const name of PASSED_DOWN) {
      // Not settled here, or already settled closer to the cell.
      if (!settles(props, name) || settles(ownProps, name) || name in out) continue;
      if (name === 'line-height') {
        // This row's value is the inherited one even if it cannot be written:
        // a row further out must not answer in its place.
        if (lineHeightDropped) continue;
        // The reset above wins over anything a row says.
        if (cellResetsLineHeight && !resetIsUnsure) continue;
        // A relative length that would change its meaning on the cell stays
        // where it is: the wrong length is worse than the default one.
        if (resetIsUnsure || (fontChanged && FONT_RELATIVE.test(String(props[name])))) {
          lineHeightDropped = true;
          continue;
        }
      }
      out[name] = props[name];
    }
    // Rows further out see this row's font change too.
    fontChanged = fontChanged || setsFont(props);
  }
  return { props: out, lineHeightDropped };
}
