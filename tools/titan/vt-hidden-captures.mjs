// tools/titan/vt-hidden-captures.mjs — an element whose view-transition snapshots are all hidden is not painted
// (wave 57, lane L13 U2).
//
// WHY. While a transition runs, a captured element is painted only through its snapshots (css-view-transitions-1 §3).
// Many tests keep the transition alive with a decoy: a 10px square whose group runs for 300 s while its image pair is
// invisible. When the bake gives up on such a page (the TARGET's snapshot is not a flat colour), the ordinary page ships,
// and that page knows nothing of the pseudo-element rules: the decoy stood beside the target as a stray grey square in
// content-with-transform-{old,new}-image and animating-new-content{,-subset}. The last two also change a colour once
// the transition is ready, which the post-load pass cannot see (it has no /common/reftest-wait.js).
//
// WHAT. Hide those elements in the live page and hand that page to the ordinary structure extraction. The live page is
// the picture only while every painted snapshot is a `new` one (a live view of the element), or when the script left the
// page as the fixture already has it. break-inside-avoid-child paints an OLD snapshot of a changed page and stays out.
import { deliverSettledPage, readSettledPage, sameComponents } from './settled-page-extract.mjs';

/** Sort the captured names of a walk: `hidden` have a group and no painted leaf, `old` show an old picture the live page
 *  may not have. `groupExists` and `leafPainted` are the bake's own answers, handed in so there is one rule for both.
 *  `solved` holds the measured snapshots: a group still fading between two equal flat pictures (the root's 250 ms default
 *  fade, whose state depends on how fast this machine is) shows the live picture at every moment of it. */
export function sortCaptures(walk, solved, { groupExists, leafPainted }) {
  const groups = walk.groups.filter((g) => groupExists(g));
  const flat = (s) => s && !s.error && s.uniform;
  const sameBoth = (g) => {
    const [before, after] = [solved[`${g.name}|old`], solved[`${g.name}|new`]];
    return flat(before) && flat(after) && JSON.stringify([before.rect, before.rgba]) === JSON.stringify([after.rect, after.rgba]);
  };
  return {
    hidden: groups.filter((g) => !leafPainted(g, g.old) && !leafPainted(g, g.new)).map((g) => g.name),
    old: groups.filter((g) => leafPainted(g, g.old) && !(leafPainted(g, g.new) && sameBoth(g))).map((g) => g.name),
  };
}

/** Runs INSIDE the page. Hides every element that holds one of `names`; returns how many, or -1 (page untouched) when
 *  one of them contains another captured element, which has its own snapshots and would vanish with it. */
export function inPageHideCaptures(names) {
  const nameOf = (el) => getComputedStyle(el).viewTransitionName;
  const targets = [...document.querySelectorAll('body *')].filter((el) => names.includes(nameOf(el)));
  if (targets.some((el) => [...el.querySelectorAll('*')].some((d) => nameOf(d) !== 'none'))) return -1;
  for (const el of targets) {
    // The whole subtree is in the snapshot, also a descendant that sets `visibility: visible` itself.
    // `visibility`, not `display`: the element keeps its place in the layout.
    for (const e of [el, ...el.querySelectorAll('*')]) {
      if (getComputedStyle(e).visibility === 'visible') e.style.setProperty('visibility', 'hidden', 'important');
    }
  }
  return targets.length;
}

/** For a given-up bake on a running transition: deliver the live page without its hidden captures. Returns a note for
 *  the log line, or null when the page has none. The fixture changes only when the note says `delivered`. */
export async function deliverWithoutHiddenCaptures({ page, walk, solved, rules, fixture, testRel, testAbs }) {
  const { hidden, old } = sortCaptures(walk, solved, rules);
  if (!hidden.length) return null;
  // A hidden root means the page content itself is invisible around the captured elements: not this case.
  if (hidden.includes(walk.rootCaptureName)) return 'hidden captures kept: the root is one of them';
  if (old.length) {
    const { fresh, refusal } = await readSettledPage(page, fixture, testRel, testAbs);
    if (refusal) return `hidden captures kept: ${refusal}`;
    if (!sameComponents(fixture.components, fresh.components)) return `hidden captures kept: '${old[0]}' paints its old picture of a page that has changed`;
  }
  const count = await page.evaluate(inPageHideCaptures, hidden);
  if (count < 0) return 'hidden captures kept: one contains another captured element';
  // A name whose element is gone has nothing left to paint in the page either.
  if (!count) return 'hidden captures kept: no element holds the name';
  return `${count} hidden capture${count === 1 ? '' : 's'}, ${await deliverSettledPage(page, fixture, testRel, testAbs)}`;
}
