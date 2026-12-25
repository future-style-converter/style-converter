//
// tools/titan/marker-string-bake.mjs — wave 56, lane L4 (U4): `li::marker { content:
// "x" }` written as `list-style-type: "x"` on the list item itself.
//
// WHY. css-lists-3 §3.3 defines the two as the same marker box: "`<string>`: the
// element's marker string is the specified <string>", and css-pseudo-4 §4.2 lets
// `content` on `::marker` name that string directly. The wire has a slot for the
// first form (ListStyleType, which every runtime paints as the marker) and only an
// unread `pseudos.marker` bucket for the second, so css-pseudo/first-letter-skip-
// marker painted "2." and "•" for `::marker { content: '::marker ' }` on the two
// natives, and web painted its own counter AND an extra box beside it.
//
// SCOPE — one plain string, nothing else:
//   • `counter()`, `attr()`, images, quotes and lists of parts stay where they are
//     (they need a value this pass does not have);
//   • `none` / `normal` are not strings and stay (web honours `none`);
//   • an item with a marker IMAGE is left alone: `content` beats the image, a
//     `list-style-type` string does not;
//   • the property is INHERITED and `::marker` is not, so an item with a nested
//     list item that would pick the string up is left alone (see `leaksInto`).
//
// Pure: no browser, no source text. Runs right before the counter-style bake.

// Tags whose UA rule sets `list-style-type` afresh, so nothing inherits through them.
const LIST_CONTAINERS = new Set(['ol', 'ul', 'menu', 'dir']);

// Exactly one CSS string token, either quote; an escaped quote does not end it.
const ONE_STRING_RX = /^(?:"(?:[^"\\\n]|\\[\s\S])*"|'(?:[^'\\\n]|\\[\s\S])*')$/;

// The component's tag, lower-cased; '' for a synthetic node.
const tagOf = (cmp) => String(cmp?._tag ?? '').toLowerCase();

/** Does this box generate a `::marker`? css-display-3: `display` includes `list-item`
 *  — which is the UA default of an `<li>` that declares no display of its own. */
export function isListItem(cmp) {
  const display = String(cmp?.properties?.display ?? '').trim().toLowerCase();
  return display ? display.split(/\s+/).includes('list-item') : tagOf(cmp) === 'li';
}

/** True when a `list-style-type` put on `cmp` would reach another list item below it:
 *  the walk stops at a list container (UA rule) and at any box declaring its own type. */
export function leaksInto(cmp) {
  return Object.values(cmp?.children ?? {}).some((child) => {
    // The UA rule for ol/ul/menu/dir beats inheritance.
    if (LIST_CONTAINERS.has(tagOf(child))) return false;
    // So does the child's own declaration (the shorthand always sets the type).
    if (child?.properties?.['list-style-type'] || child?.properties?.['list-style']) return false;
    // A list item here would change its marker; otherwise look further down.
    return isListItem(child) || leaksInto(child);
  });
}

/** An image marker in force on the item itself, from the longhand or the shorthand. */
function hasMarkerImage(props) {
  const image = String(props?.['list-style-image'] ?? '').trim().toLowerCase();
  return (image !== '' && image !== 'none') || /url\(|gradient\(|image-set\(/i.test(props?.['list-style'] ?? '');
}

/** Bake every eligible item of one component subtree; returns how many moved. */
function bakeNode(cmp) {
  // Children first or last makes no difference: the leak test reads authored types only
  // on boxes BELOW the item, and a child baked here gains its own declaration.
  let moved = 0;
  for (const child of Object.values(cmp?.children ?? {})) moved += bakeNode(child);
  const marker = cmp?._pseudo?.marker;
  const content = marker?.properties?.content;
  // Not a lone string (or no `content` at all): out of scope, untouched.
  if (typeof content !== 'string' || !ONE_STRING_RX.test(content.trim())) return moved;
  // No marker box, an image marker, or an inheriting descendant: keep the author's form.
  if (!isListItem(cmp) || hasMarkerImage(cmp.properties) || leaksInto(cmp)) return moved;
  // The item now names its marker string; a later `list-style` shorthand on the same
  // item would reset it on the way to the runtime, so the longhand goes in last.
  const { 'list-style-type': _replaced, ...rest } = cmp.properties ?? {};
  cmp.properties = { ...rest, 'list-style-type': content.trim() };
  // The content is delivered; any OTHER ::marker declaration (colour, font) stays.
  delete marker.properties.content;
  if (Object.keys(marker.properties).length === 0) delete cmp._pseudo.marker;
  if (Object.keys(cmp._pseudo).length === 0) delete cmp._pseudo;
  return moved + 1;
}

/** Bake a whole fixture in place; returns the number of list items changed. */
export function bakeMarkerStrings(fixture) {
  return Object.values(fixture?.components ?? {}).reduce((n, root) => n + bakeNode(root), 0);
}
