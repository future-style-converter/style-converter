// tools/titan/closed-details.mjs — wave 59 lane L6: a closed `<details>`.
//
// THE DEFECT, seen in css-display/display-contents-details-001 and css-ui/
// appearance-auto-details-list-item: the wire carried everything inside the
// element. Web is right, because its real `<details>` hides the rest by itself;
// both natives drew the hidden text and no triangle.
//
// THE RULE (HTML §4.11.1 and §15.5.6): a `<details>` without `open` shows only
// its first `<summary>` CHILD (one further down does not count), or the word
// "Details" when it has none. The browser's sheet makes that summary a list
// item with `list-style: disclosure-closed inside`.
//
// An open one is left alone: its content is right on the natives, and web opens
// a <details> that has more than its summary (OpenDetails.ts, wave 60).
//
// It runs after the live-page passes, which find components by their path.

/** Marks a component buildNode saw as a `<details>` without `open`. A symbol,
 *  because buildNode puts a COPY (`{ id, ...cmp }`) of every nested component in
 *  the tree: a spread takes the mark along, and JSON leaves it out. */
const CLOSED = Symbol('closed <details>');
const OPEN = Symbol('open <details>');

export function noteDetails(cmp, tag, attrs) {
  if (tag === 'details') cmp[attrs && 'open' in attrs ? OPEN : CLOSED] = true;
}

/** The browser's own declarations for the summary; the author's stay. */
const SUMMARY = { display: 'list-item', 'list-style-type': 'disclosure-closed', 'list-style-position': 'inside' };

/** The bake put the summary's text into boxes of their own (bidi-bake.mjs), so no
 *  line is left for a triangle. Android gave a list item a line for it anyway,
 *  and the text stood one line too low. The missing triangle is stamped. */
const BAKED = 'baked-bidi-visual-order';
const isBaked = (cmp) => cmp._lossyReasons?.includes(BAKED) ?? false;

function stampNoTriangle(summary) {
  summary._lossy = true;
  summary._lossyReasons = [...new Set([...(summary._lossyReasons ?? []), 'marker-not-baked'])];
}

function markSummary(summary, sheet) {
  const own = summary.properties ?? {};
  summary.properties = { ...own };
  for (const [name, value] of Object.entries(sheet)) {
    if (!(name in own) && !(name !== 'display' && 'list-style' in own)) summary.properties[name] = value;
  }
}

/** wave 60: the summary of an open one has its triangle too, pointing down; everything else stays. */
function openOne(cmp, baked) {
  const summary = Object.values(cmp.children ?? {}).find((c) => c._tag === 'summary');
  if (!summary || baked || isBaked(summary) || cmp.properties?.display === 'contents') return;
  markSummary(summary, { ...SUMMARY, 'list-style-type': 'disclosure-open' });
}

function closeOne(id, cmp, baked) {
  const first = Object.entries(cmp.children ?? {}).find(([, c]) => c._tag === 'summary');
  const [key, summary] = first ?? [`${id}__0`, { id: `${id}__0`, _tag: 'summary', properties: {}, _text: 'Details' }];
  summary.properties = { ...summary.properties };
  if (first && (baked || isBaked(summary))) stampNoTriangle(summary);
  else markSummary(summary, SUMMARY);
  cmp.children = { [key]: summary };
  // Its own text and the order of its pieces are hidden with the rest.
  for (const k of ['_text', '_runs', '_textStyles']) delete cmp[k];
}

/** Reduce every closed `<details>` to its summary, in place. Returns how many.
 *  `baked`: a box around these components was baked, and they with it. */
export function closeDetails(components, baked = false) {
  let n = 0;
  for (const [id, cmp] of Object.entries(components ?? {})) {
    if (!cmp || typeof cmp !== 'object') continue;
    const inBake = baked || isBaked(cmp);
    if (cmp[CLOSED]) { closeOne(id, cmp, inBake); n += 1; }
    if (cmp[OPEN]) openOne(cmp, inBake);
    n += closeDetails(cmp.children, inBake);
  }
  return n;
}
