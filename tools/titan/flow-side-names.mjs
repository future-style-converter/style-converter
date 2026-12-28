// tools/titan/flow-side-names.mjs — `margin-inline-start` in a right-to-left box is the right margin (wave 60).
//
// WHY. bidi-bake.mjs places every word of a turned text by itself and then writes `direction: ltr` on the box, so that
// nothing is turned a second time. From then on a flow name of the box meant the other side: the margin of 40px in front
// of a Hebrew paragraph stood behind it, and took the place of the left margin the author had set. Before the direction
// goes, the flow names of the inline axis become the sides they name (css-logical-1 §4; css-writing-modes-4 §6.4).

const SIDE = { start: 'right', end: 'left' };
/** A flow name of the inline axis as the side it means in a right-to-left, horizontal box; null for every other name. */
export function physicalName(name) {
  let m = /^(margin-|padding-|scroll-margin-|scroll-padding-|inset-)inline-(start|end)$/.exec(name);
  if (m) return `${m[1] === 'inset-' ? '' : m[1]}${SIDE[m[2]]}`;
  if ((m = /^border-inline-(start|end)(-width|-style|-color)?$/.exec(name))) return `border-${SIDE[m[1]]}${m[2] ?? ''}`;
  if ((m = /^border-(start|end)-(start|end)-radius$/.exec(name))) return `border-${m[1] === 'start' ? 'top' : 'bottom'}-${SIDE[m[2]]}-radius`;
  return null;
}

/** Rename them in `props`, in place. A name keeps its place, so whatever stands later still wins. */
export function nameSides(props) {
  if (!props || !Object.keys(props).some((name) => physicalName(name) || AXES[name])) return;
  const entries = Object.entries(props);
  for (const [name] of entries) delete props[name];
  for (const [name, value] of entries) {
    for (const [to, v] of AXES[name]?.(value) ?? [[physicalName(name) ?? name, value]]) {
      delete props[to];
      props[to] = v;
    }
  }
}

/** The two-sided shorthands: `margin-inline: 4px 40px` is 4px on the right. */
const both = (prefix) => (value) => {
  const parts = String(value).trim().match(/(?:[^\s(]+(?:\([^)]*\))?|\([^)]*\))+/g) ?? [];
  if (parts.length < 1 || parts.length > 2) return [[prefix === '' ? 'inset-inline' : `${prefix}inline`, value]];
  return [[`${prefix}right`, parts[0]], [`${prefix}left`, parts[1] ?? parts[0]]];
};
const AXES = { 'margin-inline': both('margin-'), 'padding-inline': both('padding-'), 'inset-inline': both('') };
