// tools/titan/all-inherit-display.mjs — wave 58 lane L30: `all: inherit` takes
// the parent's `display` too.
//
// THE DEFECT, seen in css-cascade/all-prop-002: two divs with `all: inherit`
// inside a span are inline (css-cascade-4 §7.3.2: every property takes the
// parent's computed value), so their half squares stand side by side behind
// the green one. The native runtimes hand down inherited properties only; the
// divs stayed blocks and the second red half showed under the green square.
//
// THE RULE. The parent's display is known here, so it is written after the
// `all`, where it wins on every runtime (order of appearance, §6.4). A parent
// whose display is neither declared nor that of an inline tag is a block, and
// so is a component without a `display`: nothing to write. The other
// properties `all` hands down stay with the runtimes, which report them.

import { INLINE_TAGS, displayOf } from './inline-pieces.mjs';

/** Write the inherited display into every `all: inherit` element, in place.
 *  Returns the number of elements changed, for the extraction log. */
export function inheritDisplays(fixture) {
  let written = 0;
  const visit = (c, parentDisplay) => {
    const p = c.properties ?? {};
    const names = Object.keys(p);
    const inherits = String(p.all ?? '').trim().toLowerCase() === 'inherit';
    // A `display` written after the `all` is the author's own.
    if (inherits && parentDisplay && names.indexOf('display') < names.indexOf('all')) {
      delete p.display;                                    // re-added last: after the `all`
      p.display = parentDisplay;
      written += 1;
    }
    const own = displayOf(c) ?? (INLINE_TAGS.has(c._tag) && !p.all ? 'inline' : null);
    for (const child of Object.values(c.children ?? {})) visit(child, own);
  };
  for (const c of Object.values(fixture.components ?? {})) visit(c, null);
  return written;
}
