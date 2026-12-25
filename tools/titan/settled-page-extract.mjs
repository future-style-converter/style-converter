// tools/titan/settled-page-extract.mjs — deliver the page a view-transition test ends on when no transition is left.
//
// WHY. css-view-transitions/fragmented-during-transition-skips starts a transition, then puts its container into two
// columns; the browser skips the transition and the reference is the plain two-column page. Two passes open that test. The
// post-load pass has no /common/reftest-wait.js, so the script dies on `failIfNot` and the pass delivers the page BEFORE
// the script. The view-transition bake has the helpers and reaches the end, then found "no active transition" and threw
// that page away. The page is an ordinary document there, so it goes through the ordinary structure extraction.
import { structureExtractFromLivePage } from './post-load-extract.mjs';
import { fixtureStem } from './safe-name.mjs';
import { bakeMarkerStrings } from './marker-string-bake.mjs';

/** May the settled page replace this fixture? Returns null for yes, else the reason. Two facts decide it:
 *  1. the post-load pass delivered the fixture already. Only its STATE is corrected here; a test that was excluded from
 *     scoring as undelivered must not enter by this side door;
 *  2. no later bake wrote into the tree. The bidi and counter bakes ran before this one, on the old tree; replacing the
 *     tree would silently drop their work. Each of them leaves a reason in `lossyReasons` that a plain extraction does not. */
export function settledRefusal(fixture, fresh) {
  if (fixture._wpt.postLoadExtracted !== true) return 'not delivered by the post-load pass';
  const known = new Set(fresh._wpt.lossyReasons ?? []);
  const lost = (fixture._wpt.lossyReasons ?? []).filter((r) => !known.has(r));
  return lost.length ? `would drop ${lost.join(', ')}` : null;
}

/** Same components, whatever the order of the keys inside a property bag? The two extraction routes write the same
 *  declarations in a different order, and an unchanged page must leave the fixture byte-identical. */
export function sameComponents(a, b) {
  const sorted = (v) => {
    if (Array.isArray(v)) return v.map(sorted);
    if (!v || typeof v !== 'object') return v;
    return Object.fromEntries(Object.keys(v).sort().map((k) => [k, sorted(v[k])]));
  };
  // Order of the COMPONENTS is content (it is the drawing order), so their ids are compared as a list first.
  return JSON.stringify(Object.keys(a)) === JSON.stringify(Object.keys(b))
    && JSON.stringify(sorted(a)) === JSON.stringify(sorted(b));
}

/** Extract the settled `page` aside and judge whether it may replace `fixture`, without touching it. Returns
 *  `{ fresh }` or `{ refusal }`. */
export async function readSettledPage(page, fixture, testRel, testAbs) {
  // Same rule as the post-load pass: the fixture format has no scroll position, so a scrolled page is not deliverable.
  const scrolled = await page.evaluate(() => [...document.querySelectorAll('*')].some((e) => e.scrollTop || e.scrollLeft));
  if (scrolled) return { refusal: 'scrolled' };
  const fresh = { _wpt: {}, components: {} };                 // extracted aside, so every check below runs before a change
  const outcome = await structureExtractFromLivePage(page, fresh, testRel, testAbs, fixtureStem(testRel));
  if (outcome.status !== 'extracted') return { refusal: outcome.reason };
  bakeMarkerStrings(fresh);                                   // ran on the old tree before this bake, and leaves no lossy reason to notice it by
  const refusal = settledRefusal(fixture, fresh);
  return refusal ? { refusal } : { fresh };
}

/** Extract the settled `page` and, when it differs from what `fixture` holds, adopt it. Returns a short note for the log
 *  line in every case, so no outcome is silent. A refusal or bail leaves the fixture untouched. */
export async function deliverSettledPage(page, fixture, testRel, testAbs) {
  const { fresh, refusal } = await readSettledPage(page, fixture, testRel, testAbs);
  if (refusal) return `settled page not taken: ${refusal}`;
  if (sameComponents(fixture.components, fresh.components)) return 'settled page unchanged';
  fixture._wpt = fresh._wpt;                                  // provenance of the tree that ships, both stamps included
  fixture.components = fresh.components;
  return 'settled page delivered';
}
