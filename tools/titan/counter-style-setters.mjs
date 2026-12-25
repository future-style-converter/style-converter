// tools/titan/counter-style-setters.mjs — wave 56, lane L4 U1.
//
// css-counter-styles-3 §7.1: assigning to a CSSCounterStyleRule attribute
// REPLACES that descriptor on the rule. cssomScriptVerdict
// (counter-style-author.mjs) already reads such a script and says which
// assignments take effect; until this wave the bake then gave up on the whole
// document, so `foo_rule.pad = '3 "0"'` painted "1. 2. 3." where the reference
// has "001. 002. 003.". Everything needed to finish the job is static — the
// rule, the value and the order of the assignments — so this module writes the
// new values into the extracted rules and the ordinary table build
// (buildAuthorTable) resolves them like any authored descriptor.

import { DESCRIPTOR_PARSERS, parseName, setterTakesEffect } from './counter-style-descriptors.mjs';

/**
 * The rules as they stand AFTER the script ran.
 *
 * @param rules       extractCounterStyleRules output; never mutated, because
 *                    the verdict's own bookkeeping points into it.
 * @param assignments the verdict's `assignments`, in source order; each names
 *                    its rule by `styleId` + `index`.
 * @returns a new rule list, or null when the script reaches a sheet whose rule
 *          indexes we cannot trust (see `mixedSheet`) — the caller then keeps
 *          its old bail instead of editing the wrong rule.
 */
export function applyCssomSetters(rules, assignments) {
  // Copy two levels: `decls` is the only nested object a setter writes to.
  const out = rules.map((r) => ({ ...r, decls: { ...r.decls } }));
  for (const { setter, value, styleId, index } of assignments) {
    const target = out.find((r) => r.styleId === styleId && r.index === index);
    // `sheet.rules[N]` counts EVERY rule of the sheet, ours counts only
    // @counter-style rules: with anything else in the sheet they disagree.
    if (!target || target.mixedSheet) return null;
    // Re-judged against the rule as it is NOW: an earlier assignment may have
    // changed what this one is allowed to do (`system: extends a` → `b` → `b`).
    if (!setterTakesEffect(setter, value, target.decls.system ?? { system: 'symbolic' })) continue;
    if (setter === 'name') {
      // §7.1 `name`: the rule now defines the new name. Its place in the sheet
      // stays, so a later duplicate still wins (cssom-name-setter). The setter
      // rejects reserved names, so the renamed rule has a valid one.
      target.name = parseName(value, { forSetter: true });
      target.invalidName = false;
      continue;
    }
    // camelCase attribute → descriptor (`additiveSymbols` → `additive-symbols`);
    // the parser cannot fail here, setterTakesEffect has just run it.
    const desc = setter.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`);
    target.decls[desc] = DESCRIPTOR_PARSERS[desc](value);
  }
  return out;
}
