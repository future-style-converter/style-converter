// tools/titan/first-fragment-bake.mjs — wave-57 lane L1: `::first-letter` and `::first-line`.
//
// THE HOLE. Both pseudo-elements style a PIECE of a text that has no element of its own, and the wire has a slot only for
// ::before, ::after and ::marker. The extractor dropped such a rule, so every green first letter was black on all three
// runtimes, and a cyan first line was not there at all.
//
// THE FIX. The wire can already say "this run of text has its own style": a `<span>`. So the page is opened in the browser,
// the piece is written as a span with the declared style, and the unchanged extraction reads the page as it stands then.
// The browser itself says which characters the piece holds (DevTools snapshot), so no rule of css-pseudo-4 §2 is copied here
// except the two that Chromium does not follow (completeFirstLetters).
//
// THE CHECK. After the rewrite the page is photographed and must be the picture Chromium drew from the original rules. A
// page where it is not goes the old way, with the reason in the log. A page that looks the same without the rules
// (`paints-nothing`) goes the old way too, so its fixture does not change by a byte.
import { join } from 'node:path';
import { promises as fs } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { PNG } from 'pngjs';
import { stripComments, viewTransitionBakeTrigger, RTL_CODEPOINT_RANGES } from './extract-fixture.mjs';
import { getBrowser, runWithBrowserRecovery, postLoadDecline, linkedCssTextFor, structureExtractFromLivePage } from './post-load-extract.mjs';
import { REF_RENDER_WIDTH, REF_RENDER_MIN_HEIGHT } from './capture-browser-ref.mjs';
import { shadowFlattenTrigger } from './shadow-flatten.mjs';
import { frameAndSettle } from './shadow-flatten-live.mjs';
import { isScripted } from './live-pass-scope.mjs';
import { fixtureStem } from './safe-name.mjs';
import { measureFirstLines, holdTransitions, writeFirstLines } from './first-fragment-line.mjs';
import { writeInlineItems } from './first-fragment-marker.mjs';
import { writeCapitals, writeFirstLetters, completeFirstLetters } from './first-fragment-letter.mjs';
import { readInitialLetters, sizeInitialLetters } from './first-fragment-drop-cap.mjs';
import { writeSelectionInk } from './selection-ink-bake.mjs';
import { installFirstFragment, materialisePseudos, silenceRules } from './first-fragment-page.mjs';
import { openLinkedSheets } from './chrome-page.mjs';
import { dropClampedHeights } from './clamped-height.mjs'; // wave 58: the measuring browser ignores line-clamp

// Same corpus root (and test override) as the sibling extraction modules.
const WPT_DIR = process.env.WPT_DIR ?? join(fileURLToPath(new URL('.', import.meta.url)), '..', 'wpt');

// The picture check. A split text run may lose or gain the kerning at the split and so stand up to half a pixel further
// on; a wrong fragment changes the ink itself. So a pixel is only different when its colour does not lie between the
// colours around its place in the other picture (per channel, give or take CHANNEL_TOLERANCE). A few are allowed for:
// the corpus needs 5, and a black letter where a green one belongs is at least 10 (a single quote mark).
export const CHANNEL_TOLERANCE = 48;
export const PIXEL_TOLERANCE = 6;
// The text behind a marker starts on a whole pixel, the same text behind a word starts anywhere, which blurs its upright
// strokes. The corpus needs 14 pixels an item (12px text); a word in a wrong place or a missing one is over a hundred.
export const ITEM_TOLERANCE = 20;
// The edge of a letter three lines high, computed to a hundredth of a pixel, is a long one (wave 60): 12 pixels measured.
export const DROP_CAP_TOLERANCE = 20;

/** Does this source (page plus linked sheets) style a first letter or line, and may it be baked?
 *  null — no such rule; else `{ decline }` with a reason or null. Exported for the pins. */
export function firstFragmentTrigger(html, linkedCss = '') {
  const src = stripComments(String(html ?? ''));
  if (!/::?first-(letter|line)\b/.test(src + linkedCss)) return null;
  // Each of these is delivered by a pass of its own that opens the authored page again.
  if (shadowFlattenTrigger(src)) return { decline: 'shadow-tree' };
  if (viewTransitionBakeTrigger(src)) return { decline: 'view-transition' };
  return { decline: postLoadDecline(src) };
}

/** DOMSnapshot.captureSnapshot → `[{ kind, host, text }]`, one per pseudo-element with a layout box; `host` is the
 *  number installFirstFragment wrote on the element. Pure. */
export function parseFragments(snap) {
  const S = snap.strings, d = snap.documents[0], str = (i) => (i >= 0 ? S[i] : '');
  const texts = new Map();
  d.layout.nodeIndex.forEach((n, k) => texts.set(n, (texts.get(n) ?? '') + str(d.layout.text[k] ?? -1)));
  const numberOf = (n) => {
    const a = d.nodes.attributes[n] ?? [];
    for (let i = 0; i < a.length; i += 2) if (str(a[i]) === 'data-ff') return +str(a[i + 1]);
    return -1;                                     // <html>'s own pseudo-elements and the like
  };
  const out = [];
  (d.nodes.pseudoType?.index ?? []).forEach((n, k) => {
    if (!texts.has(n)) return;                     // no box, nothing drawn
    out.push({ kind: str(d.nodes.pseudoType.value[k]), host: numberOf(d.nodes.parentIndex[n]), text: texts.get(n) });
  });
  return out;
}

/** Pixels of either picture whose colour the other one does not have, or pass through, within one pixel to the left or
 *  right. `exact` compares place by place. Infinity for two sizes. */
export function differingPixels(a, b, exact = false) {
  if (a.equals(b)) return 0;
  const [p, q] = [PNG.sync.read(a), PNG.sync.read(b)];
  if (p.width !== q.width || p.height !== q.height) return Infinity;
  const fits = (one, i, two, around) => [0, 1, 2].every((c) => {
    const there = around.map((j) => two.data[j + c]);
    return one.data[i + c] >= Math.min(...there) - CHANNEL_TOLERANCE && one.data[i + c] <= Math.max(...there) + CHANNEL_TOLERANCE;
  });
  let n = 0;
  for (let y = 0; y < p.height; y++) {
    for (let x = 0; x < p.width; x++) {
      const i = (y * p.width + x) * 4;
      if ([0, 1, 2].every((c) => p.data[i + c] === q.data[i + c])) continue;
      const around = [x - 1, x, x + 1].filter((v) => v >= 0 && v < p.width).map((v) => (y * p.width + v) * 4);
      if (exact || !fits(p, i, q, around) || !fits(q, i, p, around)) n++;
    }
  }
  return n;
}

/** The whole page as the reference tool photographs it. */
const picture = async (page) => Buffer.from(await page.screenshot({ type: 'png', fullPage: true }));

/** How far the rewritten page is from `original`. Right after the rewriting Chrome now and then photographs the page one
 *  or two pixels taller or shorter than it is an instant later, on a busy machine more often: an article lost its drop cap
 *  in one run of ten (wave 60). A picture of another size is taken again before the page is given up. */
async function settledDifference(original, page) {
  let off = differingPixels(original, await picture(page));
  for (let again = 0; off === Infinity && again < 3; again++) {
    await new Promise((r) => setTimeout(r, 100));
    off = differingPixels(original, await picture(page));
  }
  return off;
}

/** In the page: leaves out the fragments that are part of a text that is turned round. bidi-bake.mjs places the pieces of
 *  such a line one by one, and a letter or line cut out of it before would be placed as if it stood alone. The other
 *  fragments of the page are written, and that pass then runs on the rewritten page. Wave 60 (round 6): one paragraph
 *  is left out, not the page: a mixed first line anywhere had taken the drop caps of the whole article away.
 *  Returns the numbers of the letters left out and whether any fragment is left. */
export function inPageLeaveTurnedOut({ letters, ranges }) {
  const ff = window.__ff;
  const turned = (el, text) => getComputedStyle(el).direction === 'rtl' || !/^(?:normal|isolate)$/.test(getComputedStyle(el).unicodeBidi)
    || [...text].some((c) => ranges.some(([lo, hi]) => c.codePointAt(0) >= lo && c.codePointAt(0) <= hi));
  const lineHosts = [...new Set(ff.rules.filter((r) => r.kind === 'first-line').flatMap((r) => [...document.querySelectorAll(r.host)]))];
  const lines = lineHosts.filter((el) => turned(el, el.textContent));
  const out = letters.filter(({ host, text }) => turned(ff.els[host], text)).map((l) => l.host);
  if (out.length || lines.length) ff.leaveOut([...out.map((n) => [ff.els[n], 'first-letter']), ...lines.map((el) => [el, 'first-line'])]);
  return { out, lines: lines.length, none: out.length + lines.length > 0 && out.length === letters.length && lines.length === lineHosts.length };
}

/** One page load at the reference's viewport, rewritten in one of the ways `options` names.
 *  `{ skipped }`, `{ reason, used }`, or `{ page, note }` with the page left open for the extraction. Exported for the pins. */
export async function rewrite(page, testAbs, options) {
  await page.setViewport({ width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1 });
  await page.goto('file://' + encodeURI(testAbs), { waitUntil: 'load', timeout: 30_000 });
  await openLinkedSheets(page, testAbs);           // the rules are read below, and nearly every real page links them
  const refused = await frameAndSettle(page);
  if (refused) return { reason: refused };
  // The fixture format has no scroll position (same guard as the post-load pass).
  if (await page.evaluate(() => [...document.querySelectorAll('*')].some((e) => e.scrollTop || e.scrollLeft))) return { reason: 'scrolled' };
  const found = await page.evaluate(installFirstFragment);
  if (found.unreadable) return { reason: 'unreadable-stylesheet' };
  if (found.nested) return { reason: 'nested-rule' };
  if (!found.rules) return { skipped: 'no-active-rule' };
  await page.evaluate(writeCapitals);
  const session = await page.createCDPSession();
  const boxes = parseFragments(await session.send('DOMSnapshot.captureSnapshot', { computedStyles: [] }));
  await session.detach();
  await page.evaluate(() => window.__ff.unmark());
  const drawn = boxes.filter((b) => b.kind === 'first-letter').map(({ host, text }) => ({ host, text: text.trim() }));
  const turned = await page.evaluate(inPageLeaveTurnedOut, { letters: drawn, ranges: RTL_CODEPOINT_RANGES });
  if (turned.none) return { reason: 'bidi' };
  const letters = drawn.filter((l) => !turned.out.includes(l.host));
  const pseudos = {}, markers = {};
  for (const b of boxes) if (b.kind === 'marker') markers[b.host] = b.text;
  for (const b of boxes) if (/^(before|after)$/.test(b.kind)) (pseudos[b.host] ??= {})[b.kind] = b.text;
  // Line ends and values are read while the rules still apply, then the rules go.
  const unmeasured = await page.evaluate(measureFirstLines, { markers });
  if (unmeasured) return { reason: unmeasured };
  const original = await picture(page);
  await new Promise((r) => setTimeout(r, 100));
  if (differingPixels(original, await picture(page), true)) return { reason: 'not-time-stable' };
  await page.evaluate(readInitialLetters);
  await page.evaluate(() => window.__ff.readAndDrop());
  const caps = await page.evaluate(sizeInitialLetters, letters);
  if (!differingPixels(original, await picture(page), true)) return { skipped: 'paints-nothing' };

  const broken = await page.evaluate(materialisePseudos, { letters, pseudos });
  if (broken) return { reason: broken };
  const wrote = await page.evaluate(writeFirstLetters, { letters, realFloat: options.realFloat });
  if (wrote.reason) return { reason: wrote.reason };
  await page.evaluate(holdTransitions);
  const lines = await page.evaluate(writeFirstLines, { place: options.place });
  const used = { realFloat: wrote.floats > 0, place: lines > 0 };
  const off = await settledDifference(original, page);
  if (off > PIXEL_TOLERANCE + DROP_CAP_TOLERANCE * caps) return { reason: `picture-differs (${off} px)`, used };
  const items = await page.evaluate(writeInlineItems, { markers });
  const moved = items ? differingPixels(original, await picture(page)) : 0;
  if (moved > PIXEL_TOLERANCE + DROP_CAP_TOLERANCE * caps + ITEM_TOLERANCE * items) return { reason: `items-differ (${moved} px)`, used };
  // All three were there for the check only (measureFirstLines, holdTransitions, writeFirstLines).
  await page.evaluate(() => {
    window.__ff.mask?.remove();
    window.__ff.still.remove();
    for (const m of window.__ff.markers ?? []) { const line = m.parentElement; m.replaceWith(...m.childNodes); line.normalize(); }
  });
  // Wave 58: selected text in its ::selection colour. Judged against the page as it stands, not against `original`: the
  // rewriting above has its own tolerance.
  const lit = await picture(page);
  const selected = await page.evaluate(writeSelectionInk);
  if (selected.reason) return { reason: selected.reason, used };
  if (selected.inked && differingPixels(lit, await picture(page), true)) return { reason: 'selection-differs', used };
  const grown = await page.evaluate(completeFirstLetters);
  await page.evaluate(silenceRules);
  const count = (n, what) => (n ? [`${n} ${what}`] : []);
  return { page, lines, note: [...count(letters.length, 'letters'), ...count(grown, 'completed'), ...count(lines, 'lines'), ...count(items, 'list items'), ...count(selected.inked, 'selected'), ...count(turned.out.length + turned.lines, 'left out (bidi)')].join(', ') };
}

/** The ways a page may be written, the one the native runtimes read best first. */
export const WAYS = [false, true].flatMap((realFloat) => ['host', 'flat', 'wrap'].map((place) => ({ realFloat, place })));

/** The single pass. Wrapped by firstFragmentFixture. */
async function bakeOnce(fixture, testRel, testAbs, unscripted) {
  const reasons = [];
  const seen = new Set();
  let used = null;
  for (const way of WAYS) {
    // Two ways that differ only in a choice this page does not have write the same page.
    const key = (w) => JSON.stringify(Object.entries(w).filter(([k]) => used?.[k] ?? true));
    if (used && seen.has(key(way))) continue;
    const page = await (await getBrowser()).newPage();
    try {
      const result = await rewrite(page, testAbs, way);
      if (result.skipped) return { status: 'skipped', reason: result.skipped };
      if (result.reason) {
        reasons.push(result.reason);
        used = result.used ?? { realFloat: false, place: false }; // refused before anything was written: no other way helps
        seen.add(key(way));
        continue;
      }
      const authored = fixture.components;
      // Wave 60: the lines were cut, or a box shrunk around its letter, at the width the browser found; a runtime needs
      // that width then. Every other page keeps its sizes as they are written.
      const measured = result.lines > 0 || await page.evaluate(() => window.__ff.letters.some((letter) => {
        for (let e = letter; e && e !== document.body; e = e.parentElement) {
          const cs = getComputedStyle(e);
          if (/^(?:absolute|fixed)$/.test(cs.position) || (e !== letter && cs.float !== 'none') || /^inline-|table/.test(cs.display)) return true;
        }
        return false;
      }));
      const outcome = await structureExtractFromLivePage(page, fixture, testRel, testAbs, fixtureStem(testRel), unscripted && !measured, true);
      if (outcome.status !== 'extracted') return { status: 'bailed', reason: outcome.reason };
      dropClampedHeights(fixture.components, authored);
      return { status: 'baked', reason: result.note, html: outcome.html };
    } finally {
      await page.close().catch(() => {});          // a dead browser cannot close
    }
  }
  return { status: 'bailed', reason: reasons.join('; ') };
}

/**
 * Replace `fixture`'s content by the extraction of the page with its first letters and lines written as elements.
 * Returns null when no rule asks for it, else `{ status, reason?, html? }` with status 'baked' | 'skipped' | 'declined' |
 * 'bailed' | 'errored'. The fixture is written only on 'baked'; `html` is then the source every later pass must read.
 */
export async function firstFragmentFixture(fixture, testRel) {
  const testAbs = join(WPT_DIR, testRel);
  const html = await fs.readFile(testAbs, 'utf8');
  const trigger = firstFragmentTrigger(html, await linkedCssTextFor(html, testAbs));
  if (!trigger) return null;
  if (trigger.decline) return { status: 'declined', reason: trigger.decline };
  // Caught HERE because the batch loop's own catch would skip writing the fixture pair (same as the shadow pass).
  try {
    return await runWithBrowserRecovery(() => bakeOnce(fixture, testRel, testAbs, !isScripted(html)));
  } catch (err) {
    return { status: 'errored', reason: String(err?.message ?? err).split('\n')[0] };
  }
}
