// tools/titan/post-load-decoration.mjs — the text decoration a script leaves behind (wave 58, lane L12 U1).
//
// WHY. The post-load overlay writes the settled page's computed values onto the statically read components, but no
// text-decoration property was among them. css-text-decor/text-decoration-{line,color,style}-recalc set one of them
// from an onload handler; all three shipped with the value from before the script and drew the red or the wrong line.
//
// HOW. `text-decoration` is a shorthand of line, style, colour and thickness (css-text-decor-4 §2.6), none of them
// inherited, so an element's computed line is `none` unless a rule names it. That is what decides here: `none` takes
// the declaration away, anything else is written as longhands with the initial values left out.

/** What the page walker reads for this module. */
export const DECORATION_PROPERTIES = [
  'text-decoration-line', 'text-decoration-style', 'text-decoration-color', 'text-decoration-thickness',
];

/** Elements the browser's own style sheet decorates (html.css). The extractor delivers those lines by itself, or
 *  leaves them out on purpose, so a line with no static declaration is no sign of a script here. */
const UA_DECORATED_TAGS = new Set(['a', 'u', 'ins', 's', 'strike', 'del', 'abbr', 'acronym']);

/** Every key of the family; the overlay replaces them as one, or a stale one would win over a new one. */
const FAMILY = ['text-decoration', ...DECORATION_PROPERTIES];

/**
 * Write the settled decoration of one element onto its component. `styles` holds the computed values of
 * DECORATION_PROPERTIES and `color`; `tag` is the element's name.
 *
 * A component with `_decorations` holds the lines of elements that were folded into it (extract-fixture's inline
 * collapse). Its keys then do not say what the element itself declares, so it is left alone.
 */
export function overlayDecoration(cmp, styles, tag = '') {
  const line = styles['text-decoration-line'];
  if (!line || cmp._decorations) return;                               // not read, or not this element's own line
  const props = cmp.properties;
  const declared = FAMILY.some((k) => props[k] !== undefined);
  if (!declared && (line === 'none' || UA_DECORATED_TAGS.has(String(tag).toLowerCase()))) return;
  // A colour the page names stays even when it equals the text colour: a child of another colour keeps the line's.
  const namedColour = props['text-decoration-color'] !== undefined
    || /[a-z(]/i.test(String(props['text-decoration'] ?? '').replace(NOT_A_COLOUR, ''));
  for (const k of FAMILY) delete props[k];
  props['text-decoration-line'] = line;                                // also `none`: it may undo a line of the tag
  if (line === 'none') return;
  const { 'text-decoration-style': style, 'text-decoration-color': colour, 'text-decoration-thickness': thick } = styles;
  if (style && style !== 'solid') props['text-decoration-style'] = style;
  if (colour && (namedColour || colour !== styles.color)) props['text-decoration-color'] = colour;
  if (thick && thick !== 'auto') props['text-decoration-thickness'] = thick;
}

/** The words and lengths of the shorthand that are no colour (css-text-decor-4 §2.1, §2.2, §2.4). */
const NOT_A_COLOUR = new RegExp('\\b(?:none|underline|overline|line-through|blink|spelling-error|grammar-error|solid|'
  + 'double|dotted|dashed|wavy|auto|from-font|currentcolor|initial|inherit|unset|revert)\\b|-?[\\d.]+(?:[a-z]+|%)?', 'gi');

/** A script that writes `element.classList = "…"`. The property forwards to `className` ([PutForwards=value], DOM
 *  §7.1), so it changes the page like `.className =`, which the bucketer's script rule knows; this spelling it does
 *  not (css-text-decor/text-decoration-propagation-dynamic-001). */
export const assignsClassList = (html) => /<script\b[\s\S]*?\.classList\s*=(?!=)/i.test(String(html ?? ''));
