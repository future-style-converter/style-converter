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
// An open one is left alone: its content is already right on the natives, and
// web would need the `open` attribute on the wire. No scored page has one.
//
// It runs after the live-page passes, which find components by their path.

/** Marks a component buildNode saw as a `<details>` without `open`. A symbol,
 *  because buildNode puts a COPY (`{ id, ...cmp }`) of every nested component in
 *  the tree: a spread takes the mark along, and JSON leaves it out. */
const CLOSED = Symbol('closed <details>');

export function noteDetails(cmp, tag, attrs) {
  if (tag === 'details' && !(attrs && 'open' in attrs)) cmp[CLOSED] = true;
}

/** The browser's own declarations for the summary; the author's stay. */
const SUMMARY = { display: 'list-item', 'list-style-type': 'disclosure-closed', 'list-style-position': 'inside' };

function closeOne(id, cmp) {
  const first = Object.entries(cmp.children ?? {}).find(([, c]) => c._tag === 'summary');
  const [key, summary] = first ?? [`${id}__0`, { id: `${id}__0`, _tag: 'summary', properties: {}, _text: 'Details' }];
  const own = summary.properties ?? {};
  summary.properties = { ...own };
  for (const [name, value] of Object.entries(SUMMARY)) {
    if (!(name in own) && !(name !== 'display' && 'list-style' in own)) summary.properties[name] = value;
  }
  cmp.children = { [key]: summary };
  // Its own text and the order of its pieces are hidden with the rest.
  for (const k of ['_text', '_runs', '_textStyles']) delete cmp[k];
}

/** Reduce every closed `<details>` to its summary, in place. Returns how many. */
export function closeDetails(components) {
  let n = 0;
  for (const [id, cmp] of Object.entries(components ?? {})) {
    if (!cmp || typeof cmp !== 'object') continue;
    if (cmp[CLOSED]) { closeOne(id, cmp); n += 1; }
    n += closeDetails(cmp.children);
  }
  return n;
}
