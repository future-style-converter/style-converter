// tools/titan/shadow-flatten-live.mjs — what shadow-flatten.mjs does with the
// OPEN test page besides reading its flat tree: bring it to the settled state,
// refuse what the flat document could not say, and ask the DevTools protocol
// the two questions page script gets no honest answer to (closed shadow roots,
// :visited colours).

import { CANVAS_FRAME_STYLE_ID } from './post-load-extract.mjs';
import { canvasFrameCss } from './capture-browser-ref.mjs';

// How long a page may keep its `reftest-wait` class. The view-transition bake
// waits as long (VT_SETTLE_TIMEOUT_MS); a page that needs the WPT server's
// /common/reftest-wait.js never clears it over file:// and is refused.
export const REFTEST_WAIT_TIMEOUT_MS = 4000;

// The properties :visited may change (selectors-4 §3.6.2: colours only).
export const VISITED_PROPS = [
  'color', 'background-color', 'border-top-color', 'border-right-color', 'border-bottom-color', 'border-left-color',
  'outline-color', 'column-rule-color', 'text-decoration-color',
];

/** Add the capture pipeline's canvas frame, wait until the test says it is
 *  finished, then for fonts + two frames — the settle contract of
 *  capture-browser-ref and post-load-extract. Returns null or a refusal. */
export async function frameAndSettle(page) {
  await page.evaluate(({ id, css }) => {
    const s = document.createElement('style');
    s.id = id;                                     // snapshotFlatTree skips it
    s.textContent = css;
    document.head.appendChild(s);
  }, { id: CANVAS_FRAME_STYLE_ID, css: await canvasFrameCss() });
  // WPT reftest contract: while the root carries `reftest-wait` the page is
  // not the picture yet, however still it looks.
  const finished = await page.evaluate(async (ms) => {
    const waiting = () => document.documentElement.classList.contains('reftest-wait');
    for (const end = Date.now() + ms; waiting() && Date.now() < end;) await new Promise((r) => setTimeout(r, 25));
    return !waiting();
  }, REFTEST_WAIT_TIMEOUT_MS);
  if (!finished) return 'reftest-wait-never-cleared';
  await page.evaluate(() => document.fonts.ready.then(
    () => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)))));
  return null;
}

/** Run `work` with a protocol session, detached whatever happens. */
async function withProtocol(page, work) {
  const cdp = await page.createCDPSession();
  try {
    return await work(cdp);
  } finally {
    await cdp.detach().catch(() => {});            // dies with the page anyway
  }
}

/** Is any shadow root of the page closed? `el.shadowRoot` is null then, so the
 *  page functions would take the never-drawn light children for the content.
 *  The source check in shadowFlattenTrigger only sees a literal mode; the
 *  protocol names the type of every root, however it was made. */
export async function hasClosedRoot(page) {
  return withProtocol(page, async (cdp) => {
    const { root } = await cdp.send('DOM.getDocument', { depth: -1, pierce: true });
    // The browser's own roots (inside <input>, …) are type 'user-agent'.
    const closed = (n) => n.shadowRootType === 'closed' || [...(n.shadowRoots ?? []), ...(n.children ?? [])].some(closed);
    return closed(root);
  });
}

/**
 * Runs INSIDE the page (self-contained, like shadow-flatten-page.mjs). The flat
 * document can say what ::before, ::after and ::marker look like, and nothing
 * about any other pseudo-element (::first-letter, ::placeholder, …), so a page
 * that styles one is refused by name instead of losing the style silently.
 * Returns null or the refusal.
 */
export function undeliverablePseudo() {
  // ::part() and ::slotted() select real elements, which are read as such.
  const known = /^(before|after|marker|part|slotted)$/;
  let found = null;
  const walk = (list) => {
    for (const r of list) {
      // A block for another medium styles nothing here.
      if (r.media && !matchMedia(r.media.mediaText).matches) continue;
      if (r instanceof CSSStyleRule) {
        // Escapes and quoted attribute values may hold a literal `::`.
        const sel = r.selectorText.replace(/\\./g, '').replace(/"[^"]*"/g, '');
        for (const [, name] of sel.matchAll(/::([\w-]+)/g)) if (!known.test(name)) found ??= `::${name}`;
        // The marker of a generated box has no element to be read from.
        found ??= sel.match(/::(?:before|after)::[\w-]+/)?.[0] ?? null;
      }
      // An imported sheet hangs off its rule; every other group nests rules.
      const inner = r instanceof CSSImportRule ? r.styleSheet?.cssRules : r.cssRules;
      if (inner) walk(inner);
    }
  };
  const visit = (tree) => {
    for (const s of [...tree.styleSheets, ...tree.adoptedStyleSheets]) walk(s.cssRules);
    for (const el of tree.querySelectorAll('*')) if (el.shadowRoot) visit(el.shadowRoot);
  };
  // Over file:// the rules of a linked or imported sheet may not be read.
  try { visit(document); } catch { return 'unreadable-stylesheet'; }
  return found && `pseudo-element-undeliverable (${found})`;
}

/**
 * Give links the colours the page PAINTS. Script always reads a visited link
 * as unvisited (history privacy); the DevTools protocol reports the drawn
 * style, and the reference picture of these tests shows visited colours.
 * Writes into the snapshot's own style records.
 */
export async function readVisitedColours(page, snap) {
  const links = [];
  const collect = (n) => { if (n.link != null) links[n.link] = n; for (const c of n.children ?? []) if (typeof c !== 'string') collect(c); };
  collect(snap.body);
  if (!links.length) return;                       // no link, no protocol trip
  await withProtocol(page, async (cdp) => {
    await cdp.send('DOM.enable');
    await cdp.send('CSS.enable');
    await cdp.send('DOM.getDocument', { depth: 0 }); // requestNode needs one
    for (const [i, node] of links.entries()) {
      if (!node) continue;                         // spliced: has no box
      const { result } = await cdp.send('Runtime.evaluate', { expression: `window.__flatLinks[${i}]` });
      const { nodeId } = await cdp.send('DOM.requestNode', { objectId: result.objectId });
      const before = node.style.color;
      const { computedStyle } = await cdp.send('CSS.getComputedStyleForNode', { nodeId });
      for (const { name, value } of computedStyle) if (VISITED_PROPS.includes(name)) node.style[name] = value;
      // The protocol resolves only `color` itself this way; every colour that
      // IS currentcolor (underline, emphasis, …) still carries the unvisited
      // value and follows it.
      for (const [p, v] of Object.entries(node.style)) if (p.endsWith('-color') && v === before) node.style[p] = node.style.color;
    }
  });
}
