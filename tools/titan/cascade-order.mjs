// tools/titan/cascade-order.mjs — the order in which the winners of the cascade are written down (wave 60).
//
// WHY. A bag keeps every name once, at the place where the name first appeared, and the converter expands shorthands
// from left to right. `.nav a { padding-bottom: 4px }` followed by the weaker `a { padding: 0 12px }` was written as
// [padding-bottom, padding], so the shorthand that had LOST reset the longhand that had won; and an `!important`
// longhand lost to any later shorthand. Where two names set the same longhand, the stronger one has to stand last.
//
// Only names that overlap AND stand in the wrong order are moved; every other bag keeps its order.

const SIDES = ['top', 'right', 'bottom', 'left'];
const FLOWS = ['block-start', 'block-end', 'inline-start', 'inline-end'];
const PARTS = ['width', 'style', 'color'];
const names = (prefix, list, suffix = '') => list.map((x) => `${prefix}${x}${suffix}`);

const COVERS = new Map();
for (const box of ['margin', 'padding', 'scroll-margin', 'scroll-padding']) {
  COVERS.set(box, names(`${box}-`, [...SIDES, ...FLOWS]));
  for (const axis of ['block', 'inline']) COVERS.set(`${box}-${axis}`, names(`${box}-${axis}-`, ['start', 'end']));
}
COVERS.set('inset', [...SIDES, ...names('inset-', FLOWS)]);
for (const axis of ['block', 'inline']) COVERS.set(`inset-${axis}`, names(`inset-${axis}-`, ['start', 'end']));
for (const edge of [...SIDES, ...FLOWS]) COVERS.set(`border-${edge}`, names(`border-${edge}-`, PARTS));
for (const axis of ['block', 'inline']) {
  const ends = [`${axis}-start`, `${axis}-end`];
  COVERS.set(`border-${axis}`, ends.flatMap((e) => names(`border-${e}-`, PARTS)));
  for (const part of PARTS) COVERS.set(`border-${axis}-${part}`, ends.map((e) => `border-${e}-${part}`));
}
for (const part of PARTS) COVERS.set(`border-${part}`, names('border-', [...SIDES, ...FLOWS], `-${part}`));
const IMAGE = names('border-image-', ['source', 'slice', 'width', 'outset', 'repeat']);
COVERS.set('border-image', IMAGE);
COVERS.set('border', [...PARTS.flatMap((part) => COVERS.get(`border-${part}`)), ...IMAGE]);
COVERS.set('border-radius', names('border-', ['top-left', 'top-right', 'bottom-right', 'bottom-left', 'start-start', 'start-end', 'end-end', 'end-start'], '-radius'));
const AXES = names('background-position-', ['x', 'y']);
COVERS.set('background-position', AXES);
COVERS.set('background', [...names('background-', ['color', 'image', 'repeat', 'attachment', 'clip', 'origin', 'size']), ...AXES]);
COVERS.set('font', ['line-height', ...names('font-', ['family', 'size', 'style', 'weight', 'stretch', 'variant-caps', 'variant-ligatures', 'variant-numeric', 'size-adjust', 'kerning', 'feature-settings', 'variation-settings'])]);
COVERS.set('font-variant', names('font-variant-', ['caps', 'ligatures', 'numeric', 'east-asian', 'position', 'alternates']));
COVERS.set('list-style', names('list-style-', ['type', 'position', 'image']));
COVERS.set('text-decoration', names('text-decoration-', ['line', 'style', 'color', 'thickness']));
COVERS.set('text-emphasis', names('text-emphasis-', ['style', 'color']));
COVERS.set('outline', names('outline-', PARTS));
COVERS.set('column-rule', names('column-rule-', PARTS));
COVERS.set('columns', ['column-width', 'column-count']);
COVERS.set('flex', names('flex-', ['grow', 'shrink', 'basis']));
COVERS.set('flex-flow', names('flex-', ['direction', 'wrap']));
COVERS.set('gap', ['row-gap', 'column-gap']);
COVERS.set('grid-gap', ['row-gap', 'column-gap']);
COVERS.set('overflow', names('overflow-', ['x', 'y', 'block', 'inline']));
COVERS.set('overscroll-behavior', names('overscroll-behavior-', ['x', 'y', 'block', 'inline']));
for (const what of ['content', 'items', 'self']) COVERS.set(`place-${what}`, [`align-${what}`, `justify-${what}`]);
COVERS.set('grid-row', names('grid-row-', ['start', 'end']));
COVERS.set('grid-column', names('grid-column-', ['start', 'end']));
COVERS.set('grid-area', [...COVERS.get('grid-row'), ...COVERS.get('grid-column')]);
COVERS.set('grid-template', names('grid-template-', ['rows', 'columns', 'areas']));
COVERS.set('grid', [...COVERS.get('grid-template'), ...names('grid-auto-', ['rows', 'columns', 'flow'])]);
COVERS.set('transition', names('transition-', ['property', 'duration', 'timing-function', 'delay', 'behavior']));
COVERS.set('animation', names('animation-', ['name', 'duration', 'timing-function', 'delay', 'iteration-count', 'direction', 'fill-mode', 'play-state']));
COVERS.set('mask', names('mask-', ['image', 'mode', 'repeat', 'position', 'clip', 'origin', 'size', 'composite']));

/** A side by its flow name and by its own name are one longhand in the end (css-logical-1 §4). Which of the four a flow
 *  name means is not known here and need not be: the stronger of two names may stand last even if they never meet. */
const TWINS = new Map();
const twins = (flow, physical) => { for (const [mine, other] of [[flow, physical], [physical, flow]]) for (const n of mine) TWINS.set(n, [...(TWINS.get(n) ?? []), ...other]); };
for (const box of ['margin', 'padding', 'scroll-margin', 'scroll-padding']) twins(names(`${box}-`, FLOWS), names(`${box}-`, SIDES));
twins(names('inset-', FLOWS), SIDES);
for (const part of PARTS) twins(names('border-', FLOWS, `-${part}`), names('border-', SIDES, `-${part}`));
twins(names('border-', ['start-start', 'start-end', 'end-end', 'end-start'], '-radius'), names('border-', ['top-left', 'top-right', 'bottom-right', 'bottom-left'], '-radius'));
for (const limit of ['', 'min-', 'max-']) twins([`${limit}inline-size`, `${limit}block-size`], [`${limit}width`, `${limit}height`]);

export const longhands = (name) => COVERS.get(name) ?? [name];

/** Do two different names set a longhand in common? One of them is a shorthand then, or the two are twins. */
export function overlap(a, b) {
  if (a === 'all' || b === 'all') return !/^(?:direction|unicode-bidi)$/.test(a === 'all' ? b : a);
  if (!COVERS.has(a) && !COVERS.has(b)) return TWINS.get(a)?.includes(b) ?? false;
  const mine = new Set(longhands(a).flatMap((x) => [x, ...(TWINS.get(x) ?? [])]));
  return longhands(b).some((x) => mine.has(x));
}

/** `keys` with overlapping names put in rising strength; the same array when nothing stands wrongly.
 *  @param stronger (a, b) → true when the declaration that won `a` beats the one that won `b` */
export function byStrength(keys, stronger) {
  const wrong = [];
  for (let i = 0; i < keys.length; i++) {
    for (let j = i + 1; j < keys.length; j++) if (overlap(keys[i], keys[j]) && stronger(keys[i], keys[j])) wrong.push(i, j);
  }
  if (wrong.length === 0) return keys;
  // Whoever overlaps a moved name takes part in the sorting.
  const group = new Set(wrong);
  for (let grown = true; grown;) {
    grown = false;
    keys.forEach((k, i) => {
      if (!group.has(i) && [...group].some((g) => overlap(k, keys[g]))) { group.add(i); grown = true; }
    });
  }
  const places = [...group].sort((a, b) => a - b);
  const sorted = places.map((i) => keys[i]).sort((a, b) => (stronger(a, b) ? 1 : -1));
  const out = [...keys];
  places.forEach((place, i) => { out[place] = sorted[i]; });
  return out;
}

/** Make room at the end for `name`, declared again in one block, when a name after it sets the same longhand. */
export function redeclare(bag, name) {
  const keys = Object.keys(bag);
  const at = keys.indexOf(name);
  if (at >= 0 && keys.slice(at + 1).some((k) => overlap(name, k))) delete bag[name];
}
