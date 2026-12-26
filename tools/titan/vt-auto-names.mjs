// tools/titan/vt-auto-names.mjs — read the view-transition groups the browser named itself (wave 57, lane L13 U4).
//
// WHY. `view-transition-name: auto` (css-view-transitions-2) lets the browser invent a name per element. Two things kept
// auto-name, auto-name-from-id and auto-name-from-id-shadow out of the bake: Chrome 155 parses the keyword only with a
// Blink feature switched on, and a page script only ever sees the keyword, never the invented name. The debugging
// protocol does list the groups with their names (`-ua-auto-<random>-<n>`), and the page's own getComputedStyle answers
// for such a name once it is known. So the ordinary walk works as soon as it is handed the list.
//
// WHERE THE SWITCH GOES. Only to a second browser that opens only the pages written with the keyword. The reference
// browser never gets it (BROWSER_LAUNCH_ARGS is shared with capture-browser-ref.mjs and is not touched), and every other
// bake keeps the browser it had.
//
// The invented names are random per document, so nothing here may write one into a fixture. The bake writes none:
// components are numbered.

/** Makes Chrome 155 accept `view-transition-name: auto`. */
export const AUTO_NAME_LAUNCH_ARG = '--enable-blink-features=CSSViewTransitionAutoName';

/** The source without its HTML comments. An unclosed comment runs to the end of the page, as in a browser. A scan, not a
 *  pattern: the result is only searched, never written into a page. */
function withoutHtmlComments(source) {
  const [first, ...rest] = source.split('<!--');
  return first + rest.map((part) => {
    const end = part.indexOf('-->');
    return end < 0 ? '' : part.slice(end + 3);
  }).join('');
}

/** Does the source declare the keyword? A comment that mentions it does not count. */
export function declaresAutoName(html) {
  const code = withoutHtmlComments(String(html).replace(/\/\*[\s\S]*?\*\//g, ''));
  return /view-transition-name\s*:\s*auto\b(?!-)/i.test(code);
}

/** The names of the root's groups in paint order, from a `DOM.getDocument` tree, or null when there are none to read.
 *  Only <html> is looked at: a transition scoped to another element paints elsewhere. A name with characters that would
 *  need escaping in a selector gives null, because the bake writes names into selectors as they are. */
export function groupNamesOf(documentNode) {
  const html = (documentNode?.children ?? []).find((n) => n.nodeName === 'HTML');
  const names = [];
  const visit = (node) => {
    for (const p of node?.pseudoElements ?? []) {
      if (p.pseudoType === 'view-transition-group') names.push(p.pseudoIdentifier);
      visit(p);
    }
  };
  visit(html);
  return names.length && names.every((n) => /^-?[a-z_][\w-]*$/i.test(String(n))) ? names : null;
}

/** Ask the debugging protocol for those names. */
export async function readGroupNames(page) {
  const cdp = await page.createCDPSession();
  try {
    const { root } = await cdp.send('DOM.getDocument', { depth: -1, pierce: false });
    return groupNamesOf(root);
  } finally { await cdp.detach(); }
}

/** Runs INSIDE the page: does `::view-transition` hide everything under it? Its box is the viewport by the UA sheet, so
 *  what matters is an opaque flat colour at full strength. */
export function inPageOpaqueBackdrop() {
  const cs = getComputedStyle(document.documentElement, '::view-transition');
  return /^rgb\(/.test(cs.backgroundColor) && cs.opacity === '1' && cs.visibility === 'visible' && cs.display !== 'none'
    && Number.parseFloat(cs.width) >= innerWidth && Number.parseFloat(cs.height) >= innerHeight;
}

/** The walk with the real groups in place of the keyword's. `names` null returns it as it is, and the plan then refuses it
 *  (`generated-names`). The list's order is the paint order, so it replaces the document position, which nobody can tell
 *  for an invented name. */
export function withGroupNames(walk, names, opaqueBackdrop) {
  if (!names) return walk;
  const groups = walk.groups.filter((g) => names.includes(g.name)).map((g) => ({ ...g, documentIndex: names.indexOf(g.name) }));
  return { ...walk, groups, opaqueBackdrop };
}

/**
 * wave 59 (L6): the walk with its groups in the browser's own order, for a page that names its groups itself. The walk
 * numbers them by document position, but they are made in PAINT order (css-view-transitions-1 §7.5.1 "capture the old
 * state"): css-tags-paint-order gives the first box `z-index: 1`, so its group comes last. The list also places a group
 * whose element is gone, which the walk marks with -1. A group the list does not know makes no box; it goes behind.
 */
export function inPaintOrder(walk, names) {
  if (!names || !walk.active) return walk;
  const place = ({ name, documentIndex }) => {
    const at = names.indexOf(name);
    return at >= 0 ? at : (documentIndex < 0 ? -1 : names.length + documentIndex);
  };
  return { ...walk, groups: walk.groups.map((g) => ({ ...g, documentIndex: place(g) })) };
}
