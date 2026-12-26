// tools/titan/shadow-flatten.mjs — wave-56 lane L2: SHADOW TREES.
//
// THE HOLE. The IR has one light tree per document and the static extractor
// reads source text, so a shadow tree reached the wire in one of two wrong
// ways: a script-attached one was invisible (the host stayed blank), and a
// declarative `<template shadowrootmode>` was read as ordinary children whose
// `<style>` applied to the WHOLE document (css-cascade/scope-implicit-006:
// the shadow sheet's red won over the document's green).
//
// THE FIX. A shadow page is DRAWN from its flat tree (css-shadow-1 §3.6), and
// the flat tree is an ordinary tree. So: load the test page, read that tree
// with every element's computed style, write it back as a plain document whose
// elements carry inline styles, and hand that document to the unchanged
// extraction pipeline (extractFixture's htmlOverride — the same door the
// wave-20 structure path uses). No selector crosses a shadow boundary after
// that, because no selector is left.
//
// REFUSALS. Every one leaves the fixture exactly as the older paths make it:
//   closed-shadow-root   a declarative closed root: no script attached it, so
//                        rememberClosedRoots never saw it
//   view-transition      the snapshot tree is view-transition-bake's business
//   reftest-wait-never-cleared   the test never said it was finished
//   pseudo-element-undeliverable one the extraction cannot carry is styled
//   everything the page functions return (animations, scroll offsets, adopted
//                        or unreadable sheets, generated content in a link
//                        or on the root element)
//   not-time-stable      two reads 100 ms apart differ
//   unpinned             a computed value no declaration reproduced, so the
//                        flat document would not be the page that was read
// A fault (a page function throws) is reported as 'errored' and costs only
// this pass, never the test's fixture.

import { join } from 'node:path';
import { promises as fs } from 'node:fs';
import { fileURLToPath } from 'node:url';
import {
  extractFixture, stripComments, viewTransitionBakeTrigger,
  HEAD_ONLY_TAGS, FOREIGN_NS_MARKER_ATTR, INTRINSIC_WIDGET_TAGS, NON_BOX_GENERATING_TAGS,
} from './extract-fixture.mjs';
import {
  getBrowser, runWithBrowserRecovery, postLoadDecline, snapshotsStable,
  stripForeignVoidClosers, adoptReExtractedFixture, CANVAS_FRAME_STYLE_ID, HTML_VOID_TAGS,
} from './post-load-extract.mjs';
import { REF_RENDER_WIDTH, REF_RENDER_MIN_HEIGHT } from './capture-browser-ref.mjs';
import { scopeCounterStyles } from './shadow-counter-scope.mjs';
import { frameAndSettle, hasUnreadableRoot, rememberClosedRoots, undeliverablePseudo, readVisitedColours } from './shadow-flatten-live.mjs';
import { snapshotFlatTree, pinFlatTree } from './shadow-flatten-page.mjs';

// Same corpus root (and test override) as the sibling extraction modules.
const WPT_DIR = process.env.WPT_DIR ?? join(fileURLToPath(new URL('.', import.meta.url)), '..', 'wpt');

// Declared first, because other properties are computed from them: a colour
// feeds every border/outline colour, float and position blockify `display`,
// and `content` decides whether a pseudo-element exists at all.
export const FIRST_PROPS = [
  'content', 'direction', 'writing-mode', 'font-size', 'font-family', 'color', 'position', 'float', 'display',
];

// The inherited properties a run of bare text is drawn with. When a box-less
// element (slot, display:contents) changes one of them, the text keeps it.
export const TEXT_PROPS = [
  'color', 'visibility', 'font-family', 'font-size', 'font-style', 'font-weight', 'line-height',
  'letter-spacing', 'word-spacing', 'text-transform', 'white-space-collapse', 'text-wrap-mode',
];

// Tags whose EMPTY element the extractor reads by its tag (separator, line
// break, form control, replaced content), so pinFlatTree adds nothing to them.
export const EMPTY_BY_TAG = [
  ...HTML_VOID_TAGS, ...INTRINSIC_WIDGET_TAGS, ...NON_BOX_GENERATING_TAGS, 'audio', 'canvas', 'iframe', 'object', 'video',
];

/** Does this source build a shadow tree, and may it be flattened?
 *  null — no shadow tree; else `{ decline }` with a reason or null. Exported
 *  for the pins. */
export function shadowFlattenTrigger(html) {
  const src = stripComments(String(html ?? ''));
  if (!/\.attachShadow\s*\(|<template\b[^>]*\bshadowrootmode\b/i.test(src)) return null;
  // Only the declarative kind cannot be read (a script's closed root is
  // remembered at attachShadow). This spares the page load; hasUnreadableRoot
  // catches a declarative root that a script wrote.
  if (/\bshadowrootmode\s*=\s*["']?closed/i.test(src)) return { decline: 'closed-shadow-root' };
  if (viewTransitionBakeTrigger(src)) return { decline: 'view-transition' };
  return { decline: postLoadDecline(src) }; // top layer: same wall as post-load
}

/**
 * CSS2 §9.2.1.1: inline content beside block boxes sits in an anonymous block
 * box. Below the body the extractor keeps one line for text followed by inline
 * elements; at body level it stacks them (`two` / `words` on two lines), so
 * that box is written out as a real `<div>` there. Only a run holding bare
 * text beside a block needs it. Returns the body's children. Exported for the
 * pins.
 */
export function anonymousBlocks(children) {
  const isText = (c) => typeof c === 'string';
  // A floated or positioned box is blockified, so `display` alone decides.
  const inline = (c) => isText(c) || c.style.display.startsWith('inline');
  if (!children.some((c) => !inline(c))) return children; // all inline: one line already
  const result = [];
  let run = [];
  const flush = () => {
    const wrap = run.some((c) => isText(c) && c.trim()) && run.some((c) => !isText(c));
    if (wrap) result.push({ tag: 'div', ns: 'http://www.w3.org/1999/xhtml', attrs: [], style: null, pseudos: {}, children: run });
    else result.push(...run);
    run = [];
  };
  for (const c of children) if (inline(c)) run.push(c); else { flush(); result.push(c); }
  flush();
  return result;
}

/** The flat document as HTML text. Exported for the pins. */
export function flatDocumentHtml(snap, pinned) {
  const css = [...snap.atRules, ...pinned.css].join('\n');
  return `<!DOCTYPE html>\n<html${pinned.htmlAttrs}>\n<head>${snap.head}\n` +
    `${css ? `<style>\n${css}\n</style>` : ''}</head>\n${stripForeignVoidClosers(pinned.bodyOuter)}\n</html>`;
}

/** One page load at the reference's viewport, closed whatever happens. */
async function withPage(url, work) {
  const page = await (await getBrowser()).newPage();
  try {
    await page.setViewport({ width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1 });
    await page.evaluateOnNewDocument(rememberClosedRoots); // before the page's own scripts
    await page.goto(url, { waitUntil: 'load', timeout: 30_000 });
    return await work(page);
  } finally {
    await page.close().catch(() => {});            // a dead browser cannot close
  }
}

/** Live test page → the flat document: `{ html }` or `{ reason }`. */
export async function flattenLivePage(testAbs) {
  const snap = await withPage('file://' + encodeURI(testAbs), async (page) => {
    const refused = await frameAndSettle(page)
      ?? (await hasUnreadableRoot(page) ? 'closed-shadow-root' : null)
      ?? await page.evaluate(undeliverablePseudo)
      ?? await page.evaluate(scopeCounterStyles);
    if (refused) return { error: refused };
    const params = { skipTags: [...HEAD_ONLY_TAGS, 'template'], textProps: TEXT_PROPS, canvasStyleId: CANVAS_FRAME_STYLE_ID };
    const first = await page.evaluate(snapshotFlatTree, params);
    await new Promise((r) => setTimeout(r, 100));
    const second = await page.evaluate(snapshotFlatTree, params);
    if (first.error) return first;
    if (!snapshotsStable(first, second)) return { error: 'not-time-stable' };
    await readVisitedColours(page, second);
    second.body.children = anonymousBlocks(second.body.children);
    return second;
  });
  if (snap.error) return { reason: snap.error };
  // An empty standards-mode page with the same frame: what a runtime draws
  // when a component says nothing.
  return withPage('data:text/html,<!DOCTYPE html><html><head></head><body></body></html>', async (page) => {
    await frameAndSettle(page);
    const pinned = await page.evaluate(pinFlatTree, { snap, firstProps: FIRST_PROPS, foreignNsMarker: FOREIGN_NS_MARKER_ATTR, emptyByTag: EMPTY_BY_TAG });
    if (pinned.unpinned.length) return { reason: `unpinned (${pinned.unpinned.join(' ')})` };
    return { html: flatDocumentHtml(snap, pinned) };
  });
}

/**
 * Replace `fixture`'s content by the extraction of its flat tree.
 * Returns null when the test has no shadow tree, else `{ status, reason?,
 * html? }` with status 'flattened' | 'declined' | 'bailed' | 'errored'; the
 * fixture is written only on 'flattened'. `html` is the source every later pass
 * must read instead of the authored file.
 */
export async function shadowFlattenFixture(fixture, testRel) {
  const testAbs = join(WPT_DIR, testRel);
  const trigger = shadowFlattenTrigger(await fs.readFile(testAbs, 'utf8'));
  if (!trigger) return null;
  if (trigger.decline) return { status: 'declined', reason: trigger.decline };
  // Caught HERE because the batch loop's own catch would skip writing the
  // fixture pair, losing a test the static path handles.
  try {
    return await runWithBrowserRecovery(() => flattenOnce(fixture, testRel, testAbs));
  } catch (err) {
    return { status: 'errored', reason: String(err?.message ?? err).split('\n')[0] };
  }
}

/** The single pass. Wrapped by shadowFlattenFixture. */
async function flattenOnce(fixture, testRel, testAbs) {
  const flat = await flattenLivePage(testAbs);
  if (flat.reason) return { status: 'bailed', reason: flat.reason };
  const { fixture: re } = await extractFixture(testRel, { htmlOverride: flat.html });
  // Structure and state both come from the settled page, which is what the
  // two delivery stamps of the structure path say.
  adoptReExtractedFixture(fixture, re);
  // Web fonts are per document and ride beside the components.
  if (re.fontFaces) fixture.fontFaces = re.fontFaces; else delete fixture.fontFaces;
  return { status: 'flattened', html: flat.html };
}
