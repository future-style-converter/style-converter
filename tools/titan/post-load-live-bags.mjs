// tools/titan/post-load-live-bags.mjs — wave 58: the declarations a script CHANGED, for the properties the computed
// overlay does not read.
//
// WHY. The post-load overlay writes a fixed list of computed properties. Everything else on a component kept the value of
// the page BEFORE its script: css-text-decor/text-decoration-line-recalc drew the underline its script had turned into an
// overline, and css-gaps/flex/flex-gap-decorations-023 had no gap rules. Growing the list is no way out: most properties
// have a computed value on every element, and reading them all would declare them on every component.
//
// HOW. The settled page goes through the ordinary static extraction once more (a script's `el.style.x = …` is in the
// serialized style attribute, a class it set matches its rules), and each component takes the bag it got there. Only
// what somebody DECLARED can appear or go, in the spelling the static reader uses, `_decorations` included.
//
// NOT SEEN: declarations a script writes into a style SHEET (insertRule, rule.style). A serialized sheet is its source
// text, so such a page keeps what it had.

/** A script that STARTS an animation or transition declares it, but the overlay carries the value it has reached. Added
 *  here it would run once more, on top of that value (css-transforms/backface-visibility-hidden-animated-001). */
const IN_MOTION = /^(-webkit-)?(animation|transition)\b/;

/** One component's bag, in place, key order kept: an unchanged key must not move, or the document would change. */
function adoptBag(props, live) {
  let changed = 0;
  for (const name of Object.keys(props)) {
    if (name in live) continue;
    delete props[name];
    changed += 1;
  }
  for (const [name, value] of Object.entries(live)) {
    if (props[name] === value || IN_MOTION.test(name)) continue;
    props[name] = value;
    changed += 1;
  }
  return changed;
}

/**
 * Take the live declarations over. Both maps are `flattenComponents` results with the same ids (the caller checked).
 * Runs BEFORE the computed overlay, which still has the last word on the properties it reads.
 * @returns {number} how many components changed
 */
export function adoptLiveBags(original, live) {
  let changed = 0;
  for (const [id, cmp] of original) {
    const now = live.get(id);
    if (!now) continue;
    let touched = adoptBag(cmp.properties ?? (cmp.properties = {}), now.properties ?? {}) > 0;
    // The lines of a folded <u>/<s> chain name their colour as a token, so they change with it.
    if (JSON.stringify(cmp._decorations) !== JSON.stringify(now._decorations)) {
      if (now._decorations) cmp._decorations = now._decorations; else delete cmp._decorations;
      touched = true;
    }
    if (touched) changed += 1;
  }
  return changed;
}
