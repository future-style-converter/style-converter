// tools/titan/optgroup-options.mjs — the options of an <optgroup> are the options of its <select> (wave 60).
//
// WHY. A closed drop-down shows its chosen option and is as wide as its widest one (HTML §4.10.7, §15.5.17). The runtimes
// read the <option>s right below the <select>: those in a group were not found, so the box was too narrow, and empty when
// the chosen one was among them. They are lifted out. Chrome measures an option of a group four spaces wider, which the
// open list shows as an indent; so do the options that are not shown. The label of the group is seen in the open list only.
//
// A list box (`multiple`, `size`) shows its groups and stays as it was.

const INDENT = '\u00a0'.repeat(4);

/** Lift the grouped options of every closed <select>, in place. Returns how many groups went. */
export function liftGroupedOptions(components) {
  let lifted = 0;
  for (const c of Object.values(components ?? {})) {
    lifted += liftGroupedOptions(c.children);
    if (c._tag !== 'select' || c._attrs?.multiple || Number(c._attrs?.size ?? 1) > 1) continue;
    const kids = Object.entries(c.children ?? {});
    if (!kids.some(([, k]) => k._tag === 'optgroup')) continue;
    const all = [];
    const grouped = new Set();
    let open = false;                                              // `<optgroup label="g"><option>x</select>`: no end tag
    for (const [id, k] of kids) {
      const held = k._tag === 'optgroup' ? Object.entries(k.children ?? {}) : [[id, k]];
      if (k._tag === 'optgroup') { open = !held.length; lifted += 1; }
      if (open || k._tag === 'optgroup') for (const [, o] of held) grouped.add(o);
      all.push(...held);
    }
    // The last one marked is chosen, else the first that is not disabled (HTML §4.10.7).
    const shown = all.findLast(([, o]) => o._attrs?.selected) ?? all.find(([, o]) => !o._attrs?.disabled) ?? all[0];
    c.children = Object.fromEntries(all.map(([id, o]) => [id,
      grouped.has(o) && o !== shown[1] && o._text ? { ...o, _text: INDENT + o._text } : o]));
  }
  return lifted;
}
