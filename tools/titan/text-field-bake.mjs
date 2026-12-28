// tools/titan/text-field-bake.mjs — wave 57 lane L2 unit U5: a text input the
// author did not style stays a plain text input, and shows its placeholder.
//
// THE DEFECT, seen in css-cascade/revert-layer-015 and css-pseudo/
// first-line-and-placeholder: the post-load overlay writes the computed style
// of every element, and the computed border of a bare `<input>` is `2px inset`
// with 1px/2px padding. Written down as if the author had asked for it, that
// border switches Chromium's native text field off (the picture's thin 1px
// frame became a sunken 2px one) and the native runtimes drew it around their
// own frame. The placeholder text and its `::placeholder` colours were not
// carried at all.
//
// THE RULE. The page is asked for a PRISTINE text input: one in a closed
// shadow root, which no page style can reach. A value that equals the pristine
// one restates the browser's default and is not written, provided the frame
// (border, padding, background) is wholly pristine and the author named none
// of it — any other field has already lost the native look, and keeps today's
// bake. This is the rule `barControlAuthorBoxSuppression` states for
// progress/meter, for a control whose defaults are not the initial values.
//
// `::placeholder` colours ride `_attrs` as computed CSS colour tokens, and
// only where the page changed them (schema/spec/04-metadata-fields.md).

/** The author-sensitive frame: all of it must be pristine. */
export const FRAME = ['top', 'right', 'bottom', 'left'].flatMap((side) => [
  `border-${side}-width`, `border-${side}-style`, `border-${side}-color`, `padding-${side}`,
]).concat('background-color');

/** What a pristine value may be left out for: the frame, plus the box facts
 *  every runtime's own text field already has. None of them is inherited, so
 *  leaving one out cannot expose an ancestor's value. */
export const BOX = ['width', 'height', 'box-sizing', 'display', 'overflow-x', 'overflow-y'];

/** Static keys that mean "the author styled the frame", by prefix. */
const AUTHOR_FRAME = ['border', 'background', 'padding'];

const NONE = new Set();

/**
 * The computed names the overlay must NOT write for this component.
 *
 * @param field  the walk record's `field` (only text inputs have one)
 * @param styles the element's computed snapshot
 * @param props  the STATIC property bag, before the overlay touched it
 * @param bare   the pristine input's snapshot (`readBareField`), or null
 */
export function bareFieldSuppression(field, styles, props, bare) {
  if (!field || field.inkOnly || !bare) return NONE;
  // An authored frame devolves the control on both sides: nothing to undo.
  if (Object.keys(props ?? {}).some((k) => AUTHOR_FRAME.some((p) => k.startsWith(p)))) return NONE;
  // A script (or a rule the static pass could not read) changed the frame.
  if (FRAME.some((name) => styles[name] !== bare.styles[name])) return NONE;
  const box = BOX.filter((name) => props?.[name] === undefined && styles[name] === bare.styles[name]);
  return new Set([...FRAME, ...box]);
}

/** Write the `::placeholder` colours the page changed onto `_attrs`, beside
 *  the `placeholder` text the static pass put there. Without that text the
 *  pseudo-element paints nothing. */
export function applyPlaceholderInk(cmp, field, bare) {
  if (!field || !bare || !cmp?._attrs?.placeholder) return;
  if (field.color !== bare.field.color) cmp._attrs.placeholderColor = field.color;
  if (field.background !== bare.field.background) cmp._attrs.placeholderBackground = field.background;
}

/** PAGE FUNCTION (serialised): computed style of a text input no page rule
 *  reaches. The host is removed again before the function returns. */
function inPageBareField(names) {
  const host = document.createElement('div');
  document.documentElement.appendChild(host);
  const input = document.createElement('input');
  // Without the attribute the pseudo-element does not exist and answers with
  // the field's own colour.
  input.placeholder = 'x';
  host.attachShadow({ mode: 'closed' }).appendChild(input);
  const cs = getComputedStyle(input);
  const ink = getComputedStyle(input, '::placeholder');
  const out = {
    styles: Object.fromEntries(names.map((n) => [n, cs.getPropertyValue(n)])),
    field: { color: ink.color, background: ink.backgroundColor },
  };
  host.remove();
  return out;
}

/** The pristine snapshot, or null for a page without a text input. */
export async function readBareField(page, records) {
  if (!records.some((r) => r.field)) return null;
  return page.evaluate(inPageBareField, [...FRAME, ...BOX]);
}
